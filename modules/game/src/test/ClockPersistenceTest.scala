package lila.game

import strategygames.variant.Variant
import lila.clock.{ ByoyomiClock, Clock, ClockBase }

// Pins the clock lila stores through go's pause for dead stones and a backgammon undo, on insert and
// in the per-action diff. The goldens were produced by the code as it stood before the clocks left
// strategygames, and must never be edited.
class ClockPersistenceTest extends munit.FunSuite with ClockGolden {

  import ClockStories.*

  private def story(name: String, game: Game, ts: StepTimestamper, moves: List[(String, Int)])(implicit
      loc: munit.Location
  ): Game = {
    golden(s"$name.0", BsonGolden.renderTop(doc(game), wall))
    val steps = play(game, ts, moves)
    steps.zipWithIndex.foreach { case (s, i) =>
      golden(s"$name.${i + 1}.diff", s"after ${s.uci}\n${BsonGolden.renderDiff(s.diff, wall)}")
    }
    val last = steps.lastOption.fold(game)(_.after)
    golden(s"$name.end", BsonGolden.renderTop(doc(last), wall))
    last
  }

  private def clocked(variant: Variant, clock: ClockBase) = {
    val ts = timestamper
    (newGame(variant, Some(clock.withTimestamper(ts))), ts)
  }

  private val go9        = Variant.Go(strategygames.go.variant.Go9x9)
  private val backgammon = Variant.Backgammon(strategygames.backgammon.variant.Backgammon)

  test("byoyomi with increment, and a go clock paused for dead stones") {
    val (g, ts) = clocked(go9, ByoyomiClock(ByoyomiClock.Config(60, 2, 10, 2)))
    story(
      "byoyomi-1+2_10x2",
      g,
      ts,
      List("s@e5" -> 120, "s@d5" -> 330, "s@e4" -> 410, "pass" -> 90, "pass" -> 150)
    )
  }

  test("backgammon, fischer, multi-action turns with an undo") {
    val (g, ts) = clocked(backgammon, Clock(Clock.Config(120, 5)))
    story(
      "backgammon-2+5",
      g,
      ts,
      List(
        "3/1"     -> 120,
        "g1j1"    -> 200,
        "e1f1"    -> 300,
        "endturn" -> 40,
        "6/5"     -> 100
      )
    )
    val (g2, ts2) = clocked(backgammon, Clock(Clock.Config(120, 5)))
    story("backgammon-undo", g2, ts2, List("3/1" -> 120, "g1j1" -> 200, "undo" -> 50))
  }
}
