package lila.game

import strategygames.variant.Variant
import strategygames.{ P1, Status }
import lila.clock.{ ByoyomiClock, Clock, ClockBase }

// Pins every clock field lila stores in a game document, on insert and in the per-action diff.
// The goldens were produced by the code as it stood before the clocks left strategygames, and
// must never be edited.
class ClockPersistenceTest extends munit.FunSuite with ClockGolden {

  import ClockStories.*

  private def story(name: String, game: Game, ts: StepTimestamper, moves: List[(String, Int)])(implicit
      loc: munit.Location
  ): Game = {
    golden(s"$name.0", BsonGolden.renderTop(doc(game), wall))
    val steps = play(game, ts, moves)
    steps.zipWithIndex.foreach { case (s, i) =>
      golden(s"$name.${i + 1}.diff", s"after ${s.uci}\n${BsonGolden.renderDiff(s.diff, wall)}")
    }
    val last = steps.lastOption.fold(game)(_.after)
    golden(s"$name.end", BsonGolden.renderTop(doc(last), wall))
    last
  }

  private def clocked(variant: Variant, clock: ClockBase) = {
    val ts = timestamper
    (newGame(variant, Some(clock.withTimestamper(ts))), ts)
  }

  private val chess      = Variant.Chess(strategygames.chess.variant.Standard)
  private val draughts   = Variant.Draughts(strategygames.draughts.variant.Standard)
  private val go9        = Variant.Go(strategygames.go.variant.Go9x9)
  private val backgammon = Variant.Backgammon(strategygames.backgammon.variant.Backgammon)
  private val entropy    = Variant.Entropy(strategygames.entropy.variant.Entropy)
  private val gomoku     = Variant.FiveInARow(strategygames.fiveinarow.variant.Gomoku)

  private val chessOpening =
    List("e2e4" -> 150, "e7e5" -> 220, "g1f3" -> 310, "b8c6" -> 480, "f1c4" -> 905, "g8f6" -> 1240)

  test("no clock") {
    golden("none.0", BsonGolden.renderTop(doc(newGame(chess, None)), wall))
  }

  test("fischer 3+2, unstarted, started and running") {
    val (g, ts) = clocked(chess, Clock(Clock.Config(180, 2)))
    story("fischer-3+2", g, ts, chessOpening)
  }

  test("fischer ¼+0 and 0+3, unusual limits") {
    val (g1, ts1) = clocked(chess, Clock(Clock.Config(15, 0)))
    story("fischer-15s+0", g1, ts1, chessOpening.take(4))
    val (g2, ts2) = clocked(chess, Clock(Clock.Config(0, 3)))
    story("fischer-0+3", g2, ts2, chessOpening.take(4))
  }

  test("fischer berserk, then stopped by a resignation") {
    val (g, ts)   = clocked(chess, Clock(Clock.Config(60, 0)))
    val berserked = g.goBerserk(P1).get.game
    golden("berserk-1+0.berserked", BsonGolden.renderTop(doc(berserked), wall))
    val played = story("berserk-1+0", berserked, ts, chessOpening.take(4))
    ts.advance(lila.clock.Centis(377))
    val resigned = played.finish(Status.Resign, Some(P1)).game
    golden("berserk-1+0.resigned", BsonGolden.renderTop(doc(resigned), wall))
    golden("berserk-1+0.resigned.diff", BsonGolden.renderDiff(GameDiff(played, resigned), wall))
  }

  test("bronstein 5 d+3 and 0 d+5") {
    val (g1, ts1) = clocked(chess, Clock(Clock.BronsteinConfig(300, 3)))
    story("bronstein-5d+3", g1, ts1, chessOpening)
    val (g2, ts2) = clocked(chess, Clock(Clock.BronsteinConfig(0, 5)))
    story("bronstein-0d+5", g2, ts2, chessOpening.take(4))
  }

