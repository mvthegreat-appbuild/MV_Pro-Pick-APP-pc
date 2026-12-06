package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PaperTradeRepository
import com.example.domain.MtfCalculator
import com.example.domain.MtfStock
import com.example.domain.PaperPortfolioCalculator
import com.example.model.EvaluatedPaperTrade
import com.example.model.PaperPortfolioSummary
import com.example.model.PaperProfile
import com.example.model.PaperTrade
import com.example.model.PaperTradeFilter
import com.example.model.PaperTradeStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

sealed interface PaperUiState {
    data object Loading : PaperUiState
    data class Success(
        val trades: List<PaperTrade>,
        val startingCapital: Double
    ) : PaperUiState

    data class Error(val message: String) : PaperUiState
}

data class SwingTradeFormState(
    val isExpanded: Boolean = false,
    val editingTradeId: String? = null,
    val searchQuery: String = "",
    val showStockDropdown: Boolean = false,
    val selectedCompanyName: String = "",
    val entryInput: String = "",
    val targetInput: String = "",
    val stopLossInput: String = "",
    val quantityInput: String = "10",
    val plannedDaysInput: String = "14",
    val notesInput: String = "",
    val validationError: String? = null,
    val isSubmitting: Boolean = false
)

data class CloseTradeDialogState(
    val trade: EvaluatedPaperTrade,
    val targetStatus: PaperTradeStatus,
    val exitPriceInput: String,
    val actualDaysInput: String,
    val notesInput: String,
    val error: String? = null,
    val isSubmitting: Boolean = false
)

data class CapitalDialogState(
    val capitalInput: String,
    val error: String? = null,
    val isSubmitting: Boolean = false
)

data class PaperTradeDisplayState(
    val uiState: PaperUiState = PaperUiState.Loading,
    val evaluatedAll: List<EvaluatedPaperTrade> = emptyList(),
    val filteredTrades: List<EvaluatedPaperTrade> = emptyList(),
    val summary: PaperPortfolioSummary = PaperPortfolioCalculator.summarizePortfolio(
        PaperProfile.DEFAULT_PAPER_CAPITAL,
        emptyList()
    ),
    val filter: PaperTradeFilter = PaperTradeFilter.ALL,
    val form: SwingTradeFormState = SwingTradeFormState(),
    val closeDialog: CloseTradeDialogState? = null,
    val capitalDialog: CapitalDialogState? = null,
    val actionBannerMessage: String? = null,
    val actionBannerIsError: Boolean = false
)

