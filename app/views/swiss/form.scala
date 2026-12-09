package views.html.swiss

import play.api.data.Form

import lila.api.Context
import lila.app.templating.Environment.*
import lila.app.ui.ScalatagsTemplate.*
import lila.hub.LightTeam.TeamID
import lila.swiss.{ Swiss, SwissCondition, SwissForm }
import lila.tournament.TournamentForm
import lila.i18n.VariantKeys
import lila.variantCatalog.GameGroup

object form {

  def create(form: Form[?], teamId: TeamID)(implicit ctx: Context) =
    views.html.base.layout(
      title = "New Swiss tournament",
      moreCss = cssTag("swiss.form"),
      moreJs = jsModule("tourForm")
    ) {
      val fields = new SwissFields(form, none)
      main(cls := "page-small")(
        div(cls := "swiss__form tour__form box box-pad")(
          h1("New Swiss tournament"),
          postForm(cls := "form3", action := routes.Swiss.create(teamId))(
            form3.split(fields.name, fields.nbRounds),
            form3.split(fields.rated, fields.variant),
            form3.split(fields.mcmahon, fields.mcmahonCutoff),
            form3.split(fields.handicapped, fields.inputPlayerRatings),
            fields.backgammonPoints,
            fields.victoryPoints,
            fields.xGamesChoiceRow1,
            fields.xGamesChoiceRow2,
            form3.split(fields.drawTables, fields.perPairingDrawTables),
            fields.medley,
            fields.medleyDefaults,
            fields.medleyGameFamilies,
            fields.clockRow1,
            fields.clockRow2,
            fields.clockRow3,
            form3.split(fields.description, fields.position),
            form3.split(
              fields.roundInterval,
              fields.startsAt
            ),
            form3.split(
              fields.halfwayBreak,
              fields.minutesBeforeStartToJoin
            ),
            form3.split(
              fields.chatFor,
              fields.password
            ),
            condition(form, fields, swiss = none),
            form3.split(fields.forbiddenPairings),
            form3.globalError(form),
            form3.actions(
              a(href := routes.Team.show(teamId))(trans.cancel()),
              form3.submit(trans.createANewTournament(), icon = "g".some)
            )
          )
        )
      )
    }

  def edit(swiss: Swiss, form: Form[?])(implicit ctx: Context) =
    views.html.base.layout(
      title = swiss.name,
      moreCss = cssTag("swiss.form"),
      moreJs = jsModule("tourForm")
    ) {
      val fields = new SwissFields(form, swiss.some)
      main(cls := "page-small")(
        div(cls := "swiss__form box box-pad")(
          h1("Edit ", swiss.name),
          postForm(cls := "form3", action := routes.Swiss.update(swiss.id.value))(
            form3.split(fields.name, fields.nbRounds),
            form3.split(fields.rated, fields.variant),
            form3.split(fields.mcmahon, fields.mcmahonCutoff),
            form3.split(fields.handicapped, fields.inputPlayerRatings),
            fields.backgammonPoints,
            fields.victoryPoints,
            fields.xGamesChoiceRow1,
            fields.xGamesChoiceRow2,
            form3.split(fields.drawTables, fields.perPairingDrawTables),
            fields.medley,
            fields.medleyDefaults,
            fields.medleyGameFamilies,
            fields.clockRow1,
            fields.clockRow2,
            fields.clockRow3,
            form3.split(fields.description, fields.position),
            form3.split(
              fields.roundInterval,
              swiss.isCreated.option(fields.startsAt)
            ),
            form3.split(
              fields.halfwayBreak,
              fields.minutesBeforeStartToJoin
            ),
            form3.split(
              fields.chatFor,
              fields.password
            ),
            condition(form, fields, swiss = swiss.some),
            form3.split(fields.forbiddenPairings),
            form3.globalError(form),
            form3.actions(
              a(href := routes.Swiss.show(swiss.id.value))(trans.cancel()),
              form3.submit(trans.save(), icon = "g".some)
            )
          ),
          postForm(cls := "terminate", action := routes.Swiss.terminate(swiss.id.value))(
            submitButton(dataIcon := "j", cls := "text button button-red confirm")(
              "Cancel the tournament"
            )
          )
        )
      )
    }

