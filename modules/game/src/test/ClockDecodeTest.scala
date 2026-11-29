package lila.game

import strategygames.{ P1, P2 }
import lila.clock.ByoyomiClock

// Reads stored game documents back: the clock they decode to, and that writing it again gives the
// same document. The fixtures are the goldens of ClockPersistenceTest with the wall-clock dates fixed.
class ClockDecodeTest extends munit.FunSuite with ClockGolden {

  private val fixedWall = s"date(${ClockStories.createdAt.getMillis})"

  private def summary(g: Game): String = {
    val clock = g.clock.fold("no clock") { c =>
      val players = List(P1, P2).map { p =>
        val periods = c match {
          case b: ByoyomiClock => s" periods ${b.spentPeriodsOf(p)}"
          case _               => ""
        }
        s"$p remaining ${c.clockPlayer(p).remaining.centis} berserk ${c.berserked(p)}$periods"
      }
      (s"${c.config} ${c.getClass.getSimpleName} to move ${c.player} running ${c.isRunning}" :: players)
        .mkString("\n")
    }
    s"status ${g.status}\n$clock\nhistory ${g.clockHistory}"
  }

  private val fixtures = List(
    "none.0",
    "fischer-3+2.0",
    "fischer-3+2.end",
    "fischer-15s+0.end",
    "fischer-0+3.end",
    "berserk-1+0.berserked",
    "berserk-1+0.resigned",
    "bronstein-5d+3.end",
    "bronstein-0d+5.end",
    "usdelay-5d3.end",
    "usdelay-5d3.flagged",
    "usdelay-0d5.end",
    "byoyomi-10_5x3.midperiod",
    "byoyomi-10_5x3.flagged",
    "byoyomi-1+2_10x2.end",
    "byoyomi-0_30.end",
    "draughts-2+1.end",
    "backgammon-2+5.end",
    "backgammon-undo.end",
    "gomoku-5+0.end",
    "entropy-1+0.beforeswap",
    "entropy-1+0.swap"
  )

  // Documents that already failed to round trip before the clocks moved: the clock history
  // encoding is lossy, a flagged us-delay clock re-reads its elapsed time differently, and a go
  // document drops its pocket. What they re-encode to is pinned instead.
  private val lossy = Set(
    "usdelay-5d3.flagged",
    "byoyomi-10_5x3.midperiod",
    "byoyomi-10_5x3.flagged",
    "byoyomi-1+2_10x2.end",
    "byoyomi-0_30.end"
  )

  fixtures.foreach { name =>
    test(s"decode and re-encode $name") {
      val text = resource(name).getOrElse(fail(s"missing fixture $name")).replace("<wall>", fixedWall)
      val game = BSONHandlers.gameBSONHandler.readTry(BsonGolden.parseTop(text)).get
      golden(s"decoded.$name", summary(game))
      val again = BsonGolden.renderTop(ClockStories.doc(game))
      if lossy(name) then golden(s"reencoded.$name", again)
      else assertEquals(again, text)
    }
  }

  test("a berserk flag set on the player re-reads the clock as berserked") {
    val text = resource("berserk-1+0.end").get.replace("<wall>", fixedWall) + "\np0: {be: bool(true)}"
    val game = BSONHandlers.gameBSONHandler.readTry(BsonGolden.parseTop(text)).get
    golden("decoded.berserk-1+0.end.be", summary(game))
  }
}
