package lila.variantCatalog

import java.nio.file.{ FileSystems, Files, Path, Paths }
import scala.jdk.CollectionConverters.*
import scala.util.Using

import strategygames.{ abalone, backgammon, chess, draughts, fairysf, go, samurai, togyzkumalak }
import strategygames.{ dameo, entropy, fiveinarow, yonkoma }
import strategygames.variant.Variant

// Every variant object in the strategygames jar, found by scanning it rather than read from
// Variant.all, which leaves some out (draughts' FromPosition).
object StrategygamesVariants {

  lazy val all: List[Variant] = {
    val location = Paths.get(classOf[Variant].getProtectionDomain.getCodeSource.getLocation.toURI)
    if Files.isDirectory(location) then scan(location)
    else Using.resource(FileSystems.newFileSystem(location))(jar => scan(jar.getPath("/")))
  }

  private val variantClass = """strategygames/(\w+)/variant/(\w+)\$\.class""".r

  private def scan(root: Path): List[Variant] =
    Using.resource(Files.walk(root.resolve("strategygames"))) { paths =>
      paths.iterator.asScala
        .map(path => root.relativize(path).toString)
        .collect { case variantClass(logic, name) => (logic, name) }
        .flatMap(variantObject)
        .map(wrap)
        .toList
        .sortBy(v => (v.gameLogic.id, v.id))
    }

  private def variantObject(logic: String, name: String): Option[AnyRef] = {
    val loader = getClass.getClassLoader
    val base   = Class.forName(s"strategygames.$logic.variant.Variant", false, loader)
    val cls    = Class.forName(s"strategygames.$logic.variant.$name$$", false, loader)
    Option.when(base.isAssignableFrom(cls))(cls.getField("MODULE$").get(null))
  }

  private def wrap(variant: AnyRef): Variant = variant match {
    case v: chess.variant.Variant        => Variant.Chess(v)
    case v: draughts.variant.Variant     => Variant.Draughts(v)
    case v: dameo.variant.Variant        => Variant.Dameo(v)
    case v: fairysf.variant.Variant      => Variant.FairySF(v)
    case v: samurai.variant.Variant      => Variant.Samurai(v)
    case v: togyzkumalak.variant.Variant => Variant.Togyzkumalak(v)
    case v: go.variant.Variant           => Variant.Go(v)
    case v: backgammon.variant.Variant   => Variant.Backgammon(v)
    case v: abalone.variant.Variant      => Variant.Abalone(v)
    case v: entropy.variant.Variant      => Variant.Entropy(v)
    case v: fiveinarow.variant.Variant   => Variant.FiveInARow(v)
    case v: yonkoma.variant.Variant      => Variant.Yonkoma(v)
    case other => sys.error(s"no strategygames Variant wrapper for ${other.getClass}")
  }
}
