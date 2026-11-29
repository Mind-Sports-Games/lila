package lila.study

import strategygames.format.pgn.{ Tag, TagType, Tags }

import lila.clock.TimeControlTag

object PgnTags {

  def apply(tags: Tags): Tags =
    tags.pipe(filterRelevant).pipe(removeContradictingTermination).pipe(sort)

  def setRootClockFromTags(c: Chapter): Option[Chapter] =
    c.updateRoot { _.setClockAt(TimeControlTag.config(c.tags) map (_.limit), Path.root) } filter (c !=)

  private def filterRelevant(tags: Tags) =
    Tags(tags.value.filter { t =>
      relevantTypeSet(t.name) && !unknownValues(t.value)
    })

  private def removeContradictingTermination(tags: Tags) =
    if (tags.resultPlayer.isDefined)
      Tags(tags.value.filterNot { t =>
        t.name == Tag.Termination && t.value.toLowerCase == "unterminated"
      })
    else tags

  private val unknownValues = Set("", "?", "unknown")

  private val sortedTypes: List[TagType] = {
    import Tag.*
    List(
      P1,
      P1Elo,
      P1Title,
      P1Team,
      P2,
      P2Elo,
      P2Title,
      P2Team,
      TimeControl,
      Date,
      Result,
      Termination,
      Site,
      Event,
      Round,
      Annotator
    )
  }

  val typesToString = sortedTypes mkString ","

  private val relevantTypeSet: Set[TagType] = sortedTypes.toSet

  private val typePositions: Map[TagType, Int] = sortedTypes.zipWithIndex.toMap

  private def sort(tags: Tags) =
    Tags {
      tags.value.sortBy { t =>
        typePositions.getOrElse(t.name, Int.MaxValue)
      }
    }
}
