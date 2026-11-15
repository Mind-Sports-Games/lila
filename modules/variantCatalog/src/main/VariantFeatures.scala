package lila.variantCatalog

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.{ P1, P2, Player }
import strategygames.variant.Variant

final case class VariantFeatures(perfId: Int, perfIcon: Char)

object VariantFeatures {

  def apply(variant: Variant): VariantFeatures =
    byVariant.getOrElse(
      variant,
      throw new NoSuchElementException(s"variantCatalog has no VariantFeatures for $variant")
    )

  def covers(variant: Variant): Boolean = byVariant.contains(variant)

  def playerNames(variant: Variant): Map[Player, String] =
    playerNamesByVariant.getOrElse(variant, GameFamilyFeatures(variant.gameFamily).playerNames)

  private val chessStandard    = VariantFeatures(5, '\u2044')
  private val draughtsStandard = VariantFeatures(105, '\ue90f')

  private val byVariant: Map[Variant, VariantFeatures] = Map(
    Variant.Chess(chess.variant.Standard)                   -> chessStandard,
    Variant.Chess(chess.variant.Crazyhouse)                 -> VariantFeatures(18, '\ue00b'),
    Variant.Chess(chess.variant.Chess960)                   -> VariantFeatures(11, '\''),
    Variant.Chess(chess.variant.FromPosition)               -> chessStandard,
    Variant.Chess(chess.variant.KingOfTheHill)              -> VariantFeatures(12, '('),
    Variant.Chess(chess.variant.ThreeCheck)                 -> VariantFeatures(15, '\ue909'),
    Variant.Chess(chess.variant.FiveCheck)                  -> VariantFeatures(19, '\ue906'),
    Variant.Chess(chess.variant.Antichess)                  -> VariantFeatures(13, '@'),
    Variant.Chess(chess.variant.Atomic)                     -> VariantFeatures(14, '>'),
    Variant.Chess(chess.variant.Horde)                      -> VariantFeatures(16, '_'),
    Variant.Chess(chess.variant.RacingKings)                -> VariantFeatures(17, '\ue00a'),
    Variant.Chess(chess.variant.NoCastling)                 -> VariantFeatures(20, '\ue907'),
    Variant.Chess(chess.variant.Monster)                    -> VariantFeatures(23, '\ue91c'),
    Variant.Chess(chess.variant.LinesOfAction)              -> VariantFeatures(21, '\ue918'),
    Variant.Chess(chess.variant.ScrambledEggs)              -> VariantFeatures(22, '\ue917'),
    Variant.Draughts(draughts.variant.Standard)             -> draughtsStandard,
    Variant.Draughts(draughts.variant.Frisian)              -> VariantFeatures(111, '\ue90d'),
    Variant.Draughts(draughts.variant.Frysk)                -> VariantFeatures(116, '\ue90e'),
    Variant.Draughts(draughts.variant.Antidraughts)         -> VariantFeatures(113, '\ue90a'),
    Variant.Draughts(draughts.variant.Breakthrough)         -> VariantFeatures(117, '\ue90c'),
    Variant.Draughts(draughts.variant.Russian)              -> VariantFeatures(122, '\ue912'),
    Variant.Draughts(draughts.variant.Brazilian)            -> VariantFeatures(123, '\ue90b'),
    Variant.Draughts(draughts.variant.Pool)                 -> VariantFeatures(124, '\ue910'),
    Variant.Draughts(draughts.variant.Portuguese)           -> VariantFeatures(125, '\ue914'),
    Variant.Draughts(draughts.variant.English)              -> VariantFeatures(126, '\u2039'),
    Variant.Dameo(dameo.variant.Dameo)                      -> VariantFeatures(800, '\ue934'),
    Variant.FairySF(fairysf.variant.Shogi)                  -> VariantFeatures(200, '\ue903'),
    Variant.FairySF(fairysf.variant.MiniShogi)              -> VariantFeatures(202, '\ue902'),
    Variant.FairySF(fairysf.variant.Xiangqi)                -> VariantFeatures(201, '\ue901'),
    Variant.FairySF(fairysf.variant.MiniXiangqi)            -> VariantFeatures(203, '\ue900'),
    Variant.FairySF(fairysf.variant.Flipello)               -> VariantFeatures(204, '\ue905'),
    Variant.FairySF(fairysf.variant.Flipello10)             -> VariantFeatures(205, '\ue904'),
    Variant.FairySF(fairysf.variant.AntiFlipello)           -> VariantFeatures(210, '\ue92e'),
    Variant.FairySF(fairysf.variant.OctagonFlipello)        -> VariantFeatures(211, '\ue91d'),
    Variant.FairySF(fairysf.variant.Amazons)                -> VariantFeatures(206, '\u20ac'),
    Variant.FairySF(fairysf.variant.BreakthroughTroyka)     -> VariantFeatures(208, '\ue923'),
    Variant.FairySF(fairysf.variant.MiniBreakthroughTroyka) -> VariantFeatures(209, '\ue924'),
    Variant.Samurai(samurai.variant.Oware)                  -> VariantFeatures(300, '\ue916'),
    Variant.Togyzkumalak(togyzkumalak.variant.Togyzkumalak) -> VariantFeatures(400, '\u203a'),
    Variant.Togyzkumalak(togyzkumalak.variant.Bestemshe)    -> VariantFeatures(401, '\ue925'),
    Variant.Go(go.variant.Go19x19)                          -> VariantFeatures(502, '\ue919'),
    Variant.Go(go.variant.Go13x13)                          -> VariantFeatures(501, '\ue915'),
    Variant.Go(go.variant.Go9x9)                            -> VariantFeatures(500, '\ue908'),
    Variant.Backgammon(backgammon.variant.Backgammon)       -> VariantFeatures(600, '\ue91f'),
    Variant.Backgammon(backgammon.variant.Nackgammon)       -> VariantFeatures(601, '\ue921'),
    Variant.Backgammon(backgammon.variant.Hyper)            -> VariantFeatures(602, '\ue926'),
    Variant.Abalone(abalone.variant.Abalone)                -> VariantFeatures(700, '\ue927'),
    Variant.Abalone(abalone.variant.GrandAbalone)           -> VariantFeatures(701, '\ue92c'),
    Variant.Entropy(entropy.variant.Entropy)                -> VariantFeatures(900, '\ue938'),
    Variant.FiveInARow(fiveinarow.variant.Gomoku)           -> VariantFeatures(1000, '\ue93a'),
    Variant.FiveInARow(fiveinarow.variant.Pente)            -> VariantFeatures(1001, '\ue93b'),
    Variant.FiveInARow(fiveinarow.variant.Renju)            -> VariantFeatures(1002, '\ue93c'),
    Variant.Yonkoma(yonkoma.variant.Yonkoma10x10)           -> VariantFeatures(1100, '\ue947'),
    Variant.Yonkoma(yonkoma.variant.Yonkoma12x12)           -> VariantFeatures(1101, '\ue948'),
    Variant.Draughts(draughts.variant.FromPosition)         -> draughtsStandard
  )

  private val playerNamesByVariant: Map[Variant, Map[Player, String]] = Map(
    Variant.Draughts(draughts.variant.English) -> Map(P1 -> "Black", P2 -> "White")
  )
}
