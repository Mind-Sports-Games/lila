package views.html.library

import play.api.libs.json.Json

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.common.String.html.safeJsonValue
import lila.i18n.{ I18nKeys as trans, VariantKeys }
import lila.game.MonthlyGameData

import strategygames.variant.Variant
import lila.variantCatalog.GameGroup

object home {

  def apply(
      monthlyGameData: List[MonthlyGameData],
      clockRates: (Int, Int)
      // botOrHumanGames: (Int, Int)
  )(implicit ctx: Context) =
    views.html.base.layout(
      title = trans.libraryTitle.txt(),
      moreCss = cssTag("library"),
      moreJs = frag(
        jsModule("library"),
        jsModule("chart.library"),
        embedJsUnsafeLoadThen(s"""window.libraryChartData = ${safeJsonValue(
            Json.obj(
              "freq"         -> bits.transformData(monthlyGameData),
              "i18n"         -> i18nJsObject(bits.i18nKeys),
              "variantNames" -> Json.obj(
                Variant.all.map(v =>
                  s"${v.gameFamily.id}_${v.id}" -> Json.toJsFieldJsValueWrapper(VariantKeys.variantName(v))
                )*
              ),
              "gameGroupOfFamily" -> Json.obj(
                gameGroupIdByFamilyId.map { case (fam, group) =>
                  fam -> Json.toJsFieldJsValueWrapper(group)
                }.toSeq*
              ),
              "gameGroupNames" -> Json.obj(
                GameGroup.all
                  .map(gg => s"${gg.id}" -> Json.toJsFieldJsValueWrapper(VariantKeys.gameGroupName(gg)))*
              )
            )
          )};"""),
        embedJsUnsafeLoadThen(s"""playstrategy.libraryChart(window.libraryChartData)""")
      ),
      openGraph = lila.app.ui
        .OpenGraph(
          title = trans.libraryTitle.txt(),
          url = s"$netBaseUrl${routes.Library.home.url}",
          description = trans.libraryDescription.txt()
        )
        .some,
      zoomable = true,
      canonicalPath = routes.Library.home.url.some
    )(
      main(
        id  := "library-section",
        cls := "library-all"
      )(
        h1(cls := "library-title color-choice")(trans.gameLibrary()),
        div(cls := "gamegroup-choice")(
          div(cls := "section-title")(trans.gameGroup()),
          div(cls := "gamegroup-icons")(translatedGameGroupIconChoices map { case (id, icon, hint) =>
            button(
              cls      := ("gamegroup" -> true) :: favGroupMark(favVariants)(id),
              value    := id,
              dataIcon := icon
            )(hint)
          })
        ),
        div(cls := "variants-choice hidden")(
          div(cls := "section-title")(trans.variant()),
          div(cls := "variants-icons")(translatedVariantIconChoices.filter { case (id, _, _) =>
            id != "0_3" // from position
          } map { case (id, icon, name) =>
            a(
              cls                := ("variant" -> true) :: favVariantMark(favVariants)(id),
              dataIcon           := icon,
              attr("data-value") := id,
              attr("data-gamegroup") := gameGroupValueByFamilyId.getOrElse(id.takeWhile(_ != '_'), ""),
              href                   := routes.Library.variant(variantKey(id))
            )(name)
          })
        ),
        div(id := "library_chart_area")(
          div(id := "library_chart")(canvas)
        ),
        div(cls := "library-stats-table")(
          div(cls := "library-stats-title color-choice")(
            div(dataIcon := "^"),
            h2("Overall Game Stats"),
            div(" ") // place holder to keep title centered
          ),
          bits
            .statsRow("Total Game Variants", bits.totalVariants(monthlyGameData).toString, "total-variants"),
          bits.statsRow("Total Games Played", bits.totalGames(monthlyGameData).toString, "total-games"),
          bits.statsRow(
            "Games Played Last Month",
            bits.totalGamesLastFullMonth(monthlyGameData).toString,
            "games-last-month"
          ),
          bits.statsRow("Live Games Played", clockRates._1.toString + "%", "live-games"),
          bits.statsRow("Correspondence Games Played", clockRates._2.toString + "%", "correspondence-games")
          // bits.statsRow("Human Games Played", botOrHumanGames._2.toString + "%"),
          // bits.statsRow("Bot Games Played", botOrHumanGames._1.toString + "%")
        )
      )
    )

}
