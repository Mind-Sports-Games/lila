package lila.game

import strategygames.format.{ FEN, Uci }
import strategygames.variant.Variant
import strategygames.{ Game as StratGame, GameLogic, Mode, P1, P2, Pos }

import lila.clock.{ Centis, Clock, ClockBase }

// A draughts multi-capture can arrive one leg at a time. The clock waits for the capture to complete.
class DraughtsClockTest extends munit.FunSuite {

  import ClockStories.*

  private val draughts = Variant.Draughts(strategygames.draughts.variant.Standard)

  // P1 to move with three quiet men; P2's man on 18 then captures 23 and 34 in two legs, 18x29x40
  private val doubleCapture = "W:W23,34,46:B12,18"

  private def fromFen(clock: ClockBase, ts: StepTimestamper, running: Boolean): Game =
    Game
      .make(
        stratGame = StratGame(
          GameLogic.Draughts(),
          Some(draughts),
          Some(FEN(GameLogic.Draughts(), doubleCapture))
        ),
        p1Player = Player.make(P1).copy(id = "aaaa"),
        p2Player = Player.make(P2).copy(id = "bbbb"),
        mode = Mode.Casual,
        source = Source.Lobby,
        pgnImport = None
      )
      .sloppy
      .withClock(if running then clock.withTimestamper(ts).start else clock.withTimestamper(ts))
      .game
      .start

  private def leg(g: Game, ts: StepTimestamper, spent: Int, uci: String): Game = {
    ts.advance(Centis(spent))
    val (orig, dest) = Uci(draughts, uci) match {
      case Some(Uci.DraughtsMove(m)) => (Pos.Draughts(m.orig), Pos.Draughts(m.dest))
      case other                     => sys.error(s"not a draughts move: $uci -> $other")
    }
    g.stratGame
      .apply(orig, dest)
      .fold(e => sys.error(s"$uci: $e"), { case (sg, move) => g.update(sg, move).game })
  }

  private def ghosts(g: Game) = g.situation match {
    case strategygames.Situation.Draughts(s) => s.ghosts
    case _                                   => 0
  }

  test("the second turn's capture starts the clock only on its last leg") {
    val ts        = timestamper
    val quiet     = leg(fromFen(Clock(Clock.Config(120, 1)), ts, running = false), ts, 300, "4641")
    val firstLeg  = leg(quiet, ts, 500, "1829")
    val secondLeg = leg(firstLeg, ts, 700, "2940")
    assertEquals(quiet.clock.map(c => (c.player, c.isRunning)), Some((P2, false)))
    assertEquals(ghosts(firstLeg), 1)
    assertEquals(firstLeg.clock, quiet.clock)
    assertEquals(ghosts(secondLeg), 0)
    assertEquals(secondLeg.clock.map(c => (c.player, c.isRunning)), Some((P1, true)))
  }

  test("a running clock is stepped once, for the whole capture, when its last leg lands") {
    val ts        = timestamper
    val started   = fromFen(Clock(Clock.Config(120, 1)), ts, running = true)
    val quiet     = leg(started, ts, 300, "4641")
    val firstLeg  = leg(quiet, ts, 500, "1829")
    val secondLeg = leg(firstLeg, ts, 700, "2940")
    assertEquals(firstLeg.clock, quiet.clock)
    assertEquals(secondLeg.clock.map(_.player), Some(P1))
    // two minutes, less both legs, plus the one second increment
    assertEquals(secondLeg.clock.map(_.remainingTime(P2)), Some(Centis(12000 - 500 - 700 + 100)))
  }
}
