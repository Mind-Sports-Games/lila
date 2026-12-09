package lila.puzzle

import lila.i18n.I18nKeys.puzzleTheme as i
import lila.i18n.{ I18nKey, I18nKeys as trans }
import lila.common.Iso
import strategygames.variant.Variant

case class PuzzleTheme(key: PuzzleTheme.Key, name: I18nKey, description: I18nKey)

object PuzzleTheme {

  case class Key(value: String) extends AnyVal with StringValue

  case class WithCount(theme: PuzzleTheme, count: Int)

  val mix               = PuzzleTheme(Key("mix"), i.healthyMix, i.healthyMixDescription)
  val advancedPawn      = PuzzleTheme(Key("advancedPawn"), i.advancedPawn, i.advancedPawnDescription)
  val advantage         = PuzzleTheme(Key("advantage"), i.advantage, i.advantageDescription)
  val anastasiaMate     = PuzzleTheme(Key("anastasiaMate"), i.anastasiaMate, i.anastasiaMateDescription)
  val arabianMate       = PuzzleTheme(Key("arabianMate"), i.arabianMate, i.arabianMateDescription)
  val attackingF2F7     = PuzzleTheme(Key("attackingF2F7"), i.attackingF2F7, i.attackingF2F7Description)
  val attraction        = PuzzleTheme(Key("attraction"), i.attraction, i.attractionDescription)
  val backRankMate      = PuzzleTheme(Key("backRankMate"), i.backRankMate, i.backRankMateDescription)
  val bishopEndgame     = PuzzleTheme(Key("bishopEndgame"), i.bishopEndgame, i.bishopEndgameDescription)
  val bodenMate         = PuzzleTheme(Key("bodenMate"), i.bodenMate, i.bodenMateDescription)
  val capturingDefender =
    PuzzleTheme(Key("capturingDefender"), i.capturingDefender, i.capturingDefenderDescription)
  val castling         = PuzzleTheme(Key("castling"), i.castling, i.castlingDescription)
  val clearance        = PuzzleTheme(Key("clearance"), i.clearance, i.clearanceDescription)
  val crushing         = PuzzleTheme(Key("crushing"), i.crushing, i.crushingDescription)
  val defensiveMove    = PuzzleTheme(Key("defensiveMove"), i.defensiveMove, i.defensiveMoveDescription)
  val deflection       = PuzzleTheme(Key("deflection"), i.deflection, i.deflectionDescription)
  val discoveredAttack =
    PuzzleTheme(Key("discoveredAttack"), i.discoveredAttack, i.discoveredAttackDescription)
  val doubleBishopMate =
    PuzzleTheme(Key("doubleBishopMate"), i.doubleBishopMate, i.doubleBishopMateDescription)
  val doubleCheck  = PuzzleTheme(Key("doubleCheck"), i.doubleCheck, i.doubleCheckDescription)
  val dovetailMate =
    PuzzleTheme(Key("dovetailMate"), i.dovetailMate, i.dovetailMateDescription)
  val equality         = PuzzleTheme(Key("equality"), i.equality, i.equalityDescription)
  val endgame          = PuzzleTheme(Key("endgame"), i.endgame, i.endgameDescription)
  val enPassant        = PuzzleTheme(Key("enPassant"), new I18nKey("En passant"), i.enPassantDescription)
  val exposedKing      = PuzzleTheme(Key("exposedKing"), i.exposedKing, i.exposedKingDescription)
  val fork             = PuzzleTheme(Key("fork"), i.fork, i.forkDescription)
  val hangingPiece     = PuzzleTheme(Key("hangingPiece"), i.hangingPiece, i.hangingPieceDescription)
  val hookMate         = PuzzleTheme(Key("hookMate"), i.hookMate, i.hookMateDescription)
  val interference     = PuzzleTheme(Key("interference"), i.interference, i.interferenceDescription)
  val intermezzo       = PuzzleTheme(Key("intermezzo"), i.intermezzo, i.intermezzoDescription)
  val kingsideAttack   = PuzzleTheme(Key("kingsideAttack"), i.kingsideAttack, i.kingsideAttackDescription)
  val knightEndgame    = PuzzleTheme(Key("knightEndgame"), i.knightEndgame, i.knightEndgameDescription)
  val kingOnHill       = PuzzleTheme(Key("kingOnHill"), i.kingOnHill, i.kingOnHillDescription)
  val kingOnHillIn1    = PuzzleTheme(Key("kingOnHillIn1"), i.kingOnHillIn1, i.kingOnHillIn1Description)
  val kingOnHillIn2    = PuzzleTheme(Key("kingOnHillIn2"), i.kingOnHillIn2, i.kingOnHillIn2Description)
  val kingOnHillIn3    = PuzzleTheme(Key("kingOnHillIn3"), i.kingOnHillIn3, i.kingOnHillIn3Description)
  val long             = PuzzleTheme(Key("long"), i.long, i.longDescription)
  val master           = PuzzleTheme(Key("master"), i.master, i.masterDescription)
  val masterVsMaster   = PuzzleTheme(Key("masterVsMaster"), i.masterVsMaster, i.masterVsMasterDescription)
  val mate             = PuzzleTheme(Key("mate"), i.mate, i.mateDescription)
  val mateIn1          = PuzzleTheme(Key("mateIn1"), i.mateIn1, i.mateIn1Description)
  val mateIn2          = PuzzleTheme(Key("mateIn2"), i.mateIn2, i.mateIn2Description)
  val mateIn3          = PuzzleTheme(Key("mateIn3"), i.mateIn3, i.mateIn3Description)
  val mateIn4          = PuzzleTheme(Key("mateIn4"), i.mateIn4, i.mateIn4Description)
  val mateIn5          = PuzzleTheme(Key("mateIn5"), i.mateIn5, i.mateIn5Description)
  val win              = PuzzleTheme(Key("win"), i.win, i.winDescription)
  val winIn1           = PuzzleTheme(Key("winIn1"), i.winIn1, i.winIn1Description)
  val winIn2           = PuzzleTheme(Key("winIn2"), i.winIn2, i.winIn2Description)
  val winIn3           = PuzzleTheme(Key("winIn3"), i.winIn3, i.winIn3Description)
  val smotheredMate    = PuzzleTheme(Key("smotheredMate"), i.smotheredMate, i.smotheredMateDescription)
  val threeCheckIn2    = PuzzleTheme(Key("threeCheckIn2"), i.threeCheckIn2, i.threeCheckIn2Description)
  val middlegame       = PuzzleTheme(Key("middlegame"), i.middlegame, i.middlegameDescription)
  val oneMove          = PuzzleTheme(Key("oneMove"), i.oneMove, i.oneMoveDescription)
  val opening          = PuzzleTheme(Key("opening"), i.opening, i.openingDescription)
  val pawnEndgame      = PuzzleTheme(Key("pawnEndgame"), i.pawnEndgame, i.pawnEndgameDescription)
  val pawns            = PuzzleTheme(Key("pawns"), i.pawns, i.pawnsDescription)
  val pieces           = PuzzleTheme(Key("pieces"), i.pieces, i.piecesDescription)
  val pin              = PuzzleTheme(Key("pin"), i.pin, i.pinDescription)
  val promotion        = PuzzleTheme(Key("promotion"), i.promotion, i.promotionDescription)
  val queenEndgame     = PuzzleTheme(Key("queenEndgame"), i.queenEndgame, i.queenEndgameDescription)
  val queenRookEndgame =
    PuzzleTheme(Key("queenRookEndgame"), i.queenRookEndgame, i.queenRookEndgameDescription)
  val queensideAttack = PuzzleTheme(Key("queensideAttack"), i.queensideAttack, i.queensideAttackDescription)
  val quietMove       = PuzzleTheme(Key("quietMove"), i.quietMove, i.quietMoveDescription)
  val rookEndgame     = PuzzleTheme(Key("rookEndgame"), i.rookEndgame, i.rookEndgameDescription)
  val sacrifice       = PuzzleTheme(Key("sacrifice"), i.sacrifice, i.sacrificeDescription)
  val short           = PuzzleTheme(Key("short"), i.short, i.shortDescription)
  val skewer          = PuzzleTheme(Key("skewer"), i.skewer, i.skewerDescription)
  val superGM         = PuzzleTheme(Key("superGM"), i.superGM, i.superGMDescription)
  val trappedPiece    = PuzzleTheme(Key("trappedPiece"), i.trappedPiece, i.trappedPieceDescription)
  val underPromotion  = PuzzleTheme(Key("underPromotion"), i.underPromotion, i.underPromotionDescription)
  val veryLong        = PuzzleTheme(Key("veryLong"), i.veryLong, i.veryLongDescription)
  val xRayAttack      = PuzzleTheme(Key("xRayAttack"), i.xRayAttack, i.xRayAttackDescription)
  val zugzwang        = PuzzleTheme(Key("zugzwang"), i.zugzwang, i.zugzwangDescription)

