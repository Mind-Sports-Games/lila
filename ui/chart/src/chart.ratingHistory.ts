import 'chartjs-adapter-dayjs-4';
import {
  Chart,
  LineController,
  LineElement,
  LinearScale,
  PointElement,
  TimeScale,
  Tooltip,
  type ChartConfiguration,
  type ChartDataset,
  type Plugin,
  type PointStyle,
} from 'chart.js';
import zoomPlugin from 'chartjs-plugin-zoom';
import dayjs from 'dayjs';
import utc from 'dayjs/plugin/utc';
import { PipsMode, create as createSlider, type API as NoUiSlider } from 'nouislider';
import {
  contrastText,
  favSomeOpacity,
  fontColor,
  fontFamily,
  gridColor,
  hoverBorderColor,
  maybeChart,
  primaryColor,
  seriesColor,
  seriesDash,
  tooltipBgColor,
  tooltipOpts,
  withAlpha,
} from './index';

Chart.register(LineController, LinearScale, TimeScale, PointElement, LineElement, Tooltip, zoomPlugin);
Chart.defaults.font = fontFamily();
dayjs.extend(utc);

interface Serie {
  name: string;
  points: [number, number, number, number][];
}

interface Favourites {
  mine: string[];
  theirs: string[];
}

const oneDay = 86400000;
const pointStyles: PointStyle[] = ['circle', 'triangle', 'rectRot', 'rect', 'rectRounded'];

const dateFormat = (() => {
  let formatter: (ts: number) => string;
  return () =>
    (formatter ??= (() => {
      try {
        const df = new Intl.DateTimeFormat(document.documentElement.lang, {
          month: 'short',
          day: '2-digit',
          year: 'numeric',
          timeZone: 'UTC',
        });
        return (ts: number) => df.format(new Date(ts));
      } catch {
        return (ts: number) => new Date(ts).toLocaleDateString();
      }
    })());
})();

// Every series is sampled on one shared grid of dates, so index N means the same
// day in all of them — that is what lets a single hover report every variant at
// once, the way Highstock's shared tooltip did. Outside a variant's own span the
// value is null, so each line still starts and stops where its games do, give or
// take a step: it runs on to the first grid date at or after its last game.
function fill(
  points: [number, number, number, number][],
  step: number,
  gridStart: number,
  gridEnd: number,
): { x: number; y: number | null }[] {
  const stamped = points.map(p => ({ x: Date.UTC(p[0], p[1], p[2]), y: p[3] }));
  const lastPlayed = stamped.length ? stamped[stamped.length - 1].x : -Infinity;
  const out: { x: number; y: number | null }[] = [];
  let i = 0;
  let last: number | null = null;
  for (let d = gridStart, prev = -Infinity; prev < gridEnd; prev = d, d = Math.min(d + oneDay * step, gridEnd)) {
    while (i < stamped.length && stamped[i].x <= d) last = stamped[i++].y;
    out.push({ x: d, y: prev >= lastPlayed ? null : last });
  }
  return out;
}

function datasets(
  data: Serie[],
  singlePerfName: string | undefined,
  step: number,
  gridStart: number,
  gridEnd: number,
): ChartDataset<'line'>[] {
  return data
    .map((serie, i) => ({ serie, i }))
    .filter(({ serie }) => !singlePerfName || serie.name === singlePerfName)
    .map(({ serie, i }) => ({
      type: 'line' as const,
      label: serie.name,
      // chart.js renders a null y as a gap, but its Point type does not admit one.
      data: fill(serie.points, step, gridStart, gridEnd) as unknown as ChartDataset<'line'>['data'],
      borderColor: seriesColor(i),
      backgroundColor: seriesColor(i),
      borderDash: seriesDash(i),
      borderCapStyle: 'round',
      borderJoinStyle: 'round',
      pointStyle: pointStyles[i % pointStyles.length],
      borderWidth: 2,
      pointRadius: 0,
      pointHoverRadius: 5,
      pointHoverBorderWidth: 2,
      pointHoverBackgroundColor: '#fff',
      pointHoverBorderColor: seriesColor(i),
      normalized: true,
    }));
}

