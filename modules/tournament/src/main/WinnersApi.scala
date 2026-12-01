package lila.tournament

import org.joda.time.DateTime
import reactivemongo.api.ReadPreference

import strategygames.variant.Variant

import lila.db.dsl.*
import Schedule.Freq
import lila.user.User
import reactivemongo.api.bson.BSONDocumentHandler

case class Winner(
    tourId: String,
    userId: String,
    tourName: String,
    date: DateTime,
    variantKeys: List[String]
)

case class FreqWinners(
    // mso21: Option[Winner],
    // msoGP: Option[Winner],
    // msoWarmUp: Option[Winner],
    introductory: Option[Winner],
    yearly: Option[Winner],
    // monthly: Option[Winner],
    shield: Option[Winner],
    groupCycle: Option[Winner],
    wildcard: Option[Winner]
    // daily: Option[Winner]
) {

  lazy val top: Option[Winner] =
    // daily.filter(_.date isAfter DateTime.now.minusHours(2)) orElse
    groupCycle.filter(_.date.isAfter(DateTime.now.minusDays(1))) orElse
      wildcard.filter(_.date.isAfter(DateTime.now.minusDays(1))) orElse
      // monthly.filter(_.date isAfter DateTime.now.minusDays(3)) orElse
      shield.filter(_.date.isAfter(DateTime.now.minusDays(3))) orElse
      yearly.filter(_.date.isAfter(DateTime.now.minusDays(28))) orElse
      // mso21.filter(_.date isAfter DateTime.now.minusDays(60)) orElse
      // msoGP.filter(_.date isAfter DateTime.now.minusDays(60)) orElse
      // msoWarmUp.filter(_.date isAfter DateTime.now.minusDays(14)) orElse
      // introductory orElse msoGP orElse mso21 orElse msoWarmUp orElse yearly orElse monthly orElse shield orElse weekly orElse daily
      introductory orElse yearly orElse shield orElse groupCycle orElse wildcard

  def userIds =
    List(introductory, yearly, shield, groupCycle, wildcard).flatten.map(_.userId)
  // List(mso21, msoGP, msoWarmUp, introductory, yearly, monthly, shield, weekly, daily).flatten.map(_.userId)
}

case class AllWinners(
    // hyperbullet: FreqWinners,
    // bullet: FreqWinners,
    // superblitz: FreqWinners,
    // blitz: FreqWinners,
    // rapid: FreqWinners,
    // elite: List[Winner],
    // marathon: List[Winner],
    annuals: List[Winner],
    yearlies: List[Winner],
    medleyShields: List[Winner],
    shields: List[Winner],
    groupCycles: List[Winner],
    wildcards: List[Winner],
    variants: Map[String, FreqWinners]
) {

  private def uniqueMedleyShields = {
    val uniques =
      medleyShields
        .map { ms => (ms, ms.tourName.split(" ").dropRight(1).mkString(" ")) }
        .groupBy { case (_, name) => name }
        .values
        .map(_.head._1)
        .toSet
    medleyShields.filter(uniques.contains(_))
  }

  /* Wildcards are deliberately absent from both lists. A wildcard is a random variant dropped
   * into a spare hour, so its winner says less than a group cycle winner's does, and the
   * homepage sidebar has room for only a handful.
   */
  lazy val top10: List[Winner] =
    annuals.take(1) ++
      yearlies.take(1) ++
      uniqueMedleyShields.take(5) ++
      shields.take(2) ++
      groupCycles.take(1)

  lazy val top20: List[Winner] =
    annuals.take(2) ++
      yearlies.take(2) ++
      uniqueMedleyShields.take(TournamentShield.MedleyShield.all.size) ++
      shields.take(20 - 6 - TournamentShield.MedleyShield.all.size max 1) ++
      groupCycles.take(2)

  // lichess top
  // lazy val top: List[Winner] = List(
  //  List(hyperbullet, bullet, superblitz, blitz, rapid).flatMap(_.top),
  //  List(elite.headOption, marathon.headOption).flatten,
  //  Variant.all.flatMap { v =>
  //    variants get v.key flatMap (_.top)
  //  }
  // ).flatten

  lazy val userIds =
    // List(hyperbullet, bullet, superblitz, blitz, rapid).flatMap(_.userIds) :::
    //  elite.map(_.userId) ::: marathon.map(_.userId) :::
    (annuals ++ yearlies ++ medleyShields ++ shields ++ groupCycles ++ wildcards).map(_.userId) ++
      variants.values.toList.flatMap(_.userIds)
}

