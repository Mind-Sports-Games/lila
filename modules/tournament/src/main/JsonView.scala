package lila.tournament

import strategygames.format.{ FEN, Forsyth }
import strategygames.{ P1, P2 }
import lila.clock.{ ByoyomiClock, Clock, ClockConfig }
import strategygames.variant.Variant
import org.joda.time.DateTime
import org.joda.time.format.ISODateTimeFormat
import play.api.i18n.Lang
import play.api.libs.json.*
import scala.concurrent.ExecutionContext

import lila.common.{ GreatPlayer, LightUser, Uptime }
import lila.game.{ Game, LightPov }
import lila.hub.LightTeam.TeamID
import lila.memo.CacheApi.*
import lila.quote.Quote
import lila.rating.PerfType
import lila.socket.Socket.SocketVersion
import lila.user.{ LightUserApi, User }
import lila.i18n.{ I18nKeys as trans, VariantKeys }
import lila.variantCatalog.{ perfIcon, playerColors, playerNames, recalcStartPlayerForStats }

final class JsonView(
    lightUserApi: LightUserApi,
    playerRepo: PlayerRepo,
    pairingRepo: PairingRepo,
    tournamentRepo: TournamentRepo,
    cached: Cached,
    statsApi: TournamentStatsApi,
    shieldApi: TournamentShieldApi,
    cacheApi: lila.memo.CacheApi,
    proxyRepo: lila.round.GameProxyRepo,
    verify: Condition.Verify,
    duelStore: DuelStore,
    standingApi: TournamentStandingApi,
    pause: Pause
)(implicit ec: ExecutionContext) {

  import JsonView.*

  private case class CachableData(
      duels: JsArray,
      duelTeams: Option[JsObject],
      featured: Option[JsObject],
      podium: Option[JsArray]
  )

  def apply(
      tour: Tournament,
      page: Option[Int],
      me: Option[User],
      getUserTeamIds: User => Fu[List[TeamID]],
      getTeamName: TeamID => Option[String],
      playerInfoExt: Option[PlayerInfoExt],
      socketVersion: Option[SocketVersion],
      partial: Boolean
  )(implicit lang: Lang): Fu[JsObject] =
    for {
      data   <- cachableData get tour.id
      myInfo <- me so { fetchMyInfo(tour, _) }
      pauseDelay = me flatMap { u =>
        pause.remainingDelay(u.id, tour)
      }
      full = !partial
      stand <- (myInfo, page) match {
        case (_, Some(p)) => standingApi(tour, p)
        case (Some(i), _) => standingApi(tour, i.page)
        case _            => standingApi(tour, 1)
      }
      playerInfoJson <- playerInfoExt so { pie =>
        playerInfoExtended(tour, pie).map(_.some)
      }
      verdicts <- full so {
        me match {
          case None                        => fuccess(tour.conditions.accepted.some)
          case Some(_) if myInfo.isDefined => fuccess(tour.conditions.accepted.some)
          case Some(user)                  => verify(tour.conditions, user, getUserTeamIds) map some
        }
      }
      stats           <- statsApi(tour)
      shieldOwner     <- full.so { shieldApi.currentOwner(tour) }
      teamsToJoinWith <- full.so(~(for {
        u <- me; battle <- tour.teamBattle
      } yield getUserTeamIds(u) map { teams =>
        battle.teams.intersect(teams.toSet).toList
      }))
      teamStanding <- getTeamStanding(tour)
      myTeam       <- myInfo.flatMap(_.teamId) so { getMyRankedTeam(tour, _) }
    } yield Json
      .obj(
        "nbPlayers" -> tour.nbPlayers,
        "duels"     -> data.duels,
        "standing"  -> stand
      )
      .add("isStarted" -> tour.isStarted)
      .add("isFinished" -> tour.isFinished)
      .add("isRecentlyFinished" -> tour.isRecentlyFinished)
      .add("secondsToFinish" -> tour.isStarted.option(tour.secondsToFinish))
      .add("secondsToStart" -> tour.isCreated.option(tour.secondsToStart))
      .add("me" -> myInfo.map(myInfoJson(me, pauseDelay)))
      .add("featured" -> data.featured)
      .add("podium" -> data.podium)
      .add("playerInfo" -> playerInfoJson)
      .add("pairingsClosed" -> tour.pairingsClosed)
      .add("stats" -> stats)
      .add("socketVersion" -> socketVersion.map(_.value))
      .add("teamStanding" -> teamStanding)
      .add("myTeam" -> myTeam)
      .add("duelTeams" -> data.duelTeams)
      .add("secondsToFinishInterval" -> tour.isStarted.option(tour.medleySecondsToFinishInterval))
      .add("medleyRound" -> full.option(tour.medleyRound)) ++
      full.so {
        Json
          .obj(
            "id"                     -> tour.id,
            "createdBy"              -> tour.createdBy,
            "startsAt"               -> formatDate(tour.startsAt),
            "system"                 -> "arena", // BC
            "fullName"               -> tour.name(),
            "minutes"                -> tour.minutes,
            "medley"                 -> tour.isMedley,
            "medleyMinutes"          -> tour.medleyMinutes,
            "medleyIntervalSeconds"  -> tour.medleyIntervalSeconds,
            "medleyBalanceIntervals" -> tour.medleyIsBalanced,
            "perf"                   -> full.option(tour.perfType),
            "clock"                  -> full.option(tour.clock),
            "lib"                    -> full.option(tour.variant.gameLogic.id),
            "variant"                -> full.option(variantJson(tour.variant)),
            "p1Name"                 -> full.option(
              if (tour.isMedley || tour.variant.recalcStartPlayerForStats) trans.p1.txt()
              else tour.variant.playerNames(P1)
            ),
            "p2Name" -> full.option(
              if (tour.isMedley || tour.variant.recalcStartPlayerForStats) trans.p2.txt()
              else tour.variant.playerNames(P2)
            )
          )
          .add("spotlight" -> tour.spotlight)
          .add("berserkable" -> tour.berserkable)
          .add("statusScoring" -> tour.statusScoring)
          .add("isHandicapped" -> tour.handicapped)
          .add("position" -> tour.position.ifTrue(full).map(positionJson))
          .add("verdicts" -> verdicts.map(Condition.JSONHandlers.verdictsFor(_, lang)))
          .add("schedule" -> tour.schedule.map(scheduleJson))
          .add("trophy1st" -> tour.trophy1st)
          .add("trophy2nd" -> tour.trophy2nd)
          .add("trophy3rd" -> tour.trophy3rd)
          .add("medleyVariants" -> tour.medleyVariantsInTournament.map(_.map(variantJson)))
          .add("private" -> tour.isPrivate)
          .add("quote" -> tour.isCreated.option(Quote.one(tour.id, tour.variant.gameFamily.some)))
          .add("defender" -> shieldOwner.map(_.value))
          .add("greatPlayer" -> GreatPlayer.wikiUrl(tour.name).map { url =>
            Json.obj("name" -> tour.name, "url" -> url)
          })
          .add("teamBattle" -> tour.teamBattle.map { battle =>
            Json
              .obj(
                "teams" -> JsObject(battle.sortedTeamIds.map { id =>
                  id -> JsString(getTeamName(id).getOrElse(id))
                })
              )
              .add("joinWith" -> me.isDefined.option(teamsToJoinWith.sorted))
          })
          .add("description" -> tour.description)
      }

  def clearCache(tour: Tournament): Unit = {
    standingApi.clearCache(tour)
    cachableData.invalidate(tour.id)
  }

  def fetchMyInfo(tour: Tournament, me: User): Fu[Option[MyInfo]] =
    playerRepo.find(tour.id, me.id) flatMap {
      _ so { player =>
        fetchCurrentGameId(tour, me) flatMap { gameId =>
          getOrGuessRank(tour, player) dmap { rank =>
            MyInfo(rank + 1, player.withdraw, gameId, player.team).some
          }
        }
      }
    }

  // if the user is not yet in the cached ranking,
  // guess its rank based on other players scores in the DB
  private def getOrGuessRank(tour: Tournament, player: Player): Fu[Int] =
    cached.ranking(tour) flatMap {
      _ get player.userId match {
        case Some(rank) => fuccess(rank)
        case None       => playerRepo.computeRankOf(player)
      }
    }

  def playerInfoExtended(tour: Tournament, info: PlayerInfoExt): Fu[JsObject] =
    for {
      ranking <- cached.ranking(tour)
      sheet   <- cached.sheet(tour, info.user.id)
    } yield info match {
      case PlayerInfoExt(user, player, povs) =>
        val isPlaying                                              = povs.headOption.so(_.game.playable)
        val povScores: List[(LightPov, Option[arena.Sheet.Score])] = povs zip {
          (isPlaying so List(none[arena.Sheet.Score])) ::: sheet.scores.map(some)
        }
        Json.obj(
          "player" -> Json
            .obj(
              "id"     -> user.id,
              "name"   -> user.username,
              "rating" -> player.rating,
              "score"  -> player.score,
              "fire"   -> player.fire,
              "nb"     -> sheetNbs(sheet)
            )
            .add("title" -> user.title)
            .add("country" -> user.profile.map(_.country))
            .add("performance" -> player.performanceOption)
            .add("rank" -> ranking.get(user.id).map(1 +))
            .add("provisional" -> player.provisional)
            .add("inputRating" -> player.inputRating)
            .add("withdraw" -> player.withdraw)
            .add("disqualified" -> player.disqualified)
            .add("team" -> player.team),
          "pairings" -> povScores.map { case (pov, score) =>
            Json
              .obj(
                "id"          -> pov.gameId,
                "playerIndex" -> pov.playerIndex.name,
                "playerColor" -> tour.variant.playerColors(pov.playerIndex),
                "op"          -> gameUserJson(
                  pov.opponent.userId,
                  pov.opponent.rating,
                  pov.opponent.isInputRating,
                  pov.opponent.berserk
                ),
                "win"         -> score.flatMap(_.isWin),
                "status"      -> pov.game.status.id,
                "score"       -> score.map(sheetScoreJson),
                "variantIcon" -> pov.game.variant.perfIcon.toString
              )
              .add("berserk" -> pov.player.berserk)
          }
        )
    }

  private def fetchCurrentGameId(tour: Tournament, user: User): Fu[Option[Game.ID]] =
    if (Uptime.startedSinceSeconds(60)) fuccess(duelStore.find(tour, user))
    else pairingRepo.playingByTourAndUserId(tour.id, user.id)

  private def fetchFeaturedGame(tour: Tournament): Fu[Option[FeaturedGame]] =
    tour.featuredId.ifTrue(tour.isStarted) so pairingRepo.byId flatMap {
      _ so { pairing =>
        proxyRepo.game(pairing.gameId) flatMap {
          _ so { game =>
            cached.ranking(tour) flatMap { ranking =>
              playerRepo.pairByTourAndUserIds(tour.id, pairing.user1, pairing.user2) map { pairOption =>
                for {
                  (p1, p2) <- pairOption
                  rp1      <- RankedPlayer(ranking)(p1)
                  rp2      <- RankedPlayer(ranking)(p2)
                } yield FeaturedGame(game, rp1, rp2)
              }
            }
          }
        }
      }
    }

  private def sheetNbs(s: arena.Sheet) =
    Json.obj(
      "game"    -> s.scores.size,
      "berserk" -> s.scores.count(_.isBerserk),
      "win"     -> s.scores.count(_.res == arena.Sheet.ResWin)
    )

  private val cachableData = cacheApi[Tournament.ID, CachableData](64, "tournament.json.cachable") {
    _.expireAfterWrite(1 second)
      .buildAsyncFuture { id =>
        for {
          tour <- tournamentRepo.byId(id)
          duels = duelStore.bestRated(id, 6)
          jsonDuels <- Future.sequence(duels.map(duelJson))
          duelTeams <- tour.exists(_.isTeamBattle) so {
            playerRepo.teamsOfPlayers(id, duels.flatMap(_.userIds)) map { teams =>
              JsObject(teams map { case (userId, teamId) =>
                (userId, JsString(teamId))
              }).some
            }
          }
          featured <- tour so fetchFeaturedGame
          podium   <- tour.exists(_.isFinished) so podiumJsonCache.get(id)
        } yield CachableData(
          duels = JsArray(jsonDuels),
          duelTeams = duelTeams,
          featured = featured map featuredJson,
          podium = podium
        )
      }
  }

  private[tournament] def boardSizeJson(v: Variant) = v match {
    case Variant.Draughts(v) =>
      Some(
        Json.obj(
          "size" -> Json.arr(v.boardSize.width, v.boardSize.height),
          "key"  -> v.boardSize.key
        )
      )
    case _ => None
  }

  private def featuredJson(featured: FeaturedGame) = {
    val game                                            = featured.game
    def ofPlayer(rp: RankedPlayer, p: lila.game.Player) = {
      val light = lightUserApi.sync(rp.player.userId)
      Json
        .obj(
          "rank"        -> rp.rank,
          "name"        -> light.fold(rp.player.userId)(_.name),
          "rating"      -> rp.player.rating,
          "inputRating" -> rp.player.inputRating
        )
        .add("title" -> light.flatMap(_.title))
        .add("berserk" -> p.berserk)
    }
    Json
      .obj(
        "id"          -> game.id,
        "gameLogic"   -> game.variant.gameLogic.name.toLowerCase(),
        "gameFamily"  -> game.variant.gameFamily.key,
        "variantKey"  -> game.variant.key,
        "fen"         -> Forsyth.>>(game.variant.gameLogic, game.stratGame).value,
        "orientation" -> game.naturalOrientation.name,
        "color"       -> game.variant.playerNames(
          game.naturalOrientation
        ), // app BC https://github.com/ornicar/lila/issues/7195
        "p1Color"  -> game.playerColor(P1),
        "p2Color"  -> game.playerColor(P2),
        "lastMove" -> game.lastActionKeys.getOrElse(""),
        "p1"       -> ofPlayer(featured.p1, game.player(P1)),
        "p2"       -> ofPlayer(featured.p2, game.player(P2))
      )
      .add(
        // not named `clock` to avoid conflict with lichobile
        "c" -> game.clock.ifTrue(game.isBeingPlayed).map { c =>
          Json.obj(
            "p1" -> c.remainingTime(P1).roundSeconds,
            "p2" -> c.remainingTime(P2).roundSeconds
          )
        }
      )
      .add("winner" -> game.winnerPlayerIndex.map(_.name))
      .add("boardSize" -> boardSizeJson(game.variant))
  }

  private def myInfoJson(u: Option[User], delay: Option[Pause.Delay])(i: MyInfo) =
    Json
      .obj(
        "rank"     -> i.rank,
        "withdraw" -> i.withdraw,
        "gameId"   -> i.gameId,
        "username" -> u.map(_.titleUsername)
      )
      .add("pauseDelay", delay.map(_.seconds))

  private def gameUserJson(
      userId: Option[String],
      rating: Option[Int],
      isInputRating: Boolean,
      berserk: Boolean
  ): JsObject = {
    val light = userId flatMap lightUserApi.sync
    Json
      .obj("rating" -> rating)
      .add("isInputRating" -> isInputRating)
      .add("name" -> light.map(_.name))
      .add("title" -> light.flatMap(_.title))
      .add("berserk" -> berserk)
  }

  private val podiumJsonCache = cacheApi[Tournament.ID, Option[JsArray]](32, "tournament.podiumJson") {
    _.expireAfterAccess(15 seconds)
      .expireAfterWrite(1 minute)
      .maximumSize(256)
      .buildAsyncFuture { id =>
        tournamentRepo.finishedById(id) flatMap {
          _ so { tour =>
            playerRepo
              .bestByTourWithRank(tourId = id, nb = 3, noDQs = true)
              .flatMap { top3 =>
                // check that the winner is still correctly denormalized
                top3.headOption.map(_.player.userId).filter(w => tour.winnerId.fold(true)(w !=)) foreach {
                  tournamentRepo.setWinnerId(tour.id, _)
                }
                Future.sequence(top3.map { case rp @ RankedPlayer(_, player) =>
                  for {
                    sheet <- cached.sheet(tour, player.userId)
                    json  <- playerJson(lightUserApi, sheet.some, rp, tour.streakable)
                  } yield json ++ Json
                    .obj(
                      "nb" -> sheetNbs(sheet)
                    )
                    .add("performance" -> player.performanceOption)
                })
              } map { l =>
              JsArray(l).some
            }
          }
        }
      }
  }

  private def duelPlayerJson(p: Duel.DuelPlayer): Fu[JsObject] =
    lightUserApi.async(p.name.id) map { u =>
      Json
        .obj(
          "n" -> u.fold(p.name.value)(_.name),
          "r" -> p.rating.value,
          "k" -> p.rank.value,
          "i" -> p.isInputRating
        )
        .add("t" -> u.flatMap(_.title))
    }

  private def duelJson(d: Duel): Fu[JsObject] =
    for {
      u1 <- duelPlayerJson(d.p1)
      u2 <- duelPlayerJson(d.p2)
    } yield Json.obj(
      "id" -> d.gameId,
      "p"  -> Json.arr(u1, u2)
    )

  def getTeamStanding(tour: Tournament): Fu[Option[JsArray]] =
    tour.isTeamBattle so { teamStandingJsonCache.get(tour.id).dmap(some) }

  def apiTeamStanding(tour: Tournament): Fu[Option[JsArray]] =
    tour.teamBattle so { battle =>
      if (battle.hasTooManyTeams) bigTeamStandingJsonCache.get(tour.id).dmap(some)
      else teamStandingJsonCache.get(tour.id).dmap(some)
    }

  private val teamStandingJsonCache = cacheApi[Tournament.ID, JsArray](4, "tournament.teamStanding") {
    _.expireAfterWrite(500 millis)
      .buildAsyncFuture(fetchAndRenderTeamStandingJson(TeamBattle.displayTeams))
  }

  private val bigTeamStandingJsonCache = cacheApi[Tournament.ID, JsArray](4, "tournament.teamStanding.big") {
    _.expireAfterWrite(2 seconds)
      .buildAsyncFuture(fetchAndRenderTeamStandingJson(TeamBattle.maxTeams))
  }

  private def fetchAndRenderTeamStandingJson(max: Int)(id: Tournament.ID) =
    cached.battle.teamStanding.get(id) map { ranked =>
      JsArray(ranked take max map teamBattleRankedWrites.writes)
    }

  implicit private val teamBattleRankedWrites: Writes[TeamBattle.RankedTeam] = OWrites { rt =>
    Json.obj(
      "rank"    -> rt.rank,
      "id"      -> rt.teamId,
      "score"   -> rt.score,
      "players" -> rt.leaders.map { p =>
        Json.obj(
          "user"  -> lightUserApi.sync(p.userId),
          "score" -> p.score
        )
      }
    )
  }

  private def getMyRankedTeam(tour: Tournament, teamId: TeamID): Fu[Option[TeamBattle.RankedTeam]] =
    tour.teamBattle.exists(_.hasTooManyTeams) so
      cached.battle.teamStanding.get(tour.id) map {
        _.find(_.teamId == teamId)
      }

  private val teamInfoCache =
    cacheApi[(Tournament.ID, TeamID), Option[JsObject]](16, "tournament.teamInfo.json") {
      _.expireAfterWrite(5 seconds)
        .maximumSize(32)
        .buildAsyncFuture { case (tourId, teamId) =>
          cached.teamInfo.get(tourId -> teamId) flatMap {
            _ so { info =>
              lightUserApi.preloadMany(info.topPlayers.map(_.userId)) inject Json
                .obj(
                  "id"         -> teamId,
                  "nbPlayers"  -> info.nbPlayers,
                  "rating"     -> info.avgRating,
                  "perf"       -> info.avgPerf,
                  "score"      -> info.avgScore,
                  "topPlayers" -> info.topPlayers.flatMap { p =>
                    lightUserApi.sync(p.userId) map { user =>
                      Json
                        .obj(
                          "name"   -> user.name,
                          "rating" -> p.rating,
                          "score"  -> p.score
                        )
                        .add("fire" -> p.fire)
                        .add("title" -> user.title)
                    }
                  }
                )
                .some
            }
          }
        }
    }

  def teamInfo(tour: Tournament, teamId: TeamID): Fu[Option[JsObject]] =
    tour.isTeamBattle so {
      teamInfoCache get (tour.id -> teamId)
    }
}

