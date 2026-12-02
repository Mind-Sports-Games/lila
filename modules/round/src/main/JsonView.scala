package lila.round

import actorApi.SocketStatus
import strategygames.format.{ FEN, Forsyth }
import strategygames.dameo.format.Uci as DameoUci
import strategygames.dameo.Pos as DameoPos
import strategygames.{ Player as PlayerIndex, Pos, Situation }
import lila.clock.ClockBase
import strategygames.variant.Variant
import play.api.libs.json.*
import scala.math

import lila.common.ApiVersion
import lila.game.JsonView.*
import lila.game.{ DeadStoneOfferState, Event, Game, Player as GamePlayer, PlayerName, Pov }
import lila.pref.Pref
import lila.user.{ User, UserRepo }
import lila.variantCatalog.{ ignoreSubmitAction, playerNames }

final class JsonView(
    userRepo: UserRepo,
    userJsonView: lila.user.JsonView,
    gameJsonView: lila.game.JsonView,
    getSocketStatus: Game => Fu[SocketStatus],
    takebacker: Takebacker,
    moretimer: Moretimer,
    divider: lila.game.Divider,
    evalCache: lila.evalCache.EvalCacheApi,
    isOfferingRematch: Pov => Boolean
)(implicit ec: scala.concurrent.ExecutionContext) {

  import JsonView.*

  private def checkCount(game: Game, playerIndex: PlayerIndex) =
    (game.variant == strategygames.chess.variant.ThreeCheck || game.variant == strategygames.chess.variant.FiveCheck)
      .option(
        game.history
          .checkCount(playerIndex)
      )

  private def score(game: Game, playerIndex: PlayerIndex) =
    game.displayScore.map(_.apply(playerIndex))

  private def kingMoves(game: Game, playerIndex: PlayerIndex) =
    game.variant.frisianVariant.option(game.history.kingMoves(playerIndex))

  // TODO: in analysis mode, this will be evaluated against the last move, but we don't want to set onlyDropsVariant
  // in this case. Instead just have a return of pov.game.variant.onlyDropsVariant
  private def onlyDropsVariantForCurrentAction(pov: Pov): Boolean =
    pov.game.variant.onlyDropsVariant ||
      (pov.game.situation.canOnlyDrop &&
        !List("crazyhouse", "minishogi", "shogi", "entropy").contains(pov.game.variant.key))

  private def coordSystemForVariant(prefCoordSystem: Int, gameVariant: Variant): Int =
    gameVariant match {
      case Variant.Draughts(v) => {
        if (v.invertNumericCoords && prefCoordSystem == 0) 2
        else if (!v.draughts64Variant && prefCoordSystem == 1) 0
        else prefCoordSystem
      }
      case _ => prefCoordSystem
    }

  private def commonPlayerJson(g: Game, p: GamePlayer, user: Option[User], withFlags: WithFlags): JsObject =
    Json
      // .obj("color" -> g.variant.playerNames(p.playerIndex), "playerIndex" -> p.playerIndex.name)
      .obj(
        // "color" -> p.playerIndex.classicName,
        "playerName"  -> g.variant.playerNames(p.playerIndex),
        "playerIndex" -> p.playerIndex.name,
        "playerColor" -> g.playerColor(p.playerIndex)
      )
      .add("user" -> user.map { userJsonView.minimal(_, g.perfType) })
      .add("rating" -> p.rating)
      .add("ratingDiff" -> p.ratingDiff)
      .add("provisional" -> p.provisional)
      .add("isInputRating" -> p.isInputRating)
      .add("offeringRematch" -> isOfferingRematch(Pov(g, p)))
      .add("offeringDraw" -> p.isOfferingDraw)
      .add("offeringSelectSquares" -> p.isOfferingSelectSquares)
      .add("proposingTakeback" -> p.isProposingTakeback)
      .add("checks" -> checkCount(g, p.playerIndex))
      .add("score" -> score(g, p.playerIndex))
      .add("kingMoves" -> kingMoves(g, p.playerIndex))
      .add("berserk" -> p.berserk)
      .add("blurs" -> (withFlags.blurs so blurs(g, p)))

  def playerJson(
      pov: Pov,
      pref: Pref,
      apiVersion: ApiVersion,
      playerUser: Option[User],
      initialFen: Option[FEN],
      withFlags: WithFlags,
      nvui: Boolean
  ): Fu[JsObject] =
    getSocketStatus(pov.game) zip
      (pov.opponent.userId so userRepo.byId) zip
      takebacker.isAllowedIn(pov.game) zip
      moretimer.isAllowedIn(pov.game) map { case (((socket, opponentUser), takebackable), moretimeable) =>
        import pov.*
        Json
          .obj(
            "game"   -> gameJsonView(pov.game, initialFen),
            "player" -> {
              commonPlayerJson(pov.game, player, playerUser, withFlags) ++ Json.obj(
                "id"      -> playerId,
                "version" -> socket.version.value
              )
            }.add("onGame" -> (player.isAi || socket.onGame(player.playerIndex))),
            "opponent" -> {
              commonPlayerJson(pov.game, opponent, opponentUser, withFlags) ++ Json
                .obj(
                  // "color" -> pov.game.variant.playerNames(opponent.playerIndex),
                  // "color" -> opponent.playerIndex.classicName,
                  "playerName"  -> pov.game.variant.playerNames(opponent.playerIndex),
                  "playerIndex" -> opponent.playerIndex.name,
                  "playerColor" -> pov.game.playerColor(opponent.playerIndex),
                  "ai"          -> opponent.aiLevel
                )
                .add("isGone" -> (!opponent.isAi && socket.isGone(opponent.playerIndex)))
                .add("onGame" -> (opponent.isAi || socket.onGame(opponent.playerIndex)))
            },
            "url" -> Json.obj(
              "socket" -> s"/play/$fullId/v$apiVersion",
              "round"  -> s"/$fullId"
            ),
            "captureLength" -> captureLength(pov),
            "pref"          -> Json
              .obj(
                "animationDuration" -> animationMillis(pov, pref),
                "coords"            -> pref.coords,
                "coordSystem"       -> coordSystemForVariant(pref.coordSystem, pov.game.variant),
                "resizeHandle"      -> pref.resizeHandle,
                "replay"            -> pref.replay,
                "autoQueen"         -> (if (pov.game.variant == strategygames.chess.variant.Antichess)
                                  Pref.AutoQueen.NEVER
                                else pref.autoQueen),
                "clockTenths" -> pref.clockTenths,
                "moveEvent"   -> pref.moveEvent,
                "mancalaMove" -> (pref.mancalaMove == Pref.MancalaMove.SINGLE_CLICK),
                "playForcedAction" -> pref.playForcedAction,
                "pieceSet"    -> pref.pieceSet.map(p =>
                  Json.obj("name" -> p.name, "gameFamily" -> p.gameFamilyName)
                )
              )
              .add("is3d" -> pref.is3d)
              .add("clockBar" -> pref.clockBar)
              .add("clockSound" -> pref.clockSound)
              .add("confirmResign" -> (!nvui && pref.confirmResign == Pref.ConfirmResign.YES))
              .add("confirmPass" -> (!nvui && pref.confirmPass == Pref.ConfirmPass.YES))
              .add("confirmCubeActions" -> (!nvui && pref.confirmCubeActions == Pref.ConfirmCubeActions.YES))
              .add("keyboardMove" -> (!nvui && pref.keyboardMove == Pref.KeyboardMove.YES))
              .add("rookCastle" -> (pref.rookCastle == Pref.RookCastle.YES))
              .add("blindfold" -> pref.isBlindfold)
              .add("highlight" -> pref.highlight)
              .add("destination" -> (pref.destination && !pref.isBlindfold))
              .add("playerTurnIndicator" -> pref.playerTurnIndicator)
              .add("actionReminder" -> pref.actionReminder)
              .add("entropyPatterns" -> pref.isEntropyPatterns)
              .add("enablePremove" -> pref.premove)
              .add("showCaptured" -> pref.captured)
              .add("submitMove" -> {
                import Pref.SubmitMove.*
                (pref.submitMove match {
                  case _ if pov.game.hasAi || nvui                            => false
                  case ALWAYS                                                 => true
                  case CORRESPONDENCE_UNLIMITED if pov.game.isCorrespondence  => true
                  case CORRESPONDENCE_ONLY if pov.game.hasCorrespondenceClock => true
                  case _                                                      => false
                }) && !pov.game.variant.ignoreSubmitAction
              })
          )
          .add("clock" -> pov.game.clock.map(clockJson))
          .add("correspondence" -> pov.game.correspondenceClock)
          .add("canTakeBack" -> takebackable)
          .add("takebackable" -> takebackable)
          .add("moretimeable" -> moretimeable)
          .add("crazyhouse" -> pov.game.board.pocketData)
          .add("onlyDropsVariant" -> onlyDropsVariantForCurrentAction(pov))
          .add("hasGameScore" -> pov.game.variant.hasGameScore)
          .add("possibleMoves" -> possibleMoves(pov, apiVersion))
          .add("possibleDrops" -> possibleDrops(pov))
          .add("possibleDropsByRole" -> possibleDropsByrole(pov))
          .add("possibleLifts" -> possibleLifts(pov))
          .add("cubeActions" -> possibleCubeActions(pov))
          .add("selectMode" -> selectMode(pov))
          .add("selectedSquares" -> pov.game.metadata.selectedSquares.map(_.map(_.toString)))
          .add("deadStoneOfferState" -> pov.game.metadata.deadStoneOfferState.map(_.name))
          .add("canOnlyRollDice" -> pov.game.situation.canOnlyRollDice)
          .add("canEndTurn" -> pov.game.situation.canEndTurn)
          .add("canUndo" -> pov.game.situation.canUndo)
          .add("forcedAction" -> pov.game.situation.forcedAction.map(_.toUci.uci))
          .add("forcedTurnAction" -> pov.game.situation.forcedTurnAction.map(_.toUci.uci))
          .add("pauseSecs" -> pov.game.timeWhenPaused.millis.some)
          .add("expirationAtStart" -> pov.game.expirableAtStart.option {
            Json.obj(
              "idleMillis"   -> (nowMillis - pov.game.turnAt.getMillis),
              "millisToMove" -> pov.game.timeForFirstTurn.millis
            )
          })
          .add("expirationOnPaused" -> pov.game.expirableOnPaused.option {
            Json.obj(
              "idleMillis"   -> (nowMillis - pov.game.updatedAt.getMillis),
              "millisToMove" -> pov.game.timeWhenPaused.millis
            )
          })
      }

  private def commonWatcherJson(g: Game, p: GamePlayer, user: Option[User], withFlags: WithFlags): JsObject =
    Json
      .obj(
        // "color" -> g.variant.playerNames(p.playerIndex),
        // "color" -> p.playerIndex.classicName,
        "playerName"  -> g.variant.playerNames(p.playerIndex),
        "playerIndex" -> p.playerIndex.name,
        "playerColor" -> g.playerColor(p.playerIndex),
        "name"        -> p.name
      )
      .add("user" -> user.map { userJsonView.minimal(_, g.perfType) })
      .add("ai" -> p.aiLevel)
      .add("rating" -> p.rating)
      .add("ratingDiff" -> p.ratingDiff)
      .add("provisional" -> p.provisional)
      .add("isInputRating" -> p.isInputRating)
      .add("checks" -> checkCount(g, p.playerIndex))
      .add("score" -> score(g, p.playerIndex))
      .add("kingMoves" -> kingMoves(g, p.playerIndex))
      .add("berserk" -> p.berserk)
      .add("blurs" -> (withFlags.blurs so blurs(g, p)))

  def watcherJson(
      pov: Pov,
      pref: Pref,
      apiVersion: ApiVersion,
      me: Option[User],
      tv: Option[OnTv],
      initialFen: Option[FEN] = None,
      withFlags: WithFlags
  ) =
    getSocketStatus(pov.game) zip
      userRepo.pair(pov.player.userId, pov.opponent.userId) map { case (socket, (playerUser, opponentUser)) =>
        import pov.*
        Json
          .obj(
            "game" -> gameJsonView(game, initialFen)
              .add("plyCentis" -> (withFlags.plytimes so game.plyTimes.map(_.map(_.centis))))
              .add("division" -> withFlags.division.option(divider(game, initialFen)))
              .add("opening" -> game.opening)
              .add("importedBy" -> game.pgnImport.flatMap(_.user)),
            "clock"          -> game.clock.map(clockJson),
            "correspondence" -> game.correspondenceClock,
            "player"         -> {
              commonWatcherJson(game, player, playerUser, withFlags) ++ Json.obj(
                "version"   -> socket.version.value,
                "spectator" -> true,
                "id"        -> me.flatMap(game.player).map(_.id)
              )
            }.add("onGame" -> (player.isAi || socket.onGame(player.playerIndex))),
            "opponent" -> commonWatcherJson(game, opponent, opponentUser, withFlags).add(
              "onGame" -> (opponent.isAi || socket.onGame(opponent.playerIndex))
            ),
            "captureLength" -> captureLength(pov),
            // "orientation" -> pov.game.variant.playerNames(pov.playerIndex),
            "orientation" -> pov.playerIndex.name,
            "url"         -> Json.obj(
              "socket" -> s"/watch/$gameId/${game.variant.playerNames(playerIndex)}/v$apiVersion",
              "round"  -> s"/$gameId/${game.variant.playerNames(playerIndex)}"
            ),
            "pref" -> Json
              .obj(
                "animationDuration" -> animationMillis(pov, pref),
                "coords"            -> pref.coords,
                "coordSystem"       -> coordSystemForVariant(pref.coordSystem, game.variant),
                "resizeHandle"      -> pref.resizeHandle,
                "replay"            -> pref.replay,
                "clockTenths"       -> pref.clockTenths,
                "mancalaMove"       -> (pref.mancalaMove == Pref.MancalaMove.SINGLE_CLICK),
                "pieceSet"          -> pref.pieceSet.map(p =>
                  Json.obj("name" -> p.name, "gameFamily" -> p.gameFamilyName)
                )
              )
              .add("is3d" -> pref.is3d)
              .add("clockBar" -> pref.clockBar)
              .add("highlight" -> pref.highlight)
              .add("destination" -> (pref.destination && !pref.isBlindfold))
              .add("playerTurnIndicator" -> false)
              .add("actionReminder" -> false)
              .add("entropyPatterns" -> pref.isEntropyPatterns)
              .add("rookCastle" -> (pref.rookCastle == Pref.RookCastle.YES))
              .add("showCaptured" -> pref.captured),
            "evalPut" -> JsBoolean(me.so(evalCache.shouldPut))
          )
          .add("evalPut" -> me.so(evalCache.shouldPut))
          .add("tv" -> tv.collect { case OnPlayStrategyTv(channel, flip) =>
            Json.obj("channel" -> channel, "flip" -> flip)
          })
          .add("userTv" -> tv.collect { case OnUserTv(userId) =>
            Json.obj("id" -> userId)
          })
          .add("onlyDropsVariant" -> onlyDropsVariantForCurrentAction(pov))
          .add("hasGameScore" -> pov.game.variant.hasGameScore)
          .add("cubeActions" -> possibleCubeActions(pov))
      }

  def userAnalysisJson(
      pov: Pov,
      pref: Pref,
      initialFen: Option[FEN],
      orientation: PlayerIndex,
      owner: Boolean,
      me: Option[User],
      division: Option[strategygames.Division] = none
  ) = {
    import pov.*
    val fen = Forsyth.>>(game.variant.gameLogic, game.stratGame)
    Json
      .obj(
        "game" -> Json
          .obj(
            "id"           -> gameId,
            "lib"          -> game.variant.gameLogic.id,
            "variant"      -> game.variant,
            "opening"      -> game.opening,
            "initialFen"   -> (initialFen | game.variant.initialFen),
            "fen"          -> fen,
            "plies"        -> game.plies,
            "turns"        -> game.turnCount,
            "player"       -> game.activePlayerIndex.name,
            "status"       -> game.status,
            "gameFamily"   -> game.variant.gameFamily.key,
            "gameFamilyId" -> game.variant.gameFamily.id,
            "pointValue"   -> game.pointValue
          )
          .add("division", division)
          .add("winner", game.winner.map(_.playerIndex.name))
          .add("winnerPlayer", game.winner.map(w => PlayerName(game, w.playerIndex))),
        "player" -> Json.obj(
          "id"          -> owner.option(pov.playerId),
          "playerName"  -> game.variant.playerNames(playerIndex),
          "playerIndex" -> playerIndex.name,
          "playerColor" -> game.playerColor(playerIndex)
        ),
        "opponent" -> Json.obj(
          "playerName"  -> game.variant.playerNames(opponent.playerIndex),
          "playerIndex" -> opponent.playerIndex.name,
          "playerColor" -> game.playerColor(opponent.playerIndex),
          "ai"          -> opponent.aiLevel
        ),
        "orientation" -> orientation.name,
        "pref"        -> Json
          .obj(
            "animationDuration" -> animationMillis(pov, pref),
            "coords"            -> pref.coords,
            "coordSystem"       -> coordSystemForVariant(pref.coordSystem, game.variant),
            "moveEvent"         -> pref.moveEvent,
            "mancalaMove"       -> (pref.mancalaMove == Pref.MancalaMove.SINGLE_CLICK),
            "pieceSet" -> pref.pieceSet.map(p => Json.obj("name" -> p.name, "gameFamily" -> p.gameFamilyName))
          )
          .add("rookCastle" -> (pref.rookCastle == Pref.RookCastle.YES))
          .add("is3d" -> pref.is3d)
          .add("highlight" -> pref.highlight)
          .add("destination" -> (pref.destination && !pref.isBlindfold))
          .add("playerTurnIndicator" -> false)
          .add("actionReminder" -> false)
          .add("entropyPatterns" -> pref.isEntropyPatterns),
        "path"             -> pov.game.plies,
        "gameRecordFormat" -> pov.game.gameRecordFormat,
        "userAnalysis"     -> true
      )
      .add("evalPut" -> me.so(evalCache.shouldPut))
      .add("possibleDropsByRole" -> possibleDropsByrole(pov))
      .add("onlyDropsVariant" -> onlyDropsVariantForCurrentAction(pov))
      .add("hasGameScore" -> pov.game.variant.hasGameScore)
      .add("cubeActions" -> possibleCubeActions(pov))
  }

  private def blurs(game: Game, player: lila.game.Player) =
    player.blurs.nonEmpty option {
      blursWriter.writes(player.blurs) +
        ("percent" -> JsNumber(game.playerBlurPercent(player.playerIndex)))
    }

  private def clockJson(clock: ClockBase): JsObject =
    clockWriter.writes(clock) + ("moretime" -> JsNumber(
      actorApi.round.Moretime.defaultDuration.toSeconds
    ))

  private def possibleMoves(pov: Pov, apiVersion: ApiVersion): Option[JsValue] =
    (pov.game.situation, pov.game.variant) match {
      // TODO: The Draughts specific logic should be pushed into strategygames
      // and should be ready to go now validMoves handles this ghosts logic internally
      // see Situation.Draughts.destinations
      case (Situation.Chess(_), Variant.Chess(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Draughts(situation), Variant.Draughts(variant)) =>
        (pov.game.playableBy(pov.player)) option {
          if (situation.ghosts > 0) {
            val move    = pov.game.actionStrs(pov.game.actionStrs.length - 1)(0)
            val destPos = variant.boardSize.pos.posAt(move.substring(move.lastIndexOf('x') + 1))
            destPos match {
              case Some(dest) =>
                Event.PossibleMoves.json(
                  Map(Pos.Draughts(dest) -> situation.destinationsFrom(dest).map(Pos.Draughts.apply)),
                  apiVersion
                )
              case _ =>
                Event.PossibleMoves.json(
                  situation.allDestinations.map { case (p, lp) =>
                    (Pos.Draughts(p), lp.map(Pos.Draughts.apply))
                  },
                  apiVersion
                )
            }
          } else
            Event.PossibleMoves.json(
              situation.allDestinations.map { case (p, lp) =>
                (Pos.Draughts(p), lp.map(Pos.Draughts.apply))
              },
              apiVersion
            )
        }
      case (Situation.FairySF(_), Variant.FairySF(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Samurai(_), Variant.Samurai(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Togyzkumalak(_), Variant.Togyzkumalak(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Go(_), Variant.Go(_))                 => None
      case (Situation.Backgammon(_), Variant.Backgammon(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Abalone(_), Variant.Abalone(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Dameo(_), Variant.Dameo(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.Entropy(_), Variant.Entropy(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case (Situation.FiveInARow(_), Variant.FiveInARow(_)) => None
      case (Situation.Yonkoma(_), Variant.Yonkoma(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleMoves.json(pov.game.situation.destinations, apiVersion))
      case _ => sys.error("Mismatch of types for possibleMoves")
    }

  private def possibleDropsByrole(pov: Pov): Option[JsValue] =
    (pov.game.situation, pov.game.variant) match {
      case (Situation.Chess(_), Variant.Chess(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.FairySF(_), Variant.FairySF(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.Samurai(_), Variant.Samurai(_))           => None
      case (Situation.Togyzkumalak(_), Variant.Togyzkumalak(_)) => None
      case (Situation.Go(_), Variant.Go(_))                     =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.Backgammon(_), Variant.Backgammon(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.Abalone(_), Variant.Abalone(_))   => None
      case (Situation.Dameo(_), Variant.Dameo(_))       => None
      case (Situation.Draughts(_), Variant.Draughts(_)) => None
      case (Situation.Entropy(_), Variant.Entropy(_))   =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.FiveInARow(_), Variant.FiveInARow(_)) =>
        pov.game
          .playableBy(pov.player)
          .option(Event.PossibleDropsByRole.json(pov.game.situation.dropsByRole.getOrElse(Map.empty)))
      case (Situation.Yonkoma(_), Variant.Yonkoma(_)) => None
      case _ => sys.error("Mismatch of types for possibleDropsByrole")
    }

  private def possibleDrops(pov: Pov): Option[JsValue] =
    (pov.game.playableBy(pov.player)) so {
      pov.game.situation.drops map { drops =>
        JsString(drops.map(_.key).mkString)
      }
    }

  private def possibleLifts(pov: Pov): Option[JsValue] =
    (pov.game.playableBy(pov.player)) option { JsString(pov.game.situation.lifts.map(_.pos.key).mkString) }

  private def possibleCubeActions(pov: Pov): Option[JsValue] =
    (pov.game.situation, pov.game.variant) match {
      case (Situation.Backgammon(_), Variant.Backgammon(_)) => {
        Some(JsString(pov.game.situation.cubeActions.map(_.interaction).map(_.name).mkString(",")))
      }
      case _ => None
    }

  private def selectMode(pov: Pov): Boolean =
    pov.game.situation match {
      case Situation.Go(s) =>
        s.canSelectSquares && (
          (pov.game.turnOf(pov.player) && !pov.player.isOfferingSelectSquares)
            ||
              pov.opponent.isOfferingSelectSquares
        ) && !pov.game.deadStoneOfferState.map(_.is(DeadStoneOfferState.RejectedOffer)).contains(true)
      case _ => false
    }

  // draughts and dameo
  private def captureLength(pov: Pov): Int =
    (pov.game.situation, pov.game.variant) match {
      case (Situation.Draughts(situation), Variant.Draughts(variant)) =>
        if (situation.ghosts > 0) {
          val move    = pov.game.actionStrs(pov.game.actionStrs.length - 1)(0)
          val destPos = variant.boardSize.pos.posAt(move.substring(move.lastIndexOf('x') + 1))
          destPos match {
            case Some(dest) => ~situation.captureLengthFrom(dest)
            case _          => situation.allMovesCaptureLength
          }
        } else situation.allMovesCaptureLength
      case (Situation.Dameo(situation), Variant.Dameo(_)) => {
        if (situation.ghosts > 0) {
          val action = pov.game.actionStrs(pov.game.actionStrs.length - 1)
          val move   = action(action.length - 1)
          move match {
            case DameoUci.Move.moveR(_, dest, _) => {
              val posStr = DameoPos.fromKey(dest)
              posStr match {
                case Some(pos) => ~situation.captureLengthFrom(pos)
                case _         => situation.allMovesCaptureLength
              }
            }
            case _ =>
              situation.allMovesCaptureLength
          }
        } else situation.allMovesCaptureLength
      }
      case _ => 0
    }

  private def animationMillis(pov: Pov, pref: Pref) =
    pref.animationMillis * {
      if (pov.game.finished) 1
      else math.max(0, math.min(1.2, ((pov.game.estimateTotalTime - 60) / 60) * 0.2))
    }
}

object JsonView {

  case class WithFlags(
      opening: Boolean = false,
      plytimes: Boolean = false,
      division: Boolean = false,
      clocks: Boolean = false,
      blurs: Boolean = false
  )
}
