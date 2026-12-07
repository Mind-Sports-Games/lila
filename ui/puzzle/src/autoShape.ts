import { winningChances, CevalCtrl } from 'ceval';
import { DrawModifiers, DrawShape } from 'chessground/draw';
import { Vm } from './interfaces';
import { Api as CgApi } from 'chessground/api';
import { opposite } from 'chessground/util';
import { shapes as stratShapes } from 'stratutils';

interface Opts {
  vm: Vm;
  ceval: CevalCtrl;
  ground: CgApi;
  turn: PlayerIndex;
  nextNodeBest?: Uci;
  threatMode: boolean;
}

export default function (opts: Opts): DrawShape[] {
  const n = opts.vm.node,
    hovering = opts.ceval.hovering(),
    playerIndex = opts.ground.state.movable.playerIndex,
    variant = opts.vm.variant.key,
    turn = opts.turn,
    makeAutoShapesFromUci = (uci: Uci, brush: string, pieceOwner: PlayerIndex, modifiers?: DrawModifiers) =>
      stratShapes.makeShapesFromUci(pieceOwner, uci, brush, variant, modifiers);
  let shapes: DrawShape[] = [];
  if (hovering && hovering.fen === n.fen) shapes = shapes.concat(makeAutoShapesFromUci(hovering.uci, 'paleBlue', turn));
  if (opts.vm.showAutoShapes() && opts.vm.showComputer()) {
    if (n.eval) shapes = shapes.concat(makeAutoShapesFromUci(n.eval.best!, 'paleGreen', opposite(turn)));
    if (!hovering) {
      let nextBest: Uci | undefined = opts.nextNodeBest;
      if (!nextBest && opts.ceval.enabled() && n.ceval) nextBest = n.ceval.pvs[0].moves[0];
      if (nextBest) shapes = shapes.concat(makeAutoShapesFromUci(nextBest, 'paleBlue', turn));
      if (
        opts.ceval.enabled() &&
        n.ceval &&
        n.ceval.pvs &&
        n.ceval.pvs[1] &&
        !(opts.threatMode && n.threat && n.threat.pvs[2])
      ) {
        n.ceval.pvs.forEach(function (pv) {
          if (pv.moves[0] === nextBest) return;
          const shift = winningChances.povDiff(playerIndex as PlayerIndex, n.ceval!.pvs[0], pv);
          if (shift > 0.2 || isNaN(shift) || shift < 0) return;
          shapes = shapes.concat(
            makeAutoShapesFromUci(pv.moves[0], 'paleGrey', turn, {
              lineWidth: Math.round(12 - shift * 50), // 12 to 2
            }),
          );
        });
      }
    }
  }
  if (opts.ceval.enabled() && opts.threatMode && n.threat) {
    if (n.threat.pvs[1]) {
      shapes = shapes.concat(makeAutoShapesFromUci(n.threat.pvs[0].moves[0], 'paleRed', opposite(turn)));
      n.threat.pvs.slice(1).forEach(function (pv) {
        const shift = winningChances.povDiff(opposite(playerIndex as PlayerIndex), pv, n.threat!.pvs[0]);
        if (shift > 0.2 || isNaN(shift) || shift < 0) return;
        shapes = shapes.concat(
          makeAutoShapesFromUci(pv.moves[0], 'paleRed', opposite(turn), {
            lineWidth: Math.round(11 - shift * 45), // 11 to 2
          }),
        );
      });
    } else shapes = shapes.concat(makeAutoShapesFromUci(n.threat.pvs[0].moves[0], 'red', opposite(turn)));
  }
  return shapes;
}
