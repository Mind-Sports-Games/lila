package lila.variantCatalog

import strategygames.{ GameFamily, GameLogic, P1, P2, Player }

final case class GameFamilyFeatures(
    name: String,
    displayPiece: String,
    pieceSetThemes: List[String],
    pieceSetDefault: String,
    boardThemes: List[String],
    boardThemeDefault: String,
    playerNames: Map[Player, String],
    playerColors: Map[Player, String],
    analysisBoard: Boolean,
    fishnet: Boolean
)

object GameFamilyFeatures {

  def apply(family: GameFamily): GameFamilyFeatures = byFamily(family)

  private lazy val byFamily: Map[GameFamily, GameFamilyFeatures] =
    GameFamily.all.map(family => family -> build(family)).toMap

  private val chessBoardThemes = List(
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
  )

  private val coreBoardThemes = List(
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
  )

  private def build(family: GameFamily): GameFamilyFeatures = family match {
    case GameFamily.Chess() =>
      GameFamilyFeatures(
        name = GameLogic.Chess().name,
        displayPiece = "wN",
        pieceSetThemes = List(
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
        pieceSetDefault = "staunty",
        boardThemes = chessBoardThemes,
        boardThemeDefault = "maple",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = true
      )
    case GameFamily.Draughts() =>
      GameFamilyFeatures(
        name = GameLogic.Draughts().name,
        displayPiece = "wK",
        pieceSetThemes = List("wide_crown", "fabirovsky", "check_yb", "plain"),
        pieceSetDefault = "wide_crown",
        boardThemes = coreBoardThemes,
        boardThemeDefault = "blue3",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = false,
        fishnet = false
      )
    case GameFamily.LinesOfAction() =>
      GameFamilyFeatures(
        name = "Lines Of Action",
        displayPiece = "bL",
        pieceSetThemes = List("fabirovsky_loa", "check_yb_loa", "wide"),
        pieceSetDefault = "check_yb_loa",
        boardThemes = chessBoardThemes,
        boardThemeDefault = "marble",
        playerNames = Map(P1 -> "Black", P2 -> "White"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Shogi() =>
      GameFamilyFeatures(
        name = "Shogi",
        displayPiece = "0KE",
        pieceSetThemes = List("2kanji", "1kanji", "ctw"),
        pieceSetDefault = "2kanji",
        boardThemes = List("wood", "clear"),
        boardThemeDefault = "wood",
        playerNames = Map(P1 -> "Sente", P2 -> "Gote"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = true
      )
    case GameFamily.Xiangqi() =>
      GameFamilyFeatures(
        name = "Xiangqi",
        displayPiece = "RH",
        pieceSetThemes = List("2dhanzi", "ka"),
        pieceSetDefault = "2dhanzi",
        boardThemes = List("grey", "green"),
        boardThemeDefault = "green",
        playerNames = Map(P1 -> "Red", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = true
      )
    case GameFamily.Flipello() =>
      GameFamilyFeatures(
        name = "Flipello",
        displayPiece = "bP",
        pieceSetThemes = List(
          "fabirovsky_flipello",
          "check_yb_flipello",
          "classic_flipello",
          "marble_bw_flipello",
          "stone_flipello",
          "disc_flipello"
        ),
        pieceSetDefault = "disc_flipello",
        boardThemes = List("green", "dark-green", "green-marble", "wood"),
        boardThemeDefault = "green",
        playerNames = Map(P1 -> "Black", P2 -> "White"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = true
      )
    case GameFamily.Amazons() =>
      GameFamilyFeatures(
        name = "Amazons",
        displayPiece = "wQ",
        pieceSetThemes = List("arrow", "queen", "counter", "counter_arrow"),
        pieceSetDefault = "arrow",
        boardThemes = coreBoardThemes,
        boardThemeDefault = "leather",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Oware() =>
      GameFamilyFeatures(
        name = "Oware",
        displayPiece = "display",
        pieceSetThemes = List("green", "blue", "red", "grey", "green_seed", "green_numbers"),
        pieceSetDefault = "green",
        boardThemes = List("light-wood", "dark-wood"),
        boardThemeDefault = "light-wood",
        playerNames = Map(P1 -> "South", P2 -> "North"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Togyzkumalak() =>
      GameFamilyFeatures(
        name = "Togyzkumalak",
        displayPiece = "display",
        pieceSetThemes = List("black_gloss"),
        pieceSetDefault = "black_gloss",
        boardThemes = List("blue", "wood"),
        boardThemeDefault = "blue",
        playerNames = Map(P1 -> "Bastaushi", P2 -> "Kostaushi"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Go() =>
      GameFamilyFeatures(
        name = "Go",
        displayPiece = "display",
        pieceSetThemes = List("classic_stone", "cross"),
        pieceSetDefault = "classic_stone",
        boardThemes = List("light-wood", "dark-wood", "yellow-wood"),
        boardThemeDefault = "light-wood",
        playerNames = Map(P1 -> "Black", P2 -> "White"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Backgammon() =>
      GameFamilyFeatures(
        name = "Backgammon",
        displayPiece = "display",
        pieceSetThemes = List("wooden", "classic", "contemporary"),
        pieceSetDefault = "wooden",
        boardThemes = List("classic", "contemporary"),
        boardThemeDefault = "classic",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = false,
        fishnet = false
      )
    case GameFamily.BreakthroughTroyka() =>
      GameFamilyFeatures(
        name = "BreakthroughTroyka",
        displayPiece = "bP",
        pieceSetThemes = List("staunty", "checkers", "fabirovsky"),
        pieceSetDefault = "staunty",
        boardThemes = List("purple-diag", "maple"),
        boardThemeDefault = "purple-diag",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = true
      )
    case GameFamily.Abalone() =>
      GameFamilyFeatures(
        name = "Abalone",
        displayPiece = "display",
        pieceSetThemes = List("classic", "spatial", "newspaper", "fantasy"),
        pieceSetDefault = "classic",
        boardThemes = List("classic", "dark", "yellow"),
        boardThemeDefault = "classic",
        playerNames = Map(P1 -> "Black", P2 -> "White"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Dameo() =>
      GameFamilyFeatures(
        name = GameLogic.Dameo().name,
        displayPiece = "wK",
        pieceSetThemes = List("wide_crown_dameo", "fabirovsky_dameo", "check_yb_dameo", "plain_dameo"),
        pieceSetDefault = "wide_crown_dameo",
        boardThemes = coreBoardThemes,
        boardThemeDefault = "blue3",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = false,
        fishnet = false
      )
    case GameFamily.Entropy() =>
      GameFamilyFeatures(
        name = GameLogic.Entropy().name,
        displayPiece = "R",
        pieceSetThemes = List("classic_entropy"),
        pieceSetDefault = "classic_entropy",
        boardThemes = List("wood"),
        boardThemeDefault = "wood",
        playerNames = Map(P1 -> "Player 1", P2 -> "Player 2"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.FiveInARow() =>
      GameFamilyFeatures(
        name = GameLogic.FiveInARow().name,
        displayPiece = "B",
        pieceSetThemes = List("classic_stone"),
        pieceSetDefault = "classic_stone",
        boardThemes = List("wood"),
        boardThemeDefault = "wood",
        playerNames = Map(P1 -> "Player 1", P2 -> "Player 2"),
        playerColors = Map(P1 -> "black", P2 -> "white"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Yonkoma() =>
      GameFamilyFeatures(
        name = GameLogic.Yonkoma().name,
        displayPiece = "wC",
        pieceSetThemes = List("classic_yonkoma", "red_blue_yonkoma"),
        pieceSetDefault = "classic_yonkoma",
        boardThemes = List("marble", "oak", "green", "grey"),
        boardThemeDefault = "marble",
        playerNames = Map(P1 -> "White", P2 -> "Black"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
    case GameFamily.Mangala() =>
      GameFamilyFeatures(
        name = "Mangala",
        displayPiece = "display",
        pieceSetThemes = List(
          "green_mangala",
          "blue_mangala",
          "red_mangala",
          "grey_mangala",
          "green_seed_mangala",
          "green_numbers_mangala"
        ),
        pieceSetDefault = "green_seed_mangala",
        boardThemes = List("light-wood", "dark-wood"),
        boardThemeDefault = "dark-wood",
        playerNames = Map(P1 -> "Beyaz", P2 -> "Siyah"),
        playerColors = Map(P1 -> "white", P2 -> "black"),
        analysisBoard = true,
        fishnet = false
      )
  }
}
