package lila.user

import org.joda.time.DateTime
import reactivemongo.api.bson.*

import lila.db.dsl.*
import lila.memo.CacheApi.*

// one row per player and game, dated from the first star; unstarring only switches it off
final class FavVariantLatest(coll: Coll, cacheApi: lila.memo.CacheApi, userRepo: UserRepo)(implicit
    ec: scala.concurrent.ExecutionContext
) {

  import FavVariantLatest.*
  implicit private val entryHandler: BSONDocumentHandler[Entry] = Macros.handler[Entry]

  private val cache = cacheApi[String, Option[Entry]](128, "user.favVariantLatest") {
    _.expireAfterWrite(1.hour)
      .buildAsyncFuture { key =>
        coll
          .find($doc("v" -> key, "on" -> true), $doc("_id" -> false, "u" -> true, "at" -> true).some)
          .sort($sort.desc("at"))
          .cursor[Entry]()
          .list(10)
          .flatMap { entries =>
            userRepo.filterNotLameOrTrollNoBot(entries.map(_.u)).dmap(shown => entries.find(e => shown(e.u)))
          }
      }
  }

  def get(variantKey: String): Fu[Option[Entry]] = cache.get(variantKey)

  private def makeId(userId: User.ID, key: String) = s"$userId@$key"

  def starred(userId: User.ID, keys: List[String], on: Boolean): Funit = {
    if (on)
      lila.common.LilaFuture.applySequentially(keys) { key =>
        coll.update
          .one(
            $id(makeId(userId, key)),
            $set("on" -> true) ++ $setOnInsert("v" -> key, "u" -> userId, "at" -> DateTime.now),
            upsert = true
          )
          .void
      }
    else coll.update.one($inIds(keys.map(makeId(userId, _))), $set("on" -> false), multi = true).void
  }.andDo(keys foreach cache.invalidate)
}

object FavVariantLatest {
  case class Entry(u: User.ID, at: DateTime)
}