  test("us delay 5 d/3 and 0 d/5, then flagged") {
    val (g1, ts1) = clocked(chess, Clock(Clock.SimpleDelayConfig(300, 3)))
    val played    = story("usdelay-5d3", g1, ts1, chessOpening)
    ts1.advance(lila.clock.Centis(40000))
    val flagged = played.finish(Status.Outoftime, Some(P1)).game
    golden("usdelay-5d3.flagged", BsonGolden.renderTop(doc(flagged), wall))
    val (g2, ts2) = clocked(chess, Clock(Clock.SimpleDelayConfig(0, 5)))
    story("usdelay-0d5", g2, ts2, chessOpening.take(4))
  }

  test("byoyomi 10|5(3x) into the periods, mid-period, and flagged") {
    val (g, ts) = clocked(go9, ByoyomiClock(ByoyomiClock.Config(10, 0, 5, 3)))
    val played  = story(
      "byoyomi-10_5x3",
      g,
      ts,
      List(
        "s@e5" -> 200,
        "s@d5" -> 300,
        "s@e4" -> 700,
        "s@d4" -> 250,
        "s@e3" -> 640,
        "s@d3" -> 1200,
        "s@e6" -> 980
      )
    )
    ts.advance(lila.clock.Centis(260))
    golden("byoyomi-10_5x3.midperiod", BsonGolden.renderTop(doc(played), wall))
    ts.advance(lila.clock.Centis(3000))
    val flagged = played.finish(Status.Outoftime, Some(P1)).game
    golden("byoyomi-10_5x3.flagged", BsonGolden.renderTop(doc(flagged), wall))
  }

  test("byoyomi with increment, and a go clock paused for dead stones") {
    val (g, ts) = clocked(go9, ByoyomiClock(ByoyomiClock.Config(60, 2, 10, 2)))
    story(
      "byoyomi-1+2_10x2",
      g,
      ts,
      List("s@e5" -> 120, "s@d5" -> 330, "s@e4" -> 410, "pass" -> 90, "pass" -> 150)
    )
  }

  test("byoyomi 0|30, starting in the periods") {
    val (g, ts) = clocked(go9, ByoyomiClock(ByoyomiClock.Config(0, 0, 30, 1)))
    story("byoyomi-0_30", g, ts, List("s@e5" -> 400, "s@d5" -> 500, "s@e4" -> 2900, "s@d4" -> 3100))
  }

  test("draughts, fischer") {
    val (g, ts) = clocked(draughts, Clock(Clock.Config(120, 1)))
    story("draughts-2+1", g, ts, List("3228" -> 200, "1923" -> 300, "2819" -> 150, "1423" -> 410))
  }

  test("backgammon, fischer, multi-action turns with an undo") {
    val (g, ts) = clocked(backgammon, Clock(Clock.Config(120, 5)))
    story(
      "backgammon-2+5",
      g,
      ts,
      List(
        "3/1"     -> 120,
        "g1j1"    -> 200,
        "e1f1"    -> 300,
        "endturn" -> 40,
        "6/5"     -> 100
      )
    )
    val (g2, ts2) = clocked(backgammon, Clock(Clock.Config(120, 5)))
    story("backgammon-undo", g2, ts2, List("3/1" -> 120, "g1j1" -> 200, "undo" -> 50))
  }

  test("five in a row, fischer") {
    val (g, ts) = clocked(gomoku, Clock(Clock.Config(300, 0)))
    story("gomoku-5+0", g, ts, List("B@j10" -> 100, "W@j11" -> 200, "B@k10" -> 300, "W@k11" -> 400))
  }

  // Each logic's first legal action, six times over, so every logic's clock step is pinned.
  private def firstActions(variant: Variant): List[(String, Int)] =
    Iterator
      .iterate(newGame(variant, None).stratGame) { sg =>
        act(sg, sg.situation.actions.head.toUci.uci)._1
      }
      .take(6)
      .map(_.situation.actions.head.toUci.uci)
      .toList
      .zip(chessOpening.map(_._2))

