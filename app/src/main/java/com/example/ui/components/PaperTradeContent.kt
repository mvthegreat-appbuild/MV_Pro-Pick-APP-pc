package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutFromPaperTrade
import com.example.data.PaperTradeRepository
import com.example.model.PaperTradeFilter
import com.example.model.PaperTradeStatus
import com.example.ui.CapitalDialogState
import com.example.ui.CloseTradeDialogState
import com.example.ui.PaperTradeViewModel
import com.example.ui.PaperUiState
import com.example.ui.theme.BoxBg
import com.example.ui.theme.BoxBorder
import com.example.ui.theme.BuyBg
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardBottom
import com.example.ui.theme.CardTop
import com.example.ui.theme.CmpCyan
import com.example.ui.theme.GreenPrimary
import com.example.ui.theme.LineBorder
import com.example.ui.theme.Panel
import com.example.ui.theme.PanelDark
import com.example.ui.theme.RedPrimary
import com.example.ui.theme.SellBg
import com.example.ui.theme.SlBorder
import com.example.ui.theme.TabOnBg
import com.example.ui.theme.TabOnBorder
import com.example.ui.theme.TabOnText
import com.example.ui.theme.TargetBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun PaperTradeTabContent(
    currentUser: FirebaseUser?,
    cmpMap: Map<String, Double>,
    onRefreshCmp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authError by remember { mutableStateOf<String?>(null) }
    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser == null && !autoSignInAttempted) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authError = null },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("paper_trade_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (currentUser == null) {
            PaperTradeAuthGate(
                authError = authError,
                onAuthSuccess = { authError = null },
                onAuthError = { authError = it }
            )
        } else {
            val uid = currentUser.uid
            androidx.compose.runtime.key(uid) {
                val paperViewModel: PaperTradeViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            PaperTradeViewModel(PaperTradeRepository(db), uid)
                        }
                    }
                )
                PaperTradeAuthenticatedBody(
                    user = currentUser,
                    viewModel = paperViewModel,
                    cmpMap = cmpMap,
                    onRefreshCmp = onRefreshCmp,
                    onSignOut = {
                        signOutFromPaperTrade(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun PaperTradeAuthGate(
    authError: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(CardTop, CardBottom)))
            .border(1.dp, CardBorder, shape)
            .padding(20.dp)
            .testTag("paper_auth_gate"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = BuyBg,
            border = BorderStroke(1.dp, TargetBorder)
        ) {
            Text(
                text = "SWING TRADE ONLY · PAPER PORTFOLIO",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = GreenPrimary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Text(
            text = "Sync Your Swing Paper Portfolio",
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Sign in with Google to log swing paper trades (Entry, Target, Stop-Loss & Time Taken), track live unrealized & realized P&L, and keep your portfolio saved across devices.",
            fontSize = 13.sp,
            color = TextMuted,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )

        if (!authError.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SellBg)
                    .border(1.dp, SlBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = authError,
                    fontSize = 12.sp,
                    color = RedPrimary
                )
            }
        }

        GoogleSignInButton(
            onAuthSuccess = onAuthSuccess,
            onAuthError = onAuthError
        )
    }
}

