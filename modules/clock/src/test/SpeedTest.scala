package lila.clock

// lila sends a speed to lila-ws by its id, so these ids are a contract between the two.
class SpeedTest extends munit.FunSuite {

  test("each speed keeps its id, key, name, title, rough time, perf id, icon and range") {
    assertEquals(
      Speed.all.map(s =>
        (s, s.id, s.key, s.name, s.title, s.totalTimeRoughEstimationCentis, s.perfId, s.perfIcon, s.range)
      ),
      List(
        (
          Speed.UltraBullet,
          0,
          "ultraBullet",
          "UltraBullet",
          "Insanely fast games: less than 30 seconds",
          2500,
          0,
          '{',
          0 to 29
        ),
        (
          Speed.Bullet,
          1,
          "bullet",
          "Bullet",
          "Very fast games: less than 3 minutes",
          9000,
          1,
          'T',
          30 to 179
        ),
        (Speed.Blitz, 2, "blitz", "Blitz", "Fast games: 3 to 8 minutes", 42000, 2, ')', 180 to 479),
        (Speed.Rapid, 5, "rapid", "Rapid", "Rapid games: 8 to 25 minutes", 72000, 6, '#', 480 to 1499),
        (
          Speed.Classical,
          3,
          "classical",
          "Classical",
          "Classical games: 25 minutes and more",
          180000,
          3,
          '+',
          1500 to 21599
        ),
        (
          Speed.Correspondence,
          4,
          "correspondence",
          "Correspondence",
          "Correspondence games: one or several days per move",
          360000,
          4,
          ':',
          21600 to Int.MaxValue
        )
      )
    )
  }

  test("the limited speeds are bullet, blitz, rapid and classical") {
    assertEquals(Speed.limited, List(Speed.Bullet, Speed.Blitz, Speed.Rapid, Speed.Classical))
  }

  test("an id finds its speed, and an unknown id finds none") {
    assertEquals(Speed(0), Some(Speed.UltraBullet))
    assertEquals(Speed(1), Some(Speed.Bullet))
    assertEquals(Speed(2), Some(Speed.Blitz))
    assertEquals(Speed(3), Some(Speed.Classical))
    assertEquals(Speed(4), Some(Speed.Correspondence))
    assertEquals(Speed(5), Some(Speed.Rapid))
    assertEquals(Speed(6), None)
    assertEquals(Speed(-1), None)
  }

  test("speeds order from the fastest") {
    assertEquals(Speed.all.sorted, Speed.all)
    assert(Speed.UltraBullet <= Speed.Bullet)
    assert(Speed.Blitz > Speed.Bullet)
  }

  test("a total time falls in one speed, on either side of each boundary") {
    assertEquals(Speed.byTime(-1), Speed.Correspondence)
    assertEquals(Speed.byTime(0), Speed.UltraBullet)
    assertEquals(Speed.byTime(29), Speed.UltraBullet)
    assertEquals(Speed.byTime(30), Speed.Bullet)
    assertEquals(Speed.byTime(179), Speed.Bullet)
    assertEquals(Speed.byTime(180), Speed.Blitz)
    assertEquals(Speed.byTime(479), Speed.Blitz)
    assertEquals(Speed.byTime(480), Speed.Rapid)
    assertEquals(Speed.byTime(1499), Speed.Rapid)
    assertEquals(Speed.byTime(1500), Speed.Classical)
    assertEquals(Speed.byTime(21599), Speed.Classical)
    assertEquals(Speed.byTime(21600), Speed.Correspondence)
    assertEquals(Speed.byTime(Int.MaxValue), Speed.Correspondence)
  }
}