object JsonView {

  def top(t: TournamentTop, getLightUser: LightUser.GetterSync): JsArray =
    JsArray {
      t.value.map { p =>
        val light = getLightUser(p.userId)
        Json
          .obj(
            "n" -> light.fold(p.userId)(_.name),
            "s" -> p.score
          )
          .add("t" -> light.flatMap(_.title))
          .add("f" -> p.fire)
          .add("w" -> p.withdraw)
          .add("dq" -> p.disqualified)
      }
    }

  val playerResultWrites: OWrites[Player.Result] = OWrites[Player.Result] {
    case Player.Result(player, user, rank) =>
      Json
        .obj(
          "rank"     -> rank,
          "score"    -> player.score,
          "rating"   -> player.rating,
          "username" -> user.name
        )
        .add("title" -> user.title)
        .add("performance" -> player.performanceOption)
        .add("inputRating" -> player.inputRating)
        .add("team" -> player.team)
  }

  def playerJson(
      lightUserApi: LightUserApi,
      sheets: Map[String, arena.Sheet],
      streakable: Boolean
  )(rankedPlayer: RankedPlayer)(implicit ec: ExecutionContext): Fu[JsObject] =
    playerJson(lightUserApi, sheets get rankedPlayer.player.userId, rankedPlayer, streakable)