// A vertical guide at the hovered position, so a value on one line is easy to read
// off against the others.
const crosshair: Plugin<'line'> = {
  id: 'crosshair',
  afterDraw(chart) {
    const active = chart.getActiveElements();
    if (!active.length) return;
    const { ctx, chartArea } = chart;
    const x = active[0].element.x;
    ctx.save();
    ctx.beginPath();
    ctx.setLineDash([4, 4]);
    ctx.lineWidth = 1;
    ctx.strokeStyle = hoverBorderColor;
    ctx.moveTo(x, chartArea.top);
    ctx.lineTo(x, chartArea.bottom);
    ctx.stroke();
    ctx.restore();
  },
};

function roundedRect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

interface EndLabelBox {
  x: number;
  y: number;
  w: number;
  h: number;
  // Clickable band: the full column width, meeting the neighbours halfway.
  hitTop: number;
  hitBottom: number;
  label: string;
  text: string;
  color: string;
  last: LastPoint;
}

// Where a line stops on screen, at its true height, and that day on the grid.
interface LastPoint {
  x: number;
  y: number;
  day: number;
}

interface EndLabelState {
  boxes: EndLabelBox[];
  hovered?: EndLabelBox;
  // Series singled out by clicking their badge; empty means everything is shown as usual.
  focus: Set<string>;
  favOnly: boolean;
  // Opacity of the star beside each favourite's badge while favOnly is on.
  stars: Map<string, number>;
  baseColor: Map<string, string>;
  // Days each series was played: the grid can be up to a step late.
  dates: Map<string, number[]>;
  onFocusChange?: () => void;
}

// Per-chart state for endLabels, keyed off the instance rather than the plugin
// object, so the plugin stays reentrant if more than one chart is ever on a page.
const endLabelState = new WeakMap<Chart<'line'>, EndLabelState>();

function getState(chart: Chart<'line'>): EndLabelState {
  let state = endLabelState.get(chart);
  if (!state) {
    state = { boxes: [], focus: new Set(), favOnly: false, stars: new Map(), baseColor: new Map(), dates: new Map() };
    endLabelState.set(chart, state);
  }
  return state;
}

const isFocused = (chart: Chart<'line'>, label: string) => {
  const { focus } = getState(chart);
  return !focus.size || focus.has(label);
};

const dimmedBadgeAlpha = 0.3;

// Focused lines stay, the rest are hidden: only their badges remain, faded. Datasets
// are swapped wholesale when the day-step changes, so this runs on every fresh set as
// well as on click.
function applyFocus(chart: Chart<'line'>): void {
  const { focus, baseColor } = getState(chart);
  chart.data.datasets.forEach(ds => {
    const label = ds.label as string;
    const color = baseColor.get(label) ?? (ds.borderColor as string);
    const on = !focus.size || focus.has(label);
    ds.borderColor = on ? color : 'transparent';
    ds.borderWidth = focus.size && on ? 3 : 2;
    ds.pointHoverRadius = on ? 5 : 0;
    ds.pointHoverBorderWidth = on ? 2 : 0;
  });
}

const hitBox = (chart: Chart<'line'>, x: number, y: number) =>
  x >= chart.chartArea.right ? getState(chart).boxes.find(b => y >= b.hitTop && y <= b.hitBottom) : undefined;

// Rating badges pinned to the right edge, one per visible line, showing the value
// at the current right edge of the view — so panning updates them like a readout.
// Hovering one shows which series it is, since the badge alone is just a number.
const endLabelWidth = 44;
// Column kept for the stars between the plot and the badges, on charts with favourites.
const starGutter = 12;
const idealBadgeGap = 15;
const denseGapThreshold = 13;
const denseBarWidth = 20;
const maxTooltipRows = 14;

// Ties a badge to the end of its line, which may be far from the right edge.
function drawLink(ctx: CanvasRenderingContext2D, { x, y, h, color, last }: EndLabelBox, plotRight: number) {
  ctx.save();
  ctx.strokeStyle = ctx.fillStyle = color;
  ctx.lineWidth = 1.5;
  ctx.beginPath();
  ctx.setLineDash([3, 4]);
  ctx.moveTo(last.x, last.y);
  ctx.lineTo(plotRight, last.y);
  ctx.lineTo(x - 2, y + h / 2);
  ctx.stroke();
  ctx.beginPath();
  ctx.arc(last.x, last.y, 3.5, 0, 2 * Math.PI);
  ctx.fill();
  ctx.restore();
}

