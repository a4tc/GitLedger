package com.gitledger.app.ui

import kotlin.math.roundToLong

import androidx.compose.ui.draw.drawBehind

import androidx.compose.animation.core.Animatable

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import java.time.LocalDate
import kotlin.math.abs

private val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

private enum class FeedScope(val label: String) {
    ALL("semua"),
    DAY("tanggal"),
    INCOME("masuk"),
    EXPENSE("keluar"),
    DEBT("utang")
}

private sealed class FeedEntry(val key: String, val sortDay: Long) {
    data class Tx(val tx: Transaction) : FeedEntry("tx_${tx.id}", tx.dateEpochDay)
    data class DebtRow(val summary: DebtSummary) : FeedEntry("debt_${summary.debt.id}", summary.debt.dueEpochDay ?: summary.debt.createdEpochDay)
}

@Composable
private fun GitBranchGlyph(color: Color, size: Dp = 11.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.2.dp.toPx()
        val r = w * 0.13f
        drawCircle(color = color, radius = r, center = Offset(w * 0.26f, h * 0.22f), style = Stroke(sw))
        drawCircle(color = color, radius = r, center = Offset(w * 0.26f, h * 0.78f), style = Stroke(sw))
        drawCircle(color = color, radius = r, center = Offset(w * 0.74f, h * 0.30f), style = Stroke(sw))
        drawLine(color = color, start = Offset(w * 0.26f, h * 0.22f + r), end = Offset(w * 0.26f, h * 0.78f - r), strokeWidth = sw)
        drawLine(color = color, start = Offset(w * 0.26f, h * 0.56f), end = Offset(w * 0.74f, h * 0.30f + r), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun ledgerFieldColors(p: GitHubPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = p.textPrimary,
    unfocusedTextColor = p.textPrimary,
    focusedBorderColor = p.focus,
    unfocusedBorderColor = p.border,
    focusedLabelColor = p.textSecondary,
    unfocusedLabelColor = p.textMuted,
    cursorColor = p.focus,
    focusedContainerColor = p.bgSurface,
    unfocusedContainerColor = p.bgCanvas
)

@Composable
fun GitLedgerApp(
    state: LedgerUiState,
    vm: LedgerViewModel,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val p = LocalGitHubPalette.current
    val snackbar = remember { SnackbarHostState() }
    val shortHash = remember(state.snapshot) { Formatters.snapshotHash(state.snapshot) }

    var showAddTx by remember { mutableStateOf(false) }
    var showAddVault by remember { mutableStateOf(false) }
    var showAddDebt by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showConfirmDemo by remember { mutableStateOf(false) }
    var payingDebtId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDebtId by remember { mutableStateOf<String?>(null) }
    var confirmArchiveVaultId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteTxId by remember { mutableStateOf<String?>(null) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    var editingVaultId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteVaultId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    when (val ls = state.loadState) {
        is LoadState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().background(p.bgCanvas),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = p.focus, strokeWidth = 2.dp)
            }
            return
        }
        is LoadState.Failed -> {
            Box(
                modifier = Modifier.fillMaxSize().background(p.bgCanvas).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Data gagal dimuat", color = p.textPrimary, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(ls.message, color = p.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { vm.retryLoad() },
                        colors = ButtonDefaults.buttonColors(containerColor = p.focus, contentColor = p.bgCanvas),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Coba lagi")
                    }
                    if (ls.canExportRaw) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onExportBackup, shape = RoundedCornerShape(8.dp)) {
                            Text("Ekspor data mentah", color = p.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onImportBackup, shape = RoundedCornerShape(8.dp)) {
                        Text("Impor backup", color = p.textPrimary)
                    }
                }
            }
            return
        }
        is LoadState.Ready -> Unit
    }

    val activeVault = remember(state.snapshot.vaults, state.selectedVaultId) {
        state.snapshot.vaults.firstOrNull { it.id == state.selectedVaultId && !it.archived }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgCanvas)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            LeftRail(
                shortHash = shortHash,
                activeVaultName = activeVault?.name,
                onPrimaryAdd = {
                    when {
                        state.activeTab == AppTab.VAULTS -> showAddVault = true
                        state.activeTab == AppTab.TRANSACTIONS && state.txFilter == TransactionFilter.DEBTS -> showAddDebt = true
                        else -> showAddTx = true
                    }
                },
                onCycleVault = vm::cycleActiveVault,
                onAddVault = { showAddVault = true },
                onAddDebt = { showAddDebt = true },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onToggleTheme = vm::toggleTheme,
                darkTheme = state.darkTheme
            )

            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(p.hairline)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            (fadeIn(tween(190, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(210, easing = FastOutSlowInEasing)) { it / 28 }) togetherWith
                                fadeOut(tween(110, easing = FastOutSlowInEasing))
                        },
                        label = "mainTabContent"
                    ) { currentTab ->
                    when (currentTab) {
                        AppTab.OVERVIEW -> OverviewScreen(
                            state = state,
                            vm = vm,
                            shortHash = shortHash,
                            onOpenAddVault = { showAddVault = true },
                            onOpenAddDebt = { showAddDebt = true },
                            onOpenNote = { showNoteDialog = true },
                            onRequestDemo = { showConfirmDemo = true },
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onPayDebt = { payingDebtId = it.debt.id },
                            onRequestDeleteTx = { confirmDeleteTxId = it.id }
                        )
                        AppTab.TRANSACTIONS -> TransactionsScreen(
                            state = state,
                            vm = vm,
                            onOpenAddDebt = { showAddDebt = true },
                            onPayDebt = { payingDebtId = it.debt.id },
                            onRequestDeleteTx = { confirmDeleteTxId = it.id },
                            onRequestEditTx = { editingTx = it },
                            onRequestDeleteDebt = { confirmDeleteDebtId = it.debt.id }
                        )
                        AppTab.VAULTS -> VaultsScreen(
                            state = state,
                            vm = vm,
                            onOpenAddVault = { showAddVault = true },
                            onRequestArchive = { confirmArchiveVaultId = it.id },
                            onRequestEdit = { editingVaultId = it.id },
                            onRequestDelete = { confirmDeleteVaultId = it.id }
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onToggleTheme = vm::toggleTheme,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            onRequestDemo = { showConfirmDemo = true },
                            onOpenDebts = vm::openDebts,
                            onUpdateWidgetConfig = vm::updateSummaryWidgetConfig,
                            onResetWidgetConfig = vm::resetSummaryWidgetConfig,
                            onImportWidgetSpec = vm::importSummaryWidgetConfigJson,
                            onNotify = vm::reportError
                        )
                    }
                    }
                    SnackbarHost(
                        hostState = snackbar,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                BottomTabBar(
                    activeTab = state.activeTab,
                    onSelectTab = vm::selectTab
                )
            }
        }
    }

    if (showNoteDialog) {
        val savedNote = state.snapshot.notes.find { it.dateEpochDay == state.selectedDay }?.content ?: ""
        DailyNoteDialog(
            epochDay = state.selectedDay,
            initialNote = savedNote,
            onDismiss = { showNoteDialog = false },
            onSave = { content ->
                vm.saveDailyNote(state.selectedDay, content)
                showNoteDialog = false
            }
        )
    }

    if (showConfirmDemo) {
        ConfirmDialog(
            title = "Muat contoh data?",
            body = "Contoh data akan mengganti seluruh vault, transaksi, hutang, dan catatan yang ada saat ini.",
            confirmLabel = "Muat contoh",
            onDismiss = { showConfirmDemo = false },
            onConfirm = {
                showConfirmDemo = false
                vm.loadDemoData()
            }
        )
    }

    if (showAddVault) {
        AddVaultDialog(onDismiss = { showAddVault = false }) { name, kind, balance ->
            vm.addVault(name, kind, balance)
            showAddVault = false
        }
    }

    if (showAddTx) {
        AddTransactionDialog(state = state, onDismiss = { showAddTx = false }) { kind, amt, day, vId, tId, cat, note ->
            vm.addTransaction(kind, amt, day, vId, tId, cat, note)
            showAddTx = false
        }
    }

    editingTx?.let { tx ->
        AddTransactionDialog(state = state, editing = tx, onDismiss = { editingTx = null }) { kind, amt, day, vId, tId, cat, note ->
            vm.editTransaction(
                tx.copy(
                    kind = kind,
                    amount = amt,
                    dateEpochDay = day,
                    vaultId = vId,
                    targetVaultId = if (kind == TransactionKind.TRANSFER) tId else null,
                    category = cat.trim().ifBlank { kind.name },
                    note = note.trim()
                )
            )
            editingTx = null
        }
    }

    if (showAddDebt) {
        AddDebtDialog(state = state, onDismiss = { showAddDebt = false }) { dir, cp, principal, due, note, vaultId ->
            vm.addDebt(dir, cp, principal, LocalDate.now().toEpochDay(), due, note, vaultId)
            showAddDebt = false
        }
    }

    payingDebtId?.let { id ->
        val live = state.debtSummaries.find { it.debt.id == id && !it.isSettled }
        if (live == null) {
            payingDebtId = null
        } else {
            PayDebtDialog(summary = live, state = state, onDismiss = { payingDebtId = null }) { amt, vaultId, note ->
                vm.addDebtPayment(live.debt.id, amt, state.selectedDay, vaultId, note)
                payingDebtId = null
            }
        }
    }

    confirmDeleteDebtId?.let { id ->
        val live = state.debtSummaries.find { it.debt.id == id }
        if (live == null) {
            confirmDeleteDebtId = null
        } else {
            val count = state.paymentsByDebt[live.debt.id]?.size ?: 0
            ConfirmDialog(
                title = "Hapus utang ${live.debt.counterparty}?",
                body = if (count > 0) "Ini juga menghapus $count riwayat cicilan terkait." else "Catatan ini akan dihapus permanen.",
                confirmLabel = "Hapus utang",
                onDismiss = { confirmDeleteDebtId = null },
                onConfirm = {
                    vm.deleteDebt(live.debt.id)
                    confirmDeleteDebtId = null
                }
            )
        }
    }

    editingVaultId?.let { id ->
        val live = state.snapshot.vaults.find { it.id == id }
        if (live == null) {
            editingVaultId = null
        } else {
            AddVaultDialog(initial = live, onDismiss = { editingVaultId = null }) { name, kind, balance ->
                vm.updateVault(live.id, name, kind, balance)
                editingVaultId = null
            }
        }
    }

    confirmDeleteVaultId?.let { id ->
        val live = state.snapshot.vaults.find { it.id == id }
        if (live == null) {
            confirmDeleteVaultId = null
        } else {
            ConfirmDialog(
                title = "Hapus ${live.name}?",
                body = "Vault hanya bisa dihapus jika belum punya transaksi atau hutang. Kalau sudah ada riwayat, arsipkan saja.",
                confirmLabel = "Hapus",
                onDismiss = { confirmDeleteVaultId = null },
                onConfirm = {
                    vm.deleteVault(live.id)
                    confirmDeleteVaultId = null
                }
            )
        }
    }

    confirmArchiveVaultId?.let { id ->
        val live = state.snapshot.vaults.find { it.id == id && !it.archived }
        if (live == null) {
            confirmArchiveVaultId = null
        } else {
            ConfirmDialog(
                title = "Arsipkan ${live.name}?",
                body = "Riwayat transaksi dan saldo tetap tersimpan, tapi vault disembunyikan dari form baru.",
                confirmLabel = "Arsipkan",
                onDismiss = { confirmArchiveVaultId = null },
                onConfirm = {
                    vm.archiveVault(live.id)
                    confirmArchiveVaultId = null
                }
            )
        }
    }

    confirmDeleteTxId?.let { id ->
        val live = state.snapshot.transactions.find { it.id == id }
        if (live == null) {
            confirmDeleteTxId = null
        } else {
            ConfirmDialog(
                title = "Hapus transaksi ini?",
                body = "${live.category} (${Formatters.rupiah(live.amount)}) akan dihapus dari riwayat.",
                confirmLabel = "Hapus",
                onDismiss = { confirmDeleteTxId = null },
                onConfirm = {
                    vm.deleteTransaction(live.id)
                    confirmDeleteTxId = null
                }
            )
        }
    }

    state.pendingImport?.let { pending ->
        val pendingEmpty = pending.vaults.isEmpty() && pending.transactions.isEmpty() &&
            pending.notes.isEmpty() && pending.debts.isEmpty() && pending.payments.isEmpty()
        ConfirmDialog(
            title = if (pendingEmpty) "Impor backup kosong?" else "Ganti data dengan backup?",
            body = if (pendingEmpty) {
                "Backup ini kosong. Mengimpornya menghapus seluruh vault, transaksi, utang, dan catatan saat ini."
            } else {
                "Backup berisi ${pending.vaults.size} vault, ${pending.transactions.size} transaksi, " +
                    "${pending.debts.size} utang, dan ${pending.notes.size} catatan. " +
                    "Data saat ini akan diganti seluruhnya."
            },
            confirmLabel = "Impor & ganti",
            onDismiss = vm::cancelImport,
            onConfirm = vm::confirmImport
        )
    }
}

