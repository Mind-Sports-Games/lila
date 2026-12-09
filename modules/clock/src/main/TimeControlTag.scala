package lila.clock

import strategygames.format.{ pgn, sgf }

// The clock in a PGN TimeControl tag (SGF TM). It is read as seconds and increment, "600+2",
// and written as the config's display form, "10+2", or "-" when there is no clock.
object TimeControlTag {

  def config(tags: pgn.Tags): Option[Clock.Config] = tags(_.TimeControl).flatMap(Clock.readPgnConfig)

  def clock(tags: pgn.Tags): Option[ClockBase] = config(tags).map(Clock.apply)

  def pgnTag(config: Option[ClockConfig]): pgn.Tag = pgn.Tag(_.TimeControl, value(config))

  def sgfTag(config: Option[ClockConfig]): sgf.Tag = sgf.Tag(_.TM, value(config))

  private def value(config: Option[ClockConfig]): String = config.fold("-")(_.toString)
}