const ringRadius = 5;

// Nothing but a point to the eye: a single day played, or a few so close at this zoom
// that the line between them is no longer than its ring is wide.
function isIsolated({ data, scales }: Chart<'line'>, { label, last }: EndLabelBox): boolean {
  const points = data.datasets.find(ds => ds.label === label)?.data as unknown as { x: number; y: number | null }[];
  return points.every(
    p =>
      p.y === null ||
      Math.hypot(scales.x.getPixelForValue(p.x) - last.x, scales.y.getPixelForValue(p.y) - last.y) <=
        2 * ringRadius + 2,
  );
}

// An upright stroke, fading away from the point, makes it stand out and reads as one
// moment rather than a period.
function drawIsolated(ctx: CanvasRenderingContext2D, boxes: EndLabelBox[], { top, bottom }: Chart['chartArea']) {
  ctx.save();
  ctx.lineWidth = 3;
  boxes.forEach(({ color, last: { x, y } }) => {
    const fade = ctx.createLinearGradient(0, top, 0, bottom);
    fade.addColorStop(0, withAlpha(color, 0.12));
    fade.addColorStop(Math.max(0, Math.min(1, (y - top) / (bottom - top))), color);
    fade.addColorStop(1, withAlpha(color, 0.12));
    ctx.strokeStyle = fade;
    ctx.beginPath();
    ctx.moveTo(x, top);
    ctx.lineTo(x, bottom);
    ctx.stroke();
  });
  // Points last: several variants can share a day, so one's stroke crosses another's point.
  ctx.lineWidth = 2;
  ctx.fillStyle = '#fff';
  boxes.forEach(({ color, last: { x, y } }) => {
    ctx.strokeStyle = color;
    ctx.beginPath();
    ctx.arc(x, y, ringRadius, 0, 2 * Math.PI);
    ctx.fill();
    ctx.stroke();
  });
  ctx.restore();
}