class PaperTradeViewModel(
    private val repository: PaperTradeRepository,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "PaperTradeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _cmpMap = MutableStateFlow<Map<String, Double>>(emptyMap())
    private val _filter = MutableStateFlow(PaperTradeFilter.ALL)
    private val _formState = MutableStateFlow(SwingTradeFormState())
    private val _closeDialog = MutableStateFlow<CloseTradeDialogState?>(null)
    private val _capitalDialog = MutableStateFlow<CapitalDialogState?>(null)
    private val _banner = MutableStateFlow<Pair<String, Boolean>?>(null)

    private val tradesStateFlow: StateFlow<PaperUiState> = combine(
        repository.observeTrades(currentUserId),
        repository.observeProfile(currentUserId)
    ) { trades, profile ->
        val capital = profile?.startingCapital ?: PaperProfile.DEFAULT_PAPER_CAPITAL
        PaperUiState.Success(trades = trades, startingCapital = capital) as PaperUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing paper trades", rootError)
            emit(PaperUiState.Error(rootError.message ?: "Failed to load paper portfolio"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PaperUiState.Loading
        )

    private val interactionFlow = combine(
        _filter,
        _formState,
        _closeDialog,
        _capitalDialog,
        _banner
    ) { filter, form, closeDialog, capitalDialog, banner ->
        InteractionSnapshot(filter, form, closeDialog, capitalDialog, banner)
    }

    val displayState: StateFlow<PaperTradeDisplayState> = combine(
        tradesStateFlow,
        _cmpMap,
        interactionFlow
    ) { uiState, cmpMap, ui ->
        when (uiState) {
            is PaperUiState.Loading -> PaperTradeDisplayState(
                uiState = uiState,
                filter = ui.filter,
                form = ui.form,
                closeDialog = ui.closeDialog,
                capitalDialog = ui.capitalDialog,
                actionBannerMessage = ui.banner?.first,
                actionBannerIsError = ui.banner?.second ?: false
            )
            is PaperUiState.Error -> PaperTradeDisplayState(
                uiState = uiState,
                filter = ui.filter,
                form = ui.form,
                closeDialog = ui.closeDialog,
                capitalDialog = ui.capitalDialog,
                actionBannerMessage = ui.banner?.first,
                actionBannerIsError = ui.banner?.second ?: false
            )
            is PaperUiState.Success -> {
                val evaluated = uiState.trades.map { PaperPortfolioCalculator.evaluateTrade(it, cmpMap) }
                val summary = PaperPortfolioCalculator.summarizePortfolio(
                    uiState.startingCapital,
                    evaluated
                )
                val filtered = when (ui.filter) {
                    PaperTradeFilter.ALL -> evaluated
                    PaperTradeFilter.OPEN -> evaluated.filter { it.statusEnum == PaperTradeStatus.OPEN }
                    PaperTradeFilter.CLOSED -> evaluated.filter { it.statusEnum != PaperTradeStatus.OPEN }
                }
                val resolvedForm = if (evaluated.isEmpty() && !ui.form.isExpanded && ui.form.editingTradeId == null) {
                    ui.form.copy(isExpanded = true)
                } else {
                    ui.form
                }
                PaperTradeDisplayState(
                    uiState = uiState,
                    evaluatedAll = evaluated,
                    filteredTrades = filtered,
                    summary = summary,
                    filter = ui.filter,
                    form = resolvedForm,
                    closeDialog = ui.closeDialog,
                    capitalDialog = ui.capitalDialog,
                    actionBannerMessage = ui.banner?.first,
                    actionBannerIsError = ui.banner?.second ?: false
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PaperTradeDisplayState()
    )

    fun updateLiveCmpMap(cmpMap: Map<String, Double>) {
        if (cmpMap.isNotEmpty()) {
            _cmpMap.value = cmpMap
        }
    }

    fun selectFilter(filter: PaperTradeFilter) {
        _filter.value = filter
    }

    fun dismissBanner() {
        _banner.value = null
    }

    fun openNewTradeForm() {
        _formState.value = SwingTradeFormState(isExpanded = true)
    }

    fun closeForm() {
        _formState.value = SwingTradeFormState(isExpanded = false)
    }

    fun startEditOpenTrade(trade: EvaluatedPaperTrade) {
        val raw = trade.raw
        if (trade.statusEnum != PaperTradeStatus.OPEN) return
        _formState.value = SwingTradeFormState(
            isExpanded = true,
            editingTradeId = raw.id,
            searchQuery = raw.symbol,
            showStockDropdown = false,
            selectedCompanyName = raw.companyName,
            entryInput = formatCleanPrice(raw.entryPrice),
            targetInput = formatCleanPrice(raw.targetPrice),
            stopLossInput = formatCleanPrice(raw.stopLossPrice),
            quantityInput = raw.quantity.toString(),
            plannedDaysInput = raw.plannedDays.toString(),
            notesInput = raw.notes.orEmpty()
        )
    }

    fun updateFormSearchQuery(query: String) {
        _formState.update {
            it.copy(
                searchQuery = query,
                showStockDropdown = true,
                selectedCompanyName = if (it.editingTradeId == null) "" else it.selectedCompanyName,
                validationError = null
            )
        }
    }

    fun setStockDropdownVisible(visible: Boolean) {
        _formState.update { it.copy(showStockDropdown = visible) }
    }

    fun selectStockFromDb(stock: MtfStock) {
        val livePrice = _cmpMap.value[stock.sym] ?: stock.ltp
        val entry = formatCleanPrice(livePrice)
        val target = formatCleanPrice(round(livePrice * 1.08 * 100.0) / 100.0)
        val sl = formatCleanPrice(round(livePrice * 0.96 * 100.0) / 100.0)
        _formState.update { cur ->
            val shouldAutofill = cur.editingTradeId == null
            cur.copy(
                searchQuery = stock.sym,
                selectedCompanyName = stock.name,
                showStockDropdown = false,
                entryInput = if (shouldAutofill) entry else cur.entryInput,
                targetInput = if (shouldAutofill) target else cur.targetInput,
                stopLossInput = if (shouldAutofill) sl else cur.stopLossInput,
                validationError = null
            )
        }
    }

    fun selectCustomStock(symbolRaw: String) {
        val sym = symbolRaw.trim().uppercase().take(32)
        if (sym.isEmpty()) return
        val liveCmp = _cmpMap.value[sym]
        _formState.update { cur ->
            cur.copy(
                searchQuery = sym,
                selectedCompanyName = sym,
                showStockDropdown = false,
                entryInput = if (liveCmp != null && cur.entryInput.isBlank()) {
                    formatCleanPrice(liveCmp)
                } else {
                    cur.entryInput
                },
                validationError = null
            )
        }
    }

    fun updateEntryInput(raw: String) =
        _formState.update { it.copy(entryInput = sanitizeDecimal(raw), validationError = null) }

    fun updateTargetInput(raw: String) =
        _formState.update { it.copy(targetInput = sanitizeDecimal(raw), validationError = null) }

    fun updateStopLossInput(raw: String) =
        _formState.update { it.copy(stopLossInput = sanitizeDecimal(raw), validationError = null) }

    fun updateQuantityInput(raw: String) =
        _formState.update { it.copy(quantityInput = raw.filter { c -> c.isDigit() }, validationError = null) }

    fun updatePlannedDaysInput(raw: String) =
        _formState.update { it.copy(plannedDaysInput = raw.filter { c -> c.isDigit() }, validationError = null) }

    fun selectSwingDaysPreset(days: Long) {
        _formState.update {
            it.copy(
                plannedDaysInput = days.coerceIn(2L, 365L).toString(),
                validationError = null
            )
        }
    }

    fun updateNotesInput(raw: String) {
        _formState.update { it.copy(notesInput = raw.take(500), validationError = null) }
    }

    fun submitSwingTrade() {
        val form = _formState.value
        if (form.isSubmitting) return

        val validation = PaperPortfolioCalculator.validateSwingTradeInput(
            symbolRaw = form.searchQuery,
            companyNameRaw = form.selectedCompanyName,
            entryRaw = form.entryInput,
            targetRaw = form.targetInput,
            stopLossRaw = form.stopLossInput,
            quantityRaw = form.quantityInput,
            plannedDaysRaw = form.plannedDaysInput,
            notesRaw = form.notesInput
        )

        if (!validation.isValid) {
            _formState.update { it.copy(validationError = validation.errorMessage) }
            return
        }

        _formState.update { it.copy(isSubmitting = true, validationError = null, showStockDropdown = false) }
        viewModelScope.launch {
            val editingId = form.editingTradeId
            val result = if (editingId == null) {
                repository.createSwingTrade(
                    symbol = validation.symbol,
                    companyName = validation.companyName,
                    entryPrice = validation.entryPrice,
                    targetPrice = validation.targetPrice,
                    stopLossPrice = validation.stopLossPrice,
                    quantity = validation.quantity,
                    plannedDays = validation.plannedDays,
                    notes = validation.notes
                )
            } else {
                repository.updateOpenSwingTrade(
                    tradeId = editingId,
                    companyName = validation.companyName,
                    entryPrice = validation.entryPrice,
                    targetPrice = validation.targetPrice,
                    stopLossPrice = validation.stopLossPrice,
                    quantity = validation.quantity,
                    plannedDays = validation.plannedDays,
                    notes = validation.notes
                )
            }

            result.fold(
                onSuccess = {
                    _formState.value = SwingTradeFormState(isExpanded = false)
                    _banner.value = (
                        if (editingId == null) {
                            "Swing trade added for ${validation.symbol} (${validation.plannedDays}d plan)."
                        } else {
                            "Updated ${validation.symbol} swing levels."
                        }
                    ) to false
                },
                onFailure = { err ->
                    _formState.update {
                        it.copy(
                            isSubmitting = false,
                            validationError = err.localizedMessage ?: "Failed to save swing trade."
                        )
                    }
                }
            )
        }
    }

    fun openCloseDialog(trade: EvaluatedPaperTrade, presetStatus: PaperTradeStatus) {
        val suggestedPrice = when (presetStatus) {
            PaperTradeStatus.TARGET_HIT -> trade.raw.targetPrice
            PaperTradeStatus.SL_HIT -> trade.raw.stopLossPrice
            else -> trade.liveCmp ?: trade.raw.entryPrice
        }
        _closeDialog.value = CloseTradeDialogState(
            trade = trade,
            targetStatus = presetStatus,
            exitPriceInput = formatCleanPrice(suggestedPrice),
            actualDaysInput = max(1L, trade.daysElapsed).toString(),
            notesInput = trade.raw.notes.orEmpty()
        )
    }

    fun dismissCloseDialog() {
        _closeDialog.value = null
    }

    fun updateCloseStatus(status: PaperTradeStatus) {
        _closeDialog.update { dialog ->
            dialog?.let {
                val suggested = when (status) {
                    PaperTradeStatus.TARGET_HIT -> formatCleanPrice(it.trade.raw.targetPrice)
                    PaperTradeStatus.SL_HIT -> formatCleanPrice(it.trade.raw.stopLossPrice)
                    else -> it.exitPriceInput
                }
                it.copy(targetStatus = status, exitPriceInput = suggested, error = null)
            }
        }
    }

    fun updateCloseExitPrice(raw: String) {
        _closeDialog.update { it?.copy(exitPriceInput = sanitizeDecimal(raw), error = null) }
    }

    fun updateCloseActualDays(raw: String) {
        _closeDialog.update { it?.copy(actualDaysInput = raw.filter { c -> c.isDigit() }, error = null) }
    }

    fun updateCloseNotes(raw: String) {
        _closeDialog.update { it?.copy(notesInput = raw.take(500), error = null) }
    }

    fun confirmCloseTrade() {
        val dialog = _closeDialog.value ?: return
        if (dialog.isSubmitting) return

        val exitPrice = dialog.exitPriceInput.toDoubleOrNull()
        if (exitPrice == null || !exitPrice.isFinite() || exitPrice <= 0.0 || exitPrice > 10_000_000.0) {
            _closeDialog.update { it?.copy(error = "Enter a valid exit price above ₹0.") }
            return
        }
        val actualDays = dialog.actualDaysInput.toLongOrNull()
        if (actualDays == null || actualDays < 1L || actualDays > 3650L) {
            _closeDialog.update { it?.copy(error = "Enter actual time taken (1 to 3650 days).") }
            return
        }

        _closeDialog.update { it?.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val result = repository.closeSwingTrade(
                tradeId = dialog.trade.raw.id,
                status = dialog.targetStatus,
                exitPrice = exitPrice,
                actualDaysTaken = actualDays,
                notes = dialog.notesInput
            )
            result.fold(
                onSuccess = {
                    _closeDialog.value = null
                    _banner.value = "Closed ${dialog.trade.raw.symbol} in ${actualDays}d." to false
                },
                onFailure = { err ->
                    _closeDialog.update {
                        it?.copy(
                            isSubmitting = false,
                            error = err.localizedMessage ?: "Failed to close trade."
                        )
                    }
                }
            )
        }
    }

    fun deleteTrade(tradeId: String, symbol: String) {
        viewModelScope.launch {
            val result = repository.deleteTrade(tradeId)
            result.fold(
                onSuccess = { _banner.value = "Removed $symbol from paper portfolio." to false },
                onFailure = { err ->
                    _banner.value = (err.localizedMessage ?: "Failed to delete trade.") to true
                }
            )
        }
    }

    fun openCapitalDialog(currentCapital: Double) {
        _capitalDialog.value = CapitalDialogState(
            capitalInput = formatCleanPrice(currentCapital)
        )
    }

    fun dismissCapitalDialog() {
        _capitalDialog.value = null
    }

    fun updateCapitalInput(raw: String) {
        _capitalDialog.update { it?.copy(capitalInput = sanitizeDecimal(raw), error = null) }
    }

    fun saveCapitalSettings() {
        val dialog = _capitalDialog.value ?: return
        if (dialog.isSubmitting) return
        val value = dialog.capitalInput.toDoubleOrNull()
        if (value == null || !value.isFinite() || value < 1000.0 || value > 1_000_000_000.0) {
            _capitalDialog.update { it?.copy(error = "Enter capital between ₹1,000 and ₹100 Cr.") }
            return
        }
        _capitalDialog.update { it?.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val result = repository.saveStartingCapital(value)
            result.fold(
                onSuccess = {
                    _capitalDialog.value = null
                    _banner.value = "Updated paper swing capital." to false
                },
                onFailure = { err ->
                    _capitalDialog.update {
                        it?.copy(
                            isSubmitting = false,
                            error = err.localizedMessage ?: "Failed to update capital."
                        )
                    }
                }
            )
        }
    }

    private fun formatCleanPrice(value: Double): String {
        val asLong = value.toLong()
        return if (value == asLong.toDouble()) asLong.toString() else String.format(java.util.Locale.US, "%.2f", value)
    }

    private fun sanitizeDecimal(raw: String): String {
        val filtered = raw.filter { it.isDigit() || it == '.' }
        val dotIndex = filtered.indexOf('.')
        return if (dotIndex == -1) {
            filtered
        } else {
            filtered.substring(0, dotIndex + 1) + filtered.substring(dotIndex + 1).replace(".", "")
        }
    }

    private data class InteractionSnapshot(
        val filter: PaperTradeFilter,
        val form: SwingTradeFormState,
        val closeDialog: CloseTradeDialogState?,
        val capitalDialog: CapitalDialogState?,
        val banner: Pair<String, Boolean>?
    )
}
