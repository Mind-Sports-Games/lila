package lila.game

import strategygames.format.Uci
import strategygames.variant.Variant
import strategygames.{ P1, P2, Player as PlayerIndex }
import lila.clock.{ ByoyomiClock, Centis, Clock, ClockBase, MoveMetrics }

// Pins lag compensation: each action arrives as the round receives it, with the client's lag or its
// own move time, and the clock credits the lag back out of the player's quota. The goldens were
// produced by the code as it stood before the clocks left strategygames, and must never be edited.
class ClockLagTest extends munit.FunSuite with ClockGolden {

  import ClockStories.*

  private def received(g: Game, str: String, metrics: MoveMetrics): Game = {
    val uci          = Uci(g.stratGame.situation.board.variant, str).getOrElse(sys.error(s"bad uci $str"))
    val (sg, action) = g.stratGame.applyUci(uci).fold(e => fail(e), identity)
    g.update(sg, action, metrics = metrics).game
  }

  private def lagged(lag: Int)          = MoveMetrics(clientLag = Some(Centis(lag)))
  private def moveTime(time: Int)       = MoveMetrics(clientMoveTime = Some(Centis(time)))
  private def centis(c: Option[Centis]) = c.fold("-")(_.centis.toString)

  private def lagOf(clock: ClockBase, p: PlayerIndex) = {
    val lag = clock.lag(p)
    s"$p remaining ${clock.remainingTime(p).centis} quota ${lag.quota.centis} " +
      s"estimate ${centis(lag.compEstimate)} mean ${centis(lag.lagMean)} " +
      s"comp ${lag.totalComp.centis} uncomp ${lag.totalUncomped.centis}"
  }

  private def story(
      name: String,
      variant: Variant,
      clock: ClockBase,
      moves: List[(String, Int, MoveMetrics)]
  )(implicit
      loc: munit.Location
  ): Unit = {
    val ts            = timestamper
    val (last, lines) =
      moves.foldLeft((newGame(variant, Some(clock.withTimestamper(ts))), List.empty[String])) {
        case ((g, lines), (uci, spent, metrics)) =>
          ts.advance(Centis(spent))
          val next = received(g, uci, metrics)
          val c    = next.clock.getOrElse(fail("no clock"))
          (next, s"after $uci: ${lagOf(c, P1)}; ${lagOf(c, P2)}; avg ${c.lagCompAvg.centis}" :: lines)
      }
    golden(s"$name.lag", lines.reverse.mkString("\n"))
    golden(s"$name.end", BsonGolden.renderTop(doc(last), wall))
  }

  test("fischer 3+2: client lag, client move time, lag over the quota") {
    story(
      "lag-fischer-3+2",
      Variant.Chess(strategygames.chess.variant.Standard),
      Clock(Clock.Config(180, 2)),
      List(
        ("e2e4", 150, lagged(20)),
        ("e7e5", 220, lagged(40)),
        ("g1f3", 310, lagged(80)),
        ("b8c6", 480, moveTime(400)),
        ("f1c4", 905, lagged(450)),
        ("g8f6", 1240, lagged(900)),
        ("e1g1", 300, MoveMetrics()),
        ("f8c5", 700, moveTime(100))
      )
    )
  }

  test("byoyomi 10|5(3x) on go: lag in the main time and in the periods") {
    story(
      "lag-byoyomi-10_5x3",
      Variant.Go(strategygames.go.variant.Go9x9),
      ByoyomiClock(ByoyomiClock.Config(10, 0, 5, 3)),
      List(
        ("s@e5", 200, lagged(30)),
        ("s@d5", 300, moveTime(250)),
        ("s@e4", 700, lagged(100)),
        ("s@d4", 250, lagged(20)),
        ("s@e3", 640, lagged(300)),
        ("s@d3", 1200, moveTime(1000)),
        ("s@e6", 520, lagged(60))
      )
    )
  }

  test("backgammon 2+5: lag on every action of multi-action turns, and on an undo") {
    story(
      "lag-backgammon-2+5",
      Variant.Backgammon(strategygames.backgammon.variant.Backgammon),
      Clock(Clock.Config(120, 5)),
      List(
        ("3/1", 120, lagged(30)),
        ("g1j1", 200, lagged(40)),
        ("e1f1", 300, moveTime(250)),
        ("endturn", 40, lagged(20)),
        ("6/5", 100, lagged(70)),
        ("a1e2", 150, lagged(50)),
        ("a1f2", 200, moveTime(150)),
        ("endturn", 60, lagged(30)),
        ("1/1", 90, lagged(40)),
        ("e1f1", 210, lagged(60)),
        ("undo", 80, lagged(20)),
        ("e1f1", 130, moveTime(100)),
        ("e1f1", 170, lagged(90)),
        ("f1g1", 120, lagged(250)),
        ("f1g1", 140, lagged(10)),
        ("endturn", 50, lagged(30)),
        ("2/1", 110, lagged(40))
      )
    )
  }

  test("draughts 2+1: the clock does not see the metrics") {
    story(
      "lag-draughts-2+1",
      Variant.Draughts(strategygames.draughts.variant.Standard),
      Clock(Clock.Config(120, 1)),
      List(
        ("3228", 200, lagged(50)),
        ("1923", 300, lagged(80)),
        ("2819", 150, moveTime(100)),
        ("1423", 410, lagged(120))
      )
    )
  }
}
