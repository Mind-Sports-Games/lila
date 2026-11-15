package lila.game

import reactivemongo.api.bson.*

// A typed, ordered rendering of a BSON value: two values render the same exactly when they
// serialize to the same bytes, so a golden rendering pins a stored document byte for byte.
object BsonGolden {

  def render(v: BSONValue): String = v match {
    case d: BSONDocument => d.elements.map(e => s"${e.name}: ${render(e.value)}").mkString("{", ", ", "}")
    case a: BSONArray    => a.values.map(render).mkString("[", ", ", "]")
    case BSONString(s)   => s"str(${play.api.libs.json.JsString(s)})"
    case BSONInteger(i)  => s"int($i)"
    case BSONLong(l)     => s"long($l)"
    case BSONDouble(d)   => s"double(${java.lang.Double.toString(d)})"
    case BSONBoolean(b)  => s"bool($b)"
    case BSONDateTime(t) => s"date($t)"
    case b: BSONBinary   => s"bin(${subtype(b.subtype)}:${b.byteArray.map(x => f"$x%02x").mkString})"
    case BSONNull        => "null"
    case other           => sys.error(s"BsonGolden cannot render $other")
  }

  private def subtype(s: Subtype) =
    if s == Subtype.GenericBinarySubtype then "generic" else sys.error(s"BsonGolden cannot render subtype $s")

  // One top-level field per line. Fields named in `wall` hold the wall clock: a document shows them
  // as <wall>, and a diff leaves them out, since whether they changed depends on the millisecond.
  def renderTop(d: BSONDocument, wall: Set[String] = Set.empty): String =
    d.elements
      .map { e =>
        if wall(e.name) then s"${e.name}: <wall>"
        else s"${e.name}: ${render(e.value)}"
      }
      .mkString("\n")

  def renderDiff(diff: GameDiff.Diff, wall: Set[String] = Set.empty): String = {
    val (sets, unsets) = diff
    (sets.collect { case (k, v) if !wall(k) => s"set $k: ${render(v)}" } ++
      unsets.collect { case (k, v) if !wall(k) => s"unset $k: ${render(v)}" }).mkString("\n")
  }

  def parseTop(s: String): BSONDocument =
    BSONDocument(s.linesIterator.filter(_.trim.nonEmpty).toList.map { line =>
      val i = line.indexOf(": ")
      line.take(i) -> new Parser(line.drop(i + 2)).whole()
    })

  private class Parser(s: String) {
    private var i = 0

    def whole(): BSONValue = {
      val v = value()
      require(i == s.length, s"trailing input at $i in $s")
      v
    }

    private def expect(t: String): Unit = {
      require(s.startsWith(t, i), s"expected $t at $i in $s")
      i += t.length
    }

    private def until(c: Char): String = {
      val j = s.indexOf(c, i)
      val r = s.substring(i, j)
      i = j
      r
    }

    private def value(): BSONValue =
      if s.startsWith("{", i) then {
        expect("{")
        val elems = scala.collection.mutable.ListBuffer.empty[(String, BSONValue)]
        while !s.startsWith("}", i) do {
          if elems.nonEmpty then expect(", ")
          val k = until(':')
          expect(": ")
          elems += k -> value()
        }
        expect("}")
        BSONDocument(elems.toList)
      } else if s.startsWith("[", i) then {
        expect("[")
        val vals = scala.collection.mutable.ListBuffer.empty[BSONValue]
        while !s.startsWith("]", i) do {
          if vals.nonEmpty then expect(", ")
          vals += value()
        }
        expect("]")
        BSONArray(vals.toList)
      } else if s.startsWith("null", i) then { expect("null"); BSONNull }
      else {
        val tag = until('(')
        expect("(")
        val v = tag match {
          case "str" =>
            val start = i
            i += 1
            while s(i) != '"' do i += (if s(i) == '\\' then 2 else 1)
            i += 1
            BSONString(play.api.libs.json.Json.parse(s.substring(start, i)).as[String])
          case "int"    => BSONInteger(until(')').toInt)
          case "long"   => BSONLong(until(')').toLong)
          case "double" => BSONDouble(until(')').toDouble)
          case "bool"   => BSONBoolean(until(')').toBoolean)
          case "date"   => BSONDateTime(until(')').toLong)
          case "bin"    =>
            val sub = until(':')
            require(sub == "generic", s"unsupported binary subtype $sub")
            expect(":")
            val hex = until(')')
            BSONBinary(
              hex.grouped(2).map(Integer.parseInt(_, 16).toByte).toArray,
              Subtype.GenericBinarySubtype
            )
          case t => sys.error(s"unknown tag $t")
        }
        expect(")")
        v
      }
  }
}
