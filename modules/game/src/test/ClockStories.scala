package lila.game

import org.joda.time.{ DateTime, DateTimeZone }
import strategygames.format.Uci
import strategygames.variant.Variant
import strategygames.{
  Action,
  Centis,
  ClockBase,
  Game as StratGame,
  Mode,
  P1,
  P2,
  Pos,
  Role,
  Timestamp,
  Timestamper
}

final class StepTimestamper(start: Timestamp) extends Timestamper {
  private var current          = start
  def now                      = current
  def advance(c: Centis): Unit = current = current + c
}

object ClockStories {

  val createdAt = new DateTime(2026, 1, 1, 0, 0, DateTimeZone.UTC)
  val wall      = Set(Game.BSONFields.updatedAt, Game.BSONFields.turnAt)

  def timestamper = new StepTimestamper(Timestamp(createdAt.getMillis))

  def newGame(variant: Variant, clock: Option[ClockBase]): Game = {
    val made = Game
      .make(
        stratGame = Iterator
          .continually(StratGame(variant.gameLogic, variant))
          .find(_.situation.player == P1)
          .get,
        p1Player = Player.make(P1).copy(id = "aaaa"),
        p2Player = Player.make(P2).copy(id = "bbbb"),
        mode = Mode.Casual,
        source = Source.Lobby,
        pgnImport = None
      )
      .sloppy
    clock
      .fold(made)(c => made.withClock(c).game)
      .copy(id = "clk00001", createdAt = createdAt, updatedAt = createdAt, turnAt = createdAt)
      .start
  }

  def act(sg: StratGame, str: String): (StratGame, Action) = {
    val uci     = Uci(sg.situation.board.variant, str).getOrElse(sys.error(s"bad uci $str"))
    val applied = uci match {
      case Uci.BackgammonUndo(_)     => sg.undo().toOption
      case Uci.GoSelectSquares(u)    => sg.selectSquares(u.squares.map(Pos.Go(_))).toOption
      case Uci.EntropyDrawCounter(u) => sg.drawCounter(Role.EntropyRole(u.role)).toOption
      case _                         =>
        sg.situation.actions.find(_.toUci.uci == str).map(a => sg.apply(a) -> a)
    }
    applied.getOrElse(
      sys.error(s"$str is not playable: ${sg.situation.actions.map(_.toUci.uci).mkString(" ")}")
    )
  }

  case class Step(uci: String, before: Game, after: Game) {
    def diff = GameDiff(before, after)
  }

  def play(game: Game, ts: StepTimestamper, moves: List[(String, Int)]): List[Step] =
    moves
      .foldLeft((game, List.empty[Step])) { case ((g, steps), (uci, spent)) =>
        ts.advance(Centis(spent))
        val (sg, action) = act(g.stratGame, uci)
        val next         = g.update(sg, action).game
        (next, Step(uci, g, next) :: steps)
      }
      ._2
      .reverse

  def doc(g: Game) = BSONHandlers.gameBSONHandler.writeTry(g).get
}
