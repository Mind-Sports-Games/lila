package lila.challenge

import reactivemongo.api.bson.*
import strategygames.{ ByoyomiClock, Clock }

import Challenge.TimeControl

// A challenge stores its time control in its own shape, not the shared clock config one. The
// documents were written by the code as it stood before the clocks left strategygames, and must
// never be edited.
class TimeControlStorageTest extends munit.FunSuite {

  private val handler = BSONHandlers.TimeControlBSONHandler

  private val written = List[(TimeControl, BSONDocument)](
    TimeControl.Clock(Clock.Config(300, 2)) -> BSONDocument("l" -> 300, "i" -> 2),
    TimeControl
      .Clock(Clock.BronsteinConfig(300, 3)) -> BSONDocument("t" -> "bronstein", "l" -> 300, "d" -> 3),
    TimeControl
      .Clock(Clock.SimpleDelayConfig(180, 5)) -> BSONDocument("t" -> "usdelay", "l" -> 180, "d" -> 5),
    TimeControl
      .Clock(ByoyomiClock.Config(600, 5, 30, 3)) -> BSONDocument("l" -> 600, "i" -> 5, "b" -> 30, "p" -> 3),
    TimeControl
      .Clock(ByoyomiClock.Config(600, 0, 30, 0)) -> BSONDocument("l" -> 600, "i" -> 0, "b" -> 30, "p" -> 0),
    TimeControl.Correspondence(3)                -> BSONDocument("d" -> 3),
    TimeControl.Unlimited                        -> BSONDocument()
  )

  test("write every kind of time control") {
    written.foreach { case (tc, doc) =>
      val out = handler.writeTry(tc).get
      assertEquals(out, doc, tc.toString)
      assertEquals(BSONDocument.pretty(out), BSONDocument.pretty(doc), tc.toString)
    }
  }

  test("read every kind of time control back") {
    written.foreach { case (tc, doc) =>
      assertEquals(handler.readTry(doc).get.toString, tc.toString)
    }
  }
}