final class WinnersApi(
    tournamentRepo: TournamentRepo,
    mongoCache: lila.memo.MongoCache.Api,
    scheduler: akka.actor.Scheduler
)(implicit ec: scala.concurrent.ExecutionContext) {

  import BSONHandlers.*
  implicit private val WinnerHandler: BSONDocumentHandler[Winner] =
    reactivemongo.api.bson.Macros.handler[Winner]
  implicit private val FreqWinnersHandler: BSONDocumentHandler[FreqWinners] =
    reactivemongo.api.bson.Macros.handler[FreqWinners]
  implicit private val AllWinnersHandler: BSONDocumentHandler[AllWinners] =
    reactivemongo.api.bson.Macros.handler[AllWinners]

  private def fetchLastFreq(freq: Freq, since: DateTime): Fu[List[Tournament]] =
    tournamentRepo.coll
      .find(
        $doc(
          "schedule.freq" -> freq.name,
          "startsAt".$gt(since.minusHours(12)),
          "winner".$exists(true)
        )
      )
      .sort($sort.desc("startsAt"))
      .cursor[Tournament](ReadPreference.secondaryPreferred)
      .list(Int.MaxValue)

  // private def firstStandardWinner(tours: List[Tournament], speed: Speed): Option[Winner] =
  //   tours
  //     .find { t =>
  //       t.variant.key == "standard" && t.schedule.exists(_.speed == speed)
  //     }
  //     .flatMap(_.winner)

  private def firstVariantWinner(tours: List[Tournament], variant: Variant): Option[Winner] =
    tours.find(_.variant == variant).flatMap(_.winner)

  private def fetchAll: Fu[AllWinners] =
    for {
      annuals  <- fetchLastFreq(Freq.Annual, DateTime.now.minusYears(2))
      yearlies <- fetchLastFreq(Freq.Yearly, DateTime.now.minusYears(1))
      // monthlies     <- fetchLastFreq(Freq.Monthly, DateTime.now.minusMonths(2))
      shields       <- fetchLastFreq(Freq.Shield, DateTime.now.minusMonths(2))
      medleyShields <- fetchLastFreq(Freq.MedleyShield, DateTime.now.minusMonths(2))
      // the longest group cycle takes about six days to come round, so a shorter
      // window would leave most variants without a winner to show
      groupCycles  <- fetchLastFreq(Freq.GroupCycle, DateTime.now.minusDays(8))
      wildcards    <- fetchLastFreq(Freq.Wildcard, DateTime.now.minusDays(8))
      // dailies       <- fetchLastFreq(Freq.Daily, DateTime.now.minusDays(2))
      // mso21         <- fetchLastFreq(Freq.MSO21, DateTime.now.minusMonths(8))
      // msoGP         <- fetchLastFreq(Freq.MSOGP, DateTime.now.minusMonths(10))
      // msoWarmUp     <- fetchLastFreq(Freq.MSOWarmUp, DateTime.now.minusWeeks(3))
      introductory <- fetchLastFreq(Freq.Introductory, DateTime.now.minusYears(1))
      // elites    <- fetchLastFreq(Freq.Weekend, DateTime.now.minusWeeks(3))
      // marathons <- fetchLastFreq(Freq.Marathon, DateTime.now.minusMonths(13))
    } yield
      // def standardFreqWinners(speed: Speed): FreqWinners =
      //  FreqWinners(
      //    yearly = firstStandardWinner(yearlies, speed),
      //    monthly = firstStandardWinner(monthlies, speed),
      //    weekly = firstStandardWinner(weeklies, speed),
      //    daily = firstStandardWinner(dailies, speed)
      //  )
      AllWinners(
        // hyperbullet = standardFreqWinners(Speed.HyperBullet),
        // bullet = standardFreqWinners(Speed.Bullet),
        // superblitz = standardFreqWinners(Speed.SuperBlitz),
        // blitz = standardFreqWinners(Speed.Blitz),
        // rapid = standardFreqWinners(Speed.Rapid),
        // elite = elites flatMap (_.winner) take 4,
        // marathon = marathons flatMap (_.winner) take 4,
        annuals = annuals.flatMap(_.winner),
        yearlies = yearlies.flatMap(_.winner),
        shields = shields.flatMap(_.winner),
        medleyShields = medleyShields.flatMap(_.winner),
        groupCycles = groupCycles.flatMap(_.winner),
        wildcards = wildcards.flatMap(_.winner),
        variants = Variant.all.view.map { v =>
          v.key -> FreqWinners(
            yearly = firstVariantWinner(yearlies, v),
            // monthly = firstVariantWinner(monthlies, v),
            shield = firstVariantWinner(shields, v),
            groupCycle = firstVariantWinner(groupCycles, v),
            wildcard = firstVariantWinner(wildcards, v),
            // daily = firstVariantWinner(dailies, v),
            // mso21 = firstVariantWinner(mso21, v),
            // msoGP = firstVariantWinner(msoGP, v),
            // msoWarmUp = firstVariantWinner(msoWarmUp, v),
            introductory = firstVariantWinner(introductory, v)
          )
        }.toMap
      )

  private val allCache = mongoCache.unit[AllWinners](
    "tournament:winner:all",
    59 minutes
  ) { loader =>
    _.refreshAfterWrite(1 hour)
      .buildAsyncFuture(loader(_ => fetchAll))
  }

  def all: Fu[AllWinners] = allCache.get {}

  // because we read on secondaries, delay cache clear
  def clearCache(tour: Tournament): Unit =
    if (tour.schedule.exists(_.freq.isDailyOrBetter)) {
      { val _ = scheduler.scheduleOnce(5.seconds) { allCache.invalidate {} } }
    }

  private[tournament] def clearAfterMarking(userId: User.ID): Funit = all map { winners =>
    if (winners.userIds contains userId) allCache.invalidate {}
  }
}

object WinnersApi {

  // val variants = Variant.all(GameLogic.Chess()).filter {
  //  case Variant.Chess(strategygames.chess.variant.Standard) |
  //      Variant.Chess(strategygames.chess.variant.FromPosition) =>
  //    false
  //  case _ => true
  // }
}