@Composable
private fun LeftRail(
    shortHash: String,
    activeVaultName: String?,
    onPrimaryAdd: () -> Unit,
    onCycleVault: () -> Unit,
    onAddVault: () -> Unit,
    onAddDebt: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onToggleTheme: () -> Unit,
    darkTheme: Boolean
) {
    val p = LocalGitHubPalette.current
    var menuExpanded by remember { mutableStateOf(false) }
    val badgeText = activeVaultName
        ?.trim()
        ?.take(2)
        ?.uppercase()
        ?.ifBlank { "GL" }
        ?: "GL"
    val rotatedLabel = activeVaultName
        ?.trim()
        ?.lowercase()
        ?.take(8)
        ?.ifBlank { "semua" }
        ?: "semua"

    Column(
        modifier = Modifier
            .width(56.dp)
            .fillMaxHeight()
            .background(p.railBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GitLedgerLogo(size = 22.dp, color = p.textPrimary, strokeWidth = 1.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = shortHash,
                color = p.textDim,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(0.75.dp)
                    .background(p.hairline)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPrimaryAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Tambah",
                    tint = p.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, p.textSecondary, CircleShape)
                    .clickable(onClick = onCycleVault),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = badgeText,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                    label = "railBadge"
                ) { text ->
                    Text(
                        text = text,
                        color = p.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clickable(onClick = onCycleVault),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = rotatedLabel,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                    label = "railVaultLabel"
                ) { label ->
                    Text(
                        text = label,
                        color = p.textMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        modifier = Modifier.rotate(-90f)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Menu cepat",
                        tint = p.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = p.glassElevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Tambah vault", color = p.textPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onAddVault() }
                    )
                    DropdownMenuItem(
                        text = { Text("Catat utang", color = p.textPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onAddDebt() }
                    )
                    DropdownMenuItem(
                        text = { Text("Ekspor backup", color = p.textPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onExportBackup() }
                    )
                    DropdownMenuItem(
                        text = { Text("Impor backup", color = p.textPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onImportBackup() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (darkTheme) "Mode terang" else "Mode gelap", color = p.textPrimary, fontSize = 13.sp) },
                        onClick = { menuExpanded = false; onToggleTheme() }
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomTabBar(activeTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    val p = LocalGitHubPalette.current
    val items = listOf(
        AppTab.OVERVIEW to "Ringkasan",
        AppTab.TRANSACTIONS to "Transaksi",
        AppTab.VAULTS to "Vault",
        AppTab.SETTINGS to "Atur"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.bgCanvas)
            .padding(horizontal = 8.dp)
            .height(54.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, label) ->
            val selected = tab == activeTab
            val indicatorScale by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "bottomTabScale"
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) p.textPrimary else p.textMuted,
                animationSpec = tween(160, easing = FastOutSlowInEasing),
                label = "bottomTabColor"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onSelectTab(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(1.5.dp)
                        .graphicsLayer {
                            scaleX = indicatorScale
                            alpha = indicatorScale
                        }
                        .background(p.focus)
                )
            }
        }
    }
}

@Composable
private fun OverviewScreen(
    state: LedgerUiState,
    vm: LedgerViewModel,
    shortHash: String,
    onOpenAddVault: () -> Unit,
    onOpenAddDebt: () -> Unit,
    onOpenNote: () -> Unit,
    onRequestDemo: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onPayDebt: (DebtSummary) -> Unit,
    onRequestDeleteTx: (Transaction) -> Unit
) {
    val p = LocalGitHubPalette.current
    val today = remember { LocalDate.now().toEpochDay() }
    var feedScope by remember { mutableStateOf(FeedScope.ALL) }
    var heroMenuOpen by remember { mutableStateOf(false) }
    val deviceReducedMotion = rememberReducedMotionEnabled()
    val reducedMotion = state.summaryWidgetConfig.motion.respectReducedMotion && deviceReducedMotion
    val motionConfig = state.summaryWidgetConfig.motion
    val motionEasing = rememberMotionEasing(motionConfig.easing)
    val motionDurationMs = effectiveDurationMs(motionConfig.durationMs, reducedMotion)
    var heroEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { heroEntered = true }
    val heroAlpha by animateFloatAsState(
        targetValue = if (heroEntered || reducedMotion) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "heroBalanceAlpha"
    )
    val heroOffsetY by animateFloatAsState(
        targetValue = if (heroEntered || reducedMotion) 0f else 42f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 480, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        label = "heroBalanceOffsetY"
    )

    val vaultNames = remember(state.snapshot.vaults) {
        state.snapshot.vaults.associate { it.id to it.name }
    }
    val selectedVault = remember(state.snapshot.vaults, state.selectedVaultId) {
        state.snapshot.vaults.firstOrNull { it.id == state.selectedVaultId && !it.archived }
    }
    val heroCash = if (selectedVault != null) {
        state.vaultBalances[selectedVault.id] ?: 0L
    } else {
        state.availableCash
    }
    val heroRollAnim = remember { Animatable(heroCash.toFloat()) }
    LaunchedEffect(heroCash, motionConfig.counterRoll, motionDurationMs, reducedMotion) {
        if (reducedMotion || !motionConfig.counterRoll || motionDurationMs <= 0) {
            heroRollAnim.snapTo(heroCash.toFloat())
        } else {
            heroRollAnim.animateTo(
                targetValue = heroCash.toFloat(),
                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 400, easing = EaseOutQuart)
            )
        }
    }
    var seenTxIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var initializedTxIds by remember { mutableStateOf(false) }
    var flashTxId by remember { mutableStateOf<String?>(null) }
    val insertFlashAlpha = remember { Animatable(0f) }
    LaunchedEffect(state.snapshot.transactions, motionConfig.insertFlash, reducedMotion) {
        val currentIds = state.snapshot.transactions.map { it.id }.toSet()
        if (!initializedTxIds) {
            seenTxIds = currentIds
            initializedTxIds = true
        } else {
            val addedId = currentIds.firstOrNull { it !in seenTxIds }
            seenTxIds = currentIds
            if (addedId != null && motionConfig.insertFlash && !reducedMotion) {
                flashTxId = addedId
                insertFlashAlpha.snapTo(1f)
                insertFlashAlpha.animateTo(0f, tween(durationMillis = 900, easing = StandardCubic))
                flashTxId = null
            }
        }
    }

    val weeklyStats = remember(state.snapshot.transactions, today) {
        val curStart = today - 6L
        val prevStart = today - 13L
        val prevEnd = today - 7L
        var curNet = 0L
        var prevNet = 0L
        var curCount = 0
        for (tx in state.snapshot.transactions) {
            if (tx.dateEpochDay in curStart..today) {
                curCount++
                curNet += when (tx.kind) {
                    TransactionKind.INCOME -> tx.amount
                    TransactionKind.EXPENSE -> -tx.amount
                    TransactionKind.TRANSFER -> 0L
                }
            } else if (tx.dateEpochDay in prevStart..prevEnd) {
                prevNet += when (tx.kind) {
                    TransactionKind.INCOME -> tx.amount
                    TransactionKind.EXPENSE -> -tx.amount
                    TransactionKind.TRANSFER -> 0L
                }
            }
        }
        val pct = when {
            prevNet != 0L -> ((curNet - prevNet).toDouble() / abs(prevNet).toDouble()) * 100.0
            curNet > 0L -> 100.0
            curNet < 0L -> -100.0
            else -> 0.0
        }
        Triple(pct, curCount, curNet >= prevNet)
    }

    val baseTxs = remember(state.snapshot.transactions, state.selectedVaultId) {
        if (state.selectedVaultId == null) {
            state.snapshot.transactions
        } else {
            state.snapshot.transactions.filter {
                it.vaultId == state.selectedVaultId || it.targetVaultId == state.selectedVaultId
            }
        }
    }

    val entries = remember(baseTxs, state.debtSummaries, feedScope, state.selectedDay) {
        val txRows = when (feedScope) {
            FeedScope.ALL -> baseTxs.map { FeedEntry.Tx(it) }
            FeedScope.DAY -> baseTxs.filter { it.dateEpochDay == state.selectedDay }.map { FeedEntry.Tx(it) }
            FeedScope.INCOME -> baseTxs.filter { it.kind == TransactionKind.INCOME }.map { FeedEntry.Tx(it) }
            FeedScope.EXPENSE -> baseTxs.filter { it.kind == TransactionKind.EXPENSE }.map { FeedEntry.Tx(it) }
            FeedScope.DEBT -> emptyList()
        }
        val debtRows = when (feedScope) {
            FeedScope.ALL, FeedScope.DEBT -> state.debtSummaries.filter { !it.isSettled }.map { FeedEntry.DebtRow(it) }
            FeedScope.DAY -> state.debtSummaries.filter {
                !it.isSettled && (it.debt.createdEpochDay == state.selectedDay || it.debt.dueEpochDay == state.selectedDay)
            }.map { FeedEntry.DebtRow(it) }
            else -> emptyList()
        }
        (txRows + debtRows).sortedByDescending { it.sortDay }
    }

    val totalCommits = remember(baseTxs, state.debtSummaries) {
        baseTxs.size + state.debtSummaries.count { !it.isSettled }
    }
    val selectedNote = remember(state.snapshot.notes, state.selectedDay) {
        state.snapshot.notes.find { it.dateEpochDay == state.selectedDay }?.content ?: ""
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (selectedVault != null) selectedVault.name.uppercase() else "TOTAL KAS",
                        color = p.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.1.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = vm::toggleBalanceVisibility),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.balanceVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = if (state.balanceVisible) "Sembunyikan saldo" else "Tampilkan saldo",
                            tint = p.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { heroMenuOpen = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreHoriz,
                            contentDescription = "Opsi ringkasan",
                            tint = p.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = heroMenuOpen,
                        onDismissRequest = { heroMenuOpen = false },
                        containerColor = p.glassElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Catatan ${Formatters.shortDate(state.selectedDay)}", color = p.textPrimary, fontSize = 13.sp) },
                            onClick = { heroMenuOpen = false; onOpenNote() }
                        )
                        DropdownMenuItem(
                            text = { Text("Catat utang baru", color = p.textPrimary, fontSize = 13.sp) },
                            onClick = { heroMenuOpen = false; onOpenAddDebt() }
                        )
                        DropdownMenuItem(
                            text = { Text("Ekspor backup", color = p.textPrimary, fontSize = 13.sp) },
                            onClick = { heroMenuOpen = false; onExportBackup() }
                        )
                        DropdownMenuItem(
                            text = { Text("Impor backup", color = p.textPrimary, fontSize = 13.sp) },
                            onClick = { heroMenuOpen = false; onImportBackup() }
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                GitBranchGlyph(color = p.textMuted, size = 11.dp)
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "main · $shortHash · diperbarui ${state.lastUpdatedTime}",
                    color = p.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))

            val displayedHeroCash = if (motionConfig.counterRoll && !reducedMotion) {
                heroRollAnim.value.roundToLong()
            } else {
                heroCash
            }
            AnimatedContent(
                targetState = state.balanceVisible,
                transitionSpec = { fadeIn(tween(if (reducedMotion) 0 else 180)) togetherWith fadeOut(tween(if (reducedMotion) 0 else 120)) },
                label = "heroBalance",
                modifier = Modifier.graphicsLayer {
                    alpha = heroAlpha
                    translationY = heroOffsetY
                }
            ) { visible ->
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (displayedHeroCash < 0 && visible) "-Rp" else "Rp",
                        color = p.textSecondary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(bottom = 7.dp, end = 6.dp)
                    )
                    val formatted = if (visible) Formatters.rupiahNumber(displayedHeroCash, includeDecimals = true) else "••••••"
                    val heroSize = when {
                        formatted.length >= 16 -> 29.sp
                        formatted.length >= 13 -> 34.sp
                        else -> 40.sp
                    }
                    Text(
                        text = formatted,
                        color = if (displayedHeroCash < 0 && visible) p.danger else p.textPrimary,
                        fontSize = heroSize,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularStyle
                    )
                }
            }
        }

        if (state.snapshot.vaults.isEmpty()) {
            item {
                Spacer(Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, p.border, RoundedCornerShape(4.dp))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Belum ada vault aktif",
                        color = p.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tambahkan rekening atau uang tunai pertama untuk mulai mencatat.",
                        color = p.textMuted,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = onOpenAddVault,
                            colors = ButtonDefaults.buttonColors(containerColor = p.focus, contentColor = p.bgCanvas),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Tambah vault", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        TextButton(onClick = onRequestDemo) {
                            Text("Muat contoh data", color = p.textMuted, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        item {
            val (pct, commits, isPositiveOrFlat) = weeklyStats
            SummaryWidgetSlot(
                config = state.summaryWidgetConfig,
                snapshot = state.snapshot,
                transactions = baseTxs,
                vaultBalances = state.vaultBalances,
                weeklyMetrics = SummaryWeeklyMetrics(
                    percentChange = pct,
                    commitCount = commits,
                    isPositiveOrFlat = isPositiveOrFlat
                ),
                todayEpochDay = today,
                isSimulation = false,
                modifier = Modifier.padding(top = 12.dp)
            )
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            Spacer(Modifier.height(16.dp))
        }

        item {
            MonthTimelineStrip(
                year = state.year,
                month = state.selectedMonth,
                selectedDay = state.selectedDay,
                transactions = baseTxs,
                debtSummaries = state.debtSummaries,
                calendarGlide = motionConfig.calendarGlide,
                calendarGlideDampingRatio = motionConfig.calendarGlideDampingRatio,
                calendarGlideStiffness = motionConfig.calendarGlideStiffness,
                reducedMotion = reducedMotion,
                onSelectDay = vm::selectDay,
                onShiftMonth = vm::shiftMonth,
                onOpenDebts = vm::openDebts
            )
            Spacer(Modifier.height(16.dp))
        }

        if (selectedNote.isNotBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNote)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${Formatters.shortDate(state.selectedDay)} · $selectedNote",
                        color = p.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Ubah", color = p.textMuted, fontSize = 10.sp)
                }
                HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                Spacer(Modifier.height(12.dp))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRANSAKSI",
                    color = p.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.1.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            val values = FeedScope.entries
                            feedScope = values[(feedScope.ordinal + 1) % values.size]
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    val scopeLabel = if (feedScope == FeedScope.DAY) Formatters.shortDate(state.selectedDay) else feedScope.label
                    Text(
                        text = scopeLabel,
                        color = p.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.SwapVert,
                        contentDescription = "Ubah filter",
                        tint = p.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        if (entries.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = if (feedScope == FeedScope.DAY) "Belum ada aktivitas di ${Formatters.shortDate(state.selectedDay)}."
                        else "Belum ada transaksi.",
                        color = p.textMuted,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(entries, key = { it.key }, contentType = { if (it is FeedEntry.Tx) "tx" else "debt" }) { entry ->
                val isFlashing = entry is FeedEntry.Tx && entry.tx.id == flashTxId
                val flashColor = p.focus
                Column(
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = tween(if (reducedMotion) 0 else 280, easing = StandardCubic),
                            fadeOutSpec = tween(if (reducedMotion) 0 else 120)
                        )
                        .drawBehind {
                            if (isFlashing) {
                                val a = insertFlashAlpha.value * 0.14f
                                if (a > 0f) {
                                    drawRect(color = Color(0xFFF4F4F5).copy(alpha = insertFlashAlpha.value * 0.11f))
                                    val barInset = 4.dp.toPx()
                                    drawRect(
                                        color = Color(0xFFF4F4F5).copy(alpha = insertFlashAlpha.value),
                                        topLeft = androidx.compose.ui.geometry.Offset(0f, barInset),
                                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), (size.height - barInset * 2f).coerceAtLeast(0f))
                                    )
                                }
                            }
                        }
                ) {
                when (entry) {
                    is FeedEntry.Tx -> {
                        val tx = entry.tx
                        val title = tx.note.ifBlank { tx.category }
                        val vaultLabel = if (tx.kind == TransactionKind.TRANSFER) {
                            "${vaultNames[tx.vaultId] ?: "-"} → ${vaultNames[tx.targetVaultId] ?: "-"}"
                        } else {
                            vaultNames[tx.vaultId] ?: tx.category
                        }
                        val sub = "${tx.category} · $vaultLabel · ${Formatters.relativeDay(tx.dateEpochDay, today)}"
                        val amountText = when (tx.kind) {
                            TransactionKind.INCOME -> Formatters.rupiahSpaced(tx.amount, showSign = true)
                            TransactionKind.EXPENSE -> Formatters.rupiahSpaced(-tx.amount)
                            TransactionKind.TRANSFER -> Formatters.rupiahSpaced(tx.amount)
                        }
                        LedgerFeedRow(
                            p = p,
                            title = title,
                            meta = sub,
                            amount = amountText,
                            titleColor = p.textPrimary,
                            amountColor = p.textPrimary,
                            tag = null,
                            onClick = {
                                if (tx.linkedDebtId == null && tx.linkedPaymentId == null) {
                                    onRequestDeleteTx(tx)
                                }
                            }
                        )
                    }
                    is FeedEntry.DebtRow -> {
                        val sum = entry.summary
                        val isOwe = sum.debt.direction == DebtDirection.OWE
                        val dueText = sum.debt.dueEpochDay?.let { "tempo ${Formatters.shortDate(it)}" }
                            ?: Formatters.relativeDay(sum.debt.createdEpochDay, today)
                        val title = sum.debt.note.ifBlank {
                            if (isOwe) "Utang ke ${sum.debt.counterparty}" else "Piutang ${sum.debt.counterparty}"
                        }
                        val meta = "${if (isOwe) "Utang" else "Piutang"} · ${sum.debt.counterparty} · $dueText"
                        val amountText = if (isOwe) {
                            Formatters.rupiahSpaced(-sum.remaining)
                        } else {
                            Formatters.rupiahSpaced(sum.remaining, showSign = true)
                        }
                        LedgerFeedRow(
                            p = p,
                            title = title,
                            meta = meta,
                            amount = amountText,
                            titleColor = if (isOwe) p.danger else p.textPrimary,
                            amountColor = if (isOwe) p.danger else p.success,
                            tag = if (isOwe) "UTANG" else "PIUTANG",
                            onClick = { onPayDebt(sum) }
                        )
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                }
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "— ${entries.size} dari $totalCommits commit —",
                color = p.textDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
            )
        }
    }
}