const endLabels: Plugin<'line'> = {
  id: 'endLabels',
  afterDatasetsDraw(chart) {
    const { ctx, chartArea, scales } = chart;
    const state = getState(chart);
    const xMax = scales.x.max;
    const xMin = scales.x.min;
    const entries: { y: number; text: string; color: string; label: string; last: LastPoint }[] = [];
    chart.data.datasets.forEach((ds, i) => {
      if (chart.getDatasetMeta(i).hidden) return;
      if (state.favOnly && !state.stars.has(ds.label as string)) return;
      const points = ds.data as unknown as { x: number; y: number | null }[];
      // Last rating this variant actually held within the visible window, skipping
      // the nulls it carries outside its own span.
      let last: { x: number; y: number } | undefined;
      for (let j = points.length - 1; j >= 0; j--) {
        if (points[j].x <= xMax && points[j].y !== null && points[j].y !== undefined) {
          last = points[j] as { x: number; y: number };
          break;
        }
      }
      // A line that ended before this window starts is not on screen, so it gets
      // no badge either.
      if (!last || last.x < xMin) return;
      const y = scales.y.getPixelForValue(last.y);
      entries.push({
        y,
        text: String(Math.round(last.y)),
        color: state.baseColor.get(ds.label as string) ?? (ds.borderColor as string),
        label: (ds.label as string) ?? '',
        last: { x: scales.x.getPixelForValue(last.x), y, day: last.x },
      });
    });

    if (!entries.length) {
      state.boxes = [];
      return;
    }

    entries.sort((a, b) => a.y - b.y);
    const available = chartArea.bottom - chartArea.top;
    const fitsAtValue = entries.length * idealBadgeGap <= available;

    if (fitsAtValue) {
      // Few enough lines that each badge can sit at its true rating height; only
      // nudge apart local collisions: down first, then back up off the bottom edge,
      // which closes gaps above instead of shifting the whole column.
      let min = chartArea.top;
      entries.forEach(e => {
        e.y = Math.max(e.y, min);
        min = e.y + idealBadgeGap;
      });
      let max = chartArea.bottom;
      for (let i = entries.length - 1; i >= 0; i--) {
        entries[i].y = Math.min(entries[i].y, max);
        max = entries[i].y - idealBadgeGap;
      }
    } else {
      // Too many lines to place at their true value height without piling up:
      // spread them evenly instead. Relative order (so highest-to-lowest ranking)
      // survives; exact vertical position no longer maps to the rating, which is
      // why the value stays on the badge and the name is a hover away.
      const gap = available / entries.length;
      entries.forEach((e, i) => (e.y = chartArea.top + gap * (i + 0.5)));
    }

    const gap = fitsAtValue ? idealBadgeGap : available / entries.length;
    const dense = gap < denseGapThreshold;

    const boxes: EndLabelBox[] = [];
    const x = chartArea.right + 6 + (state.stars.size ? starGutter : 0);
    ctx.save();
    if (dense) {
      // Below readable pill size: a short bar carries the colour only, value and
      // name surface together on hover.
      const radius = Math.max(2, Math.min(4, gap / 2 - 1));
      entries.forEach(({ y, color, text, label, last }) => {
        ctx.globalAlpha = isFocused(chart, label) ? 1 : dimmedBadgeAlpha;
        roundedRect(ctx, x, y - radius, denseBarWidth, radius * 2, radius);
        ctx.fillStyle = color;
        ctx.fill();
        boxes.push({
          x,
          y: y - radius,
          w: denseBarWidth,
          h: radius * 2,
          hitTop: 0,
          hitBottom: 0,
          label,
          text,
          color,
          last,
        });
      });
    } else {
      const pillHeight = Math.min(15, Math.max(10, gap - 2));
      const font = fontFamily(pillHeight >= 14 ? 11 : 9, 'bold');
      ctx.font = `${font.weight} ${font.size}px ${font.family}`;
      ctx.textBaseline = 'middle';
      ctx.textAlign = 'center';
      entries.forEach(({ y, text, color, label, last }) => {
        const pillWidth = Math.max(ctx.measureText(text).width + 10, endLabelWidth - 6);
        ctx.globalAlpha = isFocused(chart, label) ? 1 : dimmedBadgeAlpha;
        roundedRect(ctx, x, y - pillHeight / 2, pillWidth, pillHeight, pillHeight / 2);
        ctx.fillStyle = color;
        ctx.fill();
        ctx.fillStyle = contrastText(color);
        ctx.fillText(text, x + pillWidth / 2, y + 0.5);
        const star = state.favOnly && state.stars.get(label);
        if (star) {
          ctx.save();
          ctx.globalAlpha = star;
          ctx.font = '11px playstrategy';
          ctx.fillStyle = primaryColor();
          ctx.fillText('t', x - 8, y + 0.5);
          ctx.restore();
        }
        boxes.push({
          x,
          y: y - pillHeight / 2,
          w: pillWidth,
          h: pillHeight,
          hitTop: 0,
          hitBottom: 0,
          label,
          text,
          color,
          last,
        });
      });
    }
    ctx.restore();

    const centers = boxes.map(b => b.y + b.h / 2);
    // The end badges can overhang the chart area by half their height.
    boxes.forEach((b, i) => {
      b.hitTop = i === 0 ? 0 : (centers[i - 1] + centers[i]) / 2;
      b.hitBottom = i === boxes.length - 1 ? chart.height : (centers[i] + centers[i + 1]) / 2;
    });

    state.boxes = boxes;
    state.hovered = boxes.find(b => b.label === state.hovered?.label);

    const selected = boxes.filter(b => state.focus.has(b.label));
    // A variant's own page has nothing else to show, so its point needs no click.
    const isolated = (chart.data.datasets.length === 1 ? boxes : selected).filter(b => isIsolated(chart, b));
    drawIsolated(ctx, isolated, chartArea);
    // The star filter focuses every favourite at once: too many links to read.
    if (!state.favOnly) selected.filter(b => !isolated.includes(b)).forEach(b => drawLink(ctx, b, chartArea.right));

    if (state.hovered) {
      const { hovered } = state;
      const name = dense ? `${hovered.label}: ${hovered.text}` : hovered.label;
      const { day } = hovered.last;
      const played =
        state.dates
          .get(hovered.label)
          ?.filter(d => d <= day)
          .pop() ?? day;
      const content = `${name} · ${dateFormat()(played)}`;
      ctx.save();
      const padding = 7;
      const height = 22;
      const labelFont = fontFamily(12, 'bold');
      ctx.font = `${labelFont.weight} ${labelFont.size}px ${labelFont.family}`;
      const width = ctx.measureText(content).width + padding * 2;
      // Anchor to the left of the badge stack so it never runs off the canvas edge.
      const bx = Math.max(chartArea.left, chartArea.right - width - 2);
      let by = Math.min(Math.max(hovered.y + hovered.h / 2 - height / 2, chartArea.top), chartArea.bottom - height);
      // Kept off the isolated point it names: above it, or below when there is no room.
      const { x: px, y: py } = hovered.last;
      if (isolated.includes(hovered) && px > bx - 8 && py > by - 8 && py < by + height + 8)
        by = py - height - 10 < chartArea.top ? py + 10 : py - height - 10;
      roundedRect(ctx, bx, by, width, height, 4);
      ctx.fillStyle = tooltipBgColor;
      ctx.fill();
      ctx.strokeStyle = hovered.color;
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.fillStyle = fontColor;
      ctx.textAlign = 'left';
      ctx.textBaseline = 'middle';
      ctx.fillText(content, bx + padding, by + height / 2 + 0.5);
      ctx.restore();
    }
  },
  afterEvent(chart, args) {
    const state = getState(chart);
    const { event } = args;
    if (event.type === 'mouseout') {
      if (state.hovered) {
        state.hovered = undefined;
        chart.canvas.style.cursor = 'default';
        args.changed = true;
      }
      return;
    }
    if (event.x === null || event.y === null) return;
    const hit = hitBox(chart, event.x, event.y);
    if (event.type === 'click') {
      if (!hit) return;
      if (state.focus.has(hit.label)) state.focus.delete(hit.label);
      else state.focus.add(hit.label);
      if (!state.focus.size) state.favOnly = false;
      applyFocus(chart);
      chart.update('none');
      state.onFocusChange?.();
      return;
    }
    if (event.type !== 'mousemove') return;
    if ((hit?.label ?? null) === (state.hovered?.label ?? null)) return;
    state.hovered = hit;
    chart.canvas.style.cursor = hit ? 'pointer' : 'default';
    args.changed = true;
  },
};

