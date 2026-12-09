package lila.clock

import strategygames.format.pgn.{ Tag, Tags }

class TimeControlTagTest extends munit.FunSuite {

  private def tags(timeControl: String) = Tags(List(Tag(_.TimeControl, timeControl)))

  test("a TimeControl tag in seconds and increment gives a fischer clock") {
    assertEquals(TimeControlTag.config(tags("600+2")), Some(Clock.Config(600, 2)))
    assertEquals(TimeControlTag.clock(tags("600+2")).map(_.config), Some(Clock.Config(600, 2)))
    assertEquals(TimeControlTag.clock(tags("600+2")).map(_.isRunning), Some(false))
  }

  test("no tag, or one that is not seconds and increment, gives no clock") {
    assertEquals(TimeControlTag.clock(Tags.empty), None)
    assertEquals(TimeControlTag.clock(tags("-")), None)
    assertEquals(TimeControlTag.clock(tags("10 d+2")), None)
  }

  test("the tag is written as the config's display form, or - without a clock") {
    assertEquals(TimeControlTag.pgnTag(Some(Clock.Config(600, 2))).toString, """[TimeControl "10+2"]""")
    assertEquals(TimeControlTag.pgnTag(None).toString, """[TimeControl "-"]""")
    assertEquals(TimeControlTag.sgfTag(Some(Clock.BronsteinConfig(300, 3))).toString, "TM[5 d+3]")
    assertEquals(TimeControlTag.sgfTag(None).toString, "TM[-]")
  }
}
