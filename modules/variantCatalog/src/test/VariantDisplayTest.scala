package lila.variantCatalog

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.{ GameFamily, P1, P2, Player }
import strategygames.variant.Variant

// Recorded from strategygames 10.2.1-s3-ps18, the last release that held these values. perfId is
// the key of every stored rating, so a change here is a change to the database, not to the display.
class VariantDisplayTest extends munit.FunSuite {

  private val variants: List[(Variant, Int, Char, Map[Player, String])] = List(
    (Variant.Chess(chess.variant.Standard), 5, '\u2044', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Crazyhouse), 18, '\ue00b', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Chess960), 11, '\'', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.FromPosition), 5, '\u2044', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.KingOfTheHill), 12, '(', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.ThreeCheck), 15, '\ue909', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.FiveCheck), 19, '\ue906', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Antichess), 13, '@', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Atomic), 14, '>', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Horde), 16, '_', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.RacingKings), 17, '\ue00a', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.NoCastling), 20, '\ue907', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.Monster), 23, '\ue91c', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Chess(chess.variant.LinesOfAction), 21, '\ue918', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Chess(chess.variant.ScrambledEggs), 22, '\ue917', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Draughts(draughts.variant.Standard), 105, '\ue90f', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Frisian), 111, '\ue90d', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Frysk), 116, '\ue90e', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Antidraughts), 113, '\ue90a', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Breakthrough), 117, '\ue90c', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Russian), 122, '\ue912', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Brazilian), 123, '\ue90b', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Pool), 124, '\ue910', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.Portuguese), 125, '\ue914', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.English), 126, '\u2039', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Dameo(dameo.variant.Dameo), 800, '\ue934', Map(P1 -> "White", P2 -> "Black")),
    (Variant.FairySF(fairysf.variant.Shogi), 200, '\ue903', Map(P1 -> "Sente", P2 -> "Gote")),
    (Variant.FairySF(fairysf.variant.MiniShogi), 202, '\ue902', Map(P1 -> "Sente", P2 -> "Gote")),
    (Variant.FairySF(fairysf.variant.Xiangqi), 201, '\ue901', Map(P1 -> "Red", P2 -> "Black")),
    (Variant.FairySF(fairysf.variant.MiniXiangqi), 203, '\ue900', Map(P1 -> "Red", P2 -> "Black")),
    (Variant.FairySF(fairysf.variant.Flipello), 204, '\ue905', Map(P1 -> "Black", P2 -> "White")),
    (Variant.FairySF(fairysf.variant.Flipello10), 205, '\ue904', Map(P1 -> "Black", P2 -> "White")),
    (Variant.FairySF(fairysf.variant.AntiFlipello), 210, '\ue92e', Map(P1 -> "Black", P2 -> "White")),
    (Variant.FairySF(fairysf.variant.OctagonFlipello), 211, '\ue91d', Map(P1 -> "Black", P2 -> "White")),
    (Variant.FairySF(fairysf.variant.Amazons), 206, '\u20ac', Map(P1 -> "White", P2 -> "Black")),
    (Variant.FairySF(fairysf.variant.BreakthroughTroyka), 208, '\ue923', Map(P1 -> "White", P2 -> "Black")),
    (
      Variant.FairySF(fairysf.variant.MiniBreakthroughTroyka),
      209,
      '\ue924',
      Map(P1 -> "White", P2 -> "Black")
    ),
    (Variant.Samurai(samurai.variant.Oware), 300, '\ue916', Map(P1 -> "South", P2 -> "North")),
    (
      Variant.Togyzkumalak(togyzkumalak.variant.Togyzkumalak),
      400,
      '\u203a',
      Map(P1 -> "Bastaushi", P2 -> "Kostaushi")
    ),
    (
      Variant.Togyzkumalak(togyzkumalak.variant.Bestemshe),
      401,
      '\ue925',
      Map(P1 -> "Bastaushi", P2 -> "Kostaushi")
    ),
    (Variant.Go(go.variant.Go19x19), 502, '\ue919', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Go(go.variant.Go13x13), 501, '\ue915', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Go(go.variant.Go9x9), 500, '\ue908', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Backgammon(backgammon.variant.Backgammon), 600, '\ue91f', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Backgammon(backgammon.variant.Nackgammon), 601, '\ue921', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Backgammon(backgammon.variant.Hyper), 602, '\ue926', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Abalone(abalone.variant.Abalone), 700, '\ue927', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Abalone(abalone.variant.GrandAbalone), 701, '\ue92c', Map(P1 -> "Black", P2 -> "White")),
    (Variant.Entropy(entropy.variant.Entropy), 900, '\ue938', Map(P1 -> "Player 1", P2 -> "Player 2")),
    (Variant.FiveInARow(fiveinarow.variant.Gomoku), 1000, '\ue93a', Map(P1 -> "Player 1", P2 -> "Player 2")),
    (Variant.FiveInARow(fiveinarow.variant.Pente), 1001, '\ue93b', Map(P1 -> "Player 1", P2 -> "Player 2")),
    (Variant.FiveInARow(fiveinarow.variant.Renju), 1002, '\ue93c', Map(P1 -> "Player 1", P2 -> "Player 2")),
    (Variant.Yonkoma(yonkoma.variant.Yonkoma10x10), 1100, '\ue947', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Yonkoma(yonkoma.variant.Yonkoma12x12), 1101, '\ue948', Map(P1 -> "White", P2 -> "Black")),
    (Variant.Draughts(draughts.variant.FromPosition), 105, '\ue90f', Map(P1 -> "White", P2 -> "Black"))
  )

  private val families: List[
    (GameFamily, String, String, List[String], String, List[String], String, Map[Player, String])
  ] = List(
    (
      GameFamily.Chess(),
      "Chess",
      "wN",
      List(
        "cburnett",
        "merida",
        "alpha",
        "california",
        "cardinal",
        "companion",
        "dubrovny",
        "fantasy",
        "fresca",
        "gioco",
        "governor",
        "kosal",
        "leipzig",
        "letter",
        "maestro",
        "pirouetti",
        "reillycraig",
        "shapes",
        "spatial",
        "staunty",
        "tatiana"
      ),
      "staunty",
      List(
        "blue",
        "blue2",
        "blue3",
        "blue-marble",
        "canvas",
        "wood",
        "wood2",
        "wood3",
        "wood4",
        "maple",
        "maple2",
        "brown",
        "leather",
        "green",
        "marble",
        "green-plastic",
        "grey",
        "metal",
        "olive",
        "newspaper",
        "purple",
        "purple-diag",
        "pink",
        "ic",
        "horsey"
      ),
      "maple",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.Draughts(),
      "Draughts",
      "wK",
      List("wide_crown", "fabirovsky", "check_yb", "plain"),
      "wide_crown",
      List(
        "blue",
        "blue2",
        "blue3",
        "canvas",
        "wood",
        "wood2",
        "wood3",
        "maple",
        "brown",
        "leather",
        "green",
        "marble",
        "grey",
        "metal",
        "olive",
        "purple"
      ),
      "blue3",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.LinesOfAction(),
      "Lines Of Action",
      "bL",
      List("fabirovsky_loa", "check_yb_loa", "wide"),
      "check_yb_loa",
      List(
        "blue",
        "blue2",
        "blue3",
        "blue-marble",
        "canvas",
        "wood",
        "wood2",
        "wood3",
        "wood4",
        "maple",
        "maple2",
        "brown",
        "leather",
        "green",
        "marble",
        "green-plastic",
        "grey",
        "metal",
        "olive",
        "newspaper",
        "purple",
        "purple-diag",
        "pink",
        "ic",
        "horsey"
      ),
      "marble",
      Map(P1 -> "Black", P2 -> "White")
    ),
    (
      GameFamily.Shogi(),
      "Shogi",
      "0KE",
      List("2kanji", "1kanji", "ctw"),
      "2kanji",
      List("wood", "clear"),
      "wood",
      Map(P1 -> "Sente", P2 -> "Gote")
    ),
    (
      GameFamily.Xiangqi(),
      "Xiangqi",
      "RH",
      List("2dhanzi", "ka"),
      "2dhanzi",
      List("grey", "green"),
      "green",
      Map(P1 -> "Red", P2 -> "Black")
    ),
    (
      GameFamily.Flipello(),
      "Flipello",
      "bP",
      List(
        "fabirovsky_flipello",
        "check_yb_flipello",
        "classic_flipello",
        "marble_bw_flipello",
        "stone_flipello",
        "disc_flipello"
      ),
      "disc_flipello",
      List("green", "dark-green", "green-marble", "wood"),
      "green",
      Map(P1 -> "Black", P2 -> "White")
    ),
    (
      GameFamily.Amazons(),
      "Amazons",
      "wQ",
      List("arrow", "queen", "counter", "counter_arrow"),
      "arrow",
      List(
        "blue",
        "blue2",
        "blue3",
        "canvas",
        "wood",
        "wood2",
        "wood3",
        "maple",
        "brown",
        "leather",
        "green",
        "marble",
        "grey",
        "metal",
        "olive",
        "purple"
      ),
      "leather",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.Oware(),
      "Oware",
      "display",
      List("green", "blue", "red", "grey", "green_seed", "green_numbers"),
      "green",
      List("light-wood", "dark-wood"),
      "light-wood",
      Map(P1 -> "South", P2 -> "North")
    ),
    (
      GameFamily.Togyzkumalak(),
      "Togyzkumalak",
      "display",
      List("black_gloss"),
      "black_gloss",
      List("blue", "wood"),
      "blue",
      Map(P1 -> "Bastaushi", P2 -> "Kostaushi")
    ),
    (
      GameFamily.Go(),
      "Go",
      "display",
      List("classic_stone", "cross"),
      "classic_stone",
      List("light-wood", "dark-wood", "yellow-wood"),
      "light-wood",
      Map(P1 -> "Black", P2 -> "White")
    ),
    (
      GameFamily.Backgammon(),
      "Backgammon",
      "display",
      List("wooden", "classic", "contemporary"),
      "wooden",
      List("classic", "contemporary"),
      "classic",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.BreakthroughTroyka(),
      "BreakthroughTroyka",
      "bP",
      List("staunty", "checkers", "fabirovsky"),
      "staunty",
      List("purple-diag", "maple"),
      "purple-diag",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.Abalone(),
      "Abalone",
      "display",
      List("classic", "spatial", "newspaper", "fantasy"),
      "classic",
      List("classic", "dark", "yellow"),
      "classic",
      Map(P1 -> "Black", P2 -> "White")
    ),
    (
      GameFamily.Dameo(),
      "Dameo",
      "wK",
      List("wide_crown_dameo", "fabirovsky_dameo", "check_yb_dameo", "plain_dameo"),
      "wide_crown_dameo",
      List(
        "blue",
        "blue2",
        "blue3",
        "canvas",
        "wood",
        "wood2",
        "wood3",
        "maple",
        "brown",
        "leather",
        "green",
        "marble",
        "grey",
        "metal",
        "olive",
        "purple"
      ),
      "blue3",
      Map(P1 -> "White", P2 -> "Black")
    ),
    (
      GameFamily.Entropy(),
      "Entropy",
      "R",
      List("classic_entropy"),
      "classic_entropy",
      List("wood"),
      "wood",
      Map(P1 -> "Player 1", P2 -> "Player 2")
    ),
    (
      GameFamily.FiveInARow(),
      "Five in a Row",
      "B",
      List("classic_stone"),
      "classic_stone",
      List("wood"),
      "wood",
      Map(P1 -> "Player 1", P2 -> "Player 2")
    ),
    (
      GameFamily.Yonkoma(),
      "Yonkoma",
      "wC",
      List("classic_yonkoma", "red_blue_yonkoma"),
      "classic_yonkoma",
      List("marble", "oak", "green", "grey"),
      "marble",
      Map(P1 -> "White", P2 -> "Black")
    )
  )

  test("every variant keeps its perf id, icon and player names") {
    variants.foreach { case (variant, perfId, perfIcon, playerNames) =>
      assertEquals(VariantFeatures(variant).perfId, perfId, variant.key)
      assertEquals(VariantFeatures(variant).perfIcon, perfIcon, variant.key)
      assertEquals(VariantFeatures.playerNames(variant), playerNames, variant.key)
    }
  }

  test("every strategygames variant is recorded") {
    assertEquals(Variant.all.filterNot(StrategygamesVariants.all.contains), Nil)
    assertEquals(StrategygamesVariants.all.filterNot(variants.map(_._1).contains), Nil)
    assertEquals(StrategygamesVariants.all.filterNot(VariantFeatures.covers), Nil)
  }

  test("no two variants share a perf id but the FromPosition aliases") {
    val shared = StrategygamesVariants.all
      .groupBy(VariantFeatures(_).perfId)
      .collect { case (perfId, vs) if vs.sizeIs > 1 => perfId -> vs.toSet }
    assertEquals(
      shared,
      Map(
        5   -> Set(Variant.Chess(chess.variant.Standard), Variant.Chess(chess.variant.FromPosition)),
        105 -> Set(
          Variant.Draughts(draughts.variant.Standard),
          Variant.Draughts(draughts.variant.FromPosition)
        )
      )
    )
  }

  test("no variant takes one of Go's retired perf ids") {
    assertEquals(StrategygamesVariants.all.filter(v => (503 to 505).contains(VariantFeatures(v).perfId)), Nil)
  }

  test("every game family keeps its name, pieces, boards and player names") {
    families.foreach { case (family, name, displayPiece, pieceSets, pieceSet, boards, board, playerNames) =>
      val display = GameFamilyFeatures(family)
      assertEquals(display.name, name, family.key)
      assertEquals(display.displayPiece, displayPiece, family.key)
      assertEquals(display.pieceSetThemes, pieceSets, family.key)
      assertEquals(display.pieceSetDefault, pieceSet, family.key)
      assertEquals(display.boardThemes, boards, family.key)
      assertEquals(display.boardThemeDefault, board, family.key)
      assertEquals(display.playerNames, playerNames, family.key)
    }
  }

  test("every game family is recorded") {
    assertEquals(GameFamily.all.filterNot(families.map(_._1).contains), Nil)
  }
}
