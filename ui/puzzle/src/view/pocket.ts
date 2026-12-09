import { VNode } from 'snabbdom';
import * as cg from 'chessground/types';
import { pocket } from 'stratutils';
import { Role } from 'stratops/types';
import { Controller } from '../interfaces';
import { drag, selectToDrop } from '../pocket';
import { onInsert } from '../util';

export default function renderPockets(ctrl: Controller): VNode[] {
  const pockets = ctrl.getData().game.variant.hasDetachedPocket && ctrl.pockets();
  if (!pockets) return [];
  const bottom = ctrl.vm.pov,
    top = bottom === 'p1' ? 'p2' : 'p1',
    dropmode = ctrl.ground()?.state.dropmode,
    turn = ctrl.turnPlayerIndex();
  const render = (playerIndex: PlayerIndex, position: pocket.PocketPosition) =>
    pocket.renderPocket({
      variantKey: ctrl.vm.variant.key,
      playerIndex,
      position,
      bottomPlayerIndex: bottom,
      count: role => pockets[playerIndex][role as Role] || 0,
      selectedRole: dropmode?.active && dropmode.piece?.playerIndex === playerIndex ? dropmode.piece.role : undefined,
      usable: playerIndex === turn && (playerIndex === bottom || ctrl.vm.mode === 'view'),
      hook: onInsert(el => {
        ['mousedown', 'touchmove'].forEach(name =>
          el.addEventListener(name, e => drag(ctrl, playerIndex, e as cg.MouchEvent)),
        );
        ['click', 'touchstart'].forEach(name =>
          el.addEventListener(name, e => selectToDrop(ctrl, playerIndex, e as cg.MouchEvent)),
        );
      }),
    });
  return [render(top, 'top'), render(bottom, 'bottom')];
}
