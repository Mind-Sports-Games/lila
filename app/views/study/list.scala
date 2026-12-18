package views.html
package study

import play.api.mvc.Call

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.common.paginator.Paginator
import lila.study.{ Order, StudyTopic, StudyTopics }
import lila.study.Study.WithChaptersAndLiked
import lila.user.User

object list {

  def all(pag: Paginator[WithChaptersAndLiked], order: Order)(implicit ctx: Context) =
    layout(
      title = trans.study.allStudies.txt(),
      active = "all",
      order = order,
      pag = pag,
      searchFilter = "",
      url = o => routes.Study.all(o),
      canonical = routes.Study.allDefault().some,
      description = trans.studyHomeDescription.txt().some
    )

  def byOwner(pag: Paginator[WithChaptersAndLiked], order: Order, owner: User)(implicit ctx: Context) =
    layout(
      title = trans.study.studiesCreatedByX.txt(owner.titleUsername),
      active = "owner",
      order = order,
      pag = pag,
      searchFilter = s"owner:${owner.username}",
      url = o => routes.Study.byOwner(owner.username, o),
      canonical = routes.Study.byOwnerDefault(owner.username).some,
      modActions = bits.canUnfeature.option(bits.featureOwnerForms(owner))
    )

  def mine(pag: Paginator[WithChaptersAndLiked], order: Order, me: User, topics: StudyTopics)(implicit
      ctx: Context
  ) =
    layout(
      title = trans.study.myStudies.txt(),
      active = "mine",
      order = order,
      pag = pag,
      searchFilter = s"owner:${me.username}",
      url = o => routes.Study.mine(o),
      topics = topics.some
    )

  def mineLikes(
      pag: Paginator[WithChaptersAndLiked],
      order: Order
  )(implicit ctx: Context) =
    layout(
      title = trans.study.myFavoriteStudies.txt(),
      active = "mineLikes",
      order = order,
      pag = pag,
      searchFilter = "",
      url = o => routes.Study.mineLikes(o)
    )

  def mineMember(pag: Paginator[WithChaptersAndLiked], order: Order, me: User, topics: StudyTopics)(implicit
      ctx: Context
  ) =
    layout(
      title = trans.study.studiesIContributeTo.txt(),
      active = "mineMember",
      order = order,
      pag = pag,
      searchFilter = s"member:${me.username}",
      url = o => routes.Study.mineMember(o),
      topics = topics.some
    )

  def minePublic(pag: Paginator[WithChaptersAndLiked], order: Order, me: User)(implicit ctx: Context) =
    layout(
      title = trans.study.myPublicStudies.txt(),
      active = "minePublic",
      order = order,
      pag = pag,
      searchFilter = s"owner:${me.username}",
      url = o => routes.Study.minePublic(o)
    )

  def minePrivate(pag: Paginator[WithChaptersAndLiked], order: Order, me: User)(implicit ctx: Context) =
    layout(
      title = trans.study.myPrivateStudies.txt(),
      active = "minePrivate",
      order = order,
      pag = pag,
      searchFilter = s"owner:${me.username}",
      url = o => routes.Study.minePrivate(o)
    )

  def search(pag: Paginator[WithChaptersAndLiked], text: String)(implicit ctx: Context) =
    views.html.base.layout(
      title = text,
      // a search result is not a page of its own, and most queries find nothing
      robots = false,
      moreCss = cssTag("study.index"),
      wrapClass = "full-screen-force",
      moreJs = infiniteScrollTag
    ) {
      main(cls := "page-menu")(
        menu("search", Order.default),
        main(cls := "page-menu__content study-index box")(
          div(cls := "box__top")(
            searchForm(trans.search.search.txt(), text),
            bits.newForm()
          ),
          paginate(pag, routes.Study.search(text))
        )
      )
    }

  private[study] def paginate(pager: Paginator[WithChaptersAndLiked], url: Call)(implicit ctx: Context) =
    if (pager.currentPageResults.isEmpty)
      div(cls := "nostudies")(
        iconTag("4"),
        p(trans.study.noneYet())
      )
    else
      div(cls := "studies list infinite-scroll")(
        pager.currentPageResults.map { s =>
          div(cls := "study paginated")(bits.widget(s))
        },
        pagerNext(pager, np => addQueryParameter(url.url, "page", np))
      )

  private[study] def menu(active: String, order: Order, topics: List[StudyTopic] = Nil)(implicit
      ctx: Context
  ) = {
    val nonMineOrder = if (order == Order.Mine) Order.Hot else order
    st.aside(cls := "page-menu__menu subnav")(
      a(cls := active.active("all"), href := routes.Study.all(nonMineOrder.key))(trans.study.allStudies()),
      ctx.isAuth.option(bits.authLinks(active, nonMineOrder)),
      a(cls := List("active" -> active.startsWith("topic")), href := routes.Study.topics)("Topics"),
      topics.map { topic =>
        a(cls := active.active(s"topic:$topic"), href := routes.Study.byTopic(topic.value, order.key))(
          topic.value
        )
      },
      a(
        cls      := List("text" -> true, "active" -> (active == "whatAreStudies")),
        dataIcon := "",
        href     := routes.Page.whatAreStudies
      )(trans.study.whatAreStudies())
    )
  }

  def whatAreStudies(doc: io.prismic.Document, resolver: io.prismic.DocumentLinkResolver)(implicit
      ctx: Context
  ) =
    views.html.base.layout(
      title = ~doc.getText("pages.title"),
      moreCss = frag(cssTag("study.index"), cssTag("page")),
      wrapClass = "full-screen-force",
      openGraph = views.html.site.page.openGraphOf(doc, ctx.req.path)
    ) {
      main(cls := "page-menu")(
        menu("whatAreStudies", Order.default),
        main(cls := "page-menu__content page box box-pad")(
          views.html.site.page.pageContent(doc, resolver)
        )
      )
    }

  private[study] def searchForm(placeholder: String, value: String) =
    form(cls := "search", action := routes.Study.search(), method := "get")(
      input(name       := "q", st.placeholder := placeholder, st.value := value),
      submitButton(cls := "button", dataIcon  := "y")
    )

  private def layout(
      title: String,
      active: String,
      order: Order,
      pag: Paginator[WithChaptersAndLiked],
      url: String => Call,
      searchFilter: String,
      topics: Option[StudyTopics] = None,
      modActions: Option[Frag] = None,
      canonical: Option[Call] = None,
      description: Option[String] = None
  )(implicit ctx: Context) =
    // no openGraph: a listing turns over, and what gets shared is a study
    views.html.base.layout(
      title = title,
      // only the first page of a listing is worth indexing, and only if it holds something; the
      // rest is a crawl path into every study
      robots = netConfig.crawlable && pag.currentPage == 1 && pag.nbResults > 0,
      // every order of a listing holds the same studies: the orderless route is the one page
      canonicalPath = canonical.map(_.url),
      description = description,
      moreCss = cssTag("study.index"),
      wrapClass = "full-screen-force",
      moreJs = infiniteScrollTag
    ) {
      main(cls := "page-menu")(
        menu(active, order, topics.so(_.value)),
        main(cls := "page-menu__content study-index box")(
          div(cls := "box__top")(
            h1(cls := "offscreen")(title),
            searchForm(title, s"$searchFilter${searchFilter.nonEmpty so " "}"),
            bits.orderSelect(order, active, url),
            bits.newForm(),
            modActions
          ),
          topics map { ts =>
            div(cls := "box__pad")(
              views.html.study.topic.topicsList(ts, Order.Mine)
            )
          },
          paginate(pag, url(order.key))
        )
      )
    }
}
