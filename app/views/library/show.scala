package views.html.library

import play.api.libs.json.Json

import strategygames.variant.Variant

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.common.String.html.safeJsonValue
import lila.i18n.{ I18nKeys as trans, VariantKeys }
import lila.game.{ Game, MonthlyGameData, Pov, WinRatePercentages }
import lila.user.User
import lila.tournament.Tournament
import lila.puzzle.{ DailyPuzzle, Puzzle }
import lila.variantCatalog.{ hasAnalysisBoard, perfIcon }

object show {

  def apply(
      variant: Variant,
      monthlyGameData: List[MonthlyGameData],
      winRates: List[WinRatePercentages],
      leaderboard: List[User.LightPerf],
      tours: List[Tournament],
      featuredGame: Option[Game] = None,
      dailyPuzzle: Option[DailyPuzzle.WithHtml] = None,
      studies: List[lila.study.Study.WithChaptersAndLiked] = Nil,
      grandPrix: List[bits.GrandPrixEdition] = Nil,
      officialTeam: Option[bits.OfficialTeam] = None
  )(implicit ctx: Context) = {
    val mso             = msoSection(variant, bits.msoEvent(variant), grandPrix)
    val showLeaderboard = leaderboard.nonEmpty || officialTeam.nonEmpty
    // the blocks go two to a row: the studies share theirs with the leaderboard when an even number of
    // blocks come before it
    val besideLeaderboard = showLeaderboard && ((if (tours.nonEmpty) 1 else 0) + mso.size) % 2 == 0
    views.html.base.layout(
      title = bits.pageTitle(variant),
      moreCss = cssTag("library"),
      moreJs = frag(
        jsModule("libraryVariant"),
        jsModule("chart.library"),
        embedJsUnsafeLoadThen(s"""playstrategy.libraryChart(${safeJsonValue(
            Json.obj(
              "freq" -> bits
                .transformData(monthlyGameData)
                .filter(_._2 == s"${variant.gameFamily.id}_${variant.id}"),
              "i18n"         -> i18nJsObject(bits.i18nKeys),
              "variantNames" -> Json.obj(
                Variant.all.map(v =>
                  s"${v.gameFamily.id}_${v.id}" -> Json.toJsFieldJsValueWrapper(VariantKeys.variantName(v))
                )*
              )
            )
          )})""")
      ),
      openGraph = lila.app.ui
        .OpenGraph(
          title = bits.pageTitle(variant),
          url = s"$netBaseUrl${routes.Library.variant(variant.key).url}",
          description = bits.pageDescription(variant)
        )
        .some,
      zoomable = true,
      canonicalPath = routes.Library.variant(variant.key).url.some,
      alternates = true
    )(
      main(
        id  := "library-section",
        cls := "library-all library-all--variant"
      )(
        div(cls := "library-header color-choice")(
          h1(cls := "library-title")(
            a(href := routes.Library.home.url, cls := "library-back", title := "back", dataIcon := "I")(),
            span(s"${VariantKeys.variantName(variant)}"),
            span(dataIcon := variant.perfIcon)()
          ),
          div(cls := "library-links")(
            a(cls := "library-rules", href := s"${routes.Page.variant(variant.key)}")(
              "Rules"
            ),
            bits.studyLink(variant).map { studyId =>
              a(cls := "library-tutorial", href := s"${routes.Study.show(studyId)}")(
                "Tutorial"
              )
            },
            views.html.board.editor.pageUrl(variant).map { url =>
              a(cls := "library-editor", href := url)("Editor")
            },
            variant.hasAnalysisBoard.option(
              a(
                cls  := "library-analysis",
                href := routes.UserAnalysis.parseArg(variant.key)
              )(
                "Analysis"
              )
            ),
            Puzzle.puzzleVariants
              .exists(_.key == variant.key)
              .option(
                a(
                  cls  := "library-puzzles",
                  href := routes.Puzzle.home(variant.key)
                )(
                  "Puzzles"
                )
              ),
            ctx.userId.map(user =>
              a(
                cls  := "library-mystats",
                href := routes.User.perfStat(user, variant.key.replace("standard", "blitz"))
              )(
                "My Stats"
              )
            )
          )
        ),
        div(cls := "start")(
          a(
            href := s"/?variant=${variant.key}#game",
            cls  := List(
              "button button-color-choice config_game" -> true
              // "disabled"                               -> currentGame.isDefined
            ),
            trans.createAGame()
          )
        ),
        (dailyPuzzle.isDefined || featuredGame.isDefined).option(
          div(cls := "library__live")(
            dailyPuzzle map { p =>
              div(cls := "library__puzzle")(
                div(cls := "color-choice title")(
                  div(dataIcon := "-"),
                  h2(trans.dailyPuzzle()),
                  div(" ")
                ),
                views.html.puzzle.embed.dailyLink(p)(using ctx.lang)
              )
            },
            featuredGame map { g =>
              div(cls := List("library__tv" -> true, "library__tv--centered" -> dailyPuzzle.isEmpty))(
                div(cls := "color-choice title")(
                  div(dataIcon := "1"),
                  h2(trans.featuredGame()),
                  div(" ")
                ),
                views.html.game.mini(Pov.naturalOrientation(g), tv = false)
              )
            }
          )
        ),
        // two per row, a lone last one full width; short blocks first, tall ones after
        div(cls := "library__blocks")(
          tours.nonEmpty.option(tournamentList(tours)),
          mso,
          showLeaderboard.option(userTopPerf(leaderboard, officialTeam)),
          studyList(variant, studies, besideLeaderboard)
        ),
        div(cls := "library-stats-table")(
          div(cls := "library-stats-title color-choice")(
            div(dataIcon := "^"),
            h2(trans.gameInfo()),
            div(" ") // place holder to keep title centered
          ),
          p(cls := "library-info__about")(
            trans.playVariantOnlineFree(bits.nameWithAlias(variant)),
            " ",
            VariantKeys.variantTitle(variant),
            "."
          ),
          bits.statsRow("Date Released", bits.releaseDateDisplay(monthlyGameData, variant)),
          bits.statsRow("Total Games Played", bits.totalGamesForVariant(monthlyGameData, variant).toString()),
          bits.statsRow(
            "Games Played Last Month",
            bits.totalGamesLastFullMonthForVariant(monthlyGameData, variant).toString()
          ),
          bits.statsRow("Average Games/Day", bits.gamesPerDay(monthlyGameData, variant)),
          bits.statsRow("Player 1 wins", bits.winRatePlayer1(variant, winRates)),
          bits.statsRow("Player 2 wins", bits.winRatePlayer2(variant, winRates)),
          bits.statsRow("Draws", bits.winRateDraws(variant, winRates))
        ),
        div(id := "library_chart_area")(
          div(id := "library_chart")(canvas)
        ),
        relatedSection(variant)
      )
    )
  }