  @annotation.nowarn("msg=unused")
  private def condition(form: Form[?], fields: SwissFields, swiss: Option[Swiss])(implicit ctx: Context) =
    frag(
      form3.split(
        form3.group(form("conditions.nbRatedGame.nb"), frag("Minimum rated games"), half = true)(
          form3.select(_, SwissCondition.DataForm.nbRatedGameChoices)
        ),
        (ctx.me.exists(_.hasTitle) || isGranted(_.ManageTournament)) so {
          form3.checkbox(
            form("conditions.titled"),
            frag("Only titled players"),
            help = frag("Require an official title to join the tournament").some,
            half = true
          )
        }
      ),
      form3.split(
        form3.group(form("conditions.minRating.rating"), frag("Minimum rating"), half = true)(
          form3.select(_, SwissCondition.DataForm.minRatingChoices)
        ),
        form3.group(form("conditions.maxRating.rating"), frag("Maximum weekly rating"), half = true)(
          form3.select(_, SwissCondition.DataForm.maxRatingChoices)
        )
      )
    )
}

final private class SwissFields(form: Form[?], swiss: Option[Swiss])(implicit ctx: Context) {

  private def disabledAfterStart = swiss.exists(!_.isCreated)

  def name =
    form3.group(form("name"), trans.name()) { f =>
      div(
        form3.input(f),
        small(cls := "form-help")(
          trans.safeTournamentName(),
          br,
          trans.inappropriateNameWarning(),
          br,
          trans.emptyTournamentName()
        )
      )
    }
  def nbRounds =
    form3.group(
      form("nbRounds"),
      "Number of rounds",
      help = raw("An odd number of rounds allows optimal color balance.").some,
      half = true
    )(
      form3.input(_, typ = "number")
    )

  def rated =
    frag(
      form3.checkbox(
        form("rated"),
        trans.rated(),
        help = raw("Games are rated and impact players ratings").some
      ),
      st.input(tpe := "hidden", st.name := form("rated").name, value := "false") // hack allow disabling rated
    )
  def mcmahon =
    frag(
      form3.checkbox(
        form("mcmahon.mcmahon"),
        trans.mcmahon(),
        klass = "mcmahon",
        half = true,
        help = frag(
          trans.mcmahonDefinition.txt(),
          br,
          a(href := s"${routes.Swiss.home}#mcmahon", target := "_blank")("More detail here")
        ).some
      )
    )
  def mcmahonCutoff =
    form3.group(
      form("mcmahon.mcmahonCutoff"),
      trans.mcmahonCutoff(),
      klass = "mcmahonCutoff",
      half = true,
      help = trans.mcmahonCutoffDefinition().some
    )(form3.input(_))
  def handicapped =
    frag(
      form3.checkbox(
        form("variantSettings.handicaps.handicapped"),
        trans.handicapped(),
        klass = "handicapped",
        half = true,
        help = frag(
          trans.handicappedDefinition.txt(),
          br,
          a(href := routes.Page.lonePage("handicaps"), target := "_blank")("More detail here")
        ).some
      )
    )
  def inputPlayerRatings =
    form3.group(
      form("variantSettings.handicaps.inputPlayerRatings"),
      frag("Input player ratings"),
      klass = "inputPlayerRatings",
      help = frag(
        "Input player ratings to be used for the handicapped tournament. Username and Rating per line, separated by a space."
      ).some,
      half = true
    )(form3.textarea(_)(rows := 4))
  def backgammonPoints =
    form3.group(
      form("variantSettings.backgammonPoints"),
      frag("Points"),
      klass = "backgammonPoints",
      half = true,
      help = trans.backgammonPointsDefinition().some
    )(
      form3.select(_, SwissForm.backgammonPointsChoices)
    )
  def victoryPoints =
    form3.checkbox(
      form("variantSettings.victoryPoints"),
      "Use victory points",
      klass = "victoryPoints",
      half = true,
      help = frag(
        "Score each game from 0 to 100 by the difference in Order scores, instead of 1 for a win",
        br,
        a(href := s"${routes.Swiss.home}#faqVictoryPoints", target := "_blank")("More detail here")
      ).some
    )
  def matchScore =
    frag(
      form3.checkbox(
        form("xGamesChoice.matchScore"),
        trans.isMatchScore(),
        half = true,
        help = frag(
          trans.isMatchScoreDefinition.txt(),
          br,
          a(href := s"${routes.Swiss.home}#faqMatchScore", target := "_blank")("More detail here")
        ).some
      )
    )
  def xGamesChoiceRow1 =
    form3.split(bestOfX, playX)
  def xGamesChoiceRow2 =
    form3.split(matchScore, nbGamesPerRound)
  def bestOfX =
    frag(
      form3.checkbox(
        form("xGamesChoice.bestOfX"),
        "Best of X",
        klass = "xGamesChoice",
        half = true,
        help = raw("Each round, play best of X games with opponent").some
      )
    )
  def playX =
    frag(
      form3.checkbox(
        form("xGamesChoice.playX"),
        "Play X Games",
        klass = "xGamesChoice",
        half = true,
        help = raw("Each round, play X games with opponent").some
      )
    )
  def nbGamesPerRound =
    form3.group(
      form("xGamesChoice.nbGamesPerRound"),
      "Number of games per round",
      help = raw("An odd number is best (2 is a micro-match)").some,
      half = true
    )(
      form3.input(_, typ = "number")
    )
  def medley =
    frag(
      form3.checkbox(
        form("medley"),
        trans.medley(),
        help = frag(
          trans.medleyDefinition.txt(),
          br,
          a(href := routes.Page.lonePage("medley"), target := "_blank")("More detail here")
        ).some
      )
    )
  def medleyDefaults =
    form3.split(
      onePerGameFamily,
      chessVariants,
      draughts64
    )
  def medleyGameFamilies =
    form3.split(
      medleyGameGroup(GameGroup.Chess()),
      medleyGameGroup(GameGroup.Draughts()),
      medleyGameGroup(GameGroup.LinesOfAction()),
      medleyGameGroup(GameGroup.Shogi()),
      medleyGameGroup(GameGroup.Xiangqi()),
      medleyGameGroup(GameGroup.Flipello()),
      medleyGameGroup(GameGroup.Mancala()),
      medleyGameGroup(GameGroup.Amazons()),
      medleyGameGroup(GameGroup.BreakthroughTroyka()),
      medleyGameGroup(GameGroup.Go()),
      medleyGameGroup(GameGroup.Backgammon()),
      medleyGameGroup(GameGroup.Abalone()),
      medleyGameGroup(GameGroup.Entropy()),
      medleyGameGroup(GameGroup.FiveInARow()),
      medleyGameGroup(GameGroup.Yonkoma())
    )

