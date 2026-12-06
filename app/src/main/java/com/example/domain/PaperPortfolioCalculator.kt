package com.example.domain

import com.example.model.EvaluatedPaperTrade
import com.example.model.LiveSignalHint
import com.example.model.PaperPortfolioSummary
import com.example.model.PaperProfile
import com.example.model.PaperTrade
import com.example.model.PaperTradeStatus
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class SwingTradeValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val symbol: String = "",
    val companyName: String = "",
    val entryPrice: Double = 0.0,
    val targetPrice: Double = 0.0,
    val stopLossPrice: Double = 0.0,
    val quantity: Long = 0L,
    val plannedDays: Long = 0L,
    val notes: String? = null
)

object PaperPortfolioCalculator {

    const val MIN_SWING_DAYS = 2L
    const val MAX_SWING_DAYS = 365L

    fun validateSwingTradeInput(
        symbolRaw: String,
        companyNameRaw: String,
        entryRaw: String,
        targetRaw: String,
        stopLossRaw: String,
        quantityRaw: String,
        plannedDaysRaw: String,
        notesRaw: String
    ): SwingTradeValidationResult {
        val cleanSymbol = symbolRaw.trim().uppercase()
        if (cleanSymbol.isEmpty()) {
            return SwingTradeValidationResult(false, "Enter a stock symbol (e.g., HDFCBANK).")
        }
        if (cleanSymbol.length > 32) {
            return SwingTradeValidationResult(false, "Stock symbol must be 32 characters or fewer.")
        }

        val entry = entryRaw.trim().toDoubleOrNull()
        if (entry == null || !entry.isFinite() || entry <= 0.0 || entry > 10_000_000.0) {
            return SwingTradeValidationResult(false, "Enter a valid Entry price above ₹0.")
        }

        val target = targetRaw.trim().toDoubleOrNull()
        if (target == null || !target.isFinite() || target <= entry || target > 10_000_000.0) {
            return SwingTradeValidationResult(
                false,
                "Swing Target must be strictly higher than Entry price."
            )
        }

        val sl = stopLossRaw.trim().toDoubleOrNull()
        if (sl == null || !sl.isFinite() || sl <= 0.0 || sl >= entry) {
            return SwingTradeValidationResult(
                false,
                "Stop-Loss must be positive and below Entry price."
            )
        }

        val qty = quantityRaw.trim().toLongOrNull()
        if (qty == null || qty < 1L || qty > 10_000_000L) {
            return SwingTradeValidationResult(false, "Quantity must be at least 1 share.")
        }

        val days = plannedDaysRaw.trim().toLongOrNull()
        if (days == null || days < MIN_SWING_DAYS || days > MAX_SWING_DAYS) {
            return SwingTradeValidationResult(
                false,
                "Swing trade only: time frame must be between 2 and 365 days."
            )
        }

        val cleanNotes = notesRaw.trim().take(500).takeIf { it.isNotEmpty() }
        val resolvedCompany = companyNameRaw.trim().take(100).ifEmpty { cleanSymbol }

        return SwingTradeValidationResult(
            isValid = true,
            symbol = cleanSymbol,
            companyName = resolvedCompany,
            entryPrice = entry,
            targetPrice = target,
            stopLossPrice = sl,
            quantity = qty,
            plannedDays = days,
            notes = cleanNotes
        )
    }

