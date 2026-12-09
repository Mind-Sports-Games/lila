package lila.tournament

import play.api.i18n.Lang
import play.api.libs.json.*

import lila.common.Json.jodaWrites
import lila.rating.PerfType
import lila.user.LightUserApi
import lila.i18n.VariantKeys

import strategygames.variant.Variant
import lila.variantCatalog.perfIcon

final class ApiJsonView(lightUserApi: LightUserApi)(implicit ec: scala.concurrent.ExecutionContext) {

  import JsonView.*

  def apply(tournaments: VisibleTournaments)(implicit lang: Lang): Fu[JsObject] =
    for {
      created  <- Future.sequence(tournaments.created.map(fullJson))
      started  <- Future.sequence(tournaments.started.map(fullJson))
      finished <- Future.sequence(tournaments.finished.map(fullJson))
    } yield Json.obj(
      "created"  -> created,
      "started"  -> started,
      "finished" -> finished
    )

  def featured(tournaments: List[Tournament])(implicit lang: Lang): Fu[JsObject] =
    Future.sequence(tournaments.map(fullJson)) map { objs =>
      Json.obj("featured" -> objs)
    }

  def calendar(tournaments: List[Tournament])(implicit lang: Lang): JsObject =
    Json.obj(
      "since"       -> tournaments.headOption.map(_.startsAt.withTimeAtStartOfDay),
      "to"          -> tournaments.lastOption.map(_.finishesAt.withTimeAtStartOfDay.plusDays(1)),
      "tournaments" -> JsArray(tournaments.map(baseJson))
    )

  private def baseJson(tour: Tournament)(implicit lang: Lang): JsObject =
    Json
      .obj(
        "id"          -> tour.id,
        "createdBy"   -> tour.createdBy,
        "system"      -> "arena", // BC
        "minutes"     -> tour.minutes,
        "clock"       -> tour.clock,
        "rated"       -> tour.mode.rated,
        "fullName"    -> tour.name(),
        "nbPlayers"   -> tour.nbPlayers,
        "variant"     -> variantJson(tour.variant),
        "startsAt"    -> tour.startsAt,
        "finishesAt"  -> tour.finishesAt,
        "status"      -> tour.status.id,
        "perf"        -> perfJson(tour.perfType),
        "isMedley"    -> tour.isMedley,
        "handicapped" -> tour.handicapped
      )
      .add("medleyVariantKeys", tour.medleyVariantsInTournament.map(_.map(_.key)))
      .add("secondsToStart", tour.secondsToStart.some.filter(0 <))
      .add("hasMaxRating", tour.conditions.maxRating.isDefined)
      .add("private", tour.isPrivate)
      .add("team", tour.conditions.teamMember.isDefined || tour.isTeamBattle)
      .add("position", tour.position.map(positionJson))
      .add("schedule", tour.schedule map scheduleJson)
      .add(
        "teamBattle",
        tour.teamBattle.map { battle =>
          Json.obj(
            "teams"     -> battle.teams,
            "nbLeaders" -> battle.nbLeaders
          )
        }
      )

  def fullJson(tour: Tournament)(implicit lang: Lang): Fu[JsObject] =
    (tour.winnerId so lightUserApi.async) map { winner =>
      baseJson(tour).add("winner" -> winner.map(userJson))
    }

  private def userJson(u: lila.common.LightUser) =
    Json.obj(
      "id"    -> u.id,
      "name"  -> u.name,
      "title" -> u.title
    )

  private val perfPositions: Map[PerfType, Int] = {
    PerfType.allSpeed.filter(_.key != "correspondence") ::: PerfType.variants
  }.zipWithIndex.toMap

  private def perfJson(p: PerfType)(implicit lang: Lang) =
    Json.obj(
      "icon"     -> p.iconChar.toString,
      "key"      -> p.key,
      "name"     -> p.trans,
      "position" -> perfPositions.getOrElse(p, 0)
    )

  def variantJson(v: Variant)(implicit lang: Lang) =
    Json.obj(
      "key"      -> v.key,
      "short"    -> VariantKeys.variantShortName(v),
      "name"     -> VariantKeys.variantName(v),
      "iconChar" -> v.perfIcon.toString
    )
}
