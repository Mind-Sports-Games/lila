package lila.variantCatalog

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.GameFamily
import strategygames.variant.Variant

// Recorded from strategygames 10.2.1-s3-ps18, the last release that held these flags.
class VariantFeaturesTest extends munit.FunSuite {

  private val flags: List[(String, Variant => Boolean)] = List(
    "hasAnalysisBoard"          -> (_.hasAnalysisBoard),
    "hasFishnet"                -> (_.hasFishnet),
    "exoticChessVariant"        -> (_.exoticChessVariant),
    "baseVariant"               -> (_.baseVariant),
    "fenVariant"                -> (_.fenVariant),
    "variableInitialFen"        -> (_.variableInitialFen),
    "p1IsBetterVariant"         -> (_.p1IsBetterVariant),
    "blindModeVariant"          -> (_.blindModeVariant),
    "materialImbalanceVariant"  -> (_.materialImbalanceVariant),
    "recalcStartPlayerForStats" -> (_.recalcStartPlayerForStats),
    "ignoreSubmitAction"        -> (_.ignoreSubmitAction),
    "hasDetachedPocket"         -> (_.hasDetachedPocket)
  )

  private val variants: List[(Variant, Set[String])] = List(
    Variant.Chess(chess.variant.Standard) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "blindModeVariant"
    ),
    Variant.Chess(chess.variant.Crazyhouse) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "materialImbalanceVariant",
      "hasDetachedPocket"
    ),
    Variant.Chess(chess.variant.Chess960) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "fenVariant",
      "variableInitialFen",
      "blindModeVariant"
    ),
    Variant.Chess(chess.variant.FromPosition)  -> Set("hasAnalysisBoard", "hasFishnet", "blindModeVariant"),
    Variant.Chess(chess.variant.KingOfTheHill) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "blindModeVariant"
    ),
    Variant.Chess(chess.variant.ThreeCheck) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "p1IsBetterVariant",
      "blindModeVariant"
    ),
    Variant.Chess(chess.variant.FiveCheck) -> Set("hasAnalysisBoard", "hasFishnet", "blindModeVariant"),
    Variant.Chess(chess.variant.Antichess) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "p1IsBetterVariant",
      "materialImbalanceVariant"
    ),
    Variant.Chess(chess.variant.Atomic) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "p1IsBetterVariant"
    ),
    Variant.Chess(chess.variant.Horde) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "p1IsBetterVariant",
      "materialImbalanceVariant"
    ),
    Variant.Chess(chess.variant.RacingKings) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "exoticChessVariant",
      "p1IsBetterVariant"
    ),
    Variant.Chess(chess.variant.NoCastling) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "blindModeVariant"
    ),
    Variant.Chess(chess.variant.Monster) -> Set(
      "hasAnalysisBoard",
      "exoticChessVariant",
      "p1IsBetterVariant",
      "materialImbalanceVariant"
    ),
    Variant.Chess(chess.variant.LinesOfAction)  -> Set("hasAnalysisBoard", "baseVariant", "blindModeVariant"),
    Variant.Chess(chess.variant.ScrambledEggs)  -> Set("hasAnalysisBoard", "blindModeVariant"),
    Variant.Draughts(draughts.variant.Standard) -> Set("baseVariant"),
    Variant.Draughts(draughts.variant.Frisian)  -> Set(),
    Variant.Draughts(draughts.variant.Frysk)    -> Set(),
    Variant.Draughts(draughts.variant.Antidraughts) -> Set(),
    Variant.Draughts(draughts.variant.Breakthrough) -> Set(),
    Variant.Draughts(draughts.variant.Russian)      -> Set("fenVariant"),
    Variant.Draughts(draughts.variant.Brazilian)    -> Set("fenVariant"),
    Variant.Draughts(draughts.variant.Pool)         -> Set("fenVariant"),
    Variant.Draughts(draughts.variant.Portuguese)   -> Set("fenVariant"),
    Variant.Draughts(draughts.variant.English)      -> Set("fenVariant"),
    Variant.Dameo(dameo.variant.Dameo)              -> Set("hasAnalysisBoard", "baseVariant"),
    Variant.FairySF(fairysf.variant.Shogi)          -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "blindModeVariant",
      "hasDetachedPocket"
    ),
    Variant.FairySF(fairysf.variant.MiniShogi) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "blindModeVariant",
      "hasDetachedPocket"
    ),
    Variant.FairySF(fairysf.variant.Xiangqi) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "blindModeVariant"
    ),
    Variant.FairySF(fairysf.variant.MiniXiangqi) -> Set("hasAnalysisBoard", "hasFishnet", "blindModeVariant"),
    Variant.FairySF(fairysf.variant.Flipello)    -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "blindModeVariant"
    ),
    Variant.FairySF(fairysf.variant.Flipello10) -> Set("hasAnalysisBoard", "hasFishnet", "blindModeVariant"),
    Variant.FairySF(fairysf.variant.AntiFlipello) -> Set("hasAnalysisBoard", "blindModeVariant"),
    Variant
      .FairySF(fairysf.variant.OctagonFlipello) -> Set("hasAnalysisBoard", "hasFishnet", "blindModeVariant"),
    Variant.FairySF(fairysf.variant.Amazons)    -> Set("hasAnalysisBoard", "baseVariant", "blindModeVariant"),
    Variant.FairySF(fairysf.variant.BreakthroughTroyka) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "p1IsBetterVariant",
      "blindModeVariant"
    ),
    Variant.FairySF(fairysf.variant.MiniBreakthroughTroyka) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "p1IsBetterVariant",
      "blindModeVariant"
    ),
    Variant.Samurai(samurai.variant.Oware) -> Set("hasAnalysisBoard", "baseVariant", "blindModeVariant"),
    Variant.Togyzkumalak(togyzkumalak.variant.Togyzkumalak) -> Set(
      "hasAnalysisBoard",
      "baseVariant",
      "blindModeVariant"
    ),
    Variant.Togyzkumalak(togyzkumalak.variant.Bestemshe) -> Set("hasAnalysisBoard", "blindModeVariant"),
    Variant.Go(go.variant.Go19x19)                       -> Set(
      "hasAnalysisBoard",
      "baseVariant",
      "fenVariant",
      "variableInitialFen",
      "blindModeVariant"
    ),
    Variant.Go(go.variant.Go13x13) -> Set(
      "hasAnalysisBoard",
      "fenVariant",
      "variableInitialFen",
      "blindModeVariant"
    ),
    Variant.Go(go.variant.Go9x9) -> Set(
      "hasAnalysisBoard",
      "fenVariant",
      "variableInitialFen",
      "blindModeVariant"
    ),
    Variant.Backgammon(backgammon.variant.Backgammon) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "baseVariant",
      "variableInitialFen",
      "blindModeVariant",
      "recalcStartPlayerForStats",
      "ignoreSubmitAction"
    ),
    Variant.Backgammon(backgammon.variant.Nackgammon) -> Set(
      "hasAnalysisBoard",
      "hasFishnet",
      "variableInitialFen",
      "blindModeVariant",
      "recalcStartPlayerForStats",
      "ignoreSubmitAction"
    ),
    Variant.Backgammon(backgammon.variant.Hyper) -> Set(
      "hasAnalysisBoard",
      "variableInitialFen",
      "blindModeVariant",
      "recalcStartPlayerForStats",
      "ignoreSubmitAction"
    ),
    Variant.Abalone(abalone.variant.Abalone) -> Set(
      "hasAnalysisBoard",
      "baseVariant",
      "p1IsBetterVariant",
      "blindModeVariant"
    ),
    Variant.Abalone(abalone.variant.GrandAbalone) -> Set(
      "hasAnalysisBoard",
      "p1IsBetterVariant",
      "blindModeVariant"
    ),
    Variant.Entropy(entropy.variant.Entropy) -> Set("hasAnalysisBoard", "baseVariant", "hasDetachedPocket"),
    Variant.FiveInARow(fiveinarow.variant.Gomoku)   -> Set("hasAnalysisBoard", "baseVariant"),
    Variant.FiveInARow(fiveinarow.variant.Pente)    -> Set("hasAnalysisBoard"),
    Variant.FiveInARow(fiveinarow.variant.Renju)    -> Set("hasAnalysisBoard"),
    Variant.Yonkoma(yonkoma.variant.Yonkoma10x10)   -> Set("hasAnalysisBoard", "baseVariant"),
    Variant.Yonkoma(yonkoma.variant.Yonkoma12x12)   -> Set("hasAnalysisBoard"),
    Variant.Draughts(draughts.variant.FromPosition) -> Set()
  )

  private val families: List[(GameFamily, Boolean, Boolean)] = List(
    (GameFamily.Chess(), true, true),
    (GameFamily.Draughts(), false, false),
    (GameFamily.LinesOfAction(), true, false),
    (GameFamily.Shogi(), true, true),
    (GameFamily.Xiangqi(), true, true),
    (GameFamily.Flipello(), true, true),
    (GameFamily.Amazons(), true, false),
    (GameFamily.Oware(), true, false),
    (GameFamily.Togyzkumalak(), true, false),
    (GameFamily.Go(), true, false),
    (GameFamily.Backgammon(), false, false),
    (GameFamily.BreakthroughTroyka(), true, true),
    (GameFamily.Abalone(), true, false),
    (GameFamily.Dameo(), false, false),
    (GameFamily.Entropy(), true, false),
    (GameFamily.FiveInARow(), true, false),
    (GameFamily.Yonkoma(), true, false)
  )

  test("every variant keeps its flags") {
    variants.foreach { case (variant, on) =>
      assertEquals(flags.collect { case (name, flag) if flag(variant) => name }.toSet, on, variant.key)
    }
  }

  test("every strategygames variant is recorded") {
    assertEquals(StrategygamesVariants.all.filterNot(variants.map(_._1).contains), Nil)
    assertEquals(StrategygamesVariants.all.filterNot(VariantFeatures.covers), Nil)
  }

  test("every game family keeps its analysis board and fishnet flags") {
    families.foreach { case (family, analysisBoard, fishnet) =>
      assertEquals(family.hasAnalysisBoard, analysisBoard, family.key)
      assertEquals(family.hasFishnet, fishnet, family.key)
    }
    assertEquals(GameFamily.all.filterNot(families.map(_._1).contains), Nil)
  }
}