  private def onePerGameFamily =
    frag(
      form3.checkbox(
        form("medleyDefaults.onePerGameFamily"),
        trans.swiss.onePerGameGroup.txt(),
        klass = "medleyDefaults",
        displayed = false
      )
    )
  private def chessVariants =
    frag(
      form3.checkbox(
        form("medleyDefaults.exoticChessVariants"),
        trans.swiss.exoticChessVariants.txt(),
        klass = "medleyDefaults",
        displayed = false
      )
    )
  private def draughts64 =
    frag(
      form3.checkbox(
        form("medleyDefaults.draughts64Variants"),
        trans.swiss.draughts64Variants.txt(),
        klass = "medleyDefaults",
        displayed = false
      )
    )
  private def medleyGameGroup(gameGroup: GameGroup) =
    frag(
      form3.checkbox(
        form(s"medleyGameFamilies.${gameGroup.key}"),
        VariantKeys.gameGroupName(gameGroup),
        klass = "medleyGameFamily",
        displayed = false
      )
    )
  def variant =
    form3.group(form("variant"), trans.variant(), klass = "variant", half = true)(
      form3.selectWithOptGroups(
        _,
        translatedVariantChoicesWithVariants,
        disabled = disabledAfterStart
      )
    )

  def useByoyomi =
    frag(
      form3.checkbox(
        form("clock.useByoyomi"),
        trans.useByoyomi(),
        disabled = disabledAfterStart
      )
    )

  def useBronsteinDelay =
    frag(
      form3.checkbox(
        form("clock.useBronsteinDelay"),
        trans.useBronsteinDelay(),
        disabled = disabledAfterStart
      )
    )

  def useSimpleDelay =
    frag(form3.checkbox(form("clock.useSimpleDelay"), trans.useSimpleDelay(), disabled = disabledAfterStart))

