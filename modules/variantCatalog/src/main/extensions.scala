package lila.variantCatalog

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.{ GameFamily, Player }
import strategygames.variant.Variant

extension (variant: Variant) {
  def perfId: Int                       = VariantFeatures(variant).perfId
  def perfIcon: Char                    = VariantFeatures(variant).perfIcon
  def playerNames: Map[Player, String]  = VariantFeatures.playerNames(variant)
  def playerColors: Map[Player, String] = VariantFeatures.playerColors(variant)

  def hasAnalysisBoard: Boolean          = VariantFeatures(variant).analysisBoard
  def hasFishnet: Boolean                = VariantFeatures(variant).fishnet
  def exoticChessVariant: Boolean        = VariantFeatures(variant).exoticChess
  def baseVariant: Boolean               = VariantFeatures(variant).base
  def fenVariant: Boolean                = VariantFeatures(variant).fen
  def variableInitialFen: Boolean        = VariantFeatures(variant).variableInitialFen
  def p1IsBetterVariant: Boolean         = VariantFeatures(variant).p1IsBetter
  def blindModeVariant: Boolean          = VariantFeatures(variant).blindMode
  def materialImbalanceVariant: Boolean  = VariantFeatures(variant).materialImbalance
  def recalcStartPlayerForStats: Boolean = VariantFeatures(variant).recalcStartPlayerForStats
  def ignoreSubmitAction: Boolean        = VariantFeatures(variant).ignoreSubmitAction
  def hasDetachedPocket: Boolean         = VariantFeatures(variant).detachedPocket
}

extension (variant: chess.variant.Variant) {
  def perfIcon: Char = Variant.Chess(variant).perfIcon
}

extension (variant: draughts.variant.Variant) {
  def perfIcon: Char = Variant.Draughts(variant).perfIcon
}

extension (variant: fairysf.variant.Variant) {
  def perfIcon: Char = Variant.FairySF(variant).perfIcon
}

extension (variant: samurai.variant.Variant) {
  def perfIcon: Char = Variant.Samurai(variant).perfIcon
}

extension (variant: togyzkumalak.variant.Variant) {
  def perfIcon: Char = Variant.Togyzkumalak(variant).perfIcon
}

extension (variant: go.variant.Variant) {
  def perfIcon: Char = Variant.Go(variant).perfIcon
}

extension (variant: backgammon.variant.Variant) {
  def perfIcon: Char = Variant.Backgammon(variant).perfIcon
}

extension (variant: abalone.variant.Variant) {
  def perfIcon: Char = Variant.Abalone(variant).perfIcon
}

extension (variant: dameo.variant.Variant) {
  def perfIcon: Char = Variant.Dameo(variant).perfIcon
}

extension (variant: entropy.variant.Variant) {
  def perfIcon: Char = Variant.Entropy(variant).perfIcon
}

extension (variant: fiveinarow.variant.Variant) {
  def perfIcon: Char = Variant.FiveInARow(variant).perfIcon
}

extension (variant: yonkoma.variant.Variant) {
  def perfIcon: Char = Variant.Yonkoma(variant).perfIcon
}

extension (family: GameFamily) {
  def name: String                      = GameFamilyFeatures(family).name
  def displayPiece: String              = GameFamilyFeatures(family).displayPiece
  def pieceSetThemes: List[String]      = GameFamilyFeatures(family).pieceSetThemes
  def pieceSetDefault: String           = GameFamilyFeatures(family).pieceSetDefault
  def boardThemes: List[String]         = GameFamilyFeatures(family).boardThemes
  def boardThemeDefault: String         = GameFamilyFeatures(family).boardThemeDefault
  def playerNames: Map[Player, String]  = GameFamilyFeatures(family).playerNames
  def playerColors: Map[Player, String] = GameFamilyFeatures(family).playerColors

  def hasAnalysisBoard: Boolean = GameFamilyFeatures(family).analysisBoard
  def hasFishnet: Boolean       = GameFamilyFeatures(family).fishnet
}
