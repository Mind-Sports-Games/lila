package lila.user

import org.joda.time.DateTime
import reactivemongo.api.bson.*

import lila.db.dsl.*
import lila.memo.CacheApi.*

// one row per player and game, dated from the first star; unstarring only switches it off
final class FavVariantLatest(coll: Coll, cacheApi: lila.memo.CacheApi)(implicit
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
          .one[Entry]
      }
  }

  def get(variantKey: String): Fu[Option[Entry]] = cache.get(variantKey)

  private def makeId(userId: User.ID, key: String) = s"$userId@$key"

  def starred(user: User, keys: List[String], on: Boolean): Funit =
    if (on && user.lameOrTroll) funit
    else {
      if (on)
        lila.common.LilaFuture.applySequentially(keys) { key =>
          coll.update
            .one(
              $id(makeId(user.id, key)),
              $set("on" -> true) ++ $setOnInsert("v" -> key, "u" -> user.id, "at" -> DateTime.now),
              upsert = true
            )
            .void
        }
      else coll.update.one($inIds(keys.map(makeId(user.id, _))), $set("on" -> false), multi = true).void
    }.andDo(keys foreach cache.invalidate)
}

object FavVariantLatest {
  case class Entry(u: User.ID, at: DateTime)
}