@Composable
private fun LedgerFeedRow(
    p: GitHubPalette,
    title: String,
    meta: String,
    amount: String,
    titleColor: Color,
    amountColor: Color,
    tag: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = meta,
                color = p.textMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amount,
                color = amountColor,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Normal,
                style = TabularStyle,
                maxLines = 1
            )
            if (tag != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tag,
                    color = amountColor.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
private fun TransactionsScreen(
    state: LedgerUiState,
    vm: LedgerViewModel,
    onOpenAddDebt: () -> Unit,
    onPayDebt: (DebtSummary) -> Unit,
    onRequestDeleteTx: (Transaction) -> Unit,
    onRequestEditTx: (Transaction) -> Unit,
    onRequestDeleteDebt: (DebtSummary) -> Unit
) {
    val p = LocalGitHubPalette.current
    val today = remember { LocalDate.now().toEpochDay() }
    val vaultNames = remember(state.snapshot.vaults) { state.snapshot.vaults.associate { it.id to it.name } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.txFilter == TransactionFilter.DEBTS) "UTANG & PIUTANG" else "TRANSAKSI",
                color = p.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.1.sp
            )
            if (state.txFilter == TransactionFilter.DEBTS) {
                TextButton(onClick = onOpenAddDebt) {
                    Text("+ Catat utang", color = p.textPrimary, fontSize = 12.sp)
                }
            } else {
                Text(
                    text = "${state.snapshot.transactions.size} commit",
                    color = p.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val filters = listOf(
                TransactionFilter.ALL to "Semua",
                TransactionFilter.INCOME to "Masuk",
                TransactionFilter.EXPENSE to "Keluar",
                TransactionFilter.DEBTS to "Utang"
            )
            filters.forEach { (filter, label) ->
                val selected = state.txFilter == filter
                val barScale by animateFloatAsState(
                    targetValue = if (selected) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "subTabScale"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) p.textPrimary else p.textMuted,
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                    label = "subTabColor"
                )
                Column(
                    modifier = Modifier
                        .clickable { vm.selectTxFilter(filter) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        color = labelColor,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(1.5.dp)
                            .graphicsLayer {
                                scaleX = barScale
                                alpha = barScale
                            }
                            .background(p.focus)
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)

        if (state.txFilter == TransactionFilter.DEBTS) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (state.debtSummaries.isEmpty()) {
                    item {
                        Text(
                            "Belum ada catatan utang atau piutang.",
                            color = p.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(state.debtSummaries, key = { it.debt.id }, contentType = { "debt" }) { sum ->
                        val isOwe = sum.debt.direction == DebtDirection.OWE
                        val status = when {
                            sum.isSettled -> "LUNAS"
                            sum.isOverdue -> "TELAT"
                            sum.isDueSoon -> "JATUH TEMPO"
                            else -> "AKTIF"
                        }
                        val accent = when {
                            sum.isSettled -> p.success
                            isOwe || sum.isOverdue -> p.danger
                            sum.isDueSoon -> p.warning
                            else -> p.textSecondary
                        }
                        val payments = state.paymentsByDebt[sum.debt.id].orEmpty()

                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = sum.debt.counterparty,
                                        color = if (isOwe && !sum.isSettled) p.danger else p.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val dirLabel = if (isOwe) "Utang saya" else "Piutang saya"
                                    val dueLabel = sum.debt.dueEpochDay?.let { " · tempo ${Formatters.fullDate(it)}" } ?: ""
                                    Text(
                                        text = "$dirLabel$dueLabel",
                                        color = p.textMuted,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.rupiahSpaced(sum.remaining),
                                        color = if (sum.isSettled) p.textMuted else accent,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        style = TabularStyle
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = status,
                                        color = accent,
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                            }

                            if (payments.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    payments.forEach { pay ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "  ${Formatters.shortDate(pay.dateEpochDay)} · ${Formatters.rupiahSpaced(pay.amount)}",
                                                color = p.textMuted,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                style = TabularStyle
                                            )
                                            TextButton(onClick = { vm.deleteDebtPayment(pay.id) }) {
                                                Text("Batalkan", color = p.danger, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!sum.isSettled) {
                                    TextButton(onClick = { onPayDebt(sum) }) {
                                        Text("Cicil / lunasi", color = p.success, fontSize = 12.sp)
                                    }
                                }
                                TextButton(onClick = { onRequestDeleteDebt(sum) }) {
                                    Text("Hapus", color = p.textMuted, fontSize = 12.sp)
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                    }
                }
            }
        } else {
            val filtered = remember(state.snapshot.transactions, state.txFilter) {
                when (state.txFilter) {
                    TransactionFilter.ALL -> state.snapshot.transactions
                    TransactionFilter.INCOME -> state.snapshot.transactions.filter { it.kind == TransactionKind.INCOME }
                    TransactionFilter.EXPENSE -> state.snapshot.transactions.filter { it.kind == TransactionKind.EXPENSE }
                    TransactionFilter.DEBTS -> emptyList()
                }.sortedByDescending { it.dateEpochDay }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            "Belum ada transaksi di kategori ini.",
                            color = p.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(filtered, key = { it.id }, contentType = { "tx" }) { tx ->
                        val vaultLabel = if (tx.kind == TransactionKind.TRANSFER) {
                            "${vaultNames[tx.vaultId] ?: "-"} → ${vaultNames[tx.targetVaultId] ?: "-"}"
                        } else {
                            vaultNames[tx.vaultId] ?: "-"
                        }
                        val amountText = when (tx.kind) {
                            TransactionKind.INCOME -> Formatters.rupiahSpaced(tx.amount, showSign = true)
                            TransactionKind.EXPENSE -> Formatters.rupiahSpaced(-tx.amount)
                            TransactionKind.TRANSFER -> Formatters.rupiahSpaced(tx.amount)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                LedgerFeedRow(
                                    p = p,
                                    title = tx.note.ifBlank { tx.category },
                                    meta = "${tx.category} · $vaultLabel · ${Formatters.relativeDay(tx.dateEpochDay, today)}",
                                    amount = amountText,
                                    titleColor = p.textPrimary,
                                    amountColor = if (tx.kind == TransactionKind.INCOME) p.success else p.textPrimary,
                                    tag = if (tx.kind == TransactionKind.TRANSFER) "TRANSFER" else null,
                                    onClick = {}
                                )
                            }
                            if (tx.linkedDebtId == null && tx.linkedPaymentId == null) {
                                IconButton(
                                    onClick = { onRequestEditTx(tx) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Ubah transaksi",
                                        tint = p.textDim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRequestDeleteTx(tx) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus transaksi",
                                        tint = p.textDim,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultsScreen(
    state: LedgerUiState,
    vm: LedgerViewModel,
    onOpenAddVault: () -> Unit,
    onRequestArchive: (Vault) -> Unit,
    onRequestEdit: (Vault) -> Unit,
    onRequestDelete: (Vault) -> Unit
) {
    val p = LocalGitHubPalette.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VAULT",
                    color = p.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.1.sp
                )
                TextButton(onClick = onOpenAddVault) {
                    Text("+ Tambah vault", color = p.textPrimary, fontSize = 12.sp)
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        }

        if (state.snapshot.vaults.isEmpty()) {
            item {
                Text(
                    "Belum ada vault. Tambahkan rekening bank, e-wallet, atau tunai.",
                    color = p.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            items(state.snapshot.vaults, key = { it.id }, contentType = { "vault" }) { v ->
                val bal = state.vaultBalances[v.id] ?: 0L
                val kindLabel = when (v.kind) {
                    VaultKind.BANK -> "BANK"
                    VaultKind.E_WALLET -> "E-WALLET"
                    VaultKind.CASH -> "TUNAI"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = if (v.archived) "${v.name} (arsip)" else v.name,
                            color = if (v.archived) p.textMuted else p.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = kindLabel,
                            color = p.textMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.6.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.rupiahSpaced(bal),
                            color = if (bal < 0) p.danger else p.textPrimary,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            style = TabularStyle
                        )
                        if (!v.archived) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Arsipkan",
                                color = p.textMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { onRequestArchive(v) }.padding(vertical = 2.dp)
                            )
                        } else {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Aktifkan",
                                color = p.success,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { vm.unarchiveVault(v.id) }.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Ubah",
                                color = p.textMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { onRequestEdit(v) }.padding(vertical = 2.dp)
                            )
                            Text(
                                text = "Hapus",
                                color = p.danger,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { onRequestDelete(v) }.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    state: LedgerUiState,
    onToggleTheme: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestDemo: () -> Unit,
    onOpenDebts: () -> Unit,
    onUpdateWidgetConfig: (com.gitledger.app.domain.SummaryWidgetConfig) -> Unit,
    onResetWidgetConfig: () -> Unit,
    onImportWidgetSpec: (String) -> Boolean,
    onNotify: (String) -> Unit
) {
    val p = LocalGitHubPalette.current
    var showWidgetSettings by remember { mutableStateOf(false) }
    if (showWidgetSettings) {
        SummaryWidgetSettingsPanel(
            state = state,
            onBack = { showWidgetSettings = false },
            onUpdateConfig = onUpdateWidgetConfig,
            onResetConfig = onResetWidgetConfig,
            onImportSpec = onImportWidgetSpec,
            onNotify = onNotify
        )
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "ATUR",
                color = p.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.1.sp
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        }

        item {
            SettingsRow(
                title = "Kekayaan bersih",
                meta = "Kas dikurangi utang ditambah piutang",
                trailing = Formatters.rupiahSpaced(state.netWorth),
                trailingColor = if (state.netWorth >= 0) p.success else p.danger,
                onClick = onOpenDebts
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Utang & piutang",
                meta = "${state.debtSummaries.count { !it.isSettled }} catatan aktif",
                trailing = Formatters.rupiahSpaced(state.totalOwe),
                trailingColor = if (state.totalOwe > 0) p.danger else p.textMuted,
                onClick = onOpenDebts
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Tampilan Ringkasan",
                meta = "${state.summaryWidgetConfig.activeWidget.label} · ${state.summaryWidgetConfig.layoutMode.label} · ${state.summaryWidgetConfig.heroMinHeight}dp",
                trailing = "Atur →",
                trailingColor = p.textPrimary,
                onClick = { showWidgetSettings = true }
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Tampilan",
                meta = "Tema layar utama",
                trailing = if (state.darkTheme) "Gelap OLED" else "Terang",
                trailingColor = p.textSecondary,
                onClick = onToggleTheme
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Ekspor backup JSON",
                meta = "Simpan seluruh ledger ke file",
                trailing = "Ekspor",
                trailingColor = p.textSecondary,
                onClick = onExportBackup
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Impor backup JSON",
                meta = "Ganti data dari file backup valid",
                trailing = "Impor",
                trailingColor = p.textSecondary,
                onClick = onImportBackup
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
            SettingsRow(
                title = "Muat contoh data",
                meta = "Isi ledger dengan transaksi simulasi",
                trailing = "Muat",
                trailingColor = p.textMuted,
                onClick = onRequestDemo
            )
            HorizontalDivider(thickness = 0.75.dp, color = p.hairline)
        }

        item {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "${state.snapshot.vaults.size} vault · ${state.snapshot.transactions.size} commit · ${state.snapshot.notes.size} catatan",
                color = p.textDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    meta: String,
    trailing: String,
    trailingColor: Color,
    onClick: () -> Unit
) {
    val p = LocalGitHubPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Text(meta, color = p.textMuted, fontSize = 11.sp)
        }
        Text(
            text = trailing,
            color = trailingColor,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            style = TabularStyle
        )
    }
}

@Composable
private fun DailyNoteDialog(
    epochDay: Long,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val p = LocalGitHubPalette.current
    var draft by remember { mutableStateOf(initialNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = { Text(Formatters.fullDate(epochDay), fontSize = 15.sp, fontWeight = FontWeight.Medium) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Catatan harian") },
                colors = ledgerFieldColors(p),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text("Simpan", color = p.textPrimary, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = p.textMuted)
            }
        }
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val p = LocalGitHubPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = { Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium) },
        text = { Text(body, fontSize = 13.sp) },
        confirmButton = {
            var submitted by remember { mutableStateOf(false) }
            TextButton(
                enabled = !submitted,
                onClick = {
                    submitted = true
                    onConfirm()
                }
            ) {
                Text(confirmLabel, color = if (!submitted) p.danger else p.textMuted, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = p.textMuted)
            }
        }
    )
}

@Composable
private fun VaultPicker(
    vaults: List<Vault>,
    selectedId: String?,
    includeNone: Boolean = false,
    onSelect: (String?) -> Unit
) {
    val p = LocalGitHubPalette.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (includeNone) {
            item(key = "__none__") {
                VaultChip("Tanpa vault", selectedId == null, p) { onSelect(null) }
            }
        }
        items(vaults, key = { it.id }) { v ->
            VaultChip(v.name, selectedId == v.id, p) { onSelect(v.id) }
        }
    }
}

@Composable
private fun VaultChip(label: String, selected: Boolean, p: GitHubPalette, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) p.focus.copy(alpha = 0.12f) else Color.Transparent)
            .border(0.75.dp, if (selected) p.focus else p.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) p.textPrimary else p.textMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVaultDialog(
    initial: Vault? = null,
    onDismiss: () -> Unit,
    onSave: (String, VaultKind, Long) -> Unit
) {
    val p = LocalGitHubPalette.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var balanceText by remember { mutableStateOf(initial?.openingBalance?.toString() ?: "0") }
    var kind by remember { mutableStateOf(initial?.kind ?: VaultKind.BANK) }
    val parsedBalance = if (balanceText.isEmpty()) 0L else balanceText.toLongOrNull()
    val valid = name.trim().isNotEmpty() && parsedBalance != null
    var submitted by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = {
            Text(
                if (initial == null) "Tambah vault" else "Ubah vault",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama (mis. BCA, Tunai)") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter(Char::isDigit) },
                    label = { Text("Saldo awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VaultKind.entries.forEach { k ->
                        TextButton(onClick = { kind = k }) {
                            Text(
                                k.name,
                                fontSize = 11.sp,
                                color = if (kind == k) p.textPrimary else p.textMuted,
                                fontWeight = if (kind == k) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !submitted,
                onClick = {
                    submitted = true
                    onSave(name, kind, parsedBalance ?: 0L)
                }
            ) {
                Text("Simpan vault", color = if (valid && !submitted) p.textPrimary else p.textMuted, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTransactionDialog(
    state: LedgerUiState,
    editing: Transaction? = null,
    onDismiss: () -> Unit,
    onSave: (TransactionKind, Long, Long, String, String?, String, String) -> Unit
) {
    val p = LocalGitHubPalette.current
    // The original vault stays selectable when editing, even if archived; engine allows correcting it.
    val activeVaults = remember(state.snapshot.vaults, editing) {
        state.snapshot.vaults.filter {
            !it.archived || it.id == editing?.vaultId || it.id == editing?.targetVaultId
        }
    }
    var kind by remember { mutableStateOf(editing?.kind ?: TransactionKind.EXPENSE) }
    var amountText by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var category by remember { mutableStateOf(editing?.category ?: "") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var sourceId by remember { mutableStateOf(editing?.vaultId ?: activeVaults.firstOrNull()?.id ?: "") }
    var targetId by remember { mutableStateOf(editing?.targetVaultId ?: activeVaults.getOrNull(1)?.id ?: "") }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(activeVaults) {
        if (activeVaults.none { it.id == sourceId }) sourceId = activeVaults.firstOrNull()?.id ?: ""
        if (activeVaults.none { it.id == targetId } || targetId == sourceId) {
            targetId = activeVaults.firstOrNull { it.id != sourceId }?.id ?: ""
        }
    }

    val amount = amountText.toLongOrNull() ?: 0L
    val transferValid = kind != TransactionKind.TRANSFER || (targetId.isNotBlank() && targetId != sourceId)
    val valid = amount > 0L && sourceId.isNotBlank() && transferValid

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = {
            Text(
                if (editing == null) "Catat transaksi" else "Ubah transaksi",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TransactionKind.entries.forEach { k ->
                        val label = when (k) {
                            TransactionKind.EXPENSE -> "Keluar"
                            TransactionKind.INCOME -> "Masuk"
                            TransactionKind.TRANSFER -> "Transfer"
                        }
                        TextButton(onClick = { kind = k }) {
                            Text(
                                label,
                                fontSize = 12.sp,
                                color = if (kind == k) p.textPrimary else p.textMuted,
                                fontWeight = if (kind == k) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Judul / catatan") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                if (activeVaults.isNotEmpty()) {
                    Text("Sumber vault", fontSize = 11.sp, color = p.textMuted)
                    VaultPicker(
                        vaults = activeVaults,
                        selectedId = sourceId,
                        onSelect = { chosen ->
                            if (chosen != null) {
                                sourceId = chosen
                                if (targetId == chosen) {
                                    targetId = activeVaults.firstOrNull { it.id != chosen }?.id ?: ""
                                }
                            }
                        }
                    )
                    if (kind == TransactionKind.TRANSFER) {
                        val targets = activeVaults.filter { it.id != sourceId }
                        Text("Tujuan vault", fontSize = 11.sp, color = p.textMuted)
                        if (targets.isEmpty()) {
                            Text("Tambahkan minimal 2 vault aktif untuk transfer.", fontSize = 11.sp, color = p.warning)
                        } else {
                            VaultPicker(
                                vaults = targets,
                                selectedId = targetId,
                                onSelect = { chosen -> if (chosen != null) targetId = chosen }
                            )
                        }
                    }
                } else {
                    Text("Tambahkan minimal 1 vault dulu.", color = p.warning, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !submitted,
                onClick = {
                    submitted = true
                    onSave(
                        kind,
                        amount,
                        editing?.dateEpochDay ?: state.selectedDay,
                        sourceId,
                        if (kind == TransactionKind.TRANSFER) targetId else null,
                        category,
                        note
                    )
                }
            ) {
                Text("Simpan", color = if (valid && !submitted) p.textPrimary else p.textMuted, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}

@Composable
private fun AddDebtDialog(
    state: LedgerUiState,
    onDismiss: () -> Unit,
    onSave: (DebtDirection, String, Long, Long?, String, String?) -> Unit
) {
    val p = LocalGitHubPalette.current
    val activeVaults = remember(state.snapshot.vaults) { state.snapshot.vaults.filter { !it.archived } }
    var direction by remember { mutableStateOf(DebtDirection.OWE) }
    var counterparty by remember { mutableStateOf("") }
    var principalText by remember { mutableStateOf("") }
    var dueDaysText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var linkedVaultId by remember { mutableStateOf<String?>(null) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(activeVaults) {
        if (linkedVaultId != null && activeVaults.none { it.id == linkedVaultId }) linkedVaultId = null
    }

    val principal = principalText.toLongOrNull() ?: 0L
    val parsedDueDays = if (dueDaysText.isEmpty()) null else dueDaysText.toLongOrNull()
    val dueValid = dueDaysText.isEmpty() || (parsedDueDays != null && parsedDueDays in 0L..36500L)
    val valid = counterparty.trim().isNotEmpty() && principal > 0L && dueValid

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = { Text("Catat utang / piutang", fontSize = 15.sp, fontWeight = FontWeight.Medium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { direction = DebtDirection.OWE }) {
                        Text(
                            "Utang saya",
                            color = if (direction == DebtDirection.OWE) p.danger else p.textMuted,
                            fontWeight = if (direction == DebtDirection.OWE) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                    TextButton(onClick = { direction = DebtDirection.OWED }) {
                        Text(
                            "Piutang",
                            color = if (direction == DebtDirection.OWED) p.success else p.textMuted,
                            fontWeight = if (direction == DebtDirection.OWED) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = { Text("Nama orang / pihak") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = dueDaysText,
                    onValueChange = { dueDaysText = it.filter(Char::isDigit) },
                    label = { Text("Jatuh tempo (hari lagi, opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                VaultPicker(
                    vaults = activeVaults,
                    selectedId = linkedVaultId,
                    includeNone = true,
                    onSelect = { linkedVaultId = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !submitted,
                onClick = {
                    submitted = true
                    val due = parsedDueDays?.let { LocalDate.now().toEpochDay() + it }
                    onSave(direction, counterparty, principal, due, note, linkedVaultId)
                }
            ) {
                Text("Simpan", color = if (valid && !submitted) p.textPrimary else p.textMuted, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}

@Composable
private fun PayDebtDialog(
    summary: DebtSummary,
    state: LedgerUiState,
    onDismiss: () -> Unit,
    onSave: (Long, String?, String) -> Unit
) {
    val p = LocalGitHubPalette.current
    val activeVaults = remember(state.snapshot.vaults) { state.snapshot.vaults.filter { !it.archived } }
    var amountText by remember { mutableStateOf(summary.remaining.toString()) }
    var note by remember { mutableStateOf("") }
    var vaultId by remember { mutableStateOf<String?>(activeVaults.firstOrNull()?.id) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(activeVaults) {
        if (vaultId != null && activeVaults.none { it.id == vaultId }) vaultId = activeVaults.firstOrNull()?.id
    }

    val amount = amountText.toLongOrNull() ?: 0L
    val valid = amount in 1L..summary.remaining

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(10.dp),
        title = { Text("Bayar ${summary.debt.counterparty}", fontSize = 15.sp, fontWeight = FontWeight.Medium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sisa ${Formatters.rupiahSpaced(summary.remaining)}", fontSize = 12.sp, style = TabularStyle, color = p.textMuted)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal bayar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    colors = ledgerFieldColors(p),
                    shape = RoundedCornerShape(8.dp)
                )
                VaultPicker(
                    vaults = activeVaults,
                    selectedId = vaultId,
                    includeNone = true,
                    onSelect = { vaultId = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid && !submitted,
                onClick = {
                    submitted = true
                    onSave(amount, vaultId, note)
                }
            ) {
                Text("Simpan bayar", color = if (valid && !submitted) p.textPrimary else p.textMuted, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}
