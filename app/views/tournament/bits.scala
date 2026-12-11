package views.html.tournament

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.i18n.{ I18nKeys as trans, VariantKeys }
import lila.tournament.Schedule.Freq
import lila.tournament.Tournament
import strategygames.variant.Variant

object bits {

  def notFound()(implicit ctx: Context) =
    views.html.base.layout(
      title = trans.tournamentNotFound.txt()
    ) {
      main(cls := "page-small box box-pad")(
        h1(trans.tournamentNotFound()),
        p(trans.tournamentDoesNotExist()),
        p(trans.tournamentMayHaveBeenCanceled()),
        br,
        br,
        a(href := routes.Tournament.home)(trans.returnToTournamentsHomepage())
      )
    }

  def enterable(tours: List[Tournament], markFavourites: Boolean = true)(implicit ctx: Context) = {
    val favs = if (markFavourites) favVariants else Set.empty[String]
    table(cls := "tournaments")(
      tours map { tour =>
        tr(
          td(cls := "name")(
            a(cls := "text", dataIcon := tournamentIconChar(tour), href := routes.Tournament.show(tour.id))(
              tour.name
            )
          ),
          tour.schedule.fold(td) { s =>
            td(momentFromNow(s.at))
          },
          td(tour.durationString),
          td(dataIcon := "r", cls := ("text" -> true) :: favMark(tour.variantsInTournament, favs))(
            tour.nbPlayers
          )
        )
      }
    )
  }

  def userPrizeDisclaimer(ownerId: lila.user.User.ID) =
    (!env.prizeTournamentMakers.get().value.contains(ownerId)).option(
      div(cls := "tour__prize")(
        "This tournament is NOT organized by PlayStrategy.",
        br,
        "If it has prizes, PlayStrategy is NOT responsible for paying them."
      )
    )

  def medleyGames(
      variants: List[Variant],
      tourLength: Int,
      medleyInterval: Int,
      pairingsClosedMins: Double
  )(implicit ctx: Context) =
    div(cls := "medley__info")(
      table(cls := "medley__rounds")(
        tbody(
          tr(
            td(cls := "medley__table__time__col")("Time Remaining"),
            td("Variant")
          ),
          List
            .tabulate((tourLength / medleyInterval) + 1)(n => tourLength - (n * medleyInterval))
            .filter(_ > pairingsClosedMins)
            .zip(variants)
            .map { case (i, v) =>
              tr(
                td(cls := "medley__table__time__col")(s"${i} minutes"),
                td(a(href := routes.Page.variant(v.key))(VariantKeys.variantName(v)))
              )
            }
        )
      )
    )

  private val freqKeyEntries = List(
    (Freq.GroupCycle, trans.arena.cycle, trans.arena.cycleDescription),
    (Freq.Wildcard, trans.arena.wildcard, trans.arena.wildcardDescription),
    (Freq.Shield, trans.arena.shield, trans.arena.shieldDescription),
    (Freq.Yearly, trans.arena.yearly, trans.arena.yearlyDescription)
  )

  private val userTournamentKeyEntries = List(
    ("team", trans.arena.team, trans.arena.teamDescription),
    ("public", trans.arena.public, trans.arena.publicDescription)
  )

  def freqKey(withUserTournaments: Boolean = false, favouritesToggle: Boolean = false)(implicit
      ctx: Context
  ) = {
    val entries = freqKeyEntries.map { case (freq, label, description) => (freq.name, label, description) } :::
      (if (withUserTournaments) userTournamentKeyEntries else Nil)
    div(cls := "tour-freq-key")(
      entries.map { case (swatch, label, description) =>
        span(cls := "tour-freq-key__item", title := description.txt())(
          span(cls := s"tour-freq-key__swatch $swatch"),
          label()
        )
      },
      favHighlight.filter(_ => favouritesToggle)
    )
  }

  // fades every game but the player's favourites, bound by the favHighlight script or the calendar
  def favHighlight(implicit ctx: Context): Option[Tag] =
    ctx.isAuth.option(
      button(
        tpe                  := "button",
        cls                  := "fav-highlight",
        title                := trans.highlightFavourites.txt(),
        attr("aria-pressed") := "false"
      )(
        favStar(false),
        span(cls := "fav-highlight__label")(trans.favourites()),
        span(cls := "fav-highlight__switch")
      )
    )

  def freqDescriptions(implicit ctx: Context) =
    frag(
      h2(trans.arena.whatTypesOfScheduledTournament()),
      freqKeyEntries.map { case (_, label, description) =>
        p(strong(label()), ": ", description())
      }
    )

  def jsI18n(implicit ctx: Context) = i18nJsObject(i18nKeys)

  private val i18nKeys = List(
    trans.standing,
    trans.starting,
    trans.tournamentIsStarting,
    trans.youArePlaying,
    trans.medleyVariantsXMinutesEach,
    trans.nowPairingX,
    trans.standByX,
    trans.standByXForY,
    trans.tournamentPairingsAreNowClosed,
    trans.join,
    trans.withdraw,
    trans.joinTheGame,
    trans.signIn,
    trans.averageElo,
    trans.gamesPlayed,
    trans.nbPlayers,
    trans.winRate,
    trans.berserkRate,
    trans.performance,
    trans.tournamentComplete,
    trans.movesPlayed,
    trans.turnsPlayed,
    trans.playerIndexWins,
    trans.draws,
    trans.nextXTournament,
    trans.averageOpponent,
    trans.ratedTournament,
    trans.casualTournament,
    trans.password,
    trans.arena.viewAllXTeams
  ).map(_.key)
}
