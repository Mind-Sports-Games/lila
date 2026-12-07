import { drag, selectToDrop, isDrawingFromBag } from './crazyCtrl';
import * as cg from 'chessground/types';
import { onInsert } from '../util';
import AnalyseCtrl from '../ctrl';
import * as stratUtils from 'stratutils';

const eventNames1 = ['mousedown', 'touchmove'];
const eventNames2 = ['click', 'touchstart'];

export default function (ctrl: AnalyseCtrl, playerIndex: PlayerIndex, position: stratUtils.pocket.PocketPosition) {
  if (!ctrl.node.crazy || ctrl.data.onlyDropsVariant) return;
  if (['backgammon', 'hyper', 'nackgammon', 'amazons'].includes(ctrl.data.game.variant.key)) return;
  const pocket = ctrl.node.crazy.pockets[playerIndex === 'p1' ? 0 : 1];
  const dropped = ctrl.justDropped;
  const dropMode = ctrl.chessground?.state.dropmode;
  const dropPiece = ctrl.chessground?.state.dropmode.piece;
  const capturedPiece = ctrl.justCaptured;
  const variantKey = ctrl.data.game.variant.key;
  const captured =
    capturedPiece &&
    ((variantKey === 'shogi' || variantKey === 'minishogi') && capturedPiece['promoted']
      ? (capturedPiece.role.slice(1) as cg.Role)
      : capturedPiece['promoted']
        ? 'p-piece'
        : capturedPiece.role);
  const activePlayerIndex = playerIndex === ctrl.turnPlayerIndex();
  const usable = !ctrl.embed && activePlayerIndex;
  // entropy: Chaos's pocket shows the bag until a counter is drawn, and picking one draws it (selectToDrop)
  const bag = activePlayerIndex && isDrawingFromBag(ctrl) ? stratUtils.entropy.bag(ctrl.node.fen) : undefined;

  return stratUtils.pocket.renderPocket({
    variantKey,
    playerIndex,
    position,
    bottomPlayerIndex: ctrl.bottomPlayerIndex(),
    usable,
    bag: !!bag,
    selectedRole: dropMode?.active && dropPiece?.playerIndex === playerIndex ? dropPiece.role : undefined,
    count: role => {
      let nb = bag ? bag.get(role) || 0 : pocket[role] || 0;
      if (activePlayerIndex && !bag) {
        if (dropped === role) nb--;
        if (captured === role) nb++;
      }
      return nb;
    },
    // entropy has a score and a pocket competing for the same space, so the score rides on the pocket
    attrs:
      variantKey === 'entropy'
        ? { 'data-score': stratUtils.getScore(variantKey, ctrl.node.fen, playerIndex) ?? 0 }
        : {},
    hook: onInsert(el => {
      if (ctrl.embed) return;
      eventNames1.forEach(name => {
        el.addEventListener(name, e => drag(ctrl, playerIndex, e as cg.MouchEvent));
      });
      eventNames2.forEach(name => {
        el.addEventListener(name, (e: cg.MouchEvent) => selectToDrop(ctrl, playerIndex, e));
      });
    }),
  });
}