  private[tournament] def playerJson(
      lightUserApi: LightUserApi,
      sheet: Option[arena.Sheet],
      rankedPlayer: RankedPlayer,
      streakable: Boolean
  )(implicit ec: ExecutionContext): Fu[JsObject] = {
    val p = rankedPlayer.player
    lightUserApi.async(p.userId) map { light =>
      Json
        .obj(
          "name"   -> light.fold(p.userId)(_.name),
          "rank"   -> rankedPlayer.rank,
          "rating" -> p.rating,
          "score"  -> p.score,
          "sheet"  -> sheet.map(sheetJson(streakable))
        )
        .add("country" -> light.flatMap(_.country))
        .add("title" -> light.flatMap(_.title))
        .add("provisional" -> p.provisional)
        .add("inputRating" -> p.inputRating)
        .add("withdraw" -> p.withdraw)
        .add("disqualified" -> p.disqualified)
        .add("team" -> p.team)
    }
  }

  private[tournament] def sheetJson(streakable: Boolean)(s: arena.Sheet) =
    Json
      .obj(
        "scores" -> s.scores.reverse.map(sheetScoreJson),
        "total"  -> s.total
      )
      .add("fire" -> (streakable && s.onFire))

  private[tournament] def sheetScoreJson(score: arena.Sheet.Score) =
    if (score.flag == arena.Sheet.Normal) JsNumber(score.value)
    else Json.arr(score.value, score.flag.id)

