import { fiveInARow, yonkoma } from 'stratutils';

const noPathVizualizationVariants: VariantKey[] = [
  'shogi',
  'minishogi',
  'xiangqi',
  'flipello10',
  'antiflipello',
  'octagonflipello',
];

const noVariantOutcomeVariants: VariantKey[] = [
  'minishogi',
  'shogi',
  'minixiangqi',
  'xiangqi',
  'flipello',
  'flipello10',
  'antiflipello',
  'octagonflipello',
];

const blackStartsVariants: VariantKey[] = [
  'abalone',
  'grandabalone',
  'flipello',
  'flipello10',
  'antiflipello',
  'octagonflipello',
  'go9x9',
  'go13x13',
  'go19x19',
  'linesOfAction',
  'minishogi',
  'scrambledEggs',
  'shogi',
];

const noPracticeWithComputerVariants: VariantKey[] = [
  'monster',
  'linesOfAction',
  'scrambledEggs',
  'dameo',
  'shogi',
  'xiangqi',
  'minishogi',
  'minixiangqi',
  'flipello',
  'flipello10',
  'antiflipello',
  'octagonflipello',
  'amazons',
  'breakthroughtroyka',
  'minibreakthroughtroyka',
  'oware',
  'togyzkumalak',
  'bestemshe',
  'mangala',
  'go9x9',
  'go13x13',
  'go19x19',
  'backgammon',
  'hyper',
  'nackgammon',
  'abalone',
  'grandabalone',
  'entropy',
  ...fiveInARow.variants,
  ...yonkoma.variants,
];

export function isEvalBetter(a: Tree.ClientEval, b?: Tree.ClientEval): boolean {
  return !b || a.depth > b.depth || (a.depth === b.depth && a.nodes > b.nodes);
}

export function renderEval(e: number): string {
  e = Math.max(Math.min(Math.round(e / 10) / 10, 99), -99);
  return (e > 0 ? '+' : '') + e.toFixed(1);
}

export function sanIrreversible(variant: VariantKey, san: string): boolean {
  if (san.startsWith('O-O')) return true;
  if (variant === 'crazyhouse') return false;
  if (san.includes('x')) return true; // capture
  if (san.toLowerCase() === san) return true; // pawn move
  return (variant === 'threeCheck' || variant === 'fiveCheck') && san.includes('+');
}

// Fairy-Stockfish reads a trailing checks-given count ("+1+0") as out of three, so five-check
// must be sent as checks remaining ("4+5") in the field after en passant.
export function engineFen(variant: VariantKey, fen: string): string {
  if (variant !== 'fiveCheck') return fen;
  const given = fen.match(/ \+(\d)\+(\d)/);
  if (!given) return fen;
  const fields = fen.replace(given[0], '').split(' ');
  const remaining = `${5 - parseInt(given[1])}+${5 - parseInt(given[2])}`;
  return [...fields.slice(0, 4), remaining, ...fields.slice(4)].join(' ');
}

// the server says which games the browser can run an engine for (lila.game.BrowserEngine)
export function allowedForVariant(variant: { clientEval: boolean }) {
  return variant.clientEval;
}

export function allowPv(variant: VariantKey) {
  return noPathVizualizationVariants.indexOf(variant) == -1;
}

export function noVariantOutcome(variantKey: VariantKey): boolean {
  return noVariantOutcomeVariants.indexOf(variantKey) != -1;
}

export function blackStartsVariant(variant: VariantKey) {
  return blackStartsVariants.indexOf(variant) != -1;
}

export function allowPracticeWithComputer(variant: VariantKey) {
  return noPracticeWithComputerVariants.indexOf(variant) == -1;
}
