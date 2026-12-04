package lila.game

import reactivemongo.api.bson.*

import strategygames.{ Game as StratGame, GameLogic, Mode, MoveMetrics, Player as PlayerIndex }
import strategygames.format.{ FEN, Uci }
import strategygames.togyzkumalak.variant.Mangala
import strategygames.variant.Variant

// Mangala is the only game in the togyzkumalak logic whose turns can have several actions, so it's the
// only one that can be saved part way through a turn.
class MangalaStorageTest extends munit.FunSuite {

  private val variant = Variant.Togyzkumalak(Mangala)
  private val start   =
    StratGame(GameLogic.Togyzkumalak(), Some(variant), Some(FEN.Togyzkumalak(Mangala.initialFen)))

  private def play(stratGame: StratGame, uci: String): StratGame =
    Uci(variant.gameLogic, variant.gameFamily, uci)
      .flatMap(stratGame.applyUci(_, MoveMetrics()).toOption)
      .fold(sys.error(s"$uci refused"))(_._1)

  // P1 lifts then moves, then P2 lifts twice and moves, then P1 lifts
  private val stratGames =
    List("^d1", "f1d2", "^c2", "^d2", "f2b2", "^f1").scanLeft(start)(play)

  private val game = Game
    .make(
      stratGame = start,
      p1Player = Player.make(PlayerIndex.P1),
      p2Player = Player.make(PlayerIndex.P2),
      mode = Mode.Casual,
      source = Source.Friend,
      pgnImport = None
    )
    .sloppy
    .start

  private val games = stratGames.map(g => game.copy(stratGame = g))

  private def state(g: Game) =
    (
      g.situation.player,
      g.board.pieces,
      g.history.score,
      g.stratGame.actionStrs,
      g.stratGame.plies,
      g.stratGame.turnCount,
      g.history.currentTurn.map(_.uci),
      g.history.lastTurn.map(_.uci)
    )

  private def read(doc: BSONDocument): Game = BSONHandlers.gameBSONHandler.readTry(doc).get

  private def write(g: Game): BSONDocument = BSONHandlers.gameBSONHandler.writeTry(g).get

  test("a game reads back as it was after every action, mid-turn included") {
    games.foreach { g => assertEquals(state(read(write(g))), state(g)) }
  }

  test("saving only what each action changed gives the same game") {
    games.zip(games.tail).foldLeft(write(games.head)) { case (doc, (before, after)) =>
      val (sets, unsets) = GameDiff(before, after)
      val saved          = BSONDocument(doc.toMap -- unsets.map(_._1) ++ sets)
      assertEquals(state(read(saved)), state(after))
      saved
    }
  }
}
