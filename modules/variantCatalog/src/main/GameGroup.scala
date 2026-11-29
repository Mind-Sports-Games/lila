package lila.variantCatalog

import strategygames.{ GameFamily, GameLogic }
import strategygames.variant.Variant

//GameGroups are for collections of related games
//A variant can be in multiple game groups!
//Used primarily for medley grouping atm
sealed abstract class GameGroup {
  def id: Int
  def name: String
  def key: String
  def variants: List[Variant]
  def medley: Boolean

  override def toString = s"GameGroup($name)"
}

object GameGroup {

  final case class Chess() extends GameGroup {
    def id       = 0
    def name     = "Chess"
    def key      = "chess"
    def variants = Variant.all(GameLogic.Chess()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Draughts() extends GameGroup {
    def id       = 1
    def name     = "Draughts"
    def key      = "draughts"
    def variants = Variant.all(GameLogic.Draughts()) ::: Variant.all(GameLogic.Dameo())
    def medley   = true

  }

  final case class LinesOfAction() extends GameGroup {
    def id       = 2
    def name     = "Lines of Action"
    def key      = "loa"
    def variants = Variant.all(GameLogic.Chess()).filter(_.gameFamily == GameFamily.LinesOfAction())
    def medley   = true
  }

  final case class FairySF() extends GameGroup {
    def id       = 3
    def name     = "Fairy Stockfish"
    def key      = "fairysf"
    def variants = Variant.all(GameLogic.FairySF())
    def medley   = false
  }

  final case class Shogi() extends GameGroup {
    def id       = 4
    def name     = "Shogi"
    def key      = "shogi"
    def variants = Variant.all(GameLogic.FairySF()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Xiangqi() extends GameGroup {
    def id       = 5
    def name     = "Xiangqi"
    def key      = "xiangqi"
    def variants = Variant.all(GameLogic.FairySF()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Flipello() extends GameGroup {
    def id       = 6
    def name     = "Flipello"
    def key      = "flipello"
    def variants = Variant.all(GameLogic.FairySF()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Mancala() extends GameGroup {
    def id       = 7
    def name     = "Mancala"
    def key      = "mancala"
    def variants = Variant.all(GameLogic.Togyzkumalak()) ::: Variant.all(GameLogic.Samurai())
    def medley   = true
  }

  final case class Amazons() extends GameGroup {
    def id       = 8
    def name     = "Amazons"
    def key      = "amazons"
    def variants = Variant.all(GameLogic.FairySF()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Go() extends GameGroup {
    def id       = 9
    def name     = "Go"
    def key      = "go"
    def variants = Variant.all(GameLogic.Go()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Backgammon() extends GameGroup {
    def id       = 10
    def name     = "Backgammon"
    def key      = "backgammon"
    def variants = Variant.all(GameLogic.Backgammon()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class BreakthroughTroyka() extends GameGroup {
    def id       = 11
    def name     = "BreakthroughTroyka"
    def key      = "breakthroughtroyka"
    def variants = Variant.all(GameLogic.FairySF()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Abalone() extends GameGroup {
    def id       = 12
    def name     = "Abalone"
    def key      = "abalone"
    def variants = Variant.all(GameLogic.Abalone()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Entropy() extends GameGroup {
    def id       = 13
    def name     = "Entropy"
    def key      = "entropy"
    def variants = Variant.all(GameLogic.Entropy()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class FiveInARow() extends GameGroup {
    def id       = 14
    def name     = GameLogic.FiveInARow().name
    def key      = "fiveinarow"
    def variants = Variant.all(GameLogic.FiveInARow()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  final case class Yonkoma() extends GameGroup {
    def id       = 15
    def name     = "Yonkoma"
    def key      = "yonkoma"
    def variants = Variant.all(GameLogic.Yonkoma()).filter(_.gameFamily.name == this.name)
    def medley   = true
  }

  def all: List[GameGroup] =
    List(
      Chess(),
      Draughts(),
      LinesOfAction(),
      FairySF(),
      Shogi(),
      Xiangqi(),
      Flipello(),
      Mancala(),
      Amazons(),
      Go(),
      Backgammon(),
      BreakthroughTroyka(),
      Abalone(),
      Entropy(),
      FiveInARow(),
      Yonkoma()
    )

  def medley: List[GameGroup] = all.filter(_.medley)

  // TODO: I'm sure there is a better scala way of doing this
  def apply(id: Int): GameGroup = id match {
    case 1  => Draughts()
    case 2  => LinesOfAction()
    case 3  => FairySF()
    case 4  => Shogi()
    case 5  => Xiangqi()
    case 6  => Flipello()
    case 7  => Mancala()
    case 8  => Amazons()
    case 9  => Go()
    case 10 => Backgammon()
    case 11 => BreakthroughTroyka()
    case 12 => Abalone()
    case 13 => Entropy()
    case 14 => FiveInARow()
    case 15 => Yonkoma()
    case _  => Chess()
  }
}
