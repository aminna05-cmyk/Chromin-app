package ir.samaenergy.chromin.domain

import ir.samaenergy.chromin.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class FormulaEngineTest {

    private val DELTA = 0.001

    @Test
    fun `dry weight formula`() {
        assertEquals(900.0, FormulaEngine.dryWeight(1000.0, 10.0), DELTA)
        assertEquals(1000.0, FormulaEngine.dryWeight(1000.0, 0.0), DELTA)
    }

    @Test
    fun `contained metal formula`() {
        assertEquals(180.0, FormulaEngine.containedMetal(900.0, 20.0), DELTA)
    }

    @Test
    fun `production ratio rounds to nearest int and handles zero`() {
        assertEquals(8, FormulaEngine.productionRatio(1000.0, 125.0))
        assertNull(FormulaEngine.productionRatio(1000.0, 0.0))
    }

    @Test
    fun `basic realistic scenario balances correctly`() {
        // Feed: 10,000 kg wet, 8% moisture, 18% grade
        val feed = FeedInput("B-1001", 10000.0, 8.0, 18.0)
        val products = listOf(
            ProductInput(ProductLine.SPIRAL, true, 3000.0, 9.0, 42.0),
            ProductInput(ProductLine.NEW_TABLE, true, 1500.0, 7.0, 46.0),
            ProductInput(ProductLine.OLD_TABLE, true, 800.0, 10.0, 40.0)
        )
        val result = FormulaEngine.calculate(feed, products)

        val feedDry = 10000.0 * 0.92
        assertEquals(feedDry, result.feed.dryWeightKg, DELTA)

        // Tailings must equal feed - concentrate exactly (difference method)
        val tailingsExpected = feedDry - result.totalConcentrate.dryWeightKg
        assertEquals(tailingsExpected, result.tailings.dryWeightKg, DELTA)

        // Weight recoveries of products + tailings must sum to ~100
        val sum = result.products.map { it.weightRecoveryPercent ?: 0.0 }.sum() +
            (result.tailings.weightRecoveryPercent ?: 0.0)
        assertEquals(100.0, sum, 0.01)

        // No blocking errors in a sane scenario
        assertFalse(result.hasBlockingErrors)
    }

    @Test
    fun `products exceeding feed dry weight triggers blocking red warning and non-negative tailings`() {
        val feed = FeedInput("B-1002", 1000.0, 0.0, 20.0)
        val products = listOf(
            ProductInput(ProductLine.SPIRAL, true, 900.0, 0.0, 30.0),
            ProductInput(ProductLine.NEW_TABLE, true, 300.0, 0.0, 30.0), // 900+300=1200 > 1000 feed
            ProductInput(ProductLine.OLD_TABLE, false, 0.0, 0.0, 0.0)
        )
        val result = FormulaEngine.calculate(feed, products)

        assertTrue(result.hasBlockingErrors)
        // Tailings must never go negative even when inputs are invalid
        assertTrue(result.tailings.dryWeightKg >= 0.0)
    }

    @Test
    fun `single product metal recovery above 100 percent is blocking`() {
        val feed = FeedInput("B-1003", 1000.0, 0.0, 10.0) // feed metal = 100 kg
        val products = listOf(
            // dry=200, grade=90 -> metal=180kg > feed metal(100kg) -> recovery=180%
            ProductInput(ProductLine.SPIRAL, true, 200.0, 0.0, 90.0),
            ProductInput(ProductLine.NEW_TABLE, false, 0.0, 0.0, 0.0),
            ProductInput(ProductLine.OLD_TABLE, false, 0.0, 0.0, 0.0)
        )
        val result = FormulaEngine.calculate(feed, products)
        assertTrue(result.hasBlockingErrors)
        assertTrue(result.warnings.any { it.level == WarningLevel.RED })
    }

    @Test
    fun `inactive products are excluded from totals`() {
        val feed = FeedInput("B-1004", 1000.0, 0.0, 20.0)
        val products = listOf(
            ProductInput(ProductLine.SPIRAL, true, 400.0, 0.0, 40.0),
            ProductInput(ProductLine.NEW_TABLE, false, 999.0, 0.0, 99.0), // must be ignored
            ProductInput(ProductLine.OLD_TABLE, false, 0.0, 0.0, 0.0)
        )
        val result = FormulaEngine.calculate(feed, products)
        assertEquals(1, result.products.size)
        assertEquals(400.0, result.totalConcentrate.dryWeightKg, DELTA)
    }

    @Test
    fun `zero feed dry weight does not crash and produces zero recoveries`() {
        val feed = FeedInput("B-1005", 0.0, 0.0, 0.0)
        val products = listOf(
            ProductInput(ProductLine.SPIRAL, true, 0.0, 0.0, 0.0),
            ProductInput(ProductLine.NEW_TABLE, false, 0.0, 0.0, 0.0),
            ProductInput(ProductLine.OLD_TABLE, false, 0.0, 0.0, 0.0)
        )
        val result = FormulaEngine.calculate(feed, products)
        assertEquals(0.0, result.feed.dryWeightKg, DELTA)
        assertNull(result.products[0].productionRatio)
    }

    @Test
    fun `tailings grade exceeding feed grade raises orange non-blocking warning`() {
        // Concentrate grade very low, so tailings ends up richer than feed -> should just warn, not block
        val feed = FeedInput("B-1006", 1000.0, 0.0, 20.0)
        val products = listOf(
            ProductInput(ProductLine.SPIRAL, true, 500.0, 0.0, 5.0),
            ProductInput(ProductLine.NEW_TABLE, false, 0.0, 0.0, 0.0),
            ProductInput(ProductLine.OLD_TABLE, false, 0.0, 0.0, 0.0)
        )
        val result = FormulaEngine.calculate(feed, products)
        assertFalse(result.hasBlockingErrors)
        assertTrue(result.warnings.any { it.level == WarningLevel.ORANGE })
    }

    @Test
    fun `validator blocks calculation when ore code missing or feed empty`() {
        val emptyFeed = FeedInput("", 0.0, 0.0, 0.0)
        val gate = Validator.canCalculate(emptyFeed, listOf(ProductInput(ProductLine.SPIRAL)))
        assertFalse(gate.isValid)
        assertTrue(gate.reasonsFa.isNotEmpty())
    }

    @Test
    fun `validator passes with minimal valid input`() {
        val feed = FeedInput("B-2000", 100.0, 5.0, 20.0)
        val products = listOf(ProductInput(ProductLine.SPIRAL, true, 50.0, 5.0, 40.0))
        val gate = Validator.canCalculate(feed, products)
        assertTrue(gate.isValid)
    }
}
