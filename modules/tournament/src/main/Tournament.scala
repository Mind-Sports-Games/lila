package lila.tournament

import lila.clock.{ ClockConfig, ClockSpeed }
import strategygames.format.FEN
import strategygames.Mode
import strategygames.variant.Variant
import org.joda.time.{ DateTime, Duration, Interval }
import play.api.i18n.Lang

import lila.common.GreatPlayer
import lila.common.ThreadLocalRandom
import lila.i18n.defaultLang
import lila.rating.PerfType
import lila.user.User
import lila.i18n.VariantKeys
import lila.variantCatalog.GameGroup

case class Tournament(
    id: Tournament.ID,
    name: String,
    status: Status,
    clock: ClockConfig,
    minutes: Int,
    variant: Variant,
    medleyVariantsAndIntervals: Option[List[(Variant, Int)]] = None,
    medleyMinutes: Option[Int] = None,
    position: Option[FEN],
    mode: Mode,
    handicapped: Boolean = false,
    inputPlayerRatings: Option[String] = None,
    password: Option[String] = None,
    conditions: Condition.All,
    teamBattle: Option[TeamBattle] = None,
    noBerserk: Boolean = false,
    noStreak: Boolean = false,
    statusScoring: Boolean = false,
    schedule: Option[Schedule],
    nbPlayers: Int,
    createdAt: DateTime,
    createdBy: User.ID,
    startsAt: DateTime,
    winnerId: Option[User.ID] = None,
    featuredId: Option[String] = None,
    spotlight: Option[Spotlight] = None,
    description: Option[String] = None,
    trophy1st: Option[String] = None,
    trophy2nd: Option[String] = None,
    trophy3rd: Option[String] = None,
    trophyExpiryDays: Option[Int] = None,
    botsAllowed: Boolean = false,
    hasChat: Boolean = true
) {

  def isCreated   = status == Status.Created
  def isStarted   = status == Status.Started
  def isFinished  = status == Status.Finished
  def isEnterable = !isFinished

  def isPrivate = password.isDefined

  def isTeamBattle = teamBattle.isDefined

  def name(full: Boolean = true)(implicit lang: Lang): String = {
    import lila.i18n.I18nKeys.tourname.*
    if (isMarathon || isUnique) name
    else if (isTeamBattle && full) xTeamBattle.txt(name)
    else if (isTeamBattle) name
    // else schedule.fold(if (full) s"$name Arena" else name)(_.name(full))
    else if (full) s"$name Arena"
    else name
  }

  def isMarathon =
    schedule.map(_.freq) exists {
      case Schedule.Freq.ExperimentalMarathon | Schedule.Freq.Marathon => true
      case _                                                           => false
    }

  def isShield = schedule.map(_.freq).contains(Schedule.Freq.Shield)

  def isUnique = schedule.map(_.freq).contains(Schedule.Freq.Unique)

  def isMarathonOrUnique = isMarathon || isUnique

  def isIntro = schedule.map(_.freq).contains(Schedule.Freq.Introductory)

  def isAnnual = schedule.map(_.freq).contains(Schedule.Freq.Annual)

  def isScheduled = schedule.isDefined

  def autoAnalysable = !isPrivate && schedule.map(_.freq).exists(Schedule.Freq.autoAnalyse.contains)

  def isRated = mode == Mode.Rated

  def medleyVariants: Option[List[Variant]] = medleyVariantsAndIntervals.map(_.map(_._1))

  def medleyIntervalSeconds: Option[List[Int]] = medleyVariantsAndIntervals.map(_.map(_._2).filter(_ != 0))

  def isMedley = medleyVariants.nonEmpty

  def medleyNumIntervals: Option[Int] = medleyIntervalSeconds.map(_.length)

  def medleyIsBalanced: Option[Boolean] = medleyIntervalSeconds.map(v => v.toSet.size != 1)

  def medleyDurationMinutes = medleyMinutes.getOrElse(0) * medleyNumIntervals.getOrElse(0)

  def medleySecondsToFinishInterval =
    medleyIntervalSeconds.fold(0)(
      secondsToFinish - _.drop(medleyRound + 1).sum
    )

  def finishesAt = startsAt.plusMinutes(minutes)

  def secondsToStart = (startsAt.getSeconds - nowSeconds).toInt.atLeast(0)

  def secondsToFinish = (finishesAt.getSeconds - nowSeconds).toInt.atLeast(0)

  def pairingsClosedSeconds = math.max(30, math.min(clock.limitSeconds / 2, 120))

  def waitForPlayerReturnSeconds = pairingsClosedSeconds / 2

  def pairingsClosed = secondsToFinish < pairingsClosedSeconds

  def isOver = secondsToFinish <= 0

  def finalMedleyVariant: Boolean = medleyRound.some == medleyNumIntervals.map(_ - 1)

  // start at 0 as it's actually an index for medley variants in front end
  def medleyRound: Int = {
    val cutoff = (nowSeconds - startsAt.getSeconds).toInt
    medleyIntervalSeconds
      .map(_.scanLeft(0)(_ + _).count(_ <= cutoff) - 1)
      .getOrElse(0)
  }

  private def medleyVal[A, B](o: Option[List[A]]): Option[A] =
    o.flatMap(_.lift(medleyRound))

  def currentIntervalTime =
    medleyVal(medleyIntervalSeconds).fold(0)(t => (t / 60).toInt)

  private def medleyVariantByTime =
    medleyVariants.flatMap(_.lift(medleyRound)).getOrElse(variant)

  def withNextMedleyRound =
    copy(variant = medleyVariantByTime)

  def needsNewMedleyRound = medleyVariantByTime != variant

  def medleyVariantsInTournament: Option[List[Variant]] =
    medleyVariants
      .map(v => v.take(medleyNumIntervals.getOrElse(medleyVariants.map(_.size).getOrElse(0))))

  def variantsInTournament: List[Variant] = medleyVariantsInTournament.getOrElse(List(variant))

  def isRecentlyFinished = isFinished && (nowSeconds - finishesAt.getSeconds) < 30 * 60

  def isRecentlyStarted = isStarted && (nowSeconds - startsAt.getSeconds) < 15

  def isNowOrSoon = startsAt.isBefore(DateTime.now.plusMinutes(15)) && !isFinished

  def isDistant = startsAt.isAfter(DateTime.now.plusDays(1))

  def duration = new Duration(minutes * 60 * 1000)

  def interval = new Interval(startsAt, duration)

  def overlaps(other: Tournament) = interval.overlaps(other.interval)

  def similarTo(other: Tournament) =
    (schedule, other.schedule) match {
      case (Some(s1), Some(s2)) if s1.similarTo(s2) => true
      case _                                        => false
    }

  def sameFreqAndVariant(other: Tournament) =
    (schedule, other.schedule) match {
      case (Some(s1), Some(s2)) if s1.freq == s2.freq && variant.key == other.variant.key => true
      case _                                                                              => false
    }

  def speed = ClockSpeed(clock)

  def perfType: PerfType = PerfType(variant, speed)

  def iconChar = if (isMedley) '5' else perfType.iconChar

  def durationString =
    if (minutes < 60) s"${minutes}m"
    else s"${minutes / 60}h" + (if (minutes % 60 != 0) s" ${minutes % 60}m" else "")

  def berserkable = !noBerserk && clock.berserkable
  def streakable  = !noStreak

  def clockStatus =
    secondsToFinish pipe { s =>
      "%02d:%02d".format(s / 60, s % 60)
    }

  def medleyClockStatus =
    medleySecondsToFinishInterval pipe { s =>
      "%02d:%02d".format(s / 60, s % 60)
    }

  def schedulePair = schedule map { this -> _ }

  def winner =
    winnerId map { userId =>
      Winner(
        tourId = id,
        userId = userId,
        tourName = name,
        date = finishesAt,
        variantKeys = variantsInTournament.map(_.key)
      )
    }

  def nonPlayStrategyCreatedBy = (createdBy != User.playstrategyId).option(createdBy)

  def ratingVariant =
    if (variant.fromPositionVariant) Variant.libStandard(variant.gameLogic) else variant

  def startingPosition = position flatMap Thematic.byFen

  lazy val looksLikePrize = !isScheduled && lila.common.String.looksLikePrize(s"$name $description")

  def medleyGameGroups: Option[List[GameGroup]] = medleyVariants.map(mvList =>
    GameGroup.medley.filter(gg => gg.variants.exists(mvList.contains(_))).distinct.sortWith(_.name < _.name)
  )

  def medleyGameGroupsString: Option[String] =
    medleyGameGroups.map(_.map(VariantKeys.gameGroupName).mkString(", "))

  val minWaitingUsersForPairings: Int = if (botsAllowed) 1 else 2

  override def toString =
    s"$id $startsAt ${name()(using defaultLang)} $minutes minutes, $clock, $nbPlayers players"
}