  private def formatDate(date: DateTime) = ISODateTimeFormat.dateTime.print(date)

  private[tournament] def variantJson(v: Variant)(implicit lang: Lang) =
    Json.obj(
      "key"      -> v.key,
      "short"    -> VariantKeys.variantShortName(v),
      "name"     -> VariantKeys.variantName(v),
      "iconChar" -> v.perfIcon.toString
    )

  private[tournament] def scheduleJson(s: Schedule) =
    Json.obj(
      "freq"  -> s.freq.name,
      "speed" -> s.speed.key
    )

  implicit private[tournament] val clockWrites: OWrites[lila.clock.ClockConfig] = OWrites { clock =>
    clock match {
      case fc: Clock.Config => {
        Json.obj(
          "limit"     -> fc.limitSeconds,
          "increment" -> fc.incrementSeconds
        )
      }
      case fc: Clock.BronsteinConfig => {
        Json.obj(
          "limit"     -> fc.limitSeconds,
          "delay"     -> fc.delaySeconds,
          "delayType" -> "bronstein"
        )
      }
      case udc: Clock.SimpleDelayConfig => {
        Json.obj(
          "limit"     -> udc.limitSeconds,
          "delay"     -> udc.delaySeconds,
          "delayType" -> "usdelay"
        )
      }
      case bc: ByoyomiClock.Config => {
        Json.obj(
          "limit"     -> bc.limitSeconds,
          "increment" -> bc.incrementSeconds,
          "byoyomi"   -> bc.byoyomiSeconds,
          "periods"   -> bc.periodsTotal
        )
      }
    }
  }

  private[tournament] def positionJson(fen: FEN): JsObject =
    Thematic.byFen(fen) match {
      case Some(pos) =>
        Json
          .obj(
            "eco"      -> pos.eco,
            "name"     -> pos.name,
            "wikiPath" -> pos.wikiPath,
            "fen"      -> pos.fen.value
          )
      case None =>
        Json
          .obj(
            "name" -> "Custom position",
            "fen"  -> fen.value
          )
    }

  implicit private[tournament] val spotlightWrites: OWrites[Spotlight] = OWrites { s =>
    Json
      .obj(
        "headline"    -> s.headline,
        "description" -> s.description
      )
      .add("iconImg" -> s.iconImg)
      .add("iconFont" -> s.iconFont)
  }

  implicit private[tournament] def perfTypeWrites(implicit lang: Lang): OWrites[PerfType] =
    OWrites[PerfType] { pt =>
      Json.obj(
        "icon" -> pt.iconChar.toString,
        "name" -> pt.trans
      )
    }

  implicit private[tournament] val statsWrites: Writes[TournamentStats] = Json.writes[TournamentStats]
}
