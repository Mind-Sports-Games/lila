package lila.clock

import org.specs2.matcher.ValidatedMatchers
import org.specs2.mutable.Specification

// strategygames' clock tests extend its chess and shogi test helpers. Of those, only the specs2 base
// comes with the tests: the board and game helpers build strategygames games, which have no clock.
trait ChessTest extends Specification with ValidatedMatchers
trait ShogiTest extends Specification with ValidatedMatchers