case class EnterableTournaments(tours: List[Tournament], scheduled: List[Tournament])

object Tournament {

  type ID = String

  val minPlayers = 2

  def make(
      by: Either[User.ID, User],
      name: Option[String],
      clock: ClockConfig,
      minutes: Int,
      variant: Variant,
      medleyVariantsAndIntervals: Option[List[(Variant, Int)]] = None,
      medleyMinutes: Option[Int] = None,
      position: Option[FEN],
      mode: Mode,
      handicapped: Boolean,
      inputPlayerRatings: Option[String],
      password: Option[String],
      waitMinutes: Int,
      startDate: Option[DateTime],
      berserkable: Boolean,
      streakable: Boolean,
      statusScoring: Boolean,
      teamBattle: Option[TeamBattle],
      description: Option[String],
      hasChat: Boolean
  ) =
    Tournament(
      id = makeId,
      name = name | (position match {
        case Some(pos) => Thematic.byFen(pos).fold("Custom position")(_.shortName)
        case None      => GreatPlayer.randomName
      }),
      status = Status.Created,
      clock = clock,
      minutes = minutes,
      createdBy = by.fold(identity, _.id),
      createdAt = DateTime.now,
      nbPlayers = 0,
      variant = variant,
      medleyVariantsAndIntervals = medleyVariantsAndIntervals,
      medleyMinutes = medleyMinutes,
      position = position,
      mode = mode,
      handicapped = handicapped,
      inputPlayerRatings = inputPlayerRatings,
      password = password,
      conditions = Condition.All.empty,
      teamBattle = teamBattle,
      noBerserk = !berserkable,
      noStreak = !streakable,
      statusScoring = statusScoring,
      schedule = None,
      startsAt = startDate match {
        case Some(startDate) => startDate.plusSeconds(ThreadLocalRandom.nextInt(60))
        case None            => DateTime.now.plusMinutes(waitMinutes)
      },
      description = description,
      hasChat = hasChat
    )

