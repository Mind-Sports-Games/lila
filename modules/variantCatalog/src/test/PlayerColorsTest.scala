package lila.variantCatalog

import strategygames.GameFamily

class PlayerColorsTest extends munit.FunSuite {

  test("every variant has the colours strategygames gives it") {
    StrategygamesVariants.all.foreach { variant =>
      assertEquals(VariantFeatures.playerColors(variant), variant.playerColors, variant.key)
    }
  }

  test("every game family has the colours strategygames gives it") {
    GameFamily.all.foreach { family =>
      assertEquals(GameFamilyFeatures(family).playerColors, family.playerColors, family.key)
    }
  }
}
