import com.typesafe.sbt.packager.Keys.{ bashScriptExtraDefines, scriptClasspath }
import play.sbt.PlayCommands
import play.sbt.PlayInternalKeys.playDependencyClasspath
import play.sbt.routes.RoutesKeys

import BuildSettings._
import Dependencies._

lazy val root = Project("lila", file("."))
  .enablePlugins(JavaServerAppPackaging, RoutesCompiler)
  .dependsOn(api)
  .aggregate(api)
  .settings(buildSettings)

// shorter prod classpath
scriptClasspath             := Seq("*")
maintainer                  := "contact@playstrategy.org"
Compile / resourceDirectory := baseDirectory.value / "conf"
Compile / sourceDirectory   := baseDirectory.value / "app"
Compile / scalaSource       := baseDirectory.value / "app"
Universal / sourceDirectory := baseDirectory.value / "dist"
Compile / mainClass         := Some("lila.app.Lila")
// settings previously supplied by the PlayScala plugin
shellPrompt             := PlayCommands.playPrompt
playDependencyClasspath := (Runtime / externalDependencyClasspath).value
bashScriptExtraDefines += "addJava \"-Duser.dir=$(realpath \"$(cd \"${app_home}/..\"; pwd -P)\"  $(is_cygwin && echo \"fix\"))\"\n"
Compile / RoutesKeys.routes / sources ++= {
  val dirs = (Compile / unmanagedResourceDirectories).value
  (dirs * "routes").get ++ (dirs * "*.routes").get
}
Compile / RoutesKeys.generateReverseRouter := false
Compile / RoutesKeys.generateForwardRouter := true

ThisBuild / evictionErrorLevel := Level.Warn

// Override Play library versions from the sbt plugin (plugin is 1.26, libraries are 3.22)
val playLibVersion = "2.8.18-lila_3.22"
ThisBuild / dependencyOverrides ++= Seq(
  "com.typesafe.play" %% "play"                  % playLibVersion,
  "com.typesafe.play" %% "play-server"           % playLibVersion,
  "com.typesafe.play" %% "play-netty-server"     % playLibVersion,
  "com.typesafe.play" %% "play-logback"          % playLibVersion,
  "com.typesafe.play" %% "play-streams"          % playLibVersion,
  "com.typesafe.play" %% "play-java"             % playLibVersion,
  "com.typesafe.play" %% "play-guice"            % playLibVersion,
  "com.typesafe.play" %% "play-akka-http-server" % playLibVersion,
  "com.typesafe.play" %% "filters-helpers"       % playLibVersion
)

// Exclude Scala 2.13 version and force Scala 3 version
ThisBuild / excludeDependencies += "org.scala-lang.modules"  % "scala-java8-compat_2.13"
ThisBuild / dependencyOverrides += "org.scala-lang.modules" %% "scala-java8-compat" % "1.0.2"

// Align jackson-module-scala with the jackson-databind version pulled transitively
// (scrimage and others bump jackson-databind to 2.16.0, but akka ships jackson-module-scala 2.14.3
// which enforces a strict databind version match at runtime).
ThisBuild / dependencyOverrides += "com.fasterxml.jackson.module" %% "jackson-module-scala" % "2.16.0"

// org.lz4:lz4-java:1.8.1 is the highest version under the archived group ID; its POM relocates to
// at.yawk.lz4:lz4-java. The second override forces the actual resolved jar to 1.10.1, which fixes
// both CVE-2025-12183 (OOB read/DoS) and the follow-on buffer-disclosure CVE (Java decompressor
// leaking previous buffer contents). JNI-based decompressors are unaffected, but the Java
// implementations used via the Play framework and lichess modules are.
ThisBuild / dependencyOverrides += "org.lz4"     % "lz4-java" % "1.8.1"
ThisBuild / dependencyOverrides += "at.yawk.lz4" % "lz4-java" % "1.10.1"

// All netty 4.2.x modules are pinned to one version: a patch-level override on a single module
// (e.g. netty-handler) against older netty-common/netty-buffer risks NoSuchMethodError at boot.
// netty-codec-dns 4.2.16.Final+ also fixes a memory leak in the DNS record decoder on malformed names.
val netty42Version = "4.2.17.Final"
ThisBuild / dependencyOverrides ++= Seq(
  "netty-buffer", "netty-common", "netty-codec-base", "netty-codec-dns", "netty-resolver",
  "netty-transport", "netty-transport-classes-epoll", "netty-transport-native-unix-common"
).map("io.netty" % _ % netty42Version)