  def scheduleAs(sched: Schedule, minutes: Int) = {
    val medleyVariantsAndIntervals = sched.medleyShield.map(ms => ms.generateVariants(ms.variants))
    Tournament(
      id = makeId,
      name = sched.medleyShield.fold(sched.name(full = false)(using defaultLang))(ms =>
        TournamentShield.MedleyShield
          .makeName(ms.medleyName, sched.at, ms.weekOfMonth.isEmpty, ms.countOffset)
      ),
      status = Status.Created,
      clock = Schedule.clockFor(sched),
      minutes = minutes,
      createdBy = User.playstrategyId,
      createdAt = DateTime.now,
      nbPlayers = 0,
      variant =
        medleyVariantsAndIntervals.fold(sched.variant)(v => v.headOption.map(_._1).getOrElse(sched.variant)),
      medleyVariantsAndIntervals = medleyVariantsAndIntervals,
      medleyMinutes = sched.medleyShield.map(_.medleyMinutes),
      position = sched.position,
      mode = Mode.Rated,
      conditions = sched.conditions,
      statusScoring = sched.statusScoring,
      schedule = Some(sched),
      startsAt = sched.at.plusSeconds(ThreadLocalRandom.nextInt(60)),
      description = sched.medleyShield.map(_.arenaDescriptionFull),
      trophy1st = sched.medleyShield.map(_.key),
      trophyExpiryDays = sched.trophyExpiryDays,
      // we've scheduled this tour so make bots allowed for any of our tours
      botsAllowed = true
    )
  }

  def tournamentUrl(tourId: String): String = s"https://playstrategy.org/tournament/$tourId"

  def makeId = ThreadLocalRandom.nextString(8)

  case class PastAndNext(past: List[Tournament], next: List[Tournament])

  sealed abstract class JoinResult(val error: Option[String]) {
    def ok = error.isEmpty
  }
  object JoinResult {
    case object Ok            extends JoinResult(none)
    case object WrongPassword extends JoinResult("Wrong password".some)
    case object Paused        extends JoinResult("Your pause is not over yet".some)
    case object Verdicts      extends JoinResult("Tournament restrictions".some)
    case object MissingTeam   extends JoinResult("Missing team".some)
    case object NoBotsAllowed extends JoinResult("No bots allowed".some)
    case object Disqualified  extends JoinResult("You have been disqualified from this tournament".some)
    case object Nope          extends JoinResult("Couldn't join for some reason?".some)
  }
}
