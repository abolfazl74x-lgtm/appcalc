package com.example.ui.calculators.buffer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplexBufferEngineTest {

    @Test
    fun testSectionCategorization() {
        val simpleIds = BufferViewModel.simpleBufferDatabase.map { it.id }
        val complexIds = BufferViewModel.complexBufferDatabase.map { it.id }

        assertTrue(simpleIds.contains("citrate"))
        assertTrue(simpleIds.contains("tris"))
        assertTrue(simpleIds.contains("popso"))

        assertTrue(complexIds.contains("pbs"))
        assertTrue(complexIds.contains("mcilvaine"))
        assertTrue(complexIds.contains("britton_robinson"))
        assertTrue(complexIds.contains("boric_acid_phosphate"))
        assertTrue(complexIds.contains("te"))
        assertTrue(complexIds.contains("tae"))
        assertTrue(complexIds.contains("hbs"))
    }

    @Test
    fun testPbsMolarityAndEquivalentXBadge() {
        val pbsDef = ComplexBufferEngine.getDefinition("pbs")
        assertNotNull(pbsDef)

        // 1 Liter of 0.01 M PBS (Equivalent to 1X)
        val res1X = ComplexBufferEngine.calculate(
            definition = pbsDef!!,
            volumeLiters = 1.0,
            targetMolarity = 0.01,
            targetPh = 7.4
        )
        assertNotNull(res1X)
        assertEquals("[ Equivalent to 1X ]", res1X!!.equivalentXBadgeText)
        assertEquals(4, res1X.components.size)
        assertEquals("8 g", res1X.components[0].primaryAmountFormatted)
        assertEquals("0.2 g", res1X.components[1].primaryAmountFormatted)
        assertEquals("1.44 g", res1X.components[2].primaryAmountFormatted)
        assertEquals("0.24 g", res1X.components[3].primaryAmountFormatted)
        assertTrue(res1X.checklistSummaryText.contains("To make 1 Liters of 0.01 M (1X) PBS:"))
        assertTrue(res1X.checklistSummaryText.contains("- NaCl: 8 g"))
        assertTrue(res1X.checklistSummaryText.contains("- KCl: 0.2 g"))
        assertTrue(res1X.checklistSummaryText.contains("- Na2HPO4: 1.44 g"))
        assertTrue(res1X.checklistSummaryText.contains("- KH2PO4: 0.24 g"))
        assertTrue(res1X.checklistSummaryText.contains("Adjust to pH 7.4 and top up with ultra-pure water."))

        // 2 Liters of 0.1 M PBS (Equivalent to 10X -> 20x total scale factor)
        val res2L10X = ComplexBufferEngine.calculate(
            definition = pbsDef,
            volumeLiters = 2.0,
            targetMolarity = 0.1,
            targetPh = 7.4
        )
        assertNotNull(res2L10X)
        assertEquals("[ Equivalent to 10X ]", res2L10X!!.equivalentXBadgeText)
        assertEquals("160 g", res2L10X.components[0].primaryAmountFormatted)
        assertEquals("4 g", res2L10X.components[1].primaryAmountFormatted)
        assertEquals("28.8 g", res2L10X.components[2].primaryAmountFormatted)
        assertEquals("4.8 g", res2L10X.components[3].primaryAmountFormatted)
    }

    @Test
    fun testMcIlvaineBufferDynamicMixing() {
        val mcDef = ComplexBufferEngine.getDefinition("mcilvaine")
        assertNotNull(mcDef)

        // At pH 5.0 for 1.0 L (1000 mL) at 0.1 M (1X): 51.5% of 0.2 M Na2HPO4 (515 mL) and 48.5% of 0.1 M Citric Acid (485 mL)
        val res = ComplexBufferEngine.calculate(
            definition = mcDef!!,
            volumeLiters = 1.0,
            targetMolarity = 0.1,
            targetPh = 5.0
        )
        assertNotNull(res)
        assertEquals("[ Equivalent to 1X ]", res!!.equivalentXBadgeText)
        assertEquals("485 mL", res.components[0].primaryAmountFormatted)
        assertEquals("515 mL", res.components[1].primaryAmountFormatted)
        assertTrue(res.isOptimalPh)
    }

    @Test
    fun testBrittonRobinsonUniversalBuffer() {
        val brDef = ComplexBufferEngine.getDefinition("britton_robinson")
        assertNotNull(brDef)
        assertEquals(2.0, brDef!!.minPh, 1e-6)
        assertEquals(13.0, brDef.maxPh, 1e-6)

        // 1.0 L at 0.04 M (1X) at pH 7.0:
        // Boric acid: 0.04 * 61.83 = 2.473 g
        // Phosphoric acid: 0.04 * 98.00 = 3.92 g
        // Acetic acid: 0.04 * 60.05 = 2.402 g
        val res = ComplexBufferEngine.calculate(
            definition = brDef,
            volumeLiters = 1.0,
            targetMolarity = 0.04,
            targetPh = 7.0
        )
        assertNotNull(res)
        assertEquals("[ Equivalent to 1X ]", res!!.equivalentXBadgeText)
        assertEquals("2.473 g", res.components[0].primaryAmountFormatted)
        assertEquals("3.92 g", res.components[1].primaryAmountFormatted)
        assertEquals("2.402 g", res.components[2].primaryAmountFormatted)
        assertTrue(res.checklistSummaryText.contains("Titrate with 0.2 M NaOH to reach target pH"))
        assertTrue(res.isOptimalPh)

        // High alkaline range up to pH 13.0 (utilizing H3PO4 pKa3 ≈ 12.32)
        for (testPh in listOf(2.0, 4.5, 9.5, 12.0, 12.32, 12.5, 13.0)) {
            val resPh = ComplexBufferEngine.calculate(
                definition = brDef,
                volumeLiters = 1.0,
                targetMolarity = 0.04,
                targetPh = testPh
            )
            assertNotNull(resPh)
            assertTrue("Expected optimal pH at $testPh", resPh!!.isOptimalPh)
        }
    }

    @Test
    fun testBoricAcidPhosphateBuffer() {
        val bpDef = ComplexBufferEngine.getDefinition("boric_acid_phosphate")
        assertNotNull(bpDef)
        assertEquals("Boric Acid-Phosphate Buffer", bpDef!!.name)
        assertEquals(2.0, bpDef.minPh, 1e-6)
        assertEquals(13.0, bpDef.maxPh, 1e-6)

        // At pH 8.0 for 1.0 L (1000 mL) at 0.1 M (1X):
        // 84.5% of 0.2 M Na2HPO4 (845 mL) and 15.5% of 0.2 M Boric Acid H3BO3 (155 mL)
        val res = ComplexBufferEngine.calculate(
            definition = bpDef,
            volumeLiters = 1.0,
            targetMolarity = 0.1,
            targetPh = 8.0
        )
        assertNotNull(res)
        assertEquals("[ Equivalent to 1X ]", res!!.equivalentXBadgeText)
        assertEquals("155 mL", res.components[0].primaryAmountFormatted)
        assertEquals("845 mL", res.components[1].primaryAmountFormatted)
        assertTrue(res.isOptimalPh)

        // High alkaline pH 12.5 and 13.0 (leveraging H3PO4 pKa3 ≈ 12.32 and NaOH titration)
        val res125 = ComplexBufferEngine.calculate(
            definition = bpDef,
            volumeLiters = 1.0,
            targetMolarity = 0.1,
            targetPh = 12.5
        )
        assertNotNull(res125)
        assertTrue(res125!!.isOptimalPh)
        assertEquals(3, res125.components.size)
        assertEquals("naoh_titrant", res125.components[2].id)
        assertTrue(res125.components[2].name.contains("NaOH"))
        assertTrue(res125.checklistSummaryText.contains("NaOH"))

        val res130 = ComplexBufferEngine.calculate(
            definition = bpDef,
            volumeLiters = 1.0,
            targetMolarity = 0.1,
            targetPh = 13.0
        )
        assertNotNull(res130)
        assertTrue(res130!!.isOptimalPh)
        assertEquals(3, res130.components.size)
        assertEquals("~720 mL", res130.components[2].primaryAmountFormatted)

        // Full pH 2.0 to 13.0 range check: no optimal range warnings anywhere in [2.0, 13.0]
        for (testPh in listOf(2.0, 3.5, 6.0, 8.0, 9.2, 10.5, 12.32, 13.0)) {
            val resPh = ComplexBufferEngine.calculate(
                definition = bpDef,
                volumeLiters = 1.0,
                targetMolarity = 0.1,
                targetPh = testPh
            )
            assertNotNull(resPh)
            assertTrue("Boric Acid-Phosphate should be optimal at pH $testPh", resPh!!.isOptimalPh)
        }
    }

    @Test
    fun testBiologicalStaples_TE_TAE_HBS() {
        // TE: 1X = 0.01 M Tris -> 0.1 M is Equivalent to 10X
        val teDef = ComplexBufferEngine.getDefinition("te")!!
        val te10X = ComplexBufferEngine.calculate(teDef, volumeLiters = 1.0, targetMolarity = 0.1, targetPh = 8.0)!!
        assertEquals("[ Equivalent to 10X ]", te10X.equivalentXBadgeText)
        assertEquals("12.114 g", te10X.components[0].primaryAmountFormatted)
        assertEquals("3.722 g", te10X.components[1].primaryAmountFormatted)

        // TAE: 1X = 0.04 M Tris -> 2.0 M is Equivalent to 50X
        val taeDef = ComplexBufferEngine.getDefinition("tae")!!
        val tae50X = ComplexBufferEngine.calculate(taeDef, volumeLiters = 1.0, targetMolarity = 2.0, targetPh = 8.3)!!
        assertEquals("[ Equivalent to 50X ]", tae50X.equivalentXBadgeText)
        assertEquals("242.28 g", tae50X.components[0].primaryAmountFormatted)
        assertEquals("57.19 mL", tae50X.components[1].primaryAmountFormatted)

        // HBS: 1X = 0.02 M HEPES -> 0.04 M is Equivalent to 2X
        val hbsDef = ComplexBufferEngine.getDefinition("hbs")!!
        val hbs2X = ComplexBufferEngine.calculate(hbsDef, volumeLiters = 0.5, targetMolarity = 0.04, targetPh = 7.4)!!
        assertEquals("[ Equivalent to 2X ]", hbs2X.equivalentXBadgeText)
        assertEquals("4.766 g", hbs2X.components[0].primaryAmountFormatted)
        assertEquals("8.766 g", hbs2X.components[1].primaryAmountFormatted)
    }
}
