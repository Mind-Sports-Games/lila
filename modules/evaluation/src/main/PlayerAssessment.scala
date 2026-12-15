package lila.evaluation

import org.joda.time.DateTime

import lila.analyse.{ Accuracy, Analysis }
import lila.game.{ Game, Player, Pov }
import lila.user.User

import strategygames.{ GameFamily, Player as PlayerIndex }
import lila.clock.Speed

case class PlayerAssessment(
    _id: String,
    gameId: Game.ID,
    userId: User.ID,
    playerIndex: PlayerIndex,
    assessment: GameAssessment,
    date: DateTime,
    basics: PlayerAssessment.Basics,
    analysis: Statistics.IntAvgSd,
    flags: PlayerFlags,
    tcFactor: Option[Double]
)

object PlayerAssessment {

  // when you don't have computer analysis
  case class Basics(
      plyTimes: Statistics.IntAvgSd,
      hold: Boolean,
      blurs: Int,
      blurStreak: Option[Int],
      mtStreak: Boolean
  )

  private def highestChunkBlursOf(pov: Pov) =
    pov.player.blurs.booleans.sliding(12).map(_.count(identity)).max

  private val fastActionVariants =
    (GameFamily.Go().variants ++
      GameFamily.Oware().variants ++
      GameFamily.Togyzkumalak().variants ++
      GameFamily.Mangala().variants ++
      GameFamily.Flipello().variants).toSet

  private def fastActionVariantAndFastMoves(pov: Pov): Boolean =
    fastActionVariants.contains(pov.game.variant) &&
      Statistics.listAverage(
        ~pov.game.plyTimes(pov.playerIndex) map (_.roundTenths)
      ) < 15 // avg move < 1.5s

  private def highlyConsistentMoveTimeStreaksOf(pov: Pov): Boolean =
    pov.game.clock.exists(_.estimateTotalSeconds > 60) && {
      Statistics.slidingMoveTimesCvs(pov) so {
        _ exists Statistics.cvIndicatesHighlyFlatTimesForStreaks
      }
    }

  def makeBasics(pov: Pov, holdAlerts: Option[Player.HoldAlert]): PlayerAssessment.Basics = {
    import Statistics.*
    import pov.{ game, playerIndex }

    Basics(
      plyTimes = intAvgSd(~game.plyTimes(playerIndex) map (_.roundTenths)),
      blurs = game.playerBlurPercent(playerIndex),
      hold = holdAlerts.exists(_.suspicious),
      blurStreak = highestChunkBlursOf(pov).some.filter(0 <),
      mtStreak = highlyConsistentMoveTimeStreaksOf(pov)
    )
  }

  def make(pov: Pov, analysis: Option[Analysis], holdAlerts: Option[Player.HoldAlert]): PlayerAssessment = {
    import Statistics.*
    import pov.{ game, playerIndex }

    val basics = makeBasics(pov, holdAlerts)

    def blursMatter = !game.isSimul && game.hasClock

    lazy val highBlurRate: Boolean =
      blursMatter && game.playerBlurPercent(playerIndex) > 90

    lazy val moderateBlurRate: Boolean =
      blursMatter && game.playerBlurPercent(playerIndex) > 70

    val highestChunkBlurs = highestChunkBlursOf(pov)

    val highChunkBlurRate: Boolean = blursMatter && highestChunkBlurs >= 11

    val moderateChunkBlurRate: Boolean = blursMatter && highestChunkBlurs >= 8

    lazy val highlyConsistentPlyTimes: Boolean =
      game.clock.exists(_.estimateTotalSeconds > 60) && {
        plyTimeCoefVariation(pov) so cvIndicatesHighlyFlatTimes
      }

    lazy val suspiciousErrorRate: Boolean =
      analysis.exists { a =>
        listAverage(Accuracy.diffsList(pov, a)) < (game.speed match {
          case Speed.Bullet => 25
          case Speed.Blitz  => 20
          case _            => 15
        })
      }

    lazy val alwaysHasAdvantage: Boolean =
      analysis.exists { a =>
        !a.infos.exists { info =>
          info.cp.fold(info.mate.fold(false) { m =>
            m.signum == playerIndex.fold(-1, 1)
          }) { cp =>
            playerIndex.fold(cp.centipawns < -100, cp.centipawns > 100)
          }
        }
      }

    lazy val flags: PlayerFlags = PlayerFlags(
      suspiciousErrorRate,
      alwaysHasAdvantage,
      highBlurRate || highChunkBlurRate,
      moderateBlurRate || moderateChunkBlurRate,
      (highlyConsistentPlyTimes || highlyConsistentMoveTimeStreaksOf(pov)) && !fastActionVariantAndFastMoves(
        pov
      ),
      moderatelyConsistentPlyTimes(pov),
      noFastPlies(pov),
      basics.hold
    )

    val T = true
    val F = false

    def assessment: GameAssessment = {
      import GameAssessment.*
      val assessment = flags match {
        //               SF1 SF2 BLR1 BLR2 HCMT MCMT NFM Holds
        case PlayerFlags(T, _, T, _, _, _, T, _) => Cheating // high accuracy, high blurs, no fast moves
        case PlayerFlags(T, _, _, T, _, _, _, _) => Cheating // high accuracy, moderate blurs
        case PlayerFlags(T, _, _, _, T, _, _, _) => Cheating // high accuracy, highly consistent move times
        case PlayerFlags(_, _, T, _, T, _, _, _) => Cheating // high blurs, highly consistent move times

        case PlayerFlags(_, _, _, T, _, T, _, _) => LikelyCheating // moderate blurs, consistent move times
        case PlayerFlags(T, _, _, _, _, _, _, T) => LikelyCheating // Holds are bad, hmk?
        case PlayerFlags(_, T, _, _, _, _, _, T) => LikelyCheating // Holds are bad, hmk?
        case PlayerFlags(_, _, _, _, T, _, _, _) => LikelyCheating // very consistent move times
        case PlayerFlags(_, T, T, _, _, _, _, _) => LikelyCheating // always has advantage, high blurs

        case PlayerFlags(_, T, _, _, _, T, T, _) => Unclear // always has advantage, consistent move times
        case PlayerFlags(T, _, _, _, _, T, T, _) =>
          Unclear // high accuracy, consistent move times, no fast moves
        case PlayerFlags(T, _, _, F, _, F, T, _) =>
          Unclear // high accuracy, no fast moves, but doesn't blur or flat line

        case PlayerFlags(T, _, _, _, _, _, F, _) => UnlikelyCheating // high accuracy, but has fast moves

        case PlayerFlags(F, F, _, _, _, _, _, _) => NotCheating // low accuracy, doesn't hold advantage
        case _                                   => NotCheating
      }

      if (flags.suspiciousHoldAlert) assessment
      else if (~game.wonBy(playerIndex)) assessment
      else if (assessment == Cheating) LikelyCheating
      else if (assessment == LikelyCheating) Unclear
      else assessment
    }

    val tcFactor: Double = game.speed match {
      case Speed.Bullet | Speed.Blitz => 1.25
      case Speed.Rapid                => 1.0
      case Speed.Classical            => 0.6
      case _                          => 1.0
    }
    PlayerAssessment(
      _id = s"${game.id}/${playerIndex.name}",
      gameId = game.id,
      userId = ~game.player(playerIndex).userId,
      playerIndex = playerIndex,
      assessment = assessment,
      date = DateTime.now,
      basics = basics,
      analysis = intAvgSd(analysis.fold(List.empty[Int])(Accuracy.diffsList(pov, _))),
      flags = flags,
      tcFactor = tcFactor.some
    )
  }
}
