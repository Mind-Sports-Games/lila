package lila.game

import strategygames.variant.Variant
import strategygames.{ P1, Status }
import lila.clock.{ ByoyomiClock, Centis, Clock, ClockBase }

// What PGN and SGF export take from the clock: the TimeControl tag value is the config's string
// form, and the %clk comments come from the clock states paired with the actions.
class ClockExportTest extends munit.FunSuite with ClockGolden {

  import ClockStories.*

  private val chess      = Variant.Chess(strategygames.chess.variant.Standard)
  private val go9        = Variant.Go(strategygames.go.variant.Go9x9)
  private val backgammon = Variant.Backgammon(strategygames.backgammon.variant.Backgammon)

  private def finished(variant: Variant, clock: ClockBase, moves: List[(String, Int)]): Game = {
    val ts     = timestamper
    val game   = newGame(variant, Some(clock.withTimestamper(ts)))
    val played = play(game, ts, moves).lastOption.fold(game)(_.after)
    ts.advance(Centis(250))
    played.finish(Status.Resign, Some(P1)).game
  }

  private def clockComments(g: Game): String =
    Centis
      .withActionStrs(~g.bothClockStates, g.actionStrs, g.startPlayerIndex)
      .map { case (actions, time) => s"${actions.mkString(",")} ${time.fold("-")(_.roundSeconds.toString)}" }
      .mkString("\n")

  private val chessOpening =
    List("e2e4" -> 150, "e7e5" -> 220, "g1f3" -> 310, "b8c6" -> 480, "f1c4" -> 905, "g8f6" -> 1240)

  test("TimeControl tag value for every kind of clock") {
    assertEquals(
      List[ClockBase](
        Clock(Clock.Config(180, 2)),
        Clock(Clock.Config(15, 0)),
        Clock(Clock.Config(30, 1)),
        Clock(Clock.Config(45, 0)),
        Clock(Clock.Config(90, 0)),
        Clock(Clock.Config(100, 0)),
        Clock(Clock.Config(0, 3)),
        Clock(Clock.BronsteinConfig(300, 3)),
        Clock(Clock.BronsteinConfig(90, 2)),
        Clock(Clock.SimpleDelayConfig(300, 3)),
        ByoyomiClock(ByoyomiClock.Config(600, 0, 30, 3)),
        ByoyomiClock(ByoyomiClock.Config(600, 5, 0, 0))
      ).map(c => newGame(chess, Some(c)).clock.map(_.config.toString)),
      List(
        "3+2",
        "¼+0",
        "½+1",
        "¾+0",
        "1.5+0",
        "1.67+0",
        "0+3",
        "5 d+3",
        "1.5 d+2",
        "5 d/3",
        "600.0.30.3",
        "600.5.0.0"
      ).map(Some(_))
    )
  }

  test("clock comments: fischer, bronstein, us delay, byoyomi and a multi-action turn") {
    golden("clk.fischer-3+2", clockComments(finished(chess, Clock(Clock.Config(180, 2)), chessOpening)))
    golden(
      "clk.bronstein-5d+3",
      clockComments(finished(chess, Clock(Clock.BronsteinConfig(300, 3)), chessOpening))
    )
    golden(
      "clk.usdelay-5d3",
      clockComments(finished(chess, Clock(Clock.SimpleDelayConfig(300, 3)), chessOpening))
    )
    golden(
      "clk.byoyomi-1+2_10x2",
      clockComments(
        finished(
          go9,
          ByoyomiClock(ByoyomiClock.Config(60, 2, 10, 2)),
          List("s@e5" -> 120, "s@d5" -> 330, "s@e4" -> 1410, "s@d4" -> 7000)
        )
      )
    )
    golden(
      "clk.backgammon-2+5",
      clockComments(
        finished(
          backgammon,
          Clock(Clock.Config(120, 5)),
          List("3/1" -> 120, "g1j1" -> 200, "e1f1" -> 300, "endturn" -> 40, "6/5" -> 100)
        )
      )
    )
  }
}
