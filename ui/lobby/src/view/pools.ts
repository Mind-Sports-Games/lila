import { h, Hooks } from 'snabbdom';
import LobbyController from '../ctrl';
import { bind, spinner, perfIcons } from './util';
import { Pool } from '../interfaces';
import { favourites } from 'common/favourites';

function renderRange(range: string) {
  return h('div.range', range.replace('-', '–'));
}

export function hooks(ctrl: LobbyController): Hooks {
  return bind(
    'click',
    e => {
      const id =
        (e.target as HTMLElement).getAttribute('data-id') ||
        ((e.target as HTMLElement).parentNode as HTMLElement).getAttribute('data-id');
      if (id === 'custom') $('.config_game').trigger('mousedown');
      else if (id) ctrl.clickPool(id);
    },
    ctrl.redraw,
  );
}

function byoyomiDisplay(pool: Pool) {
  const base = pool.inc === 0 ? pool.lim : pool.lim + '+' + pool.inc;
  const periodsString = pool.periods && pool.periods > 1 ? '(' + pool.periods + 'x)' : '';
  return pool.byoyomi && pool.byoyomi > 0 ? base + '|' + pool.byoyomi + periodsString : base;
}

function displayClockTime(pool: Pool) {
  return pool.byoyomi ? byoyomiDisplay(pool) : pool.delay ? `${pool.lim} d/${pool.delay}` : pool.lim + '+' + pool.inc;
}

export function render(ctrl: LobbyController) {
  const member = ctrl.poolMember,
    favs = favourites();
  return ctrl.pools
    .map(pool => {
      const active = !!member && member.id === pool.id,
        transp = !!member && !active;
      return h(
        'div',
        {
          class: {
            active,
            transp: !active && transp,
            fav: favs.has(pool.variant),
          },
          attrs: { 'data-id': pool.id },
        },
        [
          h('div.variant', pool.variantDisplayName),
          active && member!.range
            ? renderRange(member!.range!)
            : h('div.logo', { attrs: { 'data-icon': perfIcons[pool.variantDisplayName] || perfIcons[pool.perf] } }),
          h('div.clock', displayClockTime(pool)),
          active ? spinner() : null,
        ],
      );
    })
    .concat(
      h(
        'div.custom',
        {
          class: { transp: !!member },
          attrs: { 'data-id': 'custom' },
        },
        ctrl.trans.noarg('custom'),
      ),
    );
}