// Force netty epoll transport to 4.2.15.Final+ to fix two CVEs:
//   - Stale channels + CPU busy-loop when a TCP connection receives RST after half-close (< 4.2.13)
//   - netty_unix_socket_recvFd allocates a 24-byte control buffer; a peer sending SCM_RIGHTS with two
//     fds fits exactly (no MSG_CTRUNC), so the kernel installs both fds but the cmsg_len check
//     (expects 20 bytes) skips reading them — leaking two fds per recvmsg call until EAGAIN.
//     Reachable only via DomainSocketReadMode.FILE_DESCRIPTORS (non-default). (< 4.2.15)
ThisBuild / dependencyOverrides += "io.netty" % "netty-transport-native-epoll" % netty42Version

// Force netty-codec to 4.1.133.Final+ to fix CVE: Lz4FrameDecoder trusts untrusted decompressedLength
// header field and pre-allocates up to 32 MB per block before decompressing — 21-byte payload
// triggers full allocation, enabling memory exhaustion DoS.
// 4.1.136.Final fixes an infinite loop in the Bzip2Decoder RLE state machine.
ThisBuild / dependencyOverrides += "io.netty" % "netty-codec" % "4.1.137.Final"

// Force netty-codec-http to 4.1.133.Final+ to fix two CVEs:
//   - Request-smuggling: misparses quoted strings in chunked transfer encoding extensions (< 4.1.132)
//   - Decompression bomb: HttpContentDecompressor.maxAllocation limit silently ignored for Brotli/
//     zstd/snappy, allowing unbounded memory allocation via Content-Encoding: br (< 4.1.133).
//     DelegatingDecompressorFrameListener (HTTP/2) has the same gap.
// 4.1.135-4.1.137 fix HttpObjectDecoder skipping arbitrary leading control characters before the
// request line (reachable: play-netty-server uses HttpRequestDecoder), plus SPDY, CORS,
// HttpContentEncoder, WebSocket V07/V08 and HttpPostRequestEncoder issues that Play does not use.
// Staying on 4.1.x intentionally — play-netty-server 2.8.18 was built against 4.1.x codec APIs.
ThisBuild / dependencyOverrides += "io.netty" % "netty-codec-http" % "4.1.137.Final"

// Force netty-handler to 4.2.15.Final+ to fix CVE: IpSubnetFilterRule.compareTo() masks with
// networkAddress instead of subnetMask, allowing valid public IPv6 addresses to bypass subnet
// access-control rules. The lichess upstream modules resolve handler to 4.2.13.Final (highest
// transitive version wins), so we must patch on the 4.2.x line. We don't use IpSubnetFilterRule.
// 4.2.17.Final fixes SniHandler falling back to the default SslContext on a fragmented ClientHello,
// and its quadratic reassembly of one. We don't use SniHandler (nginx terminates TLS).
ThisBuild / dependencyOverrides += "io.netty" % "netty-handler" % netty42Version

// Force netty-resolver-dns to 4.2.15.Final+ to fix CVE: DnsResolveContext accepts NS records from
// the AUTHORITY section for parent domains (e.g. co.uk) when resolving a subdomain (e.g. evil.co.uk),
// violating bailiwick rules and allowing DNS cache poisoning. Lichess upstream modules all pull in
// 4.2.13.Final transitively, so we override on the 4.2.x line.
ThisBuild / dependencyOverrides += "io.netty" % "netty-resolver-dns" % netty42Version

// Force commons-lang3 to 3.18.0 to fix CVE: ClassUtils.getClass() uncontrolled recursion on long
// inputs throws StackOverflowError (uncaught Error) — DoS if user-controlled input reaches it.
ThisBuild / dependencyOverrides += commonsLang3

// Force jakarta.mail to 1.6.8 to fix CVE: SMTP injection via unescaped \r\n in user-controlled
// content (e.g. username in email subject/body), allowing header injection and BCC spam.
ThisBuild / dependencyOverrides += jakartaMail


// format: off
libraryDependencies ++= akka.bundle ++ playWs.bundle ++ Seq(
  macwire.macros, macwire.util, play.json,
  strategyGames, compression, scalalib.core, hasher,
  reactivemongo.driver, reactivemongo.kamon, maxmind, prismic, scalatags,
  kamon.core, kamon.influxdb, kamon.metrics, kamon.prometheus,
  scrimage, scaffeine, lettuce, uaparser
)

