package lila.variantCatalog

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.variant.Variant

class VariantFeaturesTest extends munit.FunSuite {

  test("every strategygames variant is recorded") {
    assertEquals(Variant.all.filterNot(StrategygamesVariants.all.contains), Nil)
    assertEquals(StrategygamesVariants.all.filterNot(VariantFeatures.covers), Nil)
  }

  // A variant's perf id keys its stored ratings, so changing one moves those ratings to another perf.
  test("every variant keeps its perf id") {
    val perfIds: Map[Variant, Int] = Map(
      Variant.Chess(chess.variant.Standard)                   -> 5,
      Variant.Chess(chess.variant.Crazyhouse)                 -> 18,
      Variant.Chess(chess.variant.Chess960)                   -> 11,
      Variant.Chess(chess.variant.FromPosition)               -> 5,
      Variant.Chess(chess.variant.KingOfTheHill)              -> 12,
      Variant.Chess(chess.variant.ThreeCheck)                 -> 15,
      Variant.Chess(chess.variant.FiveCheck)                  -> 19,
      Variant.Chess(chess.variant.Antichess)                  -> 13,
      Variant.Chess(chess.variant.Atomic)                     -> 14,
      Variant.Chess(chess.variant.Horde)                      -> 16,
      Variant.Chess(chess.variant.RacingKings)                -> 17,
      Variant.Chess(chess.variant.NoCastling)                 -> 20,
      Variant.Chess(chess.variant.Monster)                    -> 23,
      Variant.Chess(chess.variant.LinesOfAction)              -> 21,
      Variant.Chess(chess.variant.ScrambledEggs)              -> 22,
      Variant.Draughts(draughts.variant.Standard)             -> 105,
      Variant.Draughts(draughts.variant.Frisian)              -> 111,
      Variant.Draughts(draughts.variant.Frysk)                -> 116,
      Variant.Draughts(draughts.variant.Antidraughts)         -> 113,
      Variant.Draughts(draughts.variant.Breakthrough)         -> 117,
      Variant.Draughts(draughts.variant.Russian)              -> 122,
      Variant.Draughts(draughts.variant.Brazilian)            -> 123,
      Variant.Draughts(draughts.variant.Pool)                 -> 124,
      Variant.Draughts(draughts.variant.Portuguese)           -> 125,
      Variant.Draughts(draughts.variant.English)              -> 126,
      Variant.Dameo(dameo.variant.Dameo)                      -> 800,
      Variant.FairySF(fairysf.variant.Shogi)                  -> 200,
      Variant.FairySF(fairysf.variant.MiniShogi)              -> 202,
      Variant.FairySF(fairysf.variant.Xiangqi)                -> 201,
      Variant.FairySF(fairysf.variant.MiniXiangqi)            -> 203,
      Variant.FairySF(fairysf.variant.Flipello)               -> 204,
      Variant.FairySF(fairysf.variant.Flipello10)             -> 205,
      Variant.FairySF(fairysf.variant.AntiFlipello)           -> 210,
      Variant.FairySF(fairysf.variant.OctagonFlipello)        -> 211,
      Variant.FairySF(fairysf.variant.Amazons)                -> 206,
      Variant.FairySF(fairysf.variant.BreakthroughTroyka)     -> 208,
      Variant.FairySF(fairysf.variant.MiniBreakthroughTroyka) -> 209,
      Variant.Samurai(samurai.variant.Oware)                  -> 300,
      Variant.Togyzkumalak(togyzkumalak.variant.Togyzkumalak) -> 400,
      Variant.Togyzkumalak(togyzkumalak.variant.Bestemshe)    -> 401,
      Variant.Togyzkumalak(togyzkumalak.variant.Mangala)      -> 402,
      Variant.Go(go.variant.Go19x19)                          -> 502,
      Variant.Go(go.variant.Go13x13)                          -> 501,
      Variant.Go(go.variant.Go9x9)                            -> 500,
      Variant.Backgammon(backgammon.variant.Backgammon)       -> 600,
      Variant.Backgammon(backgammon.variant.Nackgammon)       -> 601,
      Variant.Backgammon(backgammon.variant.Hyper)            -> 602,
      Variant.Abalone(abalone.variant.Abalone)                -> 700,
      Variant.Abalone(abalone.variant.GrandAbalone)           -> 701,
      Variant.Entropy(entropy.variant.Entropy)                -> 900,
      Variant.FiveInARow(fiveinarow.variant.Gomoku)           -> 1000,
      Variant.FiveInARow(fiveinarow.variant.Pente)            -> 1001,
      Variant.FiveInARow(fiveinarow.variant.Renju)            -> 1002,
      Variant.Yonkoma(yonkoma.variant.Yonkoma10x10)           -> 1100,
      Variant.Yonkoma(yonkoma.variant.Yonkoma12x12)           -> 1101,
      Variant.Draughts(draughts.variant.FromPosition)         -> 105
    )
    assertEquals(StrategygamesVariants.all.map(v => v -> VariantFeatures(v).perfId).toMap, perfIds)
  }

  // Two variants sharing a perf id would share their stored ratings.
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
}
