package lila.game

import strategygames.variant.Variant
import strategygames.{ Board, P1, P2 }

import lila.clock.{ ByoyomiClock, Centis, Clock, ClockBase, MoveMetrics }

// lila steps the clock as it folds each action into the game.
class ClockStepTest extends munit.FunSuite {

  import ClockStories.*

  private val chess    = Variant.Chess(strategygames.chess.variant.Standard)
  private val draughts = Variant.Draughts(strategygames.draughts.variant.Standard)
  private val entropy  = Variant.Entropy(strategygames.entropy.variant.Entropy)
  private val mangala  = Variant.Togyzkumalak(strategygames.togyzkumalak.variant.Mangala)

  private def started(variant: Variant, clock: ClockBase) = {
    val ts = timestamper
    (newGame(variant, Some(clock.withTimestamper(ts).start)), ts)
  }

  private def playOne(g: Game, ts: StepTimestamper, uci: String, metrics: MoveMetrics): Game = {
    ts.advance(Centis(300))
    val (sg, action) = act(g.stratGame, uci)
    g.update(sg, action, metrics = metrics).game
  }

  test("a fischer clock hands the move over") {
    val (g, ts) = started(chess, Clock(Clock.Config(5 * 60 * 1000, 0)))
    assertEquals(g.clock.map(_.player), Some(P1))
    assertEquals(playOne(g, ts, "e2e4", MoveMetrics()).clock.map(_.player), Some(P2))
  }

  test("a byoyomi clock hands the move over") {
    val (g, ts) = started(chess, ByoyomiClock(ByoyomiClock.Config(5 * 60 * 1000, 0, 0, 0)))
    assertEquals(g.clock.map(_.player), Some(P1))
    assertEquals(playOne(g, ts, "e2e4", MoveMetrics()).clock.map(_.player), Some(P2))
  }

  test("the lag the action arrived with is compensated") {
    val lag                   = MoveMetrics(clientLag = Some(Centis(50)))
    val (g1, ts1)             = started(chess, Clock(Clock.Config(300, 0)))
    val (g2, ts2)             = started(chess, Clock(Clock.Config(300, 0)))
    def left(g: Game): Centis = g.clock.get.remainingTime(P1)
    assert(left(playOne(g1, ts1, "e2e4", lag)) > left(playOne(g2, ts2, "e2e4", MoveMetrics())))
  }

  test("draughts steps its clock without the action's metrics, as it always has") {
    val lag       = MoveMetrics(clientLag = Some(Centis(50)))
    val (g1, ts1) = started(draughts, Clock(Clock.Config(300, 0)))
    val (g2, ts2) = started(draughts, Clock(Clock.Config(300, 0)))
    assertEquals(
      playOne(g1, ts1, "3228", lag).clock.map(_.remainingTime(P1)),
      playOne(g2, ts2, "3228", MoveMetrics()).clock.map(_.remainingTime(P1))
    )
  }

  // A draughts action only keeps the turn while ghosts remain, and the ghost rule comes first, so
  // this pins the start rule on its own.
  test("on the second turn draughts starts the clock even when the turn stays; others wait for it") {
    def startsWhenTheTurnStays(variant: Variant, firstTurn: String) = {
      val (afterFirstTurn, action) = act(newGame(variant, None).stratGame, firstTurn)
      val clock                    = Clock(Clock.Config(300, 0)).withTimestamper(timestamper)
      Game.clockAfter(clock, afterFirstTurn, action, afterFirstTurn, MoveMetrics()).isRunning
    }
    assert(startsWhenTheTurnStays(draughts, "3228"))
    assert(!startsWhenTheTurnStays(chess, "e2e4"))
  }

  test("a mangala Lift keeps the clock with the player, and the Move after it hands it over") {
    val (g, ts)   = started(mangala, Clock(Clock.Config(5 * 60 * 1000, 0)))
    val afterLift = playOne(g, ts, "^d1", MoveMetrics())
    assertEquals(afterLift.clock.map(_.player), Some(P1))
    assertEquals(playOne(afterLift, ts, "c1f1", MoveMetrics()).clock.map(_.player), Some(P2))
  }

  test("entropy restarts both clocks for the new round's Chaos when the roles swap") {
    val clock                 = Clock(Clock.Config(600, 0))
    val ts                    = timestamper
    val start                 = newGame(entropy, Some(clock.withTimestamper(ts)))
    def forced(g: Game): Game =
      g.situation.flaggedAction.fold(g) { a =>
        ts.advance(Centis(20))
        g.update(g.stratGame.apply(a), a).game
      }
    def round(g: Game) = g.board match {
      case Board.Entropy(b) => b.round
      case _                => 0
    }
    val swapped = Iterator.iterate(start)(forced).take(400).find(round(_) == 2).get
    assertEquals(swapped.clock.map(_.player), Some(P2))
    assertEquals(swapped.clock.map(_.remainingTime(P1)), Some(clock.remainingTime(P1)))
    assert(swapped.clock.exists(_.remainingTime(P2) >= Centis(59000)))
  }
}
