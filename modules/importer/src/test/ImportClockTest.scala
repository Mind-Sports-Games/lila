package lila.importer

import strategygames.{ P1, P2, Status }

import lila.clock.Clock
import gamefacts.Speed
import lila.game.{ BSONHandlers, Game }

// A PGN import takes its clock from the TimeControl tag and plays it through the imported moves: it
// starts after the second turn and gains the increment on each later move.
class ImportClockTest extends munit.FunSuite {

  private val moves = "1. e4 e5 2. Nf3 Nc6"

  private def imported(tags: String): Game =
    ImportData(s"$tags\n\n$moves *", None)
      .preprocess(None)
      .fold(e => fail(s"import refused: $e"), _.game.sloppy)

  private def stored(g: Game) = BSONHandlers.gameBSONHandler.writeTry(g).get

  // The time each side has banked, as stored. A running clock's remainingTime also takes off the
  // wall time since its last switch, which depends on how fast the test runs.
  private def secondsLeft(g: Game) =
    g.clock.map(c => (c.clockPlayer(P1).remaining.roundSeconds, c.clockPlayer(P2).remaining.roundSeconds))

  test("an unfinished import with a TimeControl tag has that clock, run through its moves") {
    val g = imported("[Event \"x\"]\n[TimeControl \"600+2\"]")
    assertEquals(g.status, Status.Started)
    assertEquals(g.clock.map(_.config), Some(Clock.Config(600, 2)))
    assertEquals(g.clock.map(_.isRunning), Some(true))
    assertEquals(secondsLeft(g), Some((602, 602)))
    assertEquals(g.speed, Speed.Rapid)
    assert(stored(g).contains(Game.BSONFields.clock))
  }

  test("a finished import with a TimeControl tag has that clock, stopped") {
    val g = imported("[Event \"x\"]\n[Result \"1-0\"]\n[TimeControl \"600+2\"]")
    assertEquals(g.status, Status.Resign)
    assertEquals(g.clock.map(_.config), Some(Clock.Config(600, 2)))
    assertEquals(g.clock.map(_.isRunning), Some(false))
    assertEquals(secondsLeft(g), Some((602, 602)))
    assert(stored(g).contains(Game.BSONFields.clock))
  }

  test("an import without a TimeControl tag has no clock") {
    val g = imported("[Event \"x\"]")
    assertEquals(g.clock, None)
    assertEquals(g.speed, Speed.Correspondence)
    assert(!stored(g).contains(Game.BSONFields.clock))
  }
}
