package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.MtfCalculator
import com.example.domain.MtfStock
import com.example.model.EvaluatedPaperTrade
import com.example.model.LiveSignalHint
import com.example.model.PaperPortfolioSummary
import com.example.model.PaperTradeStatus
import com.example.ui.SwingTradeFormState
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BoxBg
import com.example.ui.theme.BoxBorder
import com.example.ui.theme.BuyBg
import com.example.ui.theme.BuyText
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardBottom
import com.example.ui.theme.CardTop
import com.example.ui.theme.ChipBg
import com.example.ui.theme.ChipBorder
import com.example.ui.theme.CmpBoxBorder
import com.example.ui.theme.CmpCyan
import com.example.ui.theme.GreenPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LineBorder
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RedPrimary
import com.example.ui.theme.SellBg
import com.example.ui.theme.SellText
import com.example.ui.theme.SlBorder
import com.example.ui.theme.TabOnBg
import com.example.ui.theme.TabOnBorder
import com.example.ui.theme.TabOnText
import com.example.ui.theme.TargetBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private val IN_LOCALE = Locale.forLanguageTag("en-IN")
private val SWING_DAY_PRESETS = listOf(5L, 10L, 15L, 30L, 45L, 90L)

@Composable
internal fun PortfolioSummaryCard(
    summary: PaperPortfolioSummary,
    onEditCapital: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val netColor = if (summary.totalNetPnl >= 0.0) GreenPrimary else RedPrimary
    val unrealColor = if (summary.unrealizedPnl >= 0.0) GreenPrimary else RedPrimary
    val realColor = if (summary.realizedPnl >= 0.0) GreenPrimary else RedPrimary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(CardTop, CardBottom)))
            .border(1.dp, CardBorder, shape)
            .padding(16.dp)
            .testTag("paper_portfolio_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MY SWING PORTFOLIO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = TabOnText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatPaperInr(summary.totalEquity, false),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "NET P&L",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatPaperInr(summary.totalNetPnl, true),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = netColor
                )
                Text(
                    text = formatPaperPct(summary.totalReturnPct),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = netColor
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val deployedFrac = if (summary.startingCapital > 0.0) {
            (summary.deployedCapital / summary.startingCapital).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(BoxBg)
        ) {
            if (deployedFrac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(deployedFrac.coerceAtLeast(0.04f))
                        .background(Brush.horizontalGradient(listOf(CmpCyan, GreenPrimary)))
                )
            }
            if (deployedFrac < 1f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight((1f - deployedFrac).coerceAtLeast(0.04f))
                        .background(Color.Transparent)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Deployed: ${formatPaperInr(summary.deployedCapital, false)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = CmpCyan
            )
            Text(
                text = "Cash: ${formatPaperInr(summary.availableCash, false)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PortfolioStatBox(
                label = "Unrealized (${summary.openCount} Open)",
                value = formatPaperInr(summary.unrealizedPnl, true),
                sub = formatPaperPct(summary.unrealizedPnlPct),
                valueColor = unrealColor,
                modifier = Modifier.weight(1f)
            )
            PortfolioStatBox(
                label = "Realized (${summary.closedCount} Closed)",
                value = formatPaperInr(summary.realizedPnl, true),
                sub = "${summary.winCount}/${summary.closedCount} wins",
                valueColor = realColor,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PortfolioStatBox(
                label = "Win Rate & Avg Time",
                value = if (summary.closedCount > 0) {
                    String.format(Locale.US, "%.0f%% Win", summary.winRatePct)
                } else {
                    "—"
                },
                sub = if (summary.avgDaysHeld > 0.0) {
                    String.format(Locale.US, "Avg %.1fd held", summary.avgDaysHeld)
                } else {
                    "Swing >= 2 days"
                },
                valueColor = AmberPrimary,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BoxBg)
                    .border(1.dp, BoxBorder, RoundedCornerShape(11.dp))
                    .clickable(onClick = onEditCapital)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
                    .testTag("paper_edit_capital_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Virtual Capital",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit capital",
                        tint = CmpCyan,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatPaperInr(summary.startingCapital, false),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap to adjust",
                    fontSize = 10.sp,
                    color = CmpCyan
                )
            }
        }
    }
}

