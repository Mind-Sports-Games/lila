import { h, Hooks, VNode } from 'snabbdom';
import type * as cg from 'chessground/types';

export type PocketPosition = 'top' | 'bottom';

const crazyhouseRoles: cg.Role[] = ['p-piece', 'n-piece', 'b-piece', 'r-piece', 'q-piece'];
const shogiRoles: cg.Role[] = ['p-piece', 'l-piece', 'n-piece', 's-piece', 'g-piece', 'b-piece', 'r-piece'];
const miniShogiRoles: cg.Role[] = ['p-piece', 's-piece', 'g-piece', 'b-piece', 'r-piece'];
const entropyRoles: cg.Role[] = ['w-piece', 'k-piece', 'y-piece', 'g-piece', 'r-piece', 'b-piece', 'p-piece'];

export function pocketRoles(variantKey: VariantKey): cg.Role[] {
  switch (variantKey) {
    case 'crazyhouse':
      return crazyhouseRoles;
    case 'minishogi':
      return miniShogiRoles;
    case 'entropy':
      return entropyRoles;
    default:
      return shogiRoles;
  }
}

export interface Pocket {
  variantKey: VariantKey;
  playerIndex: PlayerIndex;
  position: PocketPosition;
  bottomPlayerIndex: PlayerIndex;
  count: (role: cg.Role) => number;
  selectedRole?: cg.Role;
  usable: boolean;
  bag?: boolean;
  attrs?: Record<string, string | number>;
  hook?: Hooks;
}

export function renderPocket(pocket: Pocket): VNode {
  const shogiPlayer = pocket.position === 'top' ? 'enemy' : 'ally';
  return h(
    `div.pocket.is2d.pocket-${pocket.position}.pos-${pocket.bottomPlayerIndex}`,
    {
      class: { usable: pocket.usable, bag: !!pocket.bag },
      attrs: pocket.attrs ?? {},
      hook: pocket.hook,
    },
    pocketRoles(pocket.variantKey).map(role =>
      h(
        'div.pocket-c1',
        h(
          'div.pocket-c2',
          h(`piece.${role}.${pocket.playerIndex}.${shogiPlayer}`, {
            class: { 'selected-square': pocket.selectedRole === role },
            attrs: {
              'data-role': role,
              'data-playerindex': pocket.playerIndex,
              'data-nb': pocket.count(role),
            },
          }),
        ),
      ),
    ),
  );
}
