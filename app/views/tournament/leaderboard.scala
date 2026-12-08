package views.html.tournament

import play.api.i18n.Lang

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.rating.PerfType
import lila.i18n.VariantKeys

import strategygames.variant.Variant
import lila.variantCatalog.perfIcon

object leaderboard {

  private def freqWinner(w: lila.tournament.Winner, freq: String)(implicit lang: Lang) =
    li(
      userIdLink(w.userId.some),
      a(title := w.tourName, href := routes.Tournament.show(w.tourId))(freq)
    )

  private def freqWinners(
      fws: lila.tournament.FreqWinners,
      perfIcon: Char,
      name: String,
      fav: List[(String, Boolean)]
  )(implicit lang: Lang) =
    st.section(
      cls := List("tournament-leaderboards__item fav-item" -> true, "favourite" -> fav.contains("fav" -> true))
    )(
      h2(cls := ("text" -> true) :: fav, dataIcon := perfIcon)(name),
      ul(
        fws.yearly.map { w =>
          freqWinner(w, "Yearly")
        },
        // fws.monthly.map { w =>
        //  freqWinner(w, "Monthly")
        // },
        fws.shield.map { w =>
          freqWinner(w, "Shield")
        },
        fws.groupCycle.map { w =>
          freqWinner(w, "Group Cycle")
        },
        fws.wildcard.map { w =>
          freqWinner(w, "Wildcard")
        },
        // fws.daily.map { w =>
        //  freqWinner(w, "Daily")
        // },
        // fws.mso21.map { w =>
        //  freqWinner(w, "MSO 2021")
        // },
        // fws.msoGP.map { w =>
        //  freqWinner(w, "MSO Grand Prix")
        // },
        fws.introductory.map { w =>
          freqWinner(w, "Introductory")
        }
      )
    )

  def apply(winners: lila.tournament.AllWinners)(implicit ctx: Context) = {
    val favs = favVariants
    views.html.base.layout(
      title = "Tournament leaderboard",
      moreCss = cssTag("tournament.leaderboard"),
      moreJs = frag(ctx.isAuth.option(jsModule("favHighlight"))),
      wrapClass = "full-screen-force"
    ) {
      /*def eliteWinners =
        section(
          h2(cls := "text", dataIcon := "C")("Elite Arena"),
          ul(
            winners.elite.map { w =>
              li(
                userIdLink(w.userId.some),
                a(title := w.tourName, href := routes.Tournament.show(w.tourId))(showDate(w.date))
              )
            }
          )
        )

      def marathonWinners =
        section(
          h2(cls := "text", dataIcon := "\\")("Marathon"),
          ul(
            winners.marathon.map { w =>
              li(
                userIdLink(w.userId.some),
                a(title := w.tourName, href := routes.Tournament.show(w.tourId))(
                  w.tourName.replace(" Marathon", "")
                )
              )
            }
          )
        )*/
      main(cls := "page-menu")(
        views.html.user.bits.communityMenu("tournament"),
        div(cls := "page-menu__content box box-pad")(
          div(cls := "fav-highlight-head")(h1("Tournament winners"), bits.favHighlight),
          div(cls := "tournament-leaderboards")(
            /*eliteWinners,
            freqWinners(winners.hyperbullet, PerfType.orDefaultSpeed("bullet"), "HyperBullet"),
            freqWinners(winners.bullet, PerfType.orDefaultSpeed("bullet"), "Bullet"),
            freqWinners(winners.superblitz, PerfType.orDefaultSpeed("blitz"), "SuperBlitz"),
            freqWinners(winners.blitz, PerfType.orDefaultSpeed("blitz"), "Blitz"),
            freqWinners(winners.rapid, PerfType.orDefaultSpeed("rapid"), "Rapid"),
            marathonWinners,*/
            Variant.all.map { v =>
              val fav = favMark(List(v), favs)
              v.key match {
                case "standard" =>
                  winners.variants
                    .get("standard")
                    .map { w =>
                      freqWinners(w, v.perfIcon, VariantKeys.variantName(v), fav)
                    }
                    .some
                case _ =>
                  PerfType.byVariant(v).map { pt =>
                    winners.variants.get(pt.key).map { w =>
                      freqWinners(w, pt.iconChar, VariantKeys.variantName(v), fav)
                    }
                  }
              }
            }
          )
        )
      )
    }
  }
}
