package lila.security

import play.api.i18n.Lang
import scalatags.Text.all.*

import lila.common.config.BaseUrl
import lila.common.EmailAddress
import lila.hub.actorApi.msg.SystemMsg
import lila.i18n.I18nKey
import lila.i18n.I18nKeys.emails as trans
import lila.user.{ User, UserRepo }
import lila.base.LilaException

final class AutomaticEmail(
    userRepo: UserRepo,
    mailer: Mailer,
    baseUrl: BaseUrl
)(implicit ec: scala.concurrent.ExecutionContext) {

  import Mailer.html.*

  val regards = """Regards,

The PlayStrategy team"""

  def welcome(user: User, email: EmailAddress, suggestions: List[AutomaticEmail.Suggestion])(implicit
      lang: Lang
  ): Funit = {
    lila.mon.email.send.welcome.increment()
    mailer.send(
      Mailer.Message(
        to = email,
        subject = trans.welcome_subject.txt(user.username),
        text = s"""
${trans.welcome_intro.txt(user.username)}

${trans.welcome_suggestions.txt()}

${suggestions.map(suggestionTxt(_)).mkString("\n")}

${trans.welcome_haveFun.txt()}

${trans.common_signature.txt()}

${Mailer.txt.serviceNote}
""",
        htmlBody = emailMessage(
          pDesc(trans.welcome_intro(user.username)),
          p(trans.welcome_suggestions()),
          ul(suggestions.map { item =>
            li(item.text(item.links.map { case (key, path) => a(href := s"$baseUrl$path")(key()) }*))
          }),
          p(trans.welcome_haveFun()),
          p(trans.common_signature()),
          serviceNote
        ).some
      )
    )
  }

  private def suggestionTxt(item: AutomaticEmail.Suggestion)(implicit lang: Lang): String = {
    val line = item.text.txt(item.links.map(_._1.txt())*)
    (s"- $line" +: item.links.map { case (_, path) => s"  $baseUrl$path" }).mkString("\n")
  }

  def onTitleSet(username: String): Funit = {
    for {
      user        <- userRepo.named(username).orFail(s"No such user $username")
      emailOption <- userRepo.email(user.id)
      title       <- fuccess(user.title).orFail("User doesn't have a title!")
      body = alsoSendAsPrivateMessage(user) { implicit lang =>
        s"""Hello,

Thank you for confirming your $title title on PlayStrategy.
It is now visible on your profile page: $baseUrl/@/${user.username}.

$regards
"""
      }
      _ <- emailOption so { email =>
        implicit val lang = userLang(user)
        mailer.send(
          Mailer.Message(
            to = email,
            subject = s"$title title confirmed on playstrategy.org",
            text = s"""
$body

${Mailer.txt.serviceNote}
""",
            htmlBody = standardEmail(body).some
          )
        )
      }
    } yield ()
  } recover { case e: LilaException =>
    logger.info(e.message)
  }

  def onBecomeCoach(user: User): Funit = {
    val body = alsoSendAsPrivateMessage(user) { implicit lang =>
      s"""Hello,

It is our pleasure to welcome you as a PlayStrategy coach.
Your coach profile awaits you on $baseUrl/coach/edit.

$regards
"""
    }
    userRepo.email(user.id) flatMap {
      _ so { email =>
        implicit val lang = userLang(user)
        mailer.send(
          Mailer.Message(
            to = email,
            subject = "Coach profile unlocked on playstrategy.org",
            text = s"""
$body

${Mailer.txt.serviceNote}
""",
            htmlBody = standardEmail(body).some
          )
        )
      }
    }
  }

  def onFishnetKey(userId: User.ID, key: String): Funit =
    for {
      user        <- userRepo.named(userId).orFail(s"No such user $userId")
      emailOption <- userRepo.email(user.id)
      body = alsoSendAsPrivateMessage(user) { implicit lang =>
        s"""Hello,

This message contains your private fishnet key. Please treat it like a password. You can use the same key on multiple machines (even at the same time), but you should not share it with anyone.

Thank you very much for your help! Thanks to you, chess lovers all around the world will enjoy swift and powerful analysis for their games.

Your key is:

$key

$regards
"""
      }
      _ <- emailOption.so { email =>
        implicit val lang = userLang(user)
        mailer.send(
          Mailer.Message(
            to = email,
            subject = "Your private fishnet key",
            text = s"""
$body

${Mailer.txt.serviceNote}
""",
            htmlBody = standardEmail(body).some
          )
        )
      }
    } yield ()

  def onAppealReply(user: User): Funit = {
    alsoSendAsPrivateMessage(user) { implicit lang =>
      s"""Hello,

      Your appeal has received a response from the moderation team, to see it click here: ${baseUrl}/appeal

$regards
"""
    }
    funit
  }

  def gdprErase(user: User): Funit = {
    val body =
      s"""Hello,

Following your request, the PlayStrategy account "${user.username}" will be fully erased in 24h from now.

$regards
"""
    userRepo.emailOrPrevious(user.id) flatMap {
      _ so { email =>
        implicit val lang = userLang(user)
        mailer.send(
          Mailer.Message(
            to = email,
            subject = "playstrategy.org account erasure",
            text = s"""
$body

${Mailer.txt.serviceNote}
""",
            htmlBody = standardEmail(body).some
          )
        )
      }
    }
  }

  def onPatronNew(user: User): Funit =
    sendAsPrivateMessageAndEmail(user)(
      subject = _ => "Thank you for supporting PlayStrategy!",
      body = _ =>
        s"""Thank you for your donation to PlayStrategy - your patronage directly goes to keeping the site running and new features coming.
As a small token of our thanks, your account now has the awesome patron wings!

$regards"""
    )

  def onPatronStop(user: User): Funit =
    sendAsPrivateMessageAndEmail(user)(
      subject = _ => "End of PlayStrategy Patron subscription",
      body = _ =>
        s"""
Thank you for your support over the last month. We appreciate all donations.
If you're still interested in supporting us in other ways, you can see non-financial ways of supporting us here $baseUrl/help/contribute.
To make a new donation, head to $baseUrl/patron

$regards"""
    )

  private def alsoSendAsPrivateMessage(user: User)(body: Lang => String): String = {
    body(userLang(user)) tap { txt =>
      lila.common.Bus.publish(SystemMsg(user.id, txt), "msgSystemSend")
    }
  }

  private def sendAsPrivateMessageAndEmail(user: User)(subject: Lang => String, body: Lang => String): Funit =
    alsoSendAsPrivateMessage(user)(body) pipe { body =>
      userRepo.email(user.id) flatMap {
        _ so { email =>
          implicit val lang = userLang(user)
          mailer.send(
            Mailer.Message(
              to = email,
              subject = subject(lang),
              text = Mailer.txt.addServiceNote(body),
              htmlBody = standardEmail(body).some
            )
          )
        }
      }
    }

  private def userLang(user: User): Lang = user.realLang | lila.i18n.defaultLang
}

object AutomaticEmail {

  case class Suggestion(text: I18nKey, links: (I18nKey, String)*)
}
