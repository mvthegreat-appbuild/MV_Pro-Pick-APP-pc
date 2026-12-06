package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaperTradeStatus(val key: String, val label: String) {
    OPEN("OPEN", "OPEN SWING"),
    TARGET_HIT("TARGET_HIT", "TARGET HIT"),
    SL_HIT("SL_HIT", "SL HIT"),
    CLOSED("CLOSED", "EXITED");

    companion object {
        fun fromKey(raw: String?): PaperTradeStatus =
            entries.firstOrNull { it.key == raw } ?: CLOSED
    }
}

enum class PaperTradeFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    CLOSED("Closed")
}

@Keep
@IgnoreExtraProperties
data class PaperTrade(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "",
    val companyName: String = "",
    val tradeMode: String = "SWING",
    val entryPrice: Double = 0.0,
    val targetPrice: Double = 0.0,
    val stopLossPrice: Double = 0.0,
    val quantity: Long = 1L,
    val plannedDays: Long = 14L,
    val status: String = PaperTradeStatus.OPEN.key,
    val exitPrice: Double? = null,
    val actualDaysTaken: Long? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaperProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val startingCapital: Double = DEFAULT_PAPER_CAPITAL,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_PAPER_CAPITAL = 500_000.0
    }
}

enum class LiveSignalHint {
    NONE,
    TARGET_REACHED,
    SL_TRIGGERED
}

data class EvaluatedPaperTrade(
    val raw: PaperTrade,
    val statusEnum: PaperTradeStatus,
    val investedValue: Double,
    val liveCmp: Double?,
    val markPrice: Double,
    val currentValue: Double,
    val pnlAmount: Double,
    val pnlPct: Double,
    val targetUpsidePct: Double,
    val riskPct: Double,
    val riskRewardRatio: Double,
    val daysElapsed: Long,
    val displayTimeLabel: String,
    val liveSignalHint: LiveSignalHint
)

data class PaperPortfolioSummary(
    val startingCapital: Double,
    val deployedCapital: Double,
    val availableCash: Double,
    val openCurrentValue: Double,
    val totalEquity: Double,
    val unrealizedPnl: Double,
    val unrealizedPnlPct: Double,
    val realizedPnl: Double,
    val totalNetPnl: Double,
    val totalReturnPct: Double,
    val openCount: Int,
    val closedCount: Int,
    val winCount: Int,
    val winRatePct: Double,
    val avgDaysHeld: Double
)
