package com.example

import com.example.domain.PaperPortfolioCalculator
import com.example.model.LiveSignalHint
import com.example.model.PaperTrade
import com.example.model.PaperTradeStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperPortfolioCalculatorTest {

    @Test
    fun validateSwingTrade_rejectsIntradayAndInvalidPriceLevels() {
        val intraday = PaperPortfolioCalculator.validateSwingTradeInput(
            symbolRaw = "HDFCBANK",
            companyNameRaw = "HDFC Bank",
            entryRaw = "1720",
            targetRaw = "1850",
            stopLossRaw = "1660",
            quantityRaw = "10",
            plannedDaysRaw = "1",
            notesRaw = ""
        )
        assertFalse(intraday.isValid)

        val badTarget = PaperPortfolioCalculator.validateSwingTradeInput(
            symbolRaw = "HDFCBANK",
            companyNameRaw = "HDFC Bank",
            entryRaw = "1720",
            targetRaw = "1700",
            stopLossRaw = "1660",
            quantityRaw = "10",
            plannedDaysRaw = "10",
            notesRaw = ""
        )
        assertFalse(badTarget.isValid)

        val valid = PaperPortfolioCalculator.validateSwingTradeInput(
            symbolRaw = "hdfcbank",
            companyNameRaw = "HDFC Bank Ltd",
            entryRaw = "1720",
            targetRaw = "1892",
            stopLossRaw = "1660",
            quantityRaw = "15",
            plannedDaysRaw = "14",
            notesRaw = "Breakout swing"
        )
        assertTrue(valid.isValid)
        assertEquals("HDFCBANK", valid.symbol)
        assertEquals(14L, valid.plannedDays)
    }

    @Test
    fun summarizePortfolio_calculatesUnrealizedRealizedAndWinRate() {
        val now = 1_700_000_000_000L
        val openTrade = PaperTrade(
            id = "open_1",
            userId = "u1",
            symbol = "HDFCBANK",
            companyName = "HDFC Bank",
            tradeMode = "SWING",
            entryPrice = 1700.0,
            targetPrice = 1850.0,
            stopLossPrice = 1650.0,
            quantity = 10L,
            plannedDays = 14L,
            status = PaperTradeStatus.OPEN.key,
            createdAt = Timestamp((now - 3 * 86_400_000L) / 1000, 0)
        )
        val closedWin = PaperTrade(
            id = "closed_1",
            userId = "u1",
            symbol = "SAIL",
            companyName = "SAIL",
            tradeMode = "SWING",
            entryPrice = 100.0,
            targetPrice = 120.0,
            stopLossPrice = 92.0,
            quantity = 100L,
            plannedDays = 15L,
            status = PaperTradeStatus.TARGET_HIT.key,
            exitPrice = 120.0,
            actualDaysTaken = 8L
        )
        val cmpMap = mapOf("HDFCBANK" to 1860.0)
        val evaluated = listOf(
            PaperPortfolioCalculator.evaluateTrade(openTrade, cmpMap, now),
            PaperPortfolioCalculator.evaluateTrade(closedWin, cmpMap, now)
        )
        assertEquals(LiveSignalHint.TARGET_REACHED, evaluated[0].liveSignalHint)
        assertEquals(4L, evaluated[0].daysElapsed)

        val summary = PaperPortfolioCalculator.summarizePortfolio(500_000.0, evaluated)
        assertEquals(17_000.0, summary.deployedCapital, 0.01)
        assertEquals(1_600.0, summary.unrealizedPnl, 0.01)
        assertEquals(2_000.0, summary.realizedPnl, 0.01)
        assertEquals(3_600.0, summary.totalNetPnl, 0.01)
        assertEquals(503_600.0, summary.totalEquity, 0.01)
        assertEquals(100.0, summary.winRatePct, 0.01)
        assertEquals(8.0, summary.avgDaysHeld, 0.01)
    }
}