@Composable
private fun PaperTradeAuthenticatedBody(
    user: FirebaseUser,
    viewModel: PaperTradeViewModel,
    cmpMap: Map<String, Double>,
    onRefreshCmp: () -> Unit,
    onSignOut: () -> Unit
) {
    LaunchedEffect(cmpMap) {
        viewModel.updateLiveCmpMap(cmpMap)
    }

    val state by viewModel.displayState.collectAsStateWithLifecycle()

    // Account Bar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PanelDark)
            .border(1.dp, LineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = user.displayName?.takeIf { it.isNotBlank() } ?: "Paper Trader",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = user.email ?: "Synced to Cloud",
                fontSize = 10.sp,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRefreshCmp,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, BoxBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh CMP",
                    tint = CmpCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("CMP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CmpCyan)
            }
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, BoxBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("paper_signout_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Sign out",
                    tint = TextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sign Out", fontSize = 11.sp, color = TextMuted)
            }
        }
    }

    if (!state.actionBannerMessage.isNullOrBlank()) {
        val isErr = state.actionBannerIsError
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isErr) SellBg else BuyBg)
                .border(1.dp, if (isErr) SlBorder else TargetBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.actionBannerMessage.orEmpty(),
                fontSize = 12.sp,
                color = if (isErr) RedPrimary else GreenPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = viewModel::dismissBanner,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = TextMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }

    when (val ui = state.uiState) {
        is PaperUiState.Loading -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Panel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = TabOnText, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    Text("Loading swing paper portfolio...", fontSize = 13.sp, color = TextMuted)
                }
            }
        }
        is PaperUiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SellBg)
                    .border(1.dp, SlBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = ui.message,
                    fontSize = 13.sp,
                    color = RedPrimary
                )
            }
        }
        is PaperUiState.Success -> {
            PortfolioSummaryCard(
                summary = state.summary,
                onEditCapital = { viewModel.openCapitalDialog(state.summary.startingCapital) }
            )

            if (state.form.isExpanded) {
                SwingTradeFormCard(
                    form = state.form,
                    cmpMap = cmpMap,
                    onSearchQueryChange = viewModel::updateFormSearchQuery,
                    onDropdownVisibilityChange = viewModel::setStockDropdownVisible,
                    onSelectStock = viewModel::selectStockFromDb,
                    onSelectCustomStock = viewModel::selectCustomStock,
                    onEntryChange = viewModel::updateEntryInput,
                    onTargetChange = viewModel::updateTargetInput,
                    onStopLossChange = viewModel::updateStopLossInput,
                    onQuantityChange = viewModel::updateQuantityInput,
                    onPlannedDaysChange = viewModel::updatePlannedDaysInput,
                    onSelectDaysPreset = viewModel::selectSwingDaysPreset,
                    onNotesChange = viewModel::updateNotesInput,
                    onSubmit = viewModel::submitSwingTrade,
                    onCancel = viewModel::closeForm
                )
            } else {
                Button(
                    onClick = viewModel::openNewTradeForm,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TabOnBg,
                        contentColor = TabOnText
                    ),
                    border = BorderStroke(1.dp, TabOnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("paper_add_trade_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enter New Swing Paper Trade",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Filter Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val counts = mapOf(
                    PaperTradeFilter.ALL to state.evaluatedAll.size,
                    PaperTradeFilter.OPEN to state.summary.openCount,
                    PaperTradeFilter.CLOSED to state.summary.closedCount
                )
                PaperTradeFilter.entries.forEach { filter ->
                    val selected = state.filter == filter
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) TabOnBg else PanelDark,
                        border = BorderStroke(1.dp, if (selected) TabOnBorder else LineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.selectFilter(filter) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${filter.label} (${counts[filter] ?: 0})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) TabOnText else TextMuted
                            )
                        }
                    }
                }
            }

            if (state.filteredTrades.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Panel,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No swing paper trades in this view yet. Add a swing setup above with Entry, Target, Stop-Loss & Time Horizon.",
                        fontSize = 12.sp,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                state.filteredTrades.forEach { item ->
                    PaperTradeItemCard(
                        evaluated = item,
                        onCloseWithStatus = { targetStatus ->
                            viewModel.openCloseDialog(item, targetStatus)
                        },
                        onEdit = { viewModel.startEditOpenTrade(item) },
                        onDelete = { viewModel.deleteTrade(item.raw.id, item.raw.symbol) }
                    )
                }
            }
        }
    }

    state.closeDialog?.let { dialog ->
        CloseSwingTradeDialog(
            dialog = dialog,
            onStatusChange = viewModel::updateCloseStatus,
            onExitPriceChange = viewModel::updateCloseExitPrice,
            onActualDaysChange = viewModel::updateCloseActualDays,
            onNotesChange = viewModel::updateCloseNotes,
            onConfirm = viewModel::confirmCloseTrade,
            onDismiss = viewModel::dismissCloseDialog
        )
    }

    state.capitalDialog?.let { dialog ->
        EditCapitalDialog(
            dialog = dialog,
            onCapitalChange = viewModel::updateCapitalInput,
            onConfirm = viewModel::saveCapitalSettings,
            onDismiss = viewModel::dismissCapitalDialog
        )
    }
}

@Composable
private fun CloseSwingTradeDialog(
    dialog: CloseTradeDialogState,
    onStatusChange: (PaperTradeStatus) -> Unit,
    onExitPriceChange: (String) -> Unit,
    onActualDaysChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        titleContentColor = TextPrimary,
        textContentColor = TextMuted,
        title = {
            Text(
                text = "Close ${dialog.trade.raw.symbol} Swing Trade",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        PaperTradeStatus.TARGET_HIT,
                        PaperTradeStatus.SL_HIT,
                        PaperTradeStatus.CLOSED
                    ).forEach { st ->
                        val selected = dialog.targetStatus == st
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) TabOnBg else BoxBg,
                            border = BorderStroke(1.dp, if (selected) TabOnBorder else BoxBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onStatusChange(st) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = st.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) TabOnText else TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = dialog.exitPriceInput,
                    onValueChange = onExitPriceChange,
                    label = { Text("Exit Price (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dialog.actualDaysInput,
                    onValueChange = onActualDaysChange,
                    label = { Text("Time Taken (Days)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dialog.notesInput,
                    onValueChange = onNotesChange,
                    label = { Text("Exit Notes (optional)") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!dialog.error.isNullOrBlank()) {
                    Text(dialog.error, fontSize = 11.sp, color = RedPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !dialog.isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = TabOnBg, contentColor = TabOnText)
            ) {
                Text(if (dialog.isSubmitting) "Saving..." else "Confirm Close")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}

@Composable
private fun EditCapitalDialog(
    dialog: CapitalDialogState,
    onCapitalChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        titleContentColor = TextPrimary,
        textContentColor = TextMuted,
        title = {
            Text("Virtual Swing Capital", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set your starting virtual capital for swing paper trading.",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                OutlinedTextField(
                    value = dialog.capitalInput,
                    onValueChange = onCapitalChange,
                    label = { Text("Starting Capital (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!dialog.error.isNullOrBlank()) {
                    Text(dialog.error, fontSize = 11.sp, color = RedPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !dialog.isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = TabOnBg, contentColor = TabOnText)
            ) {
                Text(if (dialog.isSubmitting) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}