  private def tournamentList(tours: List[Tournament])(implicit ctx: Context) =
    div(cls := "tournaments")(
      div(cls := "color-choice title")(
        div(dataIcon := "g"),
        h2(trans.openTournaments()),
        a(href := routes.Tournament.home.url, cls := "more")(trans.more(), " »")
      ),
      div(cls := "enterable_list lobby__box__content")(
        views.html.tournament.bits.enterable(tours, markFavourites = false)
      )
    )

  // the game's studies (NotableStudies), minus the tutorial linked above; six at most
  private def studyList(
      variant: Variant,
      studies: List[lila.study.Study.WithChaptersAndLiked],
      besideLeaderboard: Boolean
  )(implicit ctx: Context) = {
    val tutorial = bits.studyLink(variant)
    val others   = studies.filterNot(s => tutorial.has(s.study.id.value)).take(6)
    others.nonEmpty.option(
      div(
        cls := List("library__studies" -> true, "library__studies--beside-leaderboard" -> besideLeaderboard)
      )(
        div(cls := "color-choice title")(
          div(dataIcon := "4"),
          h2(trans.libraryStudies()),
          a(href := routes.Study.byVariantDefault(variant.key), cls := "more")(trans.more(), " »")
        ),
        div(cls := "studies")(
          others.map { s =>
            div(cls := "study")(
              views.html.study.bits.widget(s, h3),
              s.study.library.has(true).option(
                span(cls := "library__pin", dataIcon := "\ue946", title := trans.libraryStudyPinned.txt())
              )
            )
          }
        )
      )
    )
  }

