package lila.study

import strategygames.variant.Variant

// A study chapter's root clock is the limit parsed from the imported PGN's TimeControl tag.
class RootClockTest extends munit.FunSuite {

  implicit private val variant: Variant = Variant.Chess(strategygames.chess.variant.Standard)

  private def rootClock(timeControl: String) =
    PgnImport(s"""[TimeControl "$timeControl"]\n\n1. e4 e5 *""", Nil).toOption
      .flatMap(_.root.clock)
      .map(_.centis)

  test("root clock from the TimeControl tag") {
    assertEquals(rootClock("600+2"), Some(60000))
    assertEquals(rootClock("15+0"), Some(1500))
    assertEquals(rootClock("0+3"), Some(0))
    assertEquals(rootClock("-"), None)
    assertEquals(rootClock("5 d+3"), None)
    assertEquals(rootClock("600"), None)
  }
}
