import * as control from '../control';
import * as side from './side';
import theme from './theme';
import changeColorHandle from 'common/coordsColor';
import chessground from './chessground';
import { Coords as CgCoords } from 'chessground/types';
import feedbackView from './feedback';
import { Controller } from '../interfaces';
import { h, VNode } from 'snabbdom';
import { onInsert, bind, bindMobileMousedown } from '../util';
import { render as treeView } from './tree';
import { view as cevalView } from 'ceval';
import renderScore from './score';
import renderPockets from './pocket';

function renderAnalyse(ctrl: Controller): VNode {
  return h('div.puzzle__moves.areplay', [treeView(ctrl)]);
}

function wheel(ctrl: Controller, e: WheelEvent): false | undefined {
  const target = e.target as HTMLElement;
  if (target.tagName !== 'PIECE' && target.tagName !== 'SQUARE' && target.tagName !== 'CG-BOARD') return;
  e.preventDefault();
  if (e.deltaY > 0) control.next(ctrl);
  else if (e.deltaY < 0) control.prev(ctrl);
  ctrl.redraw();
  return false;
}

function dataAct(e: Event): string | null {
  const target = e.target as HTMLElement;
  return target.getAttribute('data-act') || (target.parentNode as HTMLElement).getAttribute('data-act');
}

function jumpButton(icon: string, effect: string, disabled: boolean, glowing = false): VNode {
  return h('button.fbt', {
    class: { disabled, glowing },
    attrs: {
      'data-act': effect,
      'data-icon': icon,
    },
  });
}

function controls(ctrl: Controller): VNode {
  const node = ctrl.vm.node;
  const nextNode = node.children[0];
  const goNext = ctrl.vm.mode == 'play' && nextNode && nextNode.puzzle != 'fail';
  return h(
    'div.puzzle__controls.analyse-controls',
    {
      hook: onInsert(el => {
        bindMobileMousedown(
          el,
          e => {
            const action = dataAct(e);
            if (action === 'prev') control.prev(ctrl);
            else if (action === 'next') control.next(ctrl);
            else if (action === 'first') control.first(ctrl);
            else if (action === 'last') control.last(ctrl);
          },
          ctrl.redraw,
        );
      }),
    },
    [
      h('div.jumps', [
        jumpButton('W', 'first', !node.ply),
        jumpButton('Y', 'prev', !node.ply),
        jumpButton('X', 'next', !nextNode, goNext),
        jumpButton('V', 'last', !nextNode, goNext),
      ]),
    ],
  );
}

let cevalShown = false;

export default function (ctrl: Controller): VNode {
  const showCeval = ctrl.vm.showComputer(),
    gaugeOn = ctrl.showEvalGauge();
  if (cevalShown !== showCeval) {
    if (!cevalShown) ctrl.vm.autoScrollNow = true;
    cevalShown = showCeval;
  }
  return h(
    `main.puzzle.puzzle-${ctrl.getData().replay ? 'replay' : 'play'}${ctrl.streak ? '.puzzle--streak' : ''}.variant-${ctrl.vm.variant.key}`,
    {
      class: { 'gauge-on': gaugeOn },
      hook: {
        postpatch(old, vnode) {
          if (old.data!.gaugeOn !== gaugeOn) {
            if (gaugeOn && ctrl.pref.coords === CgCoords.Outside) {
              ctrl.pref.coords = CgCoords.Inside;
              changeColorHandle();
              const cg = ctrl.ground();
              if (cg && typeof cg.set === 'function') {
                cg.displayCoordinates(ctrl.pref.coords);
              }
            } else if (!gaugeOn) {
              ctrl.pref.coords = ctrl.pref.userCoords;
              changeColorHandle();
              const cg = ctrl.ground();
              if (cg && typeof cg.set === 'function') {
                cg.displayCoordinates(ctrl.pref.coords);
              }
            }
            document.body.dispatchEvent(new Event('chessground.resize'));
          }
          vnode.data!.gaugeOn = gaugeOn;
        },
      },
    },
    [
      h('aside.puzzle__side', [
        side.replay(ctrl),
        side.puzzleBox(ctrl),
        ctrl.streak ? side.streakBox(ctrl) : side.userBox(ctrl),
        side.config(ctrl),
        theme(ctrl),
      ]),
      h(
        `div.puzzle__board.main-board.variant-${ctrl.vm.variant.key}${ctrl.pref.blindfold ? '.blindfold' : ''}`,
        {
          hook: 'ontouchstart' in window ? undefined : bind('wheel', e => wheel(ctrl, e as WheelEvent)),
        },
        [chessground(ctrl), ctrl.promotion.view()],
      ),
      cevalView.renderGauge(ctrl),
      ...renderScore(ctrl),
      ...renderPockets(ctrl),
      h('div.puzzle__tools', [
        // we need the wrapping div here
        // so the siblings are only updated when ceval is added
        h(
          'div.ceval-wrap',
          {
            class: { none: !showCeval },
          },
          showCeval ? [cevalView.renderCeval(ctrl), cevalView.renderPvs(ctrl.getData().game.variant.key)(ctrl)] : [],
        ),
        renderAnalyse(ctrl),
        feedbackView(ctrl),
      ]),
      controls(ctrl),
      session(ctrl),
    ],
  );
}

function session(ctrl: Controller) {
  const rounds = ctrl.session.get().rounds,
    current = ctrl.getData().puzzle.id,
    variant = ctrl.getData().game.variant.key;
  return h('div.puzzle__session', [
    ...rounds.map(round => {
      const rd = round.ratingDiff ? (round.ratingDiff > 0 ? '+' + round.ratingDiff : round.ratingDiff) : null;
      return h(
        `a.result-${round.result}${rd ? '' : '.result-empty'}`,
        {
          key: round.id,
          class: {
            current: current == round.id,
          },
          attrs: {
            href: `/training/${variant}/${ctrl.session.theme}/${round.id}`,
            ...(ctrl.streak ? { target: '_blank' } : {}),
          },
        },
        rd,
      );
    }),
    rounds.find(r => r.id == current)
      ? ctrl.streak
        ? null
        : h('a.session-new', {
            key: 'new',
            attrs: {
              href: `/training/${variant}/${ctrl.session.theme}`,
            },
          })
      : h(
          'a.result-cursor.current',
          {
            key: current,
            attrs: ctrl.streak
              ? {}
              : {
                  href: `/training/${variant}/${ctrl.session.theme}/${current}`,
                },
          },
          ctrl.streak?.data.index,
        ),
  ]);
}