    fun evaluateTrade(
        trade: PaperTrade,
        cmpMap: Map<String, Double>,
        nowMillis: Long = System.currentTimeMillis()
    ): EvaluatedPaperTrade {
        val statusEnum = PaperTradeStatus.fromKey(trade.status)
        val qty = max(1L, trade.quantity)
        val entry = max(0.01, trade.entryPrice)
        val investedValue = entry * qty
        val liveCmp = cmpMap[trade.symbol.trim().uppercase()]?.takeIf { it.isFinite() && it > 0.0 }

        val createdMillis = trade.createdAt?.toDate()?.time ?: nowMillis
        val elapsedDays = max(1L, TimeUnit.MILLISECONDS.toDays(max(0L, nowMillis - createdMillis)) + 1L)

        val markPrice = if (statusEnum == PaperTradeStatus.OPEN) {
            liveCmp ?: entry
        } else {
            trade.exitPrice?.takeIf { it.isFinite() && it > 0.0 } ?: entry
        }

        val currentValue = markPrice * qty
        val pnlAmount = currentValue - investedValue
        val pnlPct = if (investedValue > 0.0) (pnlAmount / investedValue) * 100.0 else 0.0

        val targetUpsidePct = ((trade.targetPrice - entry) / entry) * 100.0
        val riskPct = ((entry - trade.stopLossPrice) / entry) * 100.0
        val riskPerShare = max(0.0001, entry - trade.stopLossPrice)
        val rr = max(0.0, trade.targetPrice - entry) / riskPerShare

        val actualDays = trade.actualDaysTaken ?: elapsedDays
        val displayTimeLabel = if (statusEnum == PaperTradeStatus.OPEN) {
            "Day $elapsedDays of ${trade.plannedDays}d swing"
        } else {
            "Took ${actualDays}d (Plan ${trade.plannedDays}d)"
        }

        val signalHint = if (statusEnum == PaperTradeStatus.OPEN && liveCmp != null) {
            when {
                liveCmp >= trade.targetPrice -> LiveSignalHint.TARGET_REACHED
                liveCmp <= trade.stopLossPrice -> LiveSignalHint.SL_TRIGGERED
                else -> LiveSignalHint.NONE
            }
        } else {
            LiveSignalHint.NONE
        }

        return EvaluatedPaperTrade(
            raw = trade,
            statusEnum = statusEnum,
            investedValue = investedValue,
            liveCmp = liveCmp,
            markPrice = markPrice,
            currentValue = currentValue,
            pnlAmount = pnlAmount,
            pnlPct = pnlPct,
            targetUpsidePct = targetUpsidePct,
            riskPct = riskPct,
            riskRewardRatio = rr,
            daysElapsed = elapsedDays,
            displayTimeLabel = displayTimeLabel,
            liveSignalHint = signalHint
        )
    }

    fun summarizePortfolio(
        startingCapital: Double,
        evaluatedTrades: List<EvaluatedPaperTrade>
    ): PaperPortfolioSummary {
        val safeCapital = if (startingCapital.isFinite() && startingCapital >= 1000.0) {
            startingCapital
        } else {
            PaperProfile.DEFAULT_PAPER_CAPITAL
        }

        val openTrades = evaluatedTrades.filter { it.statusEnum == PaperTradeStatus.OPEN }
        val closedTrades = evaluatedTrades.filter { it.statusEnum != PaperTradeStatus.OPEN }

        val deployedCapital = openTrades.sumOf { it.investedValue }
        val openCurrentValue = openTrades.sumOf { it.currentValue }
        val unrealizedPnl = openTrades.sumOf { it.pnlAmount }
        val unrealizedPnlPct = if (deployedCapital > 0.0) (unrealizedPnl / deployedCapital) * 100.0 else 0.0

        val realizedPnl = closedTrades.sumOf { it.pnlAmount }
        val totalNetPnl = realizedPnl + unrealizedPnl
        val totalEquity = safeCapital + totalNetPnl
        val availableCash = safeCapital + realizedPnl - deployedCapital
        val totalReturnPct = if (safeCapital > 0.0) (totalNetPnl / safeCapital) * 100.0 else 0.0

        val winCount = closedTrades.count { it.pnlAmount > 0.0 }
        val winRatePct = if (closedTrades.isNotEmpty()) {
            (winCount.toDouble() / closedTrades.size) * 100.0
        } else {
            0.0
        }

        val closedWithDays = closedTrades.mapNotNull { it.raw.actualDaysTaken }
        val avgDaysHeld = if (closedWithDays.isNotEmpty()) {
            closedWithDays.average()
        } else if (openTrades.isNotEmpty()) {
            openTrades.map { it.daysElapsed }.average()
        } else {
            0.0
        }

        return PaperPortfolioSummary(
            startingCapital = safeCapital,
            deployedCapital = deployedCapital,
            availableCash = availableCash,
            openCurrentValue = openCurrentValue,
            totalEquity = totalEquity,
            unrealizedPnl = unrealizedPnl,
            unrealizedPnlPct = unrealizedPnlPct,
            realizedPnl = realizedPnl,
            totalNetPnl = totalNetPnl,
            totalReturnPct = totalReturnPct,
            openCount = openTrades.size,
            closedCount = closedTrades.size,
            winCount = winCount,
            winRatePct = winRatePct,
            avgDaysHeld = avgDaysHeld
        )
    }
}