  def clockRow1 =
    form3.split(
      form3.group(
        form("clock.limit"),
        trans.clockInitialTime(),
        half = true,
        help = frag(
          a(href := s"${routes.Page.lonePage("clocks")}", target := "_blank")("Clock details here")
        ).some
      )(
        form3.select(_, SwissForm.clockLimitChoices, disabled = disabledAfterStart)
      ),
      form3.group(form("clock.increment"), trans.clockIncrement(), klass = "clockIncrement", half = true)(
        form3.select(_, TournamentForm.clockIncrementChoices, disabled = disabledAfterStart)
      ),
      form3.group(form("clock.delay"), trans.clockDelay(), klass = "clockDelay", half = true)(
        form3.select(_, TournamentForm.clockDelayChoices, disabled = disabledAfterStart)
      )
    )
  def clockRow2 =
    form3.split(
      useByoyomi,
      useBronsteinDelay,
      useSimpleDelay
    )
  def clockRow3 =
    form3.split(
      form3.group(form("clock.byoyomi"), trans.clockByoyomi(), klass = "byoyomiClock", half = true)(
        form3.select(_, SwissForm.clockByoyomiChoices, disabled = disabledAfterStart)
      ),
      form3.group(form("clock.periods"), trans.numberOfPeriods(), klass = "byoyomiPeriods", half = true)(
        form3.select(_, TournamentForm.periodsChoices, disabled = disabledAfterStart)
      )
    )

  def roundInterval =
    form3.group(form("roundInterval"), frag("Interval between rounds"), half = true)(
      form3.select(_, SwissForm.roundIntervalChoices)
    )
  def halfwayBreak =
    form3.group(form("halfwayBreak"), frag("Interval between rounds at halfway"), half = true)(
      form3.select(_, SwissForm.halfwayBreakChoices)
    )
  def minutesBeforeStartToJoin =
    form3.group(form("minutesBeforeStartToJoin"), frag("Time before start to join"), half = true)(
      form3.select(_, SwissForm.timeBeforeStartToJoinIntervalChoices)
    )

  def description =
    form3.group(
      form("description"),
      frag("Tournament description"),
      help = frag(
        "Anything special you want to tell the participants? Try to keep it short. Markdown links are available: [name](https://url)"
      ).some,
      half = true
    )(form3.textarea(_)(rows := 4))
  def position =
    form3.group(
      form("position"),
      trans.startPosition(),
      klass = "position",
      half = true,
      help = views.html.tournament.form.positionInputHelp.some
    )(form3.input(_))
  def drawTables =
    frag(
      form3.checkbox(
        form("drawTables.drawTables"),
        "Use Draw Tables (per round)",
        klass = "drawTables",
        half = true,
        help = raw(
          "Each round of the tournament uses a randomly selected starting position from the list of IDF/ACF Draw Tables for this variant."
        ).some,
        displayed = false
      )
    )
  def perPairingDrawTables =
    frag(
      form3.checkbox(
        form("drawTables.perPairingDrawTables"),
        "Use Draw Tables (per pairing)",
        klass = "perPairingDrawTables",
        half = true,
        help = raw(
          "Each pairing of the tournament uses a randomly selected starting position from the list of IDF/ACF Draw Tables for this variant."
        ).some,
        displayed = false
      )
    )
  def startsAt =
    form3.group(
      form("startsAt"),
      frag("Tournament start date"),
      help = frag("In your own local timezone").some,
      half = true
    )(form3.flatpickr(_))

  def chatFor =
    form3.group(form("chatFor"), frag("Tournament chat"), half = true) { f =>
      form3.select(
        f,
        Seq(
          Swiss.ChatFor.NONE    -> "No chat",
          Swiss.ChatFor.LEADERS -> "Only team leaders",
          Swiss.ChatFor.MEMBERS -> "Only team members",
          Swiss.ChatFor.ALL     -> "All PlayStrategy players"
        )
      )
    }

  def password =
    form3.group(
      form("password"),
      trans.password(),
      help = trans.makePrivateTournament().some,
      half = true
    )(form3.input(_)(autocomplete := "off"))

  def forbiddenPairings =
    form3.group(
      form("forbiddenPairings"),
      frag("Forbidden pairings"),
      help = frag(
        "Usernames of players that must not play together (Siblings, for instance). Two usernames per line, separated by a space."
      ).some,
      half = true
    )(form3.textarea(_)(rows := 4))
}