  List(
    "shogi"        -> Variant.FairySF(strategygames.fairysf.variant.Shogi),
    "amazons"      -> Variant.FairySF(strategygames.fairysf.variant.Amazons),
    "monster"      -> Variant.Chess(strategygames.chess.variant.Monster),
    "oware"        -> Variant.Samurai(strategygames.samurai.variant.Oware),
    "togyzkumalak" -> Variant.Togyzkumalak(strategygames.togyzkumalak.variant.Togyzkumalak),
    "abalone"      -> Variant.Abalone(strategygames.abalone.variant.Abalone),
    "dameo"        -> Variant.Dameo(strategygames.dameo.variant.Dameo),
    "yonkoma"      -> Variant.Yonkoma(strategygames.yonkoma.variant.Yonkoma10x10)
  ).foreach { case (name, variant) =>
    test(s"$name, fischer") {
      val (g, ts) = clocked(variant, Clock(Clock.Config(180, 2)))
      story(s"$name-3+2", g, ts, firstActions(variant))
    }
  }

  test("entropy, fischer, through the round swap and its clock reset") {
    val (g, ts) = clocked(entropy, Clock(Clock.Config(60, 0)))
    golden("entropy-1+0.0", BsonGolden.renderTop(doc(g), wall))
    def next(game: Game): Option[(String, Game)] = {
      val s   = game.stratGame.situation
      val uci = s.flaggedAction.map {
        case _: strategygames.DrawCounter =>
          List("w", "k", "y", "g", "r", "b", "p")
            .map(c => s"draw-$c")
            .find(d => scala.util.Try(act(game.stratGame, d)).isSuccess)
            .get
        case a => a.toUci.uci
      }
      uci.filterNot(_ => game.finished).map { u =>
        ts.advance(lila.clock.Centis(30))
        val (sg, action) = act(game.stratGame, u)
        u -> game.update(sg, action).game
      }
    }
    val games = Iterator
      .iterate(Option("start" -> g))(_.flatMap { case (_, game) => next(game) })
      .takeWhile(_.isDefined)
      .flatten
      .toList
    def round(game: Game) = game.board match {
      case strategygames.Board.Entropy(b) => b.round
      case _                              => 0
    }
    val swap = games.indexWhere { case (_, game) => round(game) == 2 }
    assert(swap > 0)
    val (_, before)  = games(swap - 1)
    val (uci, after) = games(swap)
    golden("entropy-1+0.beforeswap", BsonGolden.renderTop(doc(before), wall))
    golden("entropy-1+0.swap.diff", s"after $uci\n${BsonGolden.renderDiff(GameDiff(before, after), wall)}")
    golden("entropy-1+0.swap", BsonGolden.renderTop(doc(after), wall))
    val (uci2, next2) = games(swap + 1)
    golden(
      "entropy-1+0.afterswap.diff",
      s"after $uci2\n${BsonGolden.renderDiff(GameDiff(after, next2), wall)}"
    )
  }

  test("every config type writes its clock type") {
    val ts    = timestamper
    val kinds = List[ClockBase](
      Clock(Clock.Config(300, 3)),
      Clock(Clock.BronsteinConfig(300, 3)),
      Clock(Clock.SimpleDelayConfig(300, 3)),
      ByoyomiClock(ByoyomiClock.Config(300, 3, 30, 5))
    )
    golden(
      "kinds",
      kinds
        .map { c =>
          val d    = doc(newGame(chess, Some(c.withTimestamper(ts))))
          val kept = d.elements.collect {
            case e if Set("c", "ct", "cw", "cb", "pp0", "pp1")(e.name) => e.name -> e.value
          }
          s"${c.config}: ${BsonGolden.render(reactivemongo.api.bson.BSONDocument(kept))}"
        }
        .mkString("\n")
    )
  }
}