  // the game it derives from, the games derived from it, then the ones merely alike
  private def relatedSection(variant: Variant)(implicit ctx: Context) = {
    val related =
      (bits.parentVariant(variant).toList ::: bits.childVariants(variant) ::: bits.relatedVariants(variant))
        .distinct
    related.nonEmpty.option {
      div(cls := "library-related")(
        h2(trans.relatedGames()),
        div(related.map { v =>
          // the plain name: searchName adds the family word ("Three-check Chess"), which a chip on a
          // page of that family does not need
          a(href := routes.Library.variant(v.key), dataIcon := v.perfIcon, cls := "text")(
            VariantKeys.variantName(v)
          )
        })
      )
    }
  }

  private def msoSection(
      variant: Variant,
      mso: Option[bits.MsoEvent],
      grandPrix: List[bits.GrandPrixEdition]
  )(implicit ctx: Context) =
    (mso.isDefined || grandPrix.nonEmpty).option {
      val name = VariantKeys.variantName(variant)
      div(cls := "library__wc")(
        div(cls := "color-choice title")(
          div(dataIcon := "g"),
          h2(mso match {
            case Some(m) if m.worldChampionship => trans.msoWorldChampionship(name)
            case Some(_)                        => trans.msoEvent(name)
            case None                           => trans.msoGrandPrixEvent(name)
          }),
          div(" ")
        ),
        p {
          val msoLink = a(href := routes.Page.lonePage("mind-sports-olympiad"))("Mind Sports Olympiad")
          def gamesLink(id: String) = a(href := routes.Study.show(id))(trans.msoGamesLink())
          val grandPrixLink: Frag =
            if (bits.hasMsoOnline(variant)) a(href := routes.Tournament.msoHistory)(trans.msoGrandPrix())
            else trans.msoGrandPrix()
          mso match {
            // the games of an event are in a study only once somebody has recorded them
            case Some(m) =>
              m.studyId match {
                case None if m.worldChampionship => trans.msoWorldChampionshipResultsOnly(name, msoLink)
                case None                        => trans.msoEventResultsOnly(name, msoLink)
                case Some(id) if m.worldChampionship =>
                  trans.msoWorldChampionshipVenue(name, msoLink, gamesLink(id), grandPrixLink)
                case Some(id) => trans.msoEventVenue(name, msoLink, gamesLink(id), grandPrixLink)
              }
            case None => trans.msoGrandPrixVenue(name, msoLink)
          }
        },
        mso.map { m =>
          frag(
            p(
              m.resultsUrl.map(url => a(href := url)(trans.msoResultsAndMedallists())),
              " · ",
              a(href := m.allEditionsUrl)(trans.msoAllEditions())
            ),
            m.others.nonEmpty.option(
              p(
                m.others
                  .map { case (code, name) => a(href := bits.resultsUrlOf(code))(name): Frag }
                  .reduce[Frag]((a, b) => frag(a, " · ", b))
              )
            )
          )
        },
        bits.hasMsoOnline(variant).option(
          p(a(href := routes.Tournament.msoHistory)(trans.msoAllTournaments()))
        )
      )
    }

  private def userTopPerf(users: List[User.LightPerf], officialTeam: Option[bits.OfficialTeam])(implicit
      ctx: Context
  ) =
    div(cls := "leaderboards")(
      div(cls := "color-choice title")(
        div(dataIcon := "U"),
        h2(trans.leaderboard()),
        div(" ") // place holder to keep title centered
        //a(href := routes.User.topNb(200, perfType.key))("More »")
      ),
      users.nonEmpty.option(ol(users map { l =>
        li(
          lightUserLink(l.user),
          l.rating
        )
      })),
      officialTeam.map { t =>
        div(cls := "leaderboards__team")(
          if (t.joined) a(href := routes.Team.show(t.id))(trans.officialTeam())
          else if (ctx.isAuth)
            postForm(action := routes.Team.join(t.id))(
              submitButton(cls := "button button-empty")(trans.joinTheOfficialTeam())
            )
          else a(cls := "button button-empty", href := routes.Team.show(t.id))(trans.joinTheOfficialTeam())
        )
      }
    )

}
