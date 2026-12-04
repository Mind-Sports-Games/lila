import type * as cg from 'chessground/types';
import type { DrawModifiers, DrawShape } from 'chessground/draw';
import { variantClassFromKey } from 'stratops/variants/util';

function pieceDrop(key: cg.Key, role: cg.Role, playerIndex: PlayerIndex): DrawShape {
  return {
    orig: key,
    piece: {
      playerIndex,
      role,
      scale: 0.8,
    },
    brush: 'green',
  };
}

export function makeShapesFromUci(
  playerIndex: PlayerIndex,
  uci: Uci,
  brush: string,
  variant: VariantKey = 'standard',
  modifiers?: DrawModifiers,
): DrawShape[] {
  const move = variantClassFromKey(variant).parseLexicalUci(uci);
  if (move === undefined) return [];

  const to = move.to;
  const dropRole = move.dropRole;
  if (dropRole !== undefined) return [{ orig: to, brush }, pieceDrop(to, dropRole, playerIndex)];

  const shapes: DrawShape[] = [
    {
      orig: move.from,
      dest: to,
      brush,
      modifiers,
    },
  ];
  if (move.promotion) shapes.push(pieceDrop(to, move.promotion, playerIndex));
  return shapes;
}