@Composable
private fun PortfolioStatBox(
    label: String,
    value: String,
    sub: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(BoxBg)
            .border(1.dp, BoxBorder, RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sub,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SwingTradeFormCard(
    form: SwingTradeFormState,
    cmpMap: Map<String, Double>,
    onSearchQueryChange: (String) -> Unit,
    onDropdownVisibilityChange: (Boolean) -> Unit,
    onSelectStock: (MtfStock) -> Unit,
    onSelectCustomStock: (String) -> Unit,
    onEntryChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onStopLossChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onPlannedDaysChange: (String) -> Unit,
    onSelectDaysPreset: (Long) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val matches = remember(form.searchQuery) { MtfCalculator.filterStocks(form.searchQuery) }
    val trimmedUpper = form.searchQuery.trim().uppercase(Locale.ROOT)
    val showCustom = trimmedUpper.isNotEmpty() && MtfCalculator.STOCK_DB.none { it.sym == trimmedUpper }

    val entryVal = form.entryInput.toDoubleOrNull() ?: 0.0
    val targetVal = form.targetInput.toDoubleOrNull() ?: 0.0
    val slVal = form.stopLossInput.toDoubleOrNull() ?: 0.0
    val qtyVal = form.quantityInput.toLongOrNull() ?: 0L
    val requiredCapital = entryVal * qtyVal
    val rrText = if (entryVal > 0.0 && targetVal > entryVal && slVal > 0.0 && slVal < entryVal) {
        String.format(Locale.US, "1 : %.2f", (targetVal - entryVal) / (entryVal - slVal))
    } else {
        "—"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(CardTop, CardBottom)))
            .border(1.dp, TargetBorder.copy(alpha = 0.7f), shape)
            .padding(14.dp)
            .testTag("paper_trade_form")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (form.editingTradeId == null) "NEW SWING PAPER TRADE" else "EDIT SWING TRADE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TabOnText
                )
                Text(
                    text = "Swing trade only · Minimum 2 days holding horizon",
                    fontSize = 10.sp,
                    color = TextMuted
                )
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("paper_form_close")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close form",
                    tint = TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stock Search Input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(PanelDark)
                .border(1.dp, if (form.showStockDropdown) GreenPrimary else LineBorder, RoundedCornerShape(11.dp))
                .clickable { if (form.editingTradeId == null) onDropdownVisibilityChange(true) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search stock",
                tint = GreenPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (form.searchQuery.isEmpty()) {
                    Text(
                        text = "Search NSE stock (e.g., HDFCBANK, SAIL)...",
                        fontSize = 13.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = form.searchQuery,
                    onValueChange = { if (form.editingTradeId == null) onSearchQueryChange(it) },
                    enabled = form.editingTradeId == null,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    ),
                    cursorBrush = SolidColor(GreenPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            if (it.isFocused && form.editingTradeId == null) {
                                onDropdownVisibilityChange(true)
                            }
                        }
                        .testTag("paper_stock_input")
                )
            }
        }

        AnimatedVisibility(visible = form.showStockDropdown && form.editingTradeId == null) {
            Column(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .heightIn(max = 210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PanelDark)
                    .border(1.dp, LineBorder, RoundedCornerShape(12.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SWING STOCKS (${matches.size})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted
                    )
                    Text(
                        text = "Close",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GreenPrimary,
                        modifier = Modifier
                            .clickable { onDropdownVisibilityChange(false) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                matches.forEach { stock ->
                    val refPrice = cmpMap[stock.sym] ?: stock.ltp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectStock(stock) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stock.sym, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text(stock.name, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = formatPaperInr(refPrice, false),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = CmpCyan
                        )
                    }
                }
                if (showCustom) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectCustomStock(trimmedUpper) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Use \"$trimmedUpper\" as Swing Stock",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactNumberField(
                label = "Entry Price (₹)",
                value = form.entryInput,
                onValueChange = onEntryChange,
                keyboardType = KeyboardType.Decimal,
                testTag = "paper_entry_input",
                modifier = Modifier.weight(1f)
            )
            CompactNumberField(
                label = "Quantity (Shares)",
                value = form.quantityInput,
                onValueChange = onQuantityChange,
                keyboardType = KeyboardType.Number,
                testTag = "paper_qty_input",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactNumberField(
                label = "Target Price (₹)",
                value = form.targetInput,
                onValueChange = onTargetChange,
                keyboardType = KeyboardType.Decimal,
                accentColor = GreenPrimary,
                testTag = "paper_target_input",
                modifier = Modifier.weight(1f)
            )
            CompactNumberField(
                label = "Stop-Loss (₹)",
                value = form.stopLossInput,
                onValueChange = onStopLossChange,
                keyboardType = KeyboardType.Decimal,
                accentColor = RedPrimary,
                testTag = "paper_sl_input",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Time Take / Swing Horizon (Days · Min 2d)",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SWING_DAY_PRESETS.forEach { preset ->
                val selected = form.plannedDaysInput == preset.toString()
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) TabOnBg else BoxBg,
                    border = BorderStroke(1.dp, if (selected) TabOnBorder else BoxBorder),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelectDaysPreset(preset) }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset}d",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) TabOnText else TextMuted
                        )
                    }
                }
            }
            CompactNumberField(
                label = "Custom Days",
                value = form.plannedDaysInput,
                onValueChange = onPlannedDaysChange,
                keyboardType = KeyboardType.Number,
                testTag = "paper_days_input",
                modifier = Modifier.width(108.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        CompactNumberField(
            label = "Swing Setup Note (optional)",
            value = form.notesInput,
            onValueChange = onNotesChange,
            keyboardType = KeyboardType.Text,
            testTag = "paper_notes_input",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(BoxBg)
                .border(1.dp, BoxBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Capital: ${formatPaperInr(requiredCapital, false)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = CmpCyan
            )
            Text(
                text = "R:R $rrText",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AmberPrimary
            )
        }

        if (!form.validationError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = form.validationError,
                fontSize = 11.sp,
                color = RedPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("paper_form_error")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onSubmit,
            enabled = !form.isSubmitting,
            shape = RoundedCornerShape(11.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TabOnBg,
                contentColor = TabOnText
            ),
            border = BorderStroke(1.dp, TabOnBorder),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("paper_submit_trade_btn")
        ) {
            if (form.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = TabOnText,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = if (form.editingTradeId == null) "Add Swing Paper Trade" else "Save Swing Trade",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CompactNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    accentColor: Color = TextPrimary,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PanelDark)
            .border(1.dp, LineBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(
                fontFamily = if (keyboardType == KeyboardType.Text) PlusJakartaSansFontFamily else JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            ),
            cursorBrush = SolidColor(GreenPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaperTradeItemCard(
    evaluated: EvaluatedPaperTrade,
    onCloseWithStatus: (PaperTradeStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val raw = evaluated.raw
    val shape = RoundedCornerShape(16.dp)
    val isOpen = evaluated.statusEnum == PaperTradeStatus.OPEN
    val pnlColor = if (evaluated.pnlAmount >= 0.0) GreenPrimary else RedPrimary

    val (stBg, stFg, stBorder) = when (evaluated.statusEnum) {
        PaperTradeStatus.OPEN -> Triple(Color(0xFF2D2616), AmberPrimary, Color(0xFF6B5626))
        PaperTradeStatus.TARGET_HIT -> Triple(BuyBg, GreenPrimary, TargetBorder)
        PaperTradeStatus.SL_HIT -> Triple(SellBg, RedPrimary, SlBorder)
        PaperTradeStatus.CLOSED -> Triple(Color(0xFF16243D), CmpCyan, CmpBoxBorder)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(CardTop, CardBottom)))
            .border(1.dp, CardBorder, shape)
            .padding(14.dp)
            .testTag("paper_trade_card_${raw.symbol}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = raw.symbol,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = "${raw.companyName} · ${raw.quantity} shares · ${evaluated.displayTimeLabel}",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 15.sp
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = BuyBg,
                    border = BorderStroke(1.dp, TargetBorder)
                ) {
                    Text(
                        text = "SWING",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BuyText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = stBg,
                    border = BorderStroke(1.dp, stBorder)
                ) {
                    Text(
                        text = evaluated.statusEnum.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = stFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LevelBox("Entry", formatPaperInr(raw.entryPrice, false), TextPrimary, Modifier.weight(1f))
            LevelBox(
                label = if (isOpen) "Live CMP" else "Exit Price",
                value = if (isOpen) {
                    evaluated.liveCmp?.let { formatPaperInr(it, false) } ?: "N/A"
                } else {
                    formatPaperInr(evaluated.markPrice, false)
                },
                valueColor = CmpCyan,
                borderColor = CmpBoxBorder,
                modifier = Modifier.weight(1f)
            )
            LevelBox("Stop-Loss", formatPaperInr(raw.stopLossPrice, false), RedPrimary, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ChipBg,
                border = BorderStroke(1.dp, ChipBorder)
            ) {
                Text(
                    text = "Target: ${formatPaperInr(raw.targetPrice, false)} (${formatPaperPct(evaluated.targetUpsidePct)})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = GreenPrimary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = BoxBg,
                border = BorderStroke(1.dp, BoxBorder)
            ) {
                Text(
                    text = "R:R 1 : ${String.format(Locale.US, "%.2f", evaluated.riskRewardRatio)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AmberPrimary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(BoxBg)
                .border(1.dp, BoxBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOpen) "Unrealized P&L" else "Realized P&L",
                fontSize = 11.sp,
                color = TextMuted
            )
            Text(
                text = "${formatPaperInr(evaluated.pnlAmount, true)} (${formatPaperPct(evaluated.pnlPct)})",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = pnlColor
            )
        }

        if (evaluated.liveSignalHint != LiveSignalHint.NONE) {
            Spacer(modifier = Modifier.height(8.dp))
            val hintText = if (evaluated.liveSignalHint == LiveSignalHint.TARGET_REACHED) {
                "Live CMP reached your swing target! Tap Hit Target to book profit."
            } else {
                "Live CMP hit your stop-loss level. Tap Hit SL to log exit."
            }
            Text(
                text = hintText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (evaluated.liveSignalHint == LiveSignalHint.TARGET_REACHED) GreenPrimary else RedPrimary
            )
        }

        if (!raw.notes.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = raw.notes,
                fontSize = 11.sp,
                color = TextMuted,
                lineHeight = 15.sp
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = LineBorder.copy(alpha = 0.6f))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isOpen) {
                SmallActionChip(
                    label = "Hit Target",
                    bg = BuyBg,
                    fg = GreenPrimary,
                    border = TargetBorder,
                    onClick = { onCloseWithStatus(PaperTradeStatus.TARGET_HIT) }
                )
                SmallActionChip(
                    label = "Hit SL",
                    bg = SellBg,
                    fg = RedPrimary,
                    border = SlBorder,
                    onClick = { onCloseWithStatus(PaperTradeStatus.SL_HIT) }
                )
                SmallActionChip(
                    label = "Exit Trade",
                    bg = BoxBg,
                    fg = CmpCyan,
                    border = CmpBoxBorder,
                    onClick = { onCloseWithStatus(PaperTradeStatus.CLOSED) }
                )
                SmallActionChip(
                    label = "Edit",
                    bg = BoxBg,
                    fg = TextPrimary,
                    border = BoxBorder,
                    onClick = onEdit
                )
            }
            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BoxBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete trade",
                    tint = TextMuted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Delete", fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}

@Composable
private fun LevelBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color = BoxBorder
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BoxBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    bg: Color,
    fg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

internal fun formatPaperInr(value: Double, withSign: Boolean): String {
    val safe = if (value.isFinite()) value else 0.0
    val nf = NumberFormat.getNumberInstance(IN_LOCALE).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 2
        isGroupingUsed = true
    }
    val formatted = nf.format(abs(safe))
    return when {
        safe < 0.0 -> "-₹$formatted"
        withSign && safe > 0.0 -> "+₹$formatted"
        else -> "₹$formatted"
    }
}

internal fun formatPaperPct(value: Double): String {
    val safe = if (value.isFinite()) value else 0.0
    val sign = if (safe > 0.0) "+" else ""
    return String.format(Locale.US, "%s%.2f%%", sign, safe)
}
