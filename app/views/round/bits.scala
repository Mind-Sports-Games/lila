package views.html
package round

import strategygames.variant.Variant
import strategygames.format.FEN

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.game.{ Game, Pov }
import lila.variantCatalog.hasDetachedPocket

object bits {

  def layout(
      variant: Variant,
      title: String,
      moreJs: Frag = emptyFrag,
      openGraph: Option[lila.app.ui.OpenGraph] = None,
      moreCss: Frag = emptyFrag,
      playing: Boolean = false,
      robots: Boolean = false,
      // the player page lists the viewer's other games, which can be of any family; a spectator
      // page draws this game, and a preview of another family fetches its own sheet
      soleBoardFamily: Boolean = false
  )(body: Frag)(implicit ctx: Context) =
    views.html.base.layout(
      title = title,
      openGraph = openGraph,
      boardFamily = variant.gameFamily.key.some,
      soleBoardFamily = soleBoardFamily,
      moreJs = moreJs,
      moreCss = frag(
        cssTag {
          if (variant.hasDetachedPocket) "round.zh"
          else "round"
        },
        ctx.blind.option(cssTag("round.nvui")),
        moreCss
      ),
      playing = playing,
      robots = robots,
      zoomable = true,
      csp = defaultCsp.withPeer.some
    )(body)

  def crosstable(cross: Option[lila.game.Crosstable.WithMatchup], game: Game)(implicit ctx: Context) =
    cross map { c =>
      views.html.game.crosstable(ctx.userId.fold(c)(c.fromPov), game.id.some)
    }

  def underchat(game: Game)(implicit ctx: Context) =
    frag(
      views.html.chat.spectatorsFrag,
      isGranted(_.ViewBlurs).option(
        div(cls := "round__mod")(
          game.players.filter(p => game.playerBlurPercent(p.playerIndex) > 30) map { p =>
            div(
              playerLink(
                p,
                cssClass = s"is playerIndex-icon ${game.playerColor(p.playerIndex)}".some,
                withOnline = false,
                mod = true
              ),
              s" ${p.blurs.nb}/${game.playerTurns(p.playerIndex)} blurs ",
              strong(game.playerBlurPercent(p.playerIndex), "%")
            )
          }
          // game.players flatMap { p => p.holdAlert.map(p ->) } map {
          //   case (p, h) => div(
          //     playerLink(p, cssClass = s"is playerIndex-icon ${game.playerColor(p.playerIndex)}".some, mod = true, withOnline = false),
          //     "hold alert",
          //     br,
          //     s"(ply: ${h.ply}, mean: ${h.mean} ms, SD: ${h.sd})"
          //   )
          // }
        )
      )
    )

  // TODO: this is duplicated between here and app/views/board/bits.scala.
  private def boardExtra(variant: Variant): String = {
    val lib        = variant.gameLogic.name.toLowerCase()
    val gameFamily = variant.gameFamily.key
    variant match {
      case Variant.Draughts(v) => s"${variant.key} variant-${variant.key} ${lib} is${v.boardSize.key}"
      case _                   => s"${variant.key} variant-${variant.key} ${gameFamily}"
    }
  }

  def others(playing: List[Pov], simul: Option[lila.simul.Simul])(implicit ctx: Context) =
    frag(
      h3(
        simul.map { s =>
          span(cls := "simul")(
            a(href := routes.Simul.show(s.id))("SIMUL"),
            span(cls := "win")(s.wins, " W"),
            " / ",
            span(cls := "draw")(s.draws, " D"),
            " / ",
            span(cls := "loss")(s.losses, " L"),
            " / ",
            s.ongoing,
            " ongoing"
          )
        } getOrElse trans.currentGames(),
        "round-toggle-autoswitch" pipe { id =>
          span(cls := "move-on switcher", st.title := trans.automaticallyProceedToNextGameAfterMoving.txt())(
            label(`for` := id)(trans.autoSwitch()),
            span(cls := "switch")(form3.cmnToggle(id, id, checked = false))
          )
        }
      ),
      div(cls := "now-playing")(
        playing.partition(_.isMyTurn) pipe { case (myTurn, otherTurn) =>
          (myTurn ++ otherTurn.take(6 - myTurn.size)) take 9 map { pov =>
            a(href := routes.Round.player(pov.fullId), cls := pov.isMyTurn.option("my_turn"))(
              span(
                cls := s"mini-game mini-game--init ${boardExtra(pov.game.variant)} is2d",
                views.html.game.mini.renderState(pov)
              )(views.html.game.mini.cgWrap),
              span(cls := "meta")(
                playerText(pov.opponent, withRating = false),
                span(cls := "indicator")(
                  if (pov.isMyTurn)
                    pov.remainingSeconds
                      .fold[Frag](trans.yourTurn())(secondsFromNow(_, alwaysRelative = true))
                  else nbsp
                )
              )
            )
          }
        }
      )
    )

  private[round] def side(
      pov: Pov,
      data: play.api.libs.json.JsObject,
      tour: Option[lila.tournament.TourAndTeamVs],
      simul: Option[lila.simul.Simul],
      userTv: Option[lila.user.User] = None,
      bookmarked: Boolean,
      swissPairingGames: Option[lila.swiss.SwissPairingGames]
  )(implicit ctx: Context) =
    views.html.game.side(
      pov,
      (data \ "game" \ "initialFen").asOpt[String].map(s => FEN.apply(pov.game.board.variant.gameLogic, s)),
      tour,
      simul = simul,
      userTv = userTv,
      bookmarked = bookmarked,
      swissPairingGames
    )

  @annotation.nowarn("msg=unused")
  def roundAppPreload(pov: Pov, controls: Boolean)(implicit ctx: Context) =
    div(cls := s"round__app variant-${pov.game.variant.key}")(
      div(cls := "round__app__board main-board")(chessground(pov)),
      div(cls := "col1-rmoves-preload")
    )
}
