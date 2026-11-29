package lila.challenge

import org.joda.time.DateTime

import lila.common.Bus
import lila.common.config.Max
import lila.game.{ Game, Pov }
import lila.hub.actorApi.socket.SendTo
import lila.memo.CacheApi.*
import lila.user.{ User, UserRepo }
import lila.i18n.I18nLangPicker

final class ChallengeApi(
    repo: ChallengeRepo,
    challengeMaker: ChallengeMaker,
    userRepo: UserRepo,
    joiner: ChallengeJoiner,
    jsonView: JsonView,
    gameCache: lila.game.Cached,
    maxPlaying: Max,
    cacheApi: lila.memo.CacheApi
)(implicit
    ec: scala.concurrent.ExecutionContext,
    scheduler: akka.actor.Scheduler
) {

  import Challenge.*

  def allFor(userId: User.ID): Fu[AllChallenges] =
    createdByDestId(userId) zip createdByChallengerId(userId) dmap { case (in, out) =>
      AllChallenges(in, out)
    }

  // returns boolean success
  def create(c: Challenge): Fu[Boolean] =
    isLimitedByMaxPlaying(c) flatMap {
      case true  => fuFalse
      case false =>
        {
          repo.like(c) flatMap { _ so repo.cancel }
        } >> repo.insert(c).andDo {
          uncacheAndNotify(c)
          Bus.publish(Event.Create(c), "challenge")
        } inject true
    }

  def byId = repo.byId(_)

  def activeByIdFor(id: Challenge.ID, dest: User) = repo.byIdFor(id, dest).dmap(_.filter(_.active))
  def activeByIdBy(id: Challenge.ID, orig: User)  = repo.byIdBy(id, orig).dmap(_.filter(_.active))

  def onlineByIdFor(id: Challenge.ID, dest: User) = repo.byIdFor(id, dest).dmap(_.filter(_.online))

  val countInFor = cacheApi[User.ID, Int](65536, "challenge.countInFor") {
    _.expireAfterAccess(20 minutes)
      .buildAsyncFuture(repo.countCreatedByDestId)
  }

  def createdByChallengerId = repo.createdByChallengerId(_)

  def createdByDestId = repo.createdByDestId(_)

  def cancel(c: Challenge) =
    repo.cancel(c).andDo {
      uncacheAndNotify(c)
      Bus.publish(Event.Cancel(c), "challenge")
    }

  private def offline(c: Challenge) = repo.offline(c).andDo(uncacheAndNotify(c))

  private[challenge] def ping(id: Challenge.ID): Funit =
    repo.statusById(id) flatMap {
      case Some(Status.Created) => repo.setSeen(id)
      case Some(Status.Offline) => (repo.setSeenAgain(id)) >> byId(id).map { _ foreach uncacheAndNotify }
      case _                    => fuccess(socketReload(id))
    }

  def decline(c: Challenge, reason: Challenge.DeclineReason) =
    repo.decline(c, reason).andDo {
      uncacheAndNotify(c)
      Bus.publish(Event.Decline(c.declineWith(reason)), "challenge")
    }

  private val acceptQueue = new lila.hub.DuctSequencer(maxSize = 64, timeout = 5 seconds, "challengeAccept")

  def accept(
      c: Challenge,
      user: Option[User],
      sid: Option[String],
      playerIndex: Option[strategygames.Player] = None
  ): Fu[Option[Pov]] =
    acceptQueue {
      if (user.exists(_.isBot) && !Game.isBotCompatible(lila.clock.ClockSpeed(c.clock.map(_.config))))
        fuccess(none)
      else if (c.challengerIsOpen) repo.setChallenger(c.setChallenger(user, sid), playerIndex) inject none
      else
        joiner(c, user, playerIndex).flatMap {
          _ so { pov =>
            repo.accept(c).andDo {
              uncacheAndNotify(c)
              Bus.publish(Event.Accept(c, user.map(_.id)), "challenge")
              if (!c.timeControl.isInstanceOf[Challenge.TimeControl.Correspondence]) {
                if (!user.exists(_.isBot))
                  c.destUserId foreach { userId =>
                    Bus.publish(
                      SendTo(
                        userId,
                        lila.socket.Socket.makeMessage(
                          "redirect",
                          play.api.libs.json.Json.obj("id" -> pov.fullId, "url" -> s"/${pov.fullId}")
                        )
                      ),
                      "socketUsers"
                    )
                  }
                c.challengerUserId foreach { userId =>
                  Bus.publish(
                    SendTo(
                      userId,
                      lila.socket.Socket.makeMessage(
                        "redirect",
                        play.api.libs.json.Json.obj("id" -> (!pov).fullId, "url" -> s"/${(!pov).fullId}")
                      )
                    ),
                    "socketUsers"
                  )
                }
              }
            } inject pov.some
          }
        }
    }

  def sendRematchOf(game: Game, user: User): Fu[Boolean] =
    challengeMaker.makeRematchOf(game, user) flatMap { _ so create }

  def setDestUser(c: Challenge, u: User): Funit = {
    val challenge = c.setDestUser(u)
    repo.update(challenge).andDo {
      uncacheAndNotify(challenge)
      Bus.publish(Event.Create(challenge), "challenge")
    }
  }

  def removeByUserId(userId: User.ID) =
    repo.allWithUserId(userId) flatMap { cs =>
      lila.common.LilaFuture.applySequentially(cs)(remove).void
    }

  def oauthAccept(dest: User, challenge: Challenge): Fu[Option[Game]] =
    joiner(challenge, dest.some, none).map2(_.game)

  def botVsBotAccept(dest: User, challenge: Challenge): Fu[Option[Game]] =
    repo.accept(challenge) >> joiner(challenge, dest.some, none).map2(_.game)
      .recover(lila.db.recoverDuplicateKey(_ => none))

  private def isLimitedByMaxPlaying(c: Challenge) =
    if (c.hasClock) fuFalse
    else
      Future
        .sequence(
          c.userIds
            .map { userId =>
              gameCache.nbPlaying(userId).dmap(maxPlaying <=)
            }
        )
        .dmap(_ exists identity)

  private[challenge] def sweep: Funit =
    repo.realTimeUnseenSince(DateTime.now.minusSeconds(20), max = 50).flatMap { cs =>
      lila.common.LilaFuture.applySequentially(cs)(offline).void
    } >>
      repo.expired(50).flatMap { cs =>
        lila.common.LilaFuture.applySequentially(cs)(remove).void
      }

  private def remove(c: Challenge) =
    repo.remove(c.id).andDo(uncacheAndNotify(c))

  private def uncacheAndNotify(c: Challenge): Unit = {
    c.destUserId so countInFor.invalidate
    c.destUserId so notify
    c.challengerUserId so notify
    socketReload(c.id)
  }

  private def socketReload(id: Challenge.ID): Unit =
    socket.foreach(_.reload(id))

  private def notify(userId: User.ID): Funit =
    for {
      all  <- allFor(userId)
      lang <- userRepo.langOf(userId) map I18nLangPicker.byStrOrDefault
    } yield Bus.publish(
      SendTo(userId, lila.socket.Socket.makeMessage("challenges", jsonView(all)(using lang))),
      "socketUsers"
    )

  // work around circular dependency
  private var socket: Option[ChallengeSocket]               = None
  private[challenge] def registerSocket(s: ChallengeSocket) = { socket = s.some }
}
