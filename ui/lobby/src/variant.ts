type variantConfirmsType = {
  chess960: string;
  kingOfTheHill: string;
  threeCheck: string;
  fiveCheck: string;
  antichess: string;
  atomic: string;
  horde: string;
  racingKings: string;
  crazyhouse: string;
  noCastling: string;
  monster: string;
  linesOfAction: string;
  scrambledEggs: string;
  frisian: string;
  frysk: string;
  antidraughts: string;
  breakthrough: string;
  dameo: string;
  shogi: string;
  minishogi: string;
  xiangqi: string;
  minixiangqi: string;
  flipello: string;
  flipello10: string;
  antiflipello: string;
  octagonflipello: string;
  amazons: string;
  breakthroughtroyka: string;
  minibreakthroughtroyka: string;
  oware: string;
  togyzkumalak: string;
  bestemshe: string;
  mangala: string;
  go9x9: string;
  go13x13: string;
  go19x19: string;
  backgammon: string;
  hyper: string;
  nackgammon: string;
  abalone: string;
  grandabalone: string;
  entropy: string;
  gomoku: string;
  pente: string;
  renju: string;
  yonkoma10x10: string;
  yonkoma12x12: string;
};

const variantConfirms: variantConfirmsType = {
  chess960: "This is a Chess960 game!\n\nThe starting position of the pieces on the players' home ranks is randomized.",
  kingOfTheHill: 'This is a King of the Hill game!\n\nThe game can be won by bringing the king to the center.',
  threeCheck: 'This is a Three-check game!\n\nThe game can be won by checking the opponent three times.',
  fiveCheck: 'This is a Five-check game!\n\nThe game can be won by checking the opponent five times.',
  antichess:
    'This is an Antichess game!\n\nIf you can take a piece, you must. The game can be won by losing all your pieces, or by being stalemated.',
  atomic:
    "This is an Atomic chess game!\n\nCapturing a piece causes an explosion, taking out your piece and surrounding non-pawns. Win by mating or exploding your opponent's king.",
  horde: 'This is a Horde chess game!\nBlack must take all White pawns to win. White must checkmate the Black king.',
  racingKings:
    'This is a Racing Kings game!\n\nPlayers must race their kings to the eighth rank. Checks are not allowed.',
  crazyhouse:
    'This is a Crazyhouse game!\n\nEvery time a piece is captured, the capturing player gets a piece of the same type and of their color in their pocket.',
  noCastling: 'This is a No Castling game!\n\nThe game is played the same as standard chess but you cannot castle.',
  monster:
    'This is a Monster chess game!\nWhite gets two moves every turn to compensate for their starting disadvantage.',
  linesOfAction:
    "This is a Lines Of Action game! The aim of the game is to connect all of one's pieces, with movement variable on the number of pieces in a line.",
  scrambledEggs:
    "This is a Scrambled Eggs game! The aim of the game is to connect all of one's pieces, with movement variable on the number of pieces in a line.",
  frisian: 'This is a Frisian draughts game!\n\nPieces can also capture horizontally and vertically.',
  frysk: 'This is a Frysk! game!\n\nFrisian draughts starting with 5 pieces each.',
  antidraughts:
    'This is an Antidraughts game!\n\nThe game can be won by losing all your pieces, or running out of moves.',
  breakthrough: 'This is a BRKTHRU game!\n\nThe first player who makes a king wins.',
  dameo: 'This is a Dameo game!\n\nAll 64 squares are used, with pieces moving diagonally and orthogonally.',
  shogi: 'This is a Shogi game!\n\nThe aim of the game is to checkmate the opponent.',
  minishogi: 'This is a Mini Shogi game!\n\nThe aim of the game is to checkmate the opponent.',
  xiangqi: 'This is a Xiangqi game!\n\nThe aim of the game is to checkmate the opponent.',
  minixiangqi: 'This is a Mini Xiangqi game!\n\nThe aim of the game is to checkmate the opponent.',
  flipello:
    'This is a Othello game!\n\nPlayers take it in turns to place counters, flipping all opposition counters between their placed counter and another counter on the edge. The winner is the player who has the most counters face up at the end.',
  flipello10:
    'This is a Grand Othello game!\n\nPlayers take it in turns to place counters, flipping all opposition counters between their placed counter and another counter on the edge. The winner is the player who has the most counters face up at the end.',
  antiflipello:
    'This is an AntiOthello game!\n\nPlayers take it in turns to place counters, flipping all opposition counters between their placed counter and another counter on the edge. The winner is the player who has the fewest counters face up at the end.',
  octagonflipello:
    'This is an Octagon Othello game!\n\nPlayers take it in turns to place counters, flipping all opposition counters between their placed counter and another counter on the edge. The winner is the player who has the most counters face up at the end.',
  amazons: 'This is an Amazons game!\n\nImmobilize all the enemy pieces to win.',
  breakthroughtroyka:
    'This is a Breakthrough game!\n\nThe first player who reaches their last rank (opponent home row) wins.',
  minibreakthroughtroyka:
    'This is a Mini Breakthrough game!\n\nThe first player who reaches their last rank (opponent home row) wins.',
  oware: 'This is an Oware game!\n\nThe aim of the game is to capture the most stones.',
  togyzkumalak: 'This is a Togyzqumalaq game!\n\nThe aim of the game is to capture the most stones.',
  bestemshe: 'This is a Bestemshe game!\n\nThe aim of the game is to capture the most stones.',
  mangala: 'This is a Mangala game!\n\nThe aim of the game is to capture the most stones.',
  go9x9: 'This is a 9 by 9 Go game!\n\n The aim of the game is to surround the largest area(s) with your stones',
  go13x13: 'This is a 13 by 13 Go game!\n\n The aim of the game is to surround the largest area(s) with your stones',
  go19x19: 'This is a 19 by 19 Go game!\n\n The aim of the game is to surround the largest area(s) with your stones',
  backgammon:
    'This is a Backgammon game!\n\nThe aim of the game is to get all your pieces into your home, and then take them all off the board first.',
  hyper:
    'This is a Hyper Backgammon game!\n\nThe aim of the game is to get all your pieces into your home, and then take them all off the board first.',
  nackgammon:
    'This is a Nackgammon game!\n\nThe aim of the game is to get all your pieces into your home, and then take them all off the board first.',
  abalone:
    "This is an Abalone game!\n\nThe aim of the game is to be the first to push six of your opponent's marbles off the board.",
  grandabalone:
    "This is a Grand Abalone game!\n\nThe aim of the game is to be the first to push ten of your opponent's marbles off the board.",
  entropy:
    'This is an Entropy game!\n\nThe game is played over two rounds with roles swapped. Chaos draws and places counters; Order slides them to build symmetric colour patterns, scoring as it goes. The higher score wins.',
  gomoku:
    'This is a Gomoku game!\n\nThe first to make an unbroken line of exactly five stones wins; six or more in a row does not count. It opens with swap2: Player 1 places three stones, then Player 2 may play on, swap colours, or place two more and let Player 1 choose a colour.',
  pente:
    "This is a Pente game!\n\nOn a 19x19 board, the first to make an unbroken line of five or more stones wins, or the first to capture ten stones. Closing off exactly two of your opponent's stones in a line captures them. It opens with swap2, as gomoku does.",
  renju:
    'This is a Renju game!\n\nBlack wins only with exactly five in a row, and loses at once by making a double three, a double four or an overline. White wins with five or more. It opens with Taraguchi-10: the first stones go near the centre with a swap offered after each, and black may offer ten fifth stones for white to choose from.',
  yonkoma10x10:
    'This is a Yonkoma game!\n\nEach player has two checkers that slide like bishops. A move must bring the checker closer to the two enemy checkers, or keep that distance and move away from its partner. Whoever completes a crosscut (all four checkers in a 2x2 block, each player holding one of its diagonals) loses.',
  yonkoma12x12:
    'This is a Yonkoma game on a 12x12 board!\n\nEach player has two checkers that slide like bishops. A move must bring the checker closer to the two enemy checkers, or keep that distance and move away from its partner. Whoever completes a crosscut (all four checkers in a 2x2 block, each player holding one of its diagonals) loses.',
};

function storageKey(key: string) {
  return 'lobby.variant.' + key;
}

export default function (variant: string) {
  return Object.keys(variantConfirms).every(function (key: keyof variantConfirmsType) {
    const v: string = variantConfirms[key];
    if (variant === key && !playstrategy.storage.get(storageKey(key))) {
      const c = confirm(v);
      if (c) playstrategy.storage.set(storageKey(key), '1');
      return c;
    } else return true;
  });
}
