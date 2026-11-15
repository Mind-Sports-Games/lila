package lila.game

import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{ Files, Paths }

// Goldens live in resources/clock-golden. A missing one is written to $CLOCK_GOLDEN_NEW when that is
// set, and fails the test otherwise; an existing one is never rewritten.
trait ClockGolden { self: munit.FunSuite =>

  def resource(name: String): Option[String] =
    Option(getClass.getResourceAsStream(s"/clock-golden/$name.txt"))
      .map(s => new String(s.readAllBytes, UTF_8).stripSuffix("\n"))

  def golden(name: String, actual: String)(implicit loc: munit.Location): Unit =
    resource(name) match {
      case Some(expected) => assertEquals(actual, expected, name)
      case None           =>
        sys.env.get("CLOCK_GOLDEN_NEW").fold(fail(s"missing golden $name")) { dir =>
          Files.write(Paths.get(dir, s"$name.txt"), (actual + "\n").getBytes(UTF_8))
          ()
        }
    }
}