lazy val fairystockfish = Artifact("fairystockfish", "linux-x86_64")
libraryDependencies += "org.playstrategy"        % "fairystockfish"           % "0.0.20" artifacts(fairystockfish)
classpathTypes ++= Set("linux-x86_64")

lazy val modules = Seq(
  clock, core, common, variantCatalog, db, rating, user, security, hub, socket,
  msg, notifyModule, i18n, game, bookmark, search,
  gameSearch, timeline, forum, forumSearch, team, teamSearch,
  analyse, mod, round, pool, lobby, setup,
  importer, tournament, simul, relation, report, pref,
  evaluation, chat, puzzle, tv, coordinate, blog,
  history, video, shutup, push, appeal,
  playban, insight, perfStat, irc, quote, challenge,
  study, studySearch, fishnet, explorer, learn, plan,
  event, coach, practice, evalCache, irwin,
  activity, progress, relay, streamer, bot, clas, swiss, storm, racer, web, ui
)

lazy val moduleRefs = modules map projectToRef
lazy val moduleCPDeps = moduleRefs map { sbt.ClasspathDependency(_, None) }

lazy val api = module("api",
  moduleCPDeps,
  Seq(play.api, play.json, hasher, kamon.core, kamon.influxdb, lettuce) ++ tests.bundle ++ reactivemongo.bundle
).settings(
  Runtime / aggregate := false,
  Test / aggregate := true  // Test <: Runtime
) aggregate (moduleRefs: _*)

lazy val i18n = smallModule("i18n",
  Seq(common, db, hub, variantCatalog),
  Seq(scalatags) ++ tests.bundle
).settings(
  Compile / sourceGenerators += Def.task {
    MessageCompiler(
      sourceDir = new File("translation/source"),
      destDir = new File("translation/dest"),
      dbs = "site arena emails learn activity coordinates study class contact patron coach broadcast streamer tfa settings preferences team perfStat search tourname faq lag swiss puzzle puzzleTheme challenge storm variantName variantShortName variantTitle variantAlias onboarding".split(' ').toList,
      compileTo = (Compile / sourceManaged).value
    )
  }.taskValue
)

lazy val puzzle = module("puzzle",
  Seq(common, memo, hub, history, db, user, rating, pref, tree, game),
  reactivemongo.bundle
)

lazy val storm = module("storm",
  Seq(common, memo, hub, puzzle, db, user, pref, tree),
  reactivemongo.bundle
)

lazy val racer = module("racer",
  Seq(common, memo, hub, puzzle, storm, db, user, pref, tree, room),
  reactivemongo.bundle
)

lazy val quote = module("quote",
  Seq(common),
  reactivemongo.bundle
)

lazy val video = smallModule("video",
  Seq(common, memo, hub, db, user),
  reactivemongo.bundle ++ macwire.bundle
)

lazy val coach = module("coach",
  Seq(common, hub, db, user, security, notifyModule),
  reactivemongo.bundle
)

lazy val streamer = module("streamer",
  Seq(common, hub, db, user, notifyModule),
  reactivemongo.bundle
)

lazy val coordinate = smallModule("coordinate",
  Seq(common, db, user),
  reactivemongo.bundle ++ macwire.bundle
)

