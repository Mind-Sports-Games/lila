package lila.game

import org.joda.time.DateTime
import reactivemongo.api.bson.*
import scala.concurrent.duration.*

import lila.db.dsl.*
import lila.memo.CacheApi.*
import lila.user.{ User, UserRepo }

// one document per variant: its latest rated games between two people, newest first
final class LibraryRecentGames(
    coll: Coll,
    gameRepo: GameRepo,
    userRepo: UserRepo,
    cacheApi: lila.memo.CacheApi
)(implicit ec: scala.concurrent.ExecutionContext) {

  import LibraryRecentGames.*
  implicit private val entryHandler: BSONDocumentHandler[Entry] = Macros.handler[Entry]

  private val shown    = 5
  private val minShown = 3
  private val kept     = 20 // spares for players marked after their game

  private def since = DateTime.now.minusDays(365)

  private val cache = cacheApi[String, List[Game]](128, "game.library.recentGames") {
    _.expireAfterWrite(10.minutes)
      .buildAsyncFuture { key =>
        coll.primitiveOne[List[Entry]]($id(key), "g").flatMap { entries =>
          val all = ~entries
          userRepo.filterNotLameOrTrollNoBot(all.flatMap(_.u).distinct).flatMap { ok =>
            gameRepo.gamesFromPrimary(all.filter(_.u.forall(ok)).map(_.g)).dmap { games =>
              val recent = games.filter(_.updatedAt.isAfter(since)).take(shown)
              if (recent.sizeIs >= minShown) recent else Nil
            }
          }
        }
      }
  }

  def apply(variantKey: String): Fu[List[Game]] = cache.get(variantKey)

  // as long as Game.boosted asks of a rated game, and both ratings moved
  private def countedGame(game: Game) =
    game.finished && game.rated && game.playedTurns >= 10 && game.players.forall(_.ratingDiff.isDefined)

  private def countedPlayers(p1: User, p2: User) =
    p1.id != p2.id && List(p1, p2).forall(u => !u.isBot && !u.lameOrTroll)

  def record(game: Game, p1: User, p2: User): Funit =
    (countedGame(game) && countedPlayers(p1, p2)) so
      push(game.variant.key, List(Entry(game.id, List(p1.id, p2.id))), newest = true)

  // games that finished before recording began, placed after the recorded ones
  def backfill: Fu[String] =
    userRepo.botIds.flatMap { bots =>
      gameRepo
        .sortedCursor(
          Query.finished ++ Query.rated ++ Query.turnsGt(9) ++ Query.createdSince(since),
          Query.sortCreated,
          batchSize = 1000
        )
        .fold(Map.empty[String, Vector[Entry]]) { (found, game) =>
          val list = found.getOrElse(game.variant.key, Vector.empty)
          val ids  = game.userIds
          if (list.sizeIs >= kept * 2 || !countedGame(game) || ids.distinct.sizeIs != 2 || ids.exists(bots))
            found
          else found.updated(game.variant.key, list :+ Entry(game.id, ids))
        }
        .flatMap { found =>
          userRepo.byIds(found.values.flatten.flatMap(_.u).toSet).flatMap { users =>
            val byId  = users.map(u => u.id -> u).toMap
            val lists = found.view
              .mapValues(_.filter { e =>
                e.u.flatMap(byId.get) match {
                  case List(p1, p2) => countedPlayers(p1, p2)
                  case _            => false
                }
              }.take(kept).toList)
              .toMap
            lila.common.LilaFuture
              .applySequentially(lists.toList) { case (key, entries) =>
                coll.primitiveOne[List[Entry]]($id(key), "g").flatMap { recorded =>
                  val known = (~recorded).map(_.g).toSet
                  entries.filterNot(e => known(e.g)) match {
                    case Nil   => funit
                    case older => push(key, older, newest = false)
                  }
                }
              }
              .inject(
                s"${lists.values.map(_.size).sum} games found for ${lists.count(_._2.nonEmpty)} variants"
              )
          }
        }
    }

  private def push(key: String, entries: List[Entry], newest: Boolean): Funit =
    coll.update
      .one(
        $id(key),
        $push(
          "g" -> ($doc("$each" -> entries, "$slice" -> kept) ++
            (if (newest) $doc("$position" -> 0) else $empty))
        ),
        upsert = true
      )
      .void
      .andDo(cache.invalidate(key))
}

object LibraryRecentGames {
  case class Entry(g: Game.ID, u: List[User.ID])
}
