package views.html.user.show

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.rating.PerfType
import lila.user.User

object side {

  private val variants: List[PerfType] = List(
    "crazyhouse", "chess960", "kingOfTheHill", "threeCheck", "fiveCheck", "antichess", "atomic", "horde",
    "racingKings", "noCastling", "monster", "linesOfAction", "scrambledEggs", "international", "frisian",
    "frysk", "antidraughts", "breakthrough", "russian", "brazilian", "pool", "portuguese", "english",
    "dameo", "shogi", "xiangqi", "minishogi", "minixiangqi", "flipello", "flipello10", "antiflipello",
    "octagonflipello", "amazons", "breakthroughtroyka", "minibreakthroughtroyka", "oware", "togyzkumalak",
    "bestemshe", "mangala", "go9x9", "go13x13", "go19x19", "backgammon", "hyper", "nackgammon", "abalone",
    "grandabalone", "entropy", "gomoku", "pente", "renju", "yonkoma10x10", "yonkoma12x12"
  ).flatMap(PerfType(_))

  case class Ratings(favourites: List[PerfType], variants: List[PerfType], speeds: List[PerfType])

  def ratingsOf(u: User)(implicit ctx: Context): Ratings = {
    val played           = (variants ::: PerfType.allSpeed).filter(u.perfs(_).nonEmpty)
    val (mine, notMine)  = played.partition(isFav(favVariants))
    val (theirs, others) = notMine.partition(isFav(u.favVariants))
    val favourites       = mine ::: theirs
    Ratings(
      favourites = favourites,
      variants = variants.filter(others.contains),
      speeds = PerfType.allSpeed.filter(others.contains)
    )
  }

  def isFav(favs: Set[String])(pt: PerfType): Boolean = favs(PerfType.variantOf(pt).key)

  private def favClasses(u: User, pt: PerfType)(implicit ctx: Context): List[(String, Boolean)] = {
    val mine = isFav(favVariants)(pt)
    val some = !mine && isFav(u.favVariants)(pt)
    List("fav" -> (mine || some), "fav-some" -> some)
  }

  def apply(
      u: User,
      @annotation.nowarn("msg=unused") rankMap: lila.rating.UserRankMap,
      active: Option[lila.rating.PerfType],
      allGamesActive: Boolean = false
  )(implicit ctx: Context) =
    div(cls := "side sub-ratings")(
      visible(u).option(
        frag(
          div(cls := "sub-ratings__list")(list(u, active, allGamesActive)),
          a(
            cls  := "sub-ratings__all",
            href := routes.User.ratings(u.username)
          )(trans.perfStat.allRatings())
        )
      )
    )

  private def visible(u: User)(implicit ctx: Context) = !u.lame || ctx.is(u) || isGranted(_.UserModView)

  def list(u: User, active: Option[PerfType] = none, allGamesActive: Boolean = false)(implicit
      ctx: Context
  ): Frag = {

    val ratings = ratingsOf(u)

    def showNonEmptyPerf(perf: lila.rating.Perf, perfType: PerfType) =
      perf.nonEmpty.option(showPerf(perf, perfType))

    def showPerf(perf: lila.rating.Perf, perfType: PerfType) = {
      val isPuzzle = perfType.key.startsWith("puzzle")
      val fav      = if (isPuzzle) Nil else favClasses(u, perfType)
      a(
        dataIcon := perfType.iconChar,
        title    := perfType.desc,
        cls      := List("active" -> active.contains(perfType)),
        href := {
          if (isPuzzle)
            ctx.is(u).option(routes.Puzzle.dashboard(perfType.key.split("_")(1), 30, "home").url)
          else routes.User.perfStat(u.username, perfType.key).url.some
        },
        span(
          h3(cls := fav)(perfType.trans),
          st.rating(
            strong(cls := fav)(
              if (perf.glicko.clueless) frag("?")
              else frag(perf.glicko.intRating, perf.provisional.option("?"))
            ),
            " ",
            ratingProgress(perf.progress),
            " ",
            span(
              if (isPuzzle) trans.nbPuzzles(perf.nb, perf.nb.localize)
              else trans.nbGames(perf.nb, perf.nb.localize)
            )
          ) // pla-1604-hide-rank-from-player-profile-until-ranks-system-revamp rank is not properly computed (ranking col would need TTL index), and ranking system needs a revamp, so hide it for now
          // rankMap get perfType map { rank =>
          //   span(cls := "rank", title := trans.rankIsUpdatedEveryNbMinutes.pluralSameTxt(15))(
          //     trans.rankX(rank.localize)
          //   )
          // }
        ),
        iconTag("G")
      )
    }

    frag(
      List(ratings.favourites, ratings.variants, ratings.speeds)
        .filter(_.nonEmpty)
        .map(pts => frag(pts.map(pt => showPerf(u.perfs(pt), pt)), hr)),
      a(
        dataIcon := "7",
        cls      := List("all-games" -> true, "active" -> allGamesActive),
        href     := routes.User.allPerfs(u.username)
      )(
        span(h3(trans.perfStat.allGames())),
        iconTag("G")
      ),
      u.noBot.option(
        frag(
          hr,
          PerfType.allPuzzle.map[Option[Tag]](pt => showNonEmptyPerf(u.perfs.apply(pt), pt))
          // showStorm(u.perfs.storm, u),
          // showRacer(u.perfs.racer, u),
          // showStreak(u.perfs.streak, u)
        )
      )
    )
  }

/*
  private def showStorm(storm: lila.rating.Perf.Storm, user: User)(implicit lang: Lang) =
    a(
      dataIcon := '~',
      cls := List(
        "empty" -> !storm.nonEmpty
      ),
      href := routes.Storm.dashboardOf(user.username),
      span(
        h3("Puzzle Storm"),
        st.rating(
          strong(storm.score),
          storm.nonEmpty option frag(
            " ",
            span(trans.storm.xRuns.plural(storm.runs, storm.runs.localize))
          )
        )
      ),
      iconTag("G")
    )

  private def showRacer(racer: lila.rating.Perf.Racer, user: User)(implicit lang: Lang) =
    a(
      dataIcon := ',',
      cls := List(
        "empty" -> !racer.nonEmpty
      ),
      href := routes.Racer.home,
      span(
        h3("Puzzle Racer"),
        st.rating(
          strong(racer.score),
          racer.nonEmpty option frag(
            " ",
            span(trans.storm.xRuns.plural(racer.runs, racer.runs.localize))
          )
        )
      ),
      iconTag("G")
    )

  private def showStreak(streak: lila.rating.Perf.Streak, user: User)(implicit lang: Lang) =
    a(
      dataIcon := '}',
      cls := List(
        "empty" -> !streak.nonEmpty
      ),
      href := routes.Puzzle.streak,
      span(
        h3("Puzzle Streak"),
        st.rating(
          strong(streak.score),
          streak.nonEmpty option frag(
            " ",
            span(trans.storm.xRuns.plural(streak.runs, streak.runs.localize))
          )
        )
      ),
      iconTag("G")
    )
*/

}