lazy val blog = module("blog",
  Seq(common, memo, timeline),
  Seq(prismic) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val evaluation = module("evaluation",
  Seq(common, hub, db, user, game, analyse),
  tests.bundle ++ reactivemongo.bundle
)

lazy val clock = smallModule("clock",
  Seq(),
  Seq(strategyGames, gameFacts, cats, alleycats, scalalib.core, specs2, specs2Cats) ++ tests.bundle
)

lazy val core = smallModule("core",
  Seq(clock),
  akka.bundle ++ scalalib.bundle ++ Seq(cats, alleycats, catsMtl, scalatags, play.api, strategyGames) ++ reactivemongo.bundle ++ tests.bundle
)

lazy val common = smallModule("common",
  Seq(core),
  Seq(
    kamon.core, scaffeine, apacheText, scalaUri, strategyGames
  ) ++ flexmark.bundle ++ tests.bundle
)

lazy val variantCatalog = smallModule("variantCatalog",
  Seq(),
  Seq(strategyGames) ++ tests.bundle
)

lazy val rating = module("rating",
  Seq(common, db, memo, i18n, variantCatalog),
  reactivemongo.bundle
)

lazy val perfStat = module("perfStat",
  Seq(common, db, user, game, rating),
  reactivemongo.bundle
)

lazy val history = module("history",
  Seq(common, db, memo, game, user),
  Seq(scalatags) ++ reactivemongo.bundle
)

lazy val db = smallModule("db",
  Seq(common),
  Seq(hasher, scrimage) ++ reactivemongo.bundle
)

lazy val memo = smallModule("memo",
  Seq(common, db),
  Seq(scaffeine, scalatest, akka.testkit) ++ reactivemongo.bundle ++ macwire.bundle
)

lazy val search = smallModule("search",
  Seq(common, hub),
  playWs.bundle ++ macwire.bundle
)

lazy val chat = module("chat",
  Seq(common, db, user, security, i18n, socket),
  Seq(scalatags) ++ reactivemongo.bundle
)

lazy val room = module("room",
  Seq(common, socket, chat),
  Seq(lettuce) ++ reactivemongo.bundle
)

lazy val timeline = module("timeline",
  Seq(common, db, game, user, hub, security, relation),
  reactivemongo.bundle
)

lazy val event = module("event",
  Seq(common, db, memo, i18n, user),
  Seq(scalatags) ++ reactivemongo.bundle
)

lazy val mod = module("mod",
  Seq(common, db, user, hub, security, tournament, simul, game, analyse, evaluation, report, notifyModule, history, perfStat, irc),
  reactivemongo.bundle
)

lazy val user = smallModule("user",
  Seq(common, memo, db, hub, rating, socket),
  Seq(hasher, scalaUri) ++ playWs.bundle ++ reactivemongo.bundle ++ macwire.bundle ++ tests.bundle
)

lazy val game = module("game",
  Seq(common, memo, db, hub, user, chat, variantCatalog),
  Seq(compression) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val gameSearch = module("gameSearch",
  Seq(common, hub, search, game),
  reactivemongo.bundle
)

lazy val tv = module("tv",
  Seq(common, db, hub, socket, game, round, user),
  Seq(hasher) ++ reactivemongo.bundle
)

lazy val bot = module("bot",
  Seq(common, db, hub, game, user, challenge, chat, socket),
  reactivemongo.bundle
)

lazy val analyse = module("analyse",
  Seq(common, hub, game, user, notifyModule, evalCache),
  reactivemongo.bundle
)

lazy val round = module("round",
  Seq(common, db, memo, hub, socket, game, user, i18n, fishnet, pref, chat, history, playban, room, irc),
  Seq(scalatags, hasher, kamon.core, lettuce) ++ reactivemongo.bundle
)

lazy val pool = module("pool",
  Seq(common, game, user, playban),
  reactivemongo.bundle
)

lazy val activity = module("activity",
  Seq(common, game, analyse, user, forum, study, pool, puzzle, tournament, swiss, practice, team),
  reactivemongo.bundle
)

lazy val progress = module("progress",
  Seq(common, db, memo, hub, i18n, user, rating, game, notifyModule, puzzle, forum, study),
  reactivemongo.bundle
)

lazy val lobby = module("lobby",
  Seq(common, db, memo, hub, socket, game, user, round, timeline, relation, playban, security, pool),
  Seq(lettuce) ++ reactivemongo.bundle
)

lazy val setup = module("setup",
  Seq(common, db, memo, hub, socket, game, user, lobby, pref, relation, oauth),
  reactivemongo.bundle
)

lazy val importer = module("importer",
  Seq(common, game, round),
  reactivemongo.bundle
)

lazy val insight = module("insight",
  Seq(common, game, user, analyse, relation, pref, socket, round, security),
  Seq(scalatags) ++ reactivemongo.bundle
)

lazy val tournament = module("tournament",
  Seq(common, hub, socket, game, round, security, chat, memo, quote, history, notifyModule, i18n, room, swiss),
  Seq(scalatags, lettuce) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val swiss = module("swiss",
  Seq(common, hub, socket, game, round, security, chat, memo, quote, i18n, room),
  Seq(scalatags, lettuce) ++ reactivemongo.bundle
)

lazy val simul = module("simul",
  Seq(common, hub, socket, game, round, chat, memo, quote, room),
  Seq(lettuce) ++ reactivemongo.bundle
)

lazy val fishnet = module("fishnet",
  Seq(common, game, analyse, db, evalCache),
  Seq(lettuce) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val irwin = module("irwin",
  Seq(common, db, user, game, tournament, mod),
  reactivemongo.bundle
)

lazy val oauth = smallModule("oauth",
  Seq(common, db, user),
  reactivemongo.bundle ++ macwire.bundle
)

lazy val security = module("security",
  Seq(common, hub, db, user, i18n, irc, oauth),
  Seq(scalatags, maxmind, hasher, uaparser, play.mailer) ++ reactivemongo.bundle ++ tests.bundle
)

lazy val shutup = module("shutup",
  Seq(common, db, hub, game, relation),
  tests.bundle ++ reactivemongo.bundle
)

lazy val challenge = module("challenge",
  Seq(common, db, hub, setup, game, relation, pref, socket, room, msg),
  Seq(scalatags, lettuce) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val study = module("study",
  Seq(common, db, hub, socket, game, round, importer, notifyModule, relation, evalCache, explorer, i18n, room),
  Seq(scalatags, lettuce)  ++ tests.bundle ++ reactivemongo.bundle
)

lazy val relay = module("relay",
  Seq(common, study),
  Seq(scalaUri) ++ tests.bundle ++ reactivemongo.bundle
)

lazy val studySearch = module("studySearch",
  Seq(common, hub, study, search),
  reactivemongo.bundle
)

lazy val learn = smallModule("learn",
  Seq(common, db, user),
  reactivemongo.bundle
)

lazy val evalCache = module("evalCache",
  Seq(common, db, user, security, socket, tree),
  reactivemongo.bundle
)

lazy val practice = module("practice",
  Seq(common, db, memo, user, study),
  reactivemongo.bundle
)

lazy val playban = module("playban",
  Seq(common, db, game, msg, chat),
  reactivemongo.bundle
)

lazy val push = module("push",
  Seq(common, db, user, game, challenge, msg),
  Seq(googleOAuth) ++ reactivemongo.bundle
)

lazy val irc = smallModule("irc",
  Seq(common, hub, user),
  reactivemongo.bundle ++ macwire.bundle
)

lazy val plan = module("plan",
  Seq(common, user),
  reactivemongo.bundle
)

lazy val relation = module("relation",
  Seq(common, db, memo, hub, user, game, pref),
  reactivemongo.bundle
)

lazy val pref = module("pref",
  Seq(common, db, user, variantCatalog),
  Seq(macwire.util) ++ reactivemongo.bundle
)

lazy val msg = module("msg",
  Seq(common, db, user, hub, relation, security, shutup, notifyModule, chat),
  reactivemongo.bundle
)

lazy val forum = module("forum",
  Seq(common, db, user, security, hub, mod, notifyModule),
  reactivemongo.bundle
)

lazy val forumSearch = module("forumSearch",
  Seq(common, hub, forum, search),
  reactivemongo.bundle
)

lazy val team = module("team",
  Seq(common, memo, db, user, forum, security, hub, notifyModule),
  reactivemongo.bundle
)

lazy val teamSearch = module("teamSearch",
  Seq(common, hub, team, search),
  reactivemongo.bundle
)

lazy val clas = module("clas",
  Seq(common, memo, db, user, security, msg, history, puzzle),
  reactivemongo.bundle ++ Seq(bloomFilter)
)

lazy val bookmark = module("bookmark",
  Seq(common, memo, db, hub, user, game),
  reactivemongo.bundle
)

lazy val report = module("report",
  Seq(common, db, user, game, security, playban),
  reactivemongo.bundle
)

lazy val appeal = module("appeal",
  Seq(common, db, user),
  reactivemongo.bundle
)

lazy val explorer = module("explorer",
  Seq(common, db, game, importer),
  reactivemongo.bundle
)

lazy val notifyModule = module("notify",
  Seq(common, db, game, user, hub, relation),
  reactivemongo.bundle
)

lazy val tree = smallModule("tree",
  Seq(common),
  Seq()
)

lazy val socket = smallModule("socket",
  Seq(common, hub, memo, tree),
  Seq(lettuce) ++ macwire.bundle
)

lazy val hub = smallModule("hub",
  Seq(common),
  Seq(scaffeine, macwire.util)
)

lazy val web = module("web",
  Seq(common),
  playWs.bundle ++ Seq(play.api, play.server, play.netty, play.logback, macwire.util, nettyTransport, reactivemongo.shaded)
)

lazy val ui = smallModule("ui",
  Seq(core),
  Seq()
).enablePlugins(_root_.play.sbt.routes.RoutesCompiler).settings(
  Compile / _root_.play.sbt.routes.RoutesKeys.generateForwardRouter := false,
  Compile / _root_.play.sbt.routes.RoutesKeys.routes / sources ++= {
    val dirs = baseDirectory.value / ".." / ".." / "conf"
    (dirs * "routes").get ++ (dirs * "*.routes").get
  }
)

