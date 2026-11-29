package lila.tournament

import org.joda.time.{ DateTime, DateTimeZone }
import reactivemongo.api.bson.*
import strategygames.variant.Variant
import strategygames.Mode
import lila.clock.{ ByoyomiClock, Clock, ClockConfig }

// The clock config every stored tournament, swiss, simul, bulk pairing and bot stream document
// carries, through the one shared handler. The documents were written by the code as it stood
// before the clocks left strategygames, and must never be edited.
class ClockConfigStorageTest extends munit.FunSuite {

  private val handler = BSONHandlers.tournamentClockBSONHandler

  private val written = List[(ClockConfig, BSONDocument)](
    Clock.Config(180, 2)               -> BSONDocument("t" -> "fischer", "limit" -> 180, "increment" -> 2),
    Clock.Config(15, 0)                -> BSONDocument("t" -> "fischer", "limit" -> 15, "increment" -> 0),
    Clock.BronsteinConfig(300, 3)      -> BSONDocument("t" -> "bronstein", "limit" -> 300, "delay" -> 3),
    Clock.SimpleDelayConfig(0, 5)      -> BSONDocument("t" -> "usdelay", "limit" -> 0, "delay" -> 5),
    ByoyomiClock.Config(600, 5, 30, 3) ->
      BSONDocument("t" -> "byoyomi", "limit" -> 600, "increment" -> 5, "byoyomi" -> 30, "periods" -> 3),
    ByoyomiClock.Config(600, 0, 30, 0) ->
      BSONDocument("t" -> "byoyomi", "limit" -> 600, "increment" -> 0, "byoyomi" -> 30, "periods" -> 1),
    ByoyomiClock.Config(300, 10, 0, 2) ->
      BSONDocument("t" -> "byoyomi", "limit" -> 300, "increment" -> 10, "byoyomi" -> 0, "periods" -> 0)
  )

  test("write every kind of clock config") {
    written.foreach { case (config, doc) =>
      val out = handler.writeTry(config).get
      assertEquals(out, doc: BSONValue, config.toString)
      assertEquals(BSONValue.pretty(out), BSONValue.pretty(doc), config.toString)
    }
  }

  test("read every kind of clock config, including a legacy one without a type") {
    assertEquals(
      handler.readTry(BSONDocument("limit" -> 300, "increment" -> 0)).get,
      Clock.Config(300, 0): ClockConfig
    )
    assertEquals(
      handler
        .readTry(
          BSONDocument("t" -> "byoyomi", "limit" -> 600, "increment" -> 0, "byoyomi" -> 30, "periods" -> 0)
        )
        .get,
      ByoyomiClock.Config(600, 0, 30, 0): ClockConfig
    )
    written.foreach { case (config, doc) =>
      val read = handler.readTry(doc).get
      assertEquals(read.toString, config.toString)
      assertEquals(read.getClass, config.getClass)
    }
  }

  test("swiss, simul, bulk pairing and bot streams store their clock through the same handler") {
    assert(lila.swiss.BsonHandlers.clockHandler eq lila.db.dsl.clockConfigHandler)
    assert(handler eq lila.db.dsl.clockConfigHandler)
  }

  test("a tournament document stores its clock under clock") {
    val tour = Tournament
      .make(
        by = Left("someone"),
        name = Some("Clocks"),
        clock = ByoyomiClock.Config(600, 0, 30, 3),
        minutes = 60,
        variant = Variant.Go(strategygames.go.variant.Go9x9),
        position = None,
        mode = Mode.Casual,
        handicapped = false,
        inputPlayerRatings = None,
        password = None,
        waitMinutes = 5,
        startDate = Some(new DateTime(2026, 1, 1, 0, 0, DateTimeZone.UTC)),
        berserkable = true,
        streakable = true,
        statusScoring = false,
        teamBattle = None,
        description = None,
        hasChat = true
      )
    val doc = BSONHandlers.tournamentHandler.writeTry(tour).get
    assertEquals(
      doc.get("clock"),
      Some(BSONDocument("t" -> "byoyomi", "limit" -> 600, "increment" -> 0, "byoyomi" -> 30, "periods" -> 3))
    )
    assertEquals(BSONHandlers.tournamentHandler.readTry(doc).get.clock.toString, "600.0.30.3")
  }
}
