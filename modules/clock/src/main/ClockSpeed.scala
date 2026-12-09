package lila.clock

object ClockSpeed {

  def apply(clock: ClockConfig): Speed = Speed.byTime(clock.estimateTotalSeconds)

  def apply(clock: Option[ClockConfig]): Speed =
    Speed.byTime(clock.fold(Int.MaxValue)(_.estimateTotalSeconds))
}
