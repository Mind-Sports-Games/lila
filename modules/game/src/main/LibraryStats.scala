package lila.game

import lila.user.{ User, UserRepo }
import lila.db.dsl._
import lila.memo.{ CacheApi }
import org.joda.time.DateTime
import reactivemongo.api.ReadPreference
import reactivemongo.api.bson.*
import strategygames.GameLogic
import strategygames.variant.Variant

final class LibraryStats(
    gameColl: Coll,
    userRepo: UserRepo,
    cacheApi: lila.memo.CacheApi,
    mongoCache: lila.memo.MongoCache.Api
)(implicit ec: scala.concurrent.ExecutionContext) {
  import Game.BSONFields => F
  import LibraryStats.*

  def gameClockRates: Fu[(Int, Int)] = gameClockRatesCache.get {}

  def mostActive(variantKey: String): Fu[List[ActivePlayer]] =
    mostActiveCache.get {}.dmap(~_.get(variantKey))
  // def botOrHumanGames: Fu[(Int, Int)] = botOrHumanGameCache.get {}

  def finishedGameClockStats: Fu[(Int, Int, Int)] =
    gameColl
      .aggregateList(
        maxDocs = 1,
        ReadPreference.secondaryPreferred
      ) { framework =>
        import framework.*
        Match(Query.finished ++ Query.notBotVsBotStream) -> List(
          Project(
            $doc(
              "clock"   -> $doc("$cond" -> $arr($doc("$ifNull" -> $arr(s"$$${F.clock}", false)), 1, 0)),
              "noClock" -> $doc("$cond" -> $arr($doc("$ifNull" -> $arr(s"$$${F.clock}", false)), 0, 1))
            )
          ),
          Group($doc())(
            "total"   -> SumAll,
            "clock"   -> SumField("clock"),
            "noClock" -> SumField("noClock")
          )
        )
      }
      .map { docs =>
        docs.headOption.flatMap { doc =>
          for {
            total   <- doc.getAsOpt[Int]("total")
            clock   <- doc.getAsOpt[Int]("clock")
            noClock <- doc.getAsOpt[Int]("noClock")
          } yield (total, clock, noClock)
        } getOrElse (0, 0, 0)
      }

  def finishedGameClockPercentages: Fu[(Int, Int)] =
    finishedGameClockStats.map { case (total, clock, _) =>
      val clockPct   = if (total > 0) (clock * 100) / total else 0
      val noClockPct = if (total > 0) 100 - clockPct else 0
      (clockPct, noClockPct)
    }

  private val gameClockRatesCache = cacheApi.unit[(Int, Int)] {
    _.refreshAfterWrite(1 day)
      .buildAsyncFuture { _ =>
        finishedGameClockPercentages
      }
  }

  // every finished game of the past 12 months, rated or not; the ca index bounds the scan
  private def computeMostActive(nb: Int): Fu[Map[String, List[ActivePlayer]]] =
    gameColl
      .aggregateList(
        maxDocs = Int.MaxValue,
        readPreference = ReadPreference.secondaryPreferred,
        allowDiskUse = true
      ) { framework =>
        import framework.*
        Match(
          $doc(F.createdAt.$gte(DateTime.now.minusYears(1))) ++ Query.finished ++ Query.notBotVsBotStream
        ) -> List(
          Project(
            $doc(
              F.id         -> false,
              F.playerUids -> true,
              "l"          -> $doc("$ifNull" -> $arr(s"$$${F.lib}", 0)),
              "v"          -> $doc("$ifNull" -> $arr(s"$$${F.variant}", 1))
            )
          ),
          UnwindField(F.playerUids),
          Match($doc(F.playerUids.$ne(""))),
          Group($doc("l" -> "$l", "v" -> "$v", "u" -> s"$$${F.playerUids}"))("nb" -> SumAll),
          Sort(Descending("nb")),
          Group($doc("l" -> "$_id.l", "v" -> "$_id.v"))(
            "top" -> Push($doc("userId" -> "$_id.u", "nb" -> "$nb"))
          ),
          Project($doc("top" -> $doc("$slice" -> $arr("$top", nb * 2))))
        )
      }
      .flatMap { docs =>
        val byVariant = for {
          doc     <- docs
          id      <- doc.child("_id")
          lib     <- id.int("l")
          vid     <- id.int("v")
          variant <- Variant(GameLogic(lib), vid)
          top     <- doc.getAsOpt[List[ActivePlayer]]("top")
        } yield variant.key -> top
        userRepo.filterNotLameNoBot(byVariant.flatMap(_._2.map(_.userId)).distinct) map { ok =>
          byVariant.map { case (key, top) => key -> top.filter(p => ok(p.userId)).take(nb) }.toMap
        }
      }

  private val mostActiveCache = mongoCache.unit[Map[String, List[ActivePlayer]]](
    "game:library:mostActive",
    23 hours
  ) { loader =>
    _.refreshAfterWrite(1 day)
      .buildAsyncFuture(loader(_ => computeMostActive(10).logFailure(logger)))
  }
}

object LibraryStats {

  case class ActivePlayer(userId: User.ID, nb: Int)

  implicit private[game] val ActivePlayerBSONHandler: BSONDocumentHandler[ActivePlayer] =
    Macros.handler[ActivePlayer]
}

  // def finishedBotOrHumanGameStats: Fu[(Int, Int)] =
  //   for {
  //     // Get all finished games with playerUids
  //     games <- gameColl
  //       .find(Query.finished, $doc(Game.BSONFields.playerUids -> true, "p0" -> true, "p1" -> true).some)
  //       .cursor[Bdoc](ReadPreference.secondaryPreferred)
  //       .collect[List](Int.MaxValue, Cursor.FailOnError[List[Bdoc]]())

  //     // Get all unique user IDs
  //     allUserIds = games.flatMap(_.getAsOpt[List[String]](Game.BSONFields.playerUids)).flatten.distinct

  //     // Get bot user IDs
  //     botUsers <- userRepo.botsByIds(allUserIds)
  //     botIds = botUsers.map(_.id).toSet

  //     // Count games where at least one player is a bot or the ai flag is set (stockfish)
  //     (botGames, humanGames) = games.partition { doc =>
  //       val p0     = doc.getAsOpt[Bdoc]("p0")
  //       val p1     = doc.getAsOpt[Bdoc]("p1")
  //       val p0IsAi = p0.exists(_.contains("ai"))
  //       val p1IsAi = p1.exists(_.contains("ai"))
  //       val hasBotUser =
  //         doc.getAsOpt[List[String]](Game.BSONFields.playerUids).exists(_.exists(botIds.contains))
  //       hasBotUser || p0IsAi || p1IsAi
  //     }

  //     total = botGames.size + humanGames.size
  //   } yield if (total > 0) (botGames.size * 100 / total, 100 - botGames.size * 100 / total) else (0, 0)

  // private val botOrHumanGameCache = cacheApi.unit[(Int, Int)] {
  //   _.refreshAfterWrite(1 day)
  //     .buildAsyncFuture { _ =>
  //       finishedBotOrHumanGameStats
  //     }
  // }

