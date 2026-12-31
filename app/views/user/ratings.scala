package views.html.user

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.user.User

object ratings {

  def apply(u: User)(implicit ctx: Context) =
    views.html.base.layout(
      title = s"${u.username} - ${trans.perfStat.allRatings.txt()}",
      robots = false,
      moreCss = cssTag("perf-stat")
    ) {
      main(cls := "page-small box all-ratings")(
        div(cls := "box__top")(
          h1(
            a(href := routes.User.show(u.username))(u.username),
            " ",
            trans.perfStat.allRatings()
          )
        ),
        div(cls := "all-ratings__list")(show.side.list(u))
      )
    }
}
