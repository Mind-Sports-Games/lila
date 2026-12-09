import { dragNewPiece } from 'chessground/drag';
import { setDropMode, cancelDropMode } from 'chessground/drop';
import * as cg from 'chessground/types';
import { Controller } from './interfaces';

let dragDropMode = false;

function pocketRole(ctrl: Controller, playerIndex: PlayerIndex, e: cg.MouchEvent): cg.Role | undefined {
  if (e.button !== undefined && e.button !== 0) return;
  if (ctrl.ground()?.state.movable.playerIndex !== playerIndex) return;
  const el = e.target as HTMLElement,
    role = el.getAttribute('data-role') as cg.Role | null;
  return role && el.getAttribute('data-nb') !== '0' ? role : undefined;
}

export function drag(ctrl: Controller, playerIndex: PlayerIndex, e: cg.MouchEvent): void {
  const role = pocketRole(ctrl, playerIndex, e),
    ground = ctrl.ground();
  if (!role || !ground) return;
  e.preventDefault();
  if (ground.state.draggable.current?.newPiece) return;
  e.stopPropagation();
  ground.selectSquare(null);
  const dropmode = ground.state.dropmode;
  if (!dropmode.active || dropmode.piece?.role !== role) {
    setDropMode(ground.state, { playerIndex, role });
    dragDropMode = true;
    ctrl.redraw();
  }
  dragNewPiece(ground.state, { playerIndex, role }, e);
}

export function selectToDrop(ctrl: Controller, playerIndex: PlayerIndex, e: cg.MouchEvent): void {
  const role = pocketRole(ctrl, playerIndex, e),
    ground = ctrl.ground();
  if (!role || !ground) return;
  e.stopPropagation();
  e.preventDefault();
  if (dragDropMode) {
    dragDropMode = false;
    ctrl.redraw();
    return;
  }
  ground.selectSquare(null);
  const dropmode = ground.state.dropmode;
  if (dropmode.active && dropmode.piece?.role === role && dropmode.piece?.playerIndex === playerIndex)
    cancelDropMode(ground.state);
  else setDropMode(ground.state, { playerIndex, role });
  ground.state.dom.redraw();
  ctrl.redraw();
}