  val categorizedMix = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.recommended -> List(mix)
  )
  val categorizedLengths = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.lengths -> List(
      oneMove,
      short,
      long,
      veryLong
    )
  )
  val categorizedOrigin = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.origin -> List(
      master,
      masterVsMaster
      // superGM
    )
  )
  val categorizedMate = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.mates -> List(
      mate,
      mateIn1,
      mateIn2,
      mateIn3,
      mateIn4,
      mateIn5
    )
  )
  val categorizedMateIn2 = List[(I18nKey, List[PuzzleTheme])](trans.puzzle.mates -> List(mateIn2))
  val categorizedWin     = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.wins -> List(
      win,
      winIn1,
      winIn2,
      winIn3
    )
  )
  val categorizedWinIn2     = List[(I18nKey, List[PuzzleTheme])](trans.puzzle.wins -> List(winIn2))
  val categorizedKingOnHill = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.wins -> List(
      winIn2,
      mateIn2,
      kingOnHillIn2
    )
  )
  val categorizedThreeCheck = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.wins -> List(
      winIn2,
      mateIn2,
      threeCheckIn2
    )
  )
  val categorizedChessPhases = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.phases -> List(
      opening,
      middlegame,
      endgame,
      rookEndgame,
      bishopEndgame,
      pawnEndgame,
      knightEndgame,
      queenEndgame,
      queenRookEndgame
    )
  )
  val categorizedPhases = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.phases -> List(
      opening,
      middlegame,
      endgame
    )
  )
  val categorizedChessMotifs = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.motifs -> List(
      advancedPawn,
      attackingF2F7,
      capturingDefender,
      discoveredAttack,
      doubleCheck,
      exposedKing,
      fork,
      hangingPiece,
      kingsideAttack,
      pin,
      queensideAttack,
      sacrifice,
      skewer,
      trappedPiece
    )
  )
  val categorizedAdvanced = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.advanced -> List(
      attraction,
      clearance,
      defensiveMove,
      deflection,
      interference,
      intermezzo,
      quietMove,
      xRayAttack,
      zugzwang
    )
  )
  val categorizedGoals = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.goals -> List(
      equality,
      advantage,
      crushing
      // mate
    )
  )

  val categorizedSide = List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.side -> List(
      pawns,
      pieces
    )
  )

  // todo refactor common themes between variants
  val categorizedStandard =
    categorizedMix ::: categorizedChessPhases ::: categorizedChessMotifs ::: categorizedAdvanced ::: List[
      (I18nKey, List[PuzzleTheme])
    ](
      trans.puzzle.mates -> List(
        mate,
        mateIn1,
        mateIn2,
        mateIn3,
        mateIn4,
        mateIn5,
        anastasiaMate,
        arabianMate,
        backRankMate,
        bodenMate,
        doubleBishopMate,
        dovetailMate,
        hookMate,
        smotheredMate
      ),
      trans.puzzle.specialMoves -> List(
        castling,
        enPassant,
        promotion,
        underPromotion
      )
    ) ::: categorizedGoals ::: categorizedOrigin

  val categorizedLinesOfAction =
    categorizedMix ::: categorizedWin ::: categorizedPhases ::: List[(I18nKey, List[PuzzleTheme])](
      trans.puzzle.motifs -> List(
        capturingDefender,
        trappedPiece
      ),
      trans.puzzle.advanced -> List(
        defensiveMove,
        quietMove,
        zugzwang
      )
    ) ::: categorizedOrigin

  val categorizedChessVariantBase =
    categorizedMix ::: categorizedChessPhases ::: categorizedChessMotifs ::: categorizedAdvanced :::
      categorizedGoals ::: categorizedOrigin

  val categorizedAtomicVariant = categorizedChessVariantBase ::: categorizedMate

  val categorizedKingOfTheHillVariant = categorizedChessVariantBase ::: categorizedKingOnHill

  val categorizedHordeVariant = categorizedChessVariantBase ::: categorizedMateIn2 ::: categorizedSide

  val categorizedRacingKingsVariant = categorizedChessVariantBase ::: categorizedWinIn2

  val categorizedThreeCheckVariant = categorizedChessVariantBase ::: categorizedThreeCheck

  val categorizedCrazyhouseVariant = categorizedChessVariantBase ::: categorizedMateIn2

  val categorizedXiangqi = categorizedMix ::: categorizedPhases ::: List[(I18nKey, List[PuzzleTheme])](
    trans.puzzle.motifs -> List(
      advancedPawn,
      capturingDefender,
      discoveredAttack,
      doubleCheck,
      exposedKing,
      fork,
      hangingPiece,
      pin,
      sacrifice,
      skewer,
      trappedPiece
    )
  ) ::: categorizedAdvanced ::: categorizedMate ::: categorizedGoals ::: categorizedOrigin

  val byCategorizedVariant: Map[String, List[(I18nKey, List[PuzzleTheme])]] = Map(
    "standard"      -> categorizedStandard,
    "kingOfTheHill" -> categorizedKingOfTheHillVariant,
    "threeCheck"    -> categorizedThreeCheckVariant,
    "atomic"        -> categorizedAtomicVariant,
    "horde"         -> categorizedHordeVariant,
    "racingKings"   -> categorizedRacingKingsVariant,
    "crazyhouse"    -> categorizedCrazyhouseVariant,
    "linesOfAction" -> categorizedLinesOfAction
  )

  lazy val all: List[PuzzleTheme] = byCategorizedVariant.values.flatMap(_.flatMap(_._2)).toList.distinct

  def categorizedThemesFor(variant: String): List[(I18nKey, List[PuzzleTheme])] =
    byCategorizedVariant.getOrElse(variant, Nil)

  def allByVariant(variant: Variant): List[PuzzleTheme] = categorizedThemesFor(variant.key).flatMap(_._2)

  lazy val allTranslationKeys = all.flatMap { t =>
    List(t.name, t.description)
  }

  private lazy val byKey: Map[Key, PuzzleTheme] = all.view.map { t =>
    t.key -> t
  }.toMap

  private lazy val byLowerKey: Map[String, PuzzleTheme] = all.view.map { t =>
    t.key.value.toLowerCase -> t
  }.toMap

  // themes that can't be voted by players
  val staticThemes: Set[Key] = Set(
    advantage,
    castling,
    crushing,
    enPassant,
    endgame,
    equality,
    kingOnHill,
    kingOnHillIn1,
    kingOnHillIn2,
    kingOnHillIn3,
    long,
    master,
    masterVsMaster,
    mate,
    mateIn1,
    mateIn2,
    mateIn3,
    mateIn4,
    mateIn5,
    win,
    winIn1,
    winIn2,
    winIn3,
    middlegame,
    oneMove,
    opening,
    short,
    smotheredMate,
    threeCheckIn2,
    veryLong,
    pawns,
    pieces
  ).map(_.key)

  // TODO recreate these when more themes are available (also set per variant)
  val studyChapterIds: Map[PuzzleTheme.Key, String] = List(
    advancedPawn      -> "sw8VyTe1",
    attackingF2F7     -> "r1ZAcrjZ",
    attraction        -> "3arGcr8n",
    backRankMate      -> "VVzwe5vV",
    capturingDefender -> "2s7CaC2h",
    castling          -> "edXPYM70",
    discoveredAttack  -> "DYcrqEPt",
    doubleCheck       -> "EXAQJVNm",
    enPassant         -> "G7ILIqhG",
    exposedKing       -> "K882yZgm",
    fork              -> "AUQW7PKS",
    hangingPiece      -> "y65GVqXf",
    kingsideAttack    -> "f62Rz8Qb",
    pin               -> "WCTmpBFb",
    promotion         -> "aCGe2oRZ",
    skewer            -> "iF38PGid",
    clearance         -> "ZZsl7iCi",
    trappedPiece      -> "ZJQkwFP6",
    sacrifice         -> "ezFdOVtv",
    interference      -> "nAojbDwV"
  ).view.map { case (theme, id) =>
    theme.key -> id
  }.toMap

  def apply(key: Key): PuzzleTheme = byKey.getOrElse(key, mix)

  def find(key: String) = byLowerKey get key.toLowerCase

  def findOrAny(key: String) = find(key) | mix

  def findDynamic(key: String) = find(key).filterNot(t => staticThemes(t.key))

  implicit val keyIso: Iso.StringIso[Key] = lila.common.Iso.string[Key](Key.apply, _.value)
}
