package lila.round

import strategygames.format.{ Forsyth, Uci }
import strategygames.{
  Action,
  Board,
  GameLogic,
  CubeAction as StratCubeAction,
  DiceRoll as StratDiceRoll,
  DrawCounter as StratDrawCounter,
  Game as StratGame,
  Drop as StratDrop,
  EndTurn as StratEndTurn,
  Lift as StratLift,
  Move as StratMove,
  Pass as StratPass,
  SelectSquares as StratSelectSquares,
  Offer10 as StratOffer10,
  Swap as StratSwap,
  Swap2 as StratSwap2,
  Status,
  Undo as StratUndo
}
import lila.clock.{ Centis, ClockBase, MoveMetrics }

import actorApi.round.{ DrawNo, ForecastPlay, HumanPlay, TakebackNo, TooManyPlies }
import lila.game.actorApi.MoveGameEvent
import lila.common.Bus
import lila.game.{ Game, Pov, Progress, UciMemo }
import lila.game.Game.PlayerId
import cats.data.Validated

final private class Player(
    fishnetPlayer: lila.fishnet.FishnetPlayer,
    finisher: Finisher,
    scheduleExpiration: ScheduleExpiration,
    scheduleActionExpiration: ScheduleActionExpiration,
    uciMemo: UciMemo
)(implicit ec: scala.concurrent.ExecutionContext) {

  sealed private trait ActionResult
  private case object Flagged                                          extends ActionResult
  private case class ActionApplied(progress: Progress, action: Action) extends ActionResult

  private[round] def human(play: HumanPlay, round: RoundDuct)(
      pov: Pov
  )(implicit proxy: GameProxy): Fu[Events] =
    play match {
      case HumanPlay(_, uci, blur, lag, _, finalSquare) =>
        pov match {
          case Pov(game, _) if game.plies > Game.maxPlies =>
            round ! TooManyPlies
            fuccess(Nil)
          case Pov(game, _) if game.selectedSquaresOfferDoesNotMatchUci(uci) =>
            fufail(
              ClientError(s"$pov game selected squares (${game.selectedSquares}) doesn't match uci ($uci)")
            )
          case Pov(game, playerIndex) if game.playableBy(playerIndex) =>
            applyUci(game, uci, blur, lag, finalSquare)
              .leftMap(e => s"$pov $e")
              .fold(errs => fufail(ClientError(errs)), fuccess)
              .flatMap {
                case Flagged                         => outOfTime(game)
                case ActionApplied(progress, action) =>
                  proxy.save(progress) >>
                    postHumanOrBotPlay(round, pov, progress, action)
              }
          case Pov(game, _) if game.finished => fufail(ClientError(s"$pov game is finished"))
          case Pov(game, _) if game.aborted  => fufail(ClientError(s"$pov game is aborted"))
          case Pov(game, playerIndex) if !game.turnOf(playerIndex) =>
            fufail(ClientError(s"$pov not your turn"))
          case _ => fufail(ClientError(s"$pov move refused for some reason"))
        }
    }

  private[round] def bot(uci: Uci, round: RoundDuct)(pov: Pov)(implicit proxy: GameProxy): Fu[Events] =
    pov match {
      case Pov(game, _) if game.plies > Game.maxPlies =>
        round ! TooManyPlies
        fuccess(Nil)
      case Pov(game, _) if game.selectedSquaresOfferDoesNotMatchUci(uci) =>
        fufail(ClientError(s"$pov game selected squares (${game.selectedSquares}) doesn't match uci ($uci)"))
      case Pov(game, playerIndex) if game.playableBy(playerIndex) =>
        applyUci(game, uci, blur = false, botLag)
          .fold(errs => fufail(ClientError(errs)), fuccess)
          .flatMap {
            case Flagged                         => outOfTime(game)
            case ActionApplied(progress, action) =>
              proxy.save(progress) >> postHumanOrBotPlay(round, pov, progress, action)
          }
      case Pov(game, _) if game.finished                       => fufail(GameIsFinishedError(pov))
      case Pov(game, _) if game.aborted                        => fufail(ClientError(s"$pov game is aborted"))
      case Pov(game, playerIndex) if !game.turnOf(playerIndex) => fufail(ClientError(s"$pov not your turn"))
      case _ => fufail(ClientError(s"$pov move refused for some reason"))
    }

  private def postHumanOrBotPlay(
      round: RoundDuct,
      pov: Pov,
      progress: Progress,
      action: Action
  )(implicit proxy: GameProxy): Fu[Events] = {
    if (pov.game.hasAi) uciMemo.add(pov.game, action)
    notifyMove(action, progress.game)
    if (progress.game.finished) moveFinish(progress.game) dmap { progress.events ::: _ }
    else {
      if (progress.game.playableByAi) requestFishnet(progress.game, round)
      if (pov.opponent.isOfferingDraw) round ! DrawNo(PlayerId(pov.player.id))
      if (pov.player.isProposingTakeback) round ! TakebackNo(PlayerId(pov.player.id))
      if (progress.game.forecastable)
        (action match {
          case m: StratMove => Some(m)
          case _            => None
        }).map { move =>
          round ! ForecastPlay(move)
        }
      scheduleExpiration(progress.game)
      if (progress.game.selectSquaresPossible) scheduleActionExpiration(progress.game)
      if (!progress.game.flagEndsGame && progress.game.outoftime(withGrace = false))
        playFlaggedActions(progress.game) dmap { progress.events ::: _ }
      else playForcedPass(progress.game) dmap { progress.events ::: _ }
    }
  }

  // A Yonkoma player with no legal move has the turn skipped. The library offers that pass
  // as the situation's forced action, and it is played here at once, so that the game never
  // waits for the stuck player's client (a correspondence game, a closed tab, a bot on the API).
  private def playForcedPass(game: Game)(implicit proxy: GameProxy): Fu[Events] =
    (game.variant.gameLogic, game.situation.forcedAction) match {
      case (GameLogic.Yonkoma(), Some(pass: StratPass)) if game.playable =>
        val progress = game.update(game.stratGame.apply(pass), pass)
        proxy.save(progress) >> {
          notifyMove(pass, progress.game)
          if (progress.game.finished) moveFinish(progress.game) dmap { progress.events ::: _ }
          else fuccess(progress.events)
        }
      case _ => fuccess(Nil)
    }

  private[round] def outOfTime(game: Game)(implicit proxy: GameProxy): Fu[Events] =
    if (game.flagEndsGame) finisher.outOfTime(game)
    else playFlaggedActions(game)

  // A flagged player keeps their turns but is restricted to the flagged action, played for them
  // at once. Their clock is held at zero so increment never buys back choice; the reset at the
  // round swap is what frees them.
  private def playFlaggedActions(game: Game)(implicit proxy: GameProxy): Fu[Events] =
    game.situation.flaggedAction match {
      case Some(action) if game.playable && game.outoftime(withGrace = false) =>
        val after    = game.stratGame.apply(action)
        val progress = game.updateWith(after, holdClockAtZero(game, after, action), action)
        proxy.save(progress) >> {
          notifyMove(action, progress.game)
          if (progress.game.finished) moveFinish(progress.game) dmap { progress.events ::: _ }
          else playFlaggedActions(progress.game) dmap { progress.events ::: _ }
        }
      case _ => fuccess(Nil)
    }

  // The flagged action takes at least the time left, so the clock step hard-stops the clock. It is
  // restarted here, or the opponent's clock would never run and the stopped clock would read as
  // them being flagged too.
  private def holdClockAtZero(before: Game, after: StratGame, action: Action): Option[ClockBase] = {
    val stepped = before.clockAfter(after, action, MoveMetrics())
    if (round(before.stratGame) != round(after)) stepped
    else
      stepped.map { clock =>
        val held = clock.setRemainingTime(before.turnPlayerIndex, Centis(0))
        if (after.situation.status.isEmpty) held.start else held
      }
  }

  private def round(game: StratGame): Int =
    game.situation.board match {
      case Board.Entropy(board) => board.round
      case _                    => 0
    }

  private[round] def fishnet(game: Game, ply: Int, uci: Uci)(implicit proxy: GameProxy): Fu[Events] =
    if (game.playable && game.player.isAi && game.playedPlies == ply)
      applyUci(game, uci, blur = false, metrics = fishnetLag)
        .fold(errs => fufail(ClientError(errs)), fuccess)
        .flatMap {
          case Flagged                         => outOfTime(game)
          case ActionApplied(progress, action) =>
            proxy
              .save(progress)
              .andDo(uciMemo.add(progress.game, action))
              .andDo { val _ = lila.mon.fishnet.move(~game.aiLevel).increment() }
              .andDo(notifyMove(action, progress.game)) >> {
              if (progress.game.finished) moveFinish(progress.game) dmap { progress.events ::: _ }
              else fuccess(progress.events)
            }
        }
    else
      fufail(
        FishnetError(
          s"Not AI turn move: $uci id: ${game.id} playable: ${game.playable} player: ${game.player} hasAI: ${game.player.isAi} game.playedTurns: ${game.playedTurns} ply: $ply"
        )
      )

  private[round] def requestFishnet(game: Game, round: RoundDuct): Funit =
    game.playableByAi so {
      if (game.turnCount <= fishnetPlayer.maxTurns) fishnetPlayer(game)
      else fuccess(round ! actorApi.round.ResignAi)
    }

  private val fishnetLag = MoveMetrics(clientLag = Centis(5).some)
  private val botLag     = MoveMetrics(clientLag = Centis(10).some)

  private def applyUci(
      game: Game,
      uci: Uci,
      blur: Boolean,
      metrics: MoveMetrics,
      finalSquare: Boolean = false
  ): Validated[String, ActionResult] =
    game.stratGame.applyUci(uci, finalSquare).map { case (newStratGame, action) =>
      val clock = game.clockAfter(newStratGame, action, metrics)
      if (clock.exists(_.outOfTime(game.turnPlayerIndex, withGrace = false))) Flagged
      else ActionApplied(game.updateWith(newStratGame, clock, action, blur), action)
    }

  private def notifyMove(action: Action, game: Game): Unit = {
    import lila.hub.actorApi.round.{ CorresMoveEvent, MoveEvent, SimulMoveEvent }
    val playerIndex = action.player
    val moveEvent   = MoveEvent(
      gameId = game.id,
      fen = Forsyth.exportBoard(game.board.variant.gameLogic, game.board),
      move = action match {
        case m: StratMove           => m.toUci.keys
        case d: StratDrop           => d.toUci.uci
        case p: StratPass           => p.toUci.uci
        case l: StratLift           => l.toUci.uci
        case et: StratEndTurn       => et.toUci.uci
        case dr: StratDiceRoll      => dr.toUci.uci
        case dc: StratDrawCounter   => dc.toUci.uci
        case ca: StratCubeAction    => ca.toUci.uci
        case u: StratUndo           => u.toUci.uci
        case ss: StratSelectSquares => ss.toUci.uci
        case sw: StratSwap          => sw.toUci.uci
        case sw2: StratSwap2        => sw2.toUci.uci
        case o: StratOffer10        => o.toUci.uci
      }
    )

    // I checked and the bus doesn't do much if there's no subscriber for a classifier,
    // so we should be good here.
    // also used for targeted TvBroadcast subscription
    Bus.publish(MoveGameEvent(game, moveEvent.fen, moveEvent.move), MoveGameEvent.makeChan(game.id))

    // publish correspondence moves
    if (game.isCorrespondence && game.nonAi)
      Bus.publish(
        CorresMoveEvent(
          move = moveEvent,
          playerUserId = game.player(playerIndex).userId,
          mobilePushable = game.mobilePushable,
          alarmable = game.alarmable,
          unlimited = game.isUnlimited
        ),
        "moveEventCorres"
      )

    // publish simul moves
    for {
      simulId        <- game.simulId
      opponentUserId <- game.player(!playerIndex).userId
    } Bus.publish(
      SimulMoveEvent(move = moveEvent, simulId = simulId, opponentUserId = opponentUserId),
      "moveEventSimul"
    )
  }

  private def moveFinish(game: Game)(implicit proxy: GameProxy): Fu[Events] =
    game.status match {
      case Status.Mate            => finisher.other(game, _.Mate, game.situation.winner)
      case Status.PerpetualCheck  => finisher.other(game, _.PerpetualCheck, game.situation.winner)
      case Status.VariantEnd      => finisher.other(game, _.VariantEnd, game.situation.winner)
      case Status.SingleWin       => finisher.other(game, _.SingleWin, game.situation.winner)
      case Status.GammonWin       => finisher.other(game, _.GammonWin, game.situation.winner)
      case Status.BackgammonWin   => finisher.other(game, _.BackgammonWin, game.situation.winner)
      case Status.CubeDropped     => finisher.other(game, _.CubeDropped, game.situation.winner)
      case Status.LineOfFive      => finisher.other(game, _.LineOfFive, game.situation.winner)
      case Status.TenCaptures     => finisher.other(game, _.TenCaptures, game.situation.winner)
      case Status.ForbiddenAction => finisher.other(game, _.ForbiddenAction, game.situation.winner)
      case Status.Stalemate if !game.variant.stalemateIsDraw =>
        finisher.other(game, _.Stalemate, game.situation.winner)
      case status @ (Status.Stalemate | Status.Draw) => finisher.other(game, _ => status, None)
      case _                                         => fuccess(Nil)
    }
}
