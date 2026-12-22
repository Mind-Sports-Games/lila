package lila.game

import akka.actor.*
import com.softwaremill.macwire.*
import lila.common.autoconfig.{ AutoConfig, ConfigName }
import play.api.Configuration
import play.api.libs.ws.StandaloneWSClient
import scala.concurrent.duration.*

import lila.common.config.*

final private class GameConfig(
    @ConfigName("collection.game") val gameColl: CollName,
    @ConfigName("collection.crosstable") val crosstableColl: CollName,
    @ConfigName("collection.matchup") val matchupColl: CollName,
    @ConfigName("captcher.name") val captcherName: String,
    @ConfigName("captcher.duration") val captcherDuration: FiniteDuration,
    val gifUrl: String
)

@Module
final class Env(
    appConfig: Configuration,
    ws: StandaloneWSClient,
    db: lila.db.Db,
    baseUrl: BaseUrl,
    userRepo: lila.user.UserRepo,
    mongoCache: lila.memo.MongoCache.Api,
    lightUserApi: lila.user.LightUserApi,
    cacheApi: lila.memo.CacheApi
)(implicit
    ec: scala.concurrent.ExecutionContext,
    system: ActorSystem,
    scheduler: Scheduler
) {

  private val config = appConfig.get[GameConfig]("game")(using AutoConfig.loader)

  lazy val gameRepo = new GameRepo(db(config.gameColl))

  lazy val idGenerator = wire[IdGenerator]

  lazy val gifExport = new GifExport(ws, lightUserApi, baseUrl, config.gifUrl)

  lazy val divider = wire[Divider]

  lazy val cached: Cached = wire[Cached]

  lazy val paginator = wire[PaginatorBuilder]

  lazy val uciMemo = wire[UciMemo]

  lazy val pgnDump = wire[PgnDump]

  lazy val sgfDump = wire[SgfDump]

  lazy val crosstableApi = new CrosstableApi(
    coll = db(config.crosstableColl),
    matchupColl = db(config.matchupColl)
  )

  lazy val gamesByUsersStream = wire[GamesByUsersStream]

  lazy val favoriteOpponents = wire[FavoriteOpponents]

  lazy val libraryStats = new LibraryStats(db(config.gameColl), userRepo, cacheApi)

  lazy val libraryRecentGames =
    new LibraryRecentGames(db(CollName("library_recent_game")), gameRepo, userRepo, cacheApi)

  lila.common.Bus.subscribeFun("finishGame") { case actorApi.FinishGame(game, Some(p1), Some(p2)) =>
    libraryRecentGames.record(game, p1, p2).logFailure(logger).discard
  }

  lazy val rematches = Rematches(
    lila.memo.CacheApi.scaffeineNoScheduler
      .expireAfterWrite(1 hour)
      .build[Game.ID, Game.ID]()
  )

  lazy val jsonView = wire[JsonView]

  // eargerly load captcher actor
  private val captcher = system.actorOf(Props(new Captcher(gameRepo)), name = config.captcherName)
  scheduler.scheduleWithFixedDelay(config.captcherDuration, config.captcherDuration) { () =>
    captcher ! actorApi.NewCaptcha
  }
}