const ranges: [string, (end: dayjs.Dayjs) => dayjs.Dayjs][] = [
  ['1m', end => end.subtract(1, 'month')],
  ['3m', end => end.subtract(3, 'month')],
  ['6m', end => end.subtract(6, 'month')],
  ['YTD', end => end.startOf('year')],
  ['1y', end => end.subtract(1, 'year')],
  ['all', end => end],
];

export function ratingHistoryChart(
  el: HTMLElement,
  data: Serie[],
  singlePerfName?: string,
  favourites?: Favourites,
): void {
  const canvas = el.querySelector('canvas') as HTMLCanvasElement | null;
  const sliderEl = el.querySelector('.time-range-slider') as HTMLElement | null;
  const buttonsEl = el.querySelector('.time-selector-buttons .time-ranges') as HTMLElement | null;
  const resetEl = el.querySelector('.time-selector-buttons .focus-reset') as HTMLElement | null;
  const favFilterEl = el.querySelector('.time-selector-buttons .fav-filter') as HTMLElement | null;
  if (!canvas || maybeChart(canvas)) return;

  const shown = data.filter(s => !singlePerfName || s.name === singlePerfName);
  if (!shown.length || shown.every(s => !s.points.length)) {
    el.style.display = 'none';
    return;
  }

  const played = new Set(shown.filter(s => s.points.length).map(s => s.name));
  const stars = new Map<string, number>();
  favourites?.mine.filter(n => played.has(n)).forEach(n => stars.set(n, 1));
  favourites?.theirs.filter(n => played.has(n)).forEach(n => stars.set(n, favSomeOpacity()));

  const all = shown.flatMap(s => s.points.map(p => Date.UTC(p[0], p[1], p[2])));
  const minDate = Math.min(...all);
  const maxDate = Math.max(...all);
  // A variant played on a single day gives a zero-width range. noUiSlider divides
  // its margin option by (max - min) internally, so a real 0 there sends that
  // division to Infinity and the slider never finishes laying out — pad the range
  // by a day so it always has a real span to work with.
  const singleDay = minDate === maxDate;
  const startDate = minDate - (singleDay ? oneDay : 0);
  const endDate = maxDate + (singleDay ? oneDay : 0);

  const steps = [1, 7, 14].map(step => datasets(data, singlePerfName, step, startDate, endDate));
  const stepFor = (span: number) => (span > 4 * 365 * oneDay ? 2 : span > 2 * 365 * oneDay ? 1 : 0);
  let currentStep = -1;

  canvas.style.touchAction = 'pan-y';

  const config: ChartConfiguration<'line'> = {
    type: 'line',
    data: { datasets: [] },
    options: {
      maintainAspectRatio: false,
      responsive: true,
      animation: false,
      normalized: true,
      parsing: false,
      layout: { padding: { left: 4, right: endLabelWidth + (stars.size ? starGutter : 0) } },
      // 'index' reports every series at the hovered date, matching the shared
      // tooltip Highstock gave us. It relies on all series sharing one x grid.
      interaction: { mode: 'index', axis: 'x', intersect: false },
      scales: {
        x: { type: 'time', display: false, min: startDate, max: endDate, grid: { display: false } },
        y: {
          ticks: { color: fontColor, font: fontFamily() },
          border: { display: false },
          grid: { color: gridColor, drawTicks: false },
        },
      },
      plugins: {
        legend: { display: false },
        tooltip: tooltipOpts({
          usePointStyle: true,
          displayColors: true,
          boxWidth: 8,
          boxHeight: 8,
          boxPadding: 2,
          rtl: document.dir === 'rtl',
          // Highest rating first, and drop variants with no games yet at this date.
          itemSort: (a, b) => (b.parsed.y ?? 0) - (a.parsed.y ?? 0),
          filter: (item, _i, all) => {
            if (item.parsed.y === null || item.parsed.y === undefined) return false;
            const chart = item.chart as Chart<'line'>;
            if (!isFocused(chart, item.dataset.label as string)) return false;
            const rated = all.filter(
              t => t.parsed.y !== null && t.parsed.y !== undefined && isFocused(chart, t.dataset.label as string),
            );
            if (rated.length <= maxTooltipRows) return true;
            // Past a readable height the tooltip would run off the chart, so keep
            // the top rows and let the footer account for the rest.
            const cutoff = rated.map(t => t.parsed.y).sort((a, b) => b - a)[maxTooltipRows - 1];
            return item.parsed.y >= cutoff;
          },
          callbacks: {
            title: items => (items.length ? dateFormat()(items[0].parsed.x) : ''),
            label: item => `${item.dataset.label}: ${item.parsed.y}`,
            footer: items => {
              const chart = items[0]?.chart as Chart<'line'> | undefined;
              if (!chart) return '';
              const total = chart.data.datasets.filter(ds => {
                const p = ds.data[items[0].dataIndex] as { y: number | null } | null;
                return p && p.y !== null && p.y !== undefined && isFocused(chart, ds.label as string);
              }).length;
              const hidden = total - items.length;
              return hidden > 0 ? `+${hidden} more` : '';
            },
          },
        }),
        zoom: {
          limits: { x: { min: startDate, max: endDate } },
          pan: {
            enabled: true,
            mode: 'x',
            onPanStart: ({ chart }) => {
              toggleEvents(chart, true);
              return true;
            },
            onPan: ({ chart }) => syncSlider(chart),
            onPanComplete: ({ chart }) => toggleEvents(chart, false),
          },
        },
      },
    },
    plugins: [crosshair, endLabels],
  };
  const chart = new Chart(canvas, config);
  const state = getState(chart);
  state.stars = stars;
  data.forEach((serie, i) => {
    state.baseColor.set(serie.name, seriesColor(i));
    state.dates.set(
      serie.name,
      serie.points.map(p => Date.UTC(p[0], p[1], p[2])),
    );
  });

  function setFocus(labels: Iterable<string>, favOnly: boolean) {
    state.focus = new Set(labels);
    state.favOnly = favOnly;
    applyFocus(chart);
    chart.update('none');
    state.onFocusChange?.();
  }
  const clearFocus = () => setFocus([], false);

  const favButton = favFilterEl?.querySelector('button');
  state.onFocusChange = () => {
    resetEl?.classList.toggle('none', !state.focus.size || state.favOnly);
    favButton?.setAttribute('aria-pressed', String(state.favOnly));
    favButton?.querySelector('.fav-star')?.classList.toggle('on', state.favOnly);
  };
  resetEl?.addEventListener('click', clearFocus);
  if (state.stars.size) {
    favFilterEl?.classList.remove('none');
    favButton?.addEventListener('click', () => (state.favOnly ? clearFocus() : setFocus(state.stars.keys(), true)));
  }
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape' && state.focus.size) clearFocus();
  });

  // Hovering while dragging is pure cost, so events go away for the duration.
  function toggleEvents(c: Chart, stop: boolean) {
    c.options.events = stop ? [] : undefined;
    if (stop) c.setActiveElements([]);
    c.options.plugins!.tooltip!.enabled = !stop;
  }

  function applyStep(span: number) {
    const step = stepFor(span);
    if (step === currentStep) return;
    currentStep = step;
    chart.data.datasets = steps[step];
    applyFocus(chart);
  }

  let slider: NoUiSlider | undefined;
  let syncing = false;

  function render(min: number, max: number) {
    applyStep(max - min);
    chart.options.scales!.x!.min = min;
    chart.options.scales!.x!.max = max;
    chart.update('none');
  }

  // Both the slider and panning drive the same range, so guard against them
  // echoing each other back and forth.
  function show(min: number, max: number) {
    render(min, max);
    if (slider && !syncing) {
      syncing = true;
      slider.set([min, max], false, true);
      syncing = false;
    }
  }

  function syncSlider(c: Chart) {
    show(c.scales.x.min, c.scales.x.max);
  }

  if (sliderEl) {
    const labels = new Map<number, string>();
    for (let y = dayjs.utc(startDate).year(); y <= dayjs.utc(endDate).year(); y++) {
      const jan = Date.UTC(y, 0, 1);
      if (jan > startDate && jan < endDate) labels.set(jan, String(y));
    }

    if (labels.size < 2) {
      labels.clear();
      labels.set(startDate, dayjs.utc(startDate).format('MMM YYYY'));
      labels.set(endDate, dayjs.utc(endDate).format('MMM YYYY'));
    }
    const pipValues = [...labels.keys()];
    slider = createSlider(sliderEl, {
      start: [startDate, endDate],
      connect: true,
      behaviour: 'drag',
      range: { min: startDate, max: endDate },
      step: oneDay * 7,
      margin: oneDay * 7,
      pips: {
        mode: PipsMode.Values,
        values: pipValues.filter((_, i) => pipValues.length < 7 || i % 2 === 0) as unknown as number[],
        density: 100,
        format: { to: (v: number) => labels.get(v) ?? '', from: Number },
      },
    });
    slider.on('update', (values: (string | number)[]) => {
      if (syncing) return;
      const [min, max] = values.map(Number);
      syncing = true;
      render(min, max);
      syncing = false;
    });
  }

  if (buttonsEl) {
    const end = dayjs.utc(endDate);
    ranges.forEach(([label, from]) => {
      const min = label === 'all' ? startDate : from(end).valueOf();
      if (label !== 'all' && min < startDate) return;
      const btn = document.createElement('button');
      btn.className = 'btn-rack__btn';
      btn.textContent = label;
      btn.addEventListener('click', () => {
        buttonsEl.querySelectorAll('.btn-rack__btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        show(Math.max(min, startDate), endDate);
      });
      buttonsEl.appendChild(btn);
    });
  }

  // Default to the last three months, as upstream does.
  show(Math.max(dayjs.utc(endDate).subtract(3, 'month').valueOf(), startDate), endDate);
  el.querySelector('.spinner')?.remove();
}

playstrategy.ratingHistoryChart = (data: Serie[], singlePerfName?: string, favourites?: Favourites) => {
  document
    .querySelectorAll('.rating-history-container')
    .forEach(el => ratingHistoryChart(el as HTMLElement, data, singlePerfName, favourites));
};
