package com.gitledger.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import android.os.Build
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind

private val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Int = 14,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGitHubPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.glassSurface)
            .border(1.dp, p.glassBorder, shape)
            .padding(padding.dp),
        content = content
    )
}

@Composable
private fun glassFieldColors(p: GitHubPalette) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = p.textPrimary,
    unfocusedTextColor = p.textPrimary,
    focusedBorderColor = p.success,
    unfocusedBorderColor = p.glassBorder,
    focusedLabelColor = p.success,
    unfocusedLabelColor = p.textMuted,
    cursorColor = p.success,
    focusedContainerColor = p.bgSubtle.copy(alpha = 0.55f),
    unfocusedContainerColor = p.bgSubtle.copy(alpha = 0.35f)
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
    var showAddTx by remember { mutableStateOf(false) }
    var showAddVault by remember { mutableStateOf(false) }
    var showAddDebt by remember { mutableStateOf(false) }
    var payingDebtId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDebtId by remember { mutableStateOf<String?>(null) }
    var confirmArchiveVaultId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteTxId by remember { mutableStateOf<String?>(null) }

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
            ) { CircularProgressIndicator(color = p.success) }
            return
        }
        is LoadState.Failed -> {
            Box(
                modifier = Modifier.fillMaxSize().background(p.bgCanvas).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Data gagal dimuat", color = p.textPrimary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(ls.message, color = p.textMuted)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { vm.retryLoad() }) { Text("Coba Lagi") }
                    if (ls.canExportRaw) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onExportBackup) { Text("Ekspor Data Mentah") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onImportBackup) { Text("Impor Backup") }
                }
            }
            return
        }
        is LoadState.Ready -> Unit
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgCanvas)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.bgCanvas)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "GitLedger",
                        color = p.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(onClick = onExportBackup) {
                            Icon(Icons.Default.Download, contentDescription = "Ekspor Backup", tint = p.textMuted)
                        }
                        IconButton(onClick = onImportBackup) {
                            Icon(Icons.Default.Upload, contentDescription = "Impor Backup", tint = p.textMuted)
                        }
                        IconButton(onClick = vm::toggleTheme) {
                            Icon(
                                if (state.darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Ganti Tema",
                                tint = p.textMuted
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    shape = RoundedCornerShape(18.dp),
                    onClick = {
                        when (state.activeTab) {
                            AppTab.VAULTS -> showAddVault = true
                            AppTab.DEBTS -> showAddDebt = true
                            else -> showAddTx = true
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah")
                }
            },
            bottomBar = {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = p.textPrimary,
                    indicatorColor = Color.White.copy(alpha = 0.14f),
                    unselectedIconColor = p.textMuted,
                    unselectedTextColor = p.textMuted
                )
                NavigationBar(
                    containerColor = p.glassSurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(0.75.dp, p.glassBorder, RoundedCornerShape(28.dp))
                ) {
                    NavigationBarItem(
                        selected = state.activeTab == AppTab.OVERVIEW,
                        onClick = { vm.selectTab(AppTab.OVERVIEW) },
                        icon = { Icon(Icons.Default.GridView, contentDescription = "Overview") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = state.activeTab == AppTab.TRANSACTIONS,
                        onClick = { vm.selectTab(AppTab.TRANSACTIONS) },
                        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Transaksi") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = state.activeTab == AppTab.VAULTS,
                        onClick = { vm.selectTab(AppTab.VAULTS) },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Vault") },
                        colors = navColors
                    )
                    NavigationBarItem(
                        selected = state.activeTab == AppTab.DEBTS,
                        onClick = { vm.selectTab(AppTab.DEBTS) },
                        icon = { Icon(Icons.Default.CreditCard, contentDescription = "Hutang") },
                        colors = navColors
                    )
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when (state.activeTab) {
                    AppTab.OVERVIEW -> OverviewScreen(state, vm, onOpenAddVault = { showAddVault = true })
                    AppTab.TRANSACTIONS -> TransactionsScreen(state, onRequestDelete = { confirmDeleteTxId = it.id })
                    AppTab.VAULTS -> VaultsScreen(
                        state = state,
                        onOpenAddVault = { showAddVault = true },
                        onRequestArchive = { confirmArchiveVaultId = it.id }
                    )
                    AppTab.DEBTS -> DebtsScreen(
                        state = state,
                        vm = vm,
                        onOpenAddDebt = { showAddDebt = true },
                        onPayDebt = { payingDebtId = it.debt.id },
                        onRequestDeleteDebt = { confirmDeleteDebtId = it.debt.id }
                    )
                }
            }
        }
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

    if (showAddDebt) {
        AddDebtDialog(state = state, onDismiss = { showAddDebt = false }) { dir, cp, principal, due, note, vaultId ->
            vm.addDebt(dir, cp, principal, java.time.LocalDate.now().toEpochDay(), due, note, vaultId)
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
                title = "Hapus hutang ${live.debt.counterparty}?",
                body = if (count > 0) "Ini juga menghapus $count riwayat cicilan terkait." else "Catatan ini akan dihapus permanen.",
                confirmLabel = "Hapus Hutang",
                onDismiss = { confirmDeleteDebtId = null },
                onConfirm = {
                    vm.deleteDebt(live.debt.id)
                    confirmDeleteDebtId = null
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
                body = "Riwayat transaksi dan saldo tetap tersimpan, tapi Vault disembunyikan dari form baru.",
                confirmLabel = "Arsipkan Vault",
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
                confirmLabel = "Hapus Transaksi",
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
            title = if (pendingEmpty) "Impor backup kosong?" else "Ganti semua data dengan backup ini?",
            body = if (pendingEmpty) {
                "Backup ini tidak berisi data apa pun. Mengimpornya akan menghapus seluruh vault, transaksi, hutang, dan catatan saat ini."
            } else {
                "Backup berisi ${pending.vaults.size} vault, ${pending.transactions.size} transaksi, " +
                    "${pending.debts.size} hutang/piutang, dan ${pending.notes.size} catatan. " +
                    "Data saat ini akan diganti seluruhnya dan tidak bisa dikembalikan."
            },
            confirmLabel = "Impor & Ganti Data",
            onDismiss = vm::cancelImport,
            onConfirm = vm::confirmImport
        )
    }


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
        shape = RoundedCornerShape(18.dp),
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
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
                Text(confirmLabel, color = if (!submitted) p.danger else p.textMuted, fontWeight = FontWeight.SemiBold)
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
                VaultChip("Tanpa Vault", selectedId == null, p) { onSelect(null) }
            }
        }
        items(vaults, key = { it.id }, contentType = { "vault-chip" }) { v ->
            VaultChip(v.name, selectedId == v.id, p) { onSelect(v.id) }
        }
    }
}

@Composable
private fun VaultChip(label: String, selected: Boolean, p: GitHubPalette, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) p.successStrong.copy(alpha = 0.2f) else p.bgSubtle.copy(alpha = 0.4f))
            .border(1.dp, if (selected) p.success else p.glassBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) p.textPrimary else p.textMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewScreen(state: LedgerUiState, vm: LedgerViewModel, onOpenAddVault: () -> Unit) {
    val p = LocalGitHubPalette.current
    val dayTxs = state.snapshot.transactions.filter { it.dateEpochDay == state.selectedDay }
    val savedNote = state.snapshot.notes.find { it.dateEpochDay == state.selectedDay }?.content ?: ""
    var confirmDemo by remember { mutableStateOf(false) }
    var noteDraft by remember(state.selectedDay) { mutableStateOf(savedNote) }
    var lastSavedNote by remember(state.selectedDay) { mutableStateOf(savedNote) }
    LaunchedEffect(savedNote) {
        if (noteDraft == lastSavedNote) noteDraft = savedNote
        lastSavedNote = savedNote
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Rail vault: inisial lingkaran + saldo vertikal, struktur referensi al.
        Column(
            modifier = Modifier.width(64.dp).fillMaxSize().border(0.75.dp, p.glassBorder).padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Git\nLedger", color = p.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            state.snapshot.vaults.forEach { vault ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).border(1.dp, p.textMuted, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(vault.name.take(1).uppercase(), color = p.textPrimary, fontSize = 14.sp)
                    }
                    Text(
                        Formatters.rupiah(state.vaultBalances[vault.id] ?: 0L),
                        color = p.textMuted, fontSize = 9.sp, maxLines = 1,
                        modifier = Modifier.rotate(-90f)
                    )
                }
            }
        }
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.snapshot.vaults.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Mulai catat keuanganmu", color = p.textPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Tambahkan rekening atau cash pertamamu untuk mulai mencatat.", color = p.textMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    // Jalur utama penuh; contoh data sekunder, bukan pilihan setara.
                    Button(
                        onClick = onOpenAddVault,
                        colors = ButtonDefaults.buttonColors(containerColor = p.successStrong),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tambah Vault", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { confirmDemo = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("atau lihat contoh data dulu", color = p.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("TOTAL KAS", color = p.textMuted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                AnimatedContent(
                    targetState = state.availableCash,
                    transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith fadeOut() },
                    label = "totalKas"
                ) { cash ->
                    Text(
                        Formatters.rupiah(cash),
                        color = if (cash < 0) p.danger else p.success,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularStyle
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kekayaan Bersih  ", color = p.textMuted, fontSize = 12.sp)
                    Text(
                        Formatters.rupiah(state.netWorth),
                        color = if (state.netWorth >= 0) p.success else p.danger,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularStyle
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Hutang", Formatters.rupiah(state.totalOwe), if (state.totalOwe > 0) p.danger else p.textMuted, Modifier.weight(1f))
                StatCard("Piutang", Formatters.rupiah(state.totalOwed), if (state.totalOwed > 0) p.success else p.textMuted, Modifier.weight(1f))
            }
        }

        item {
            GithubCalendarCard(
                weeks = state.calendarWeeks,
                year = state.year,
                mode = state.calendarMode,
                selectedDay = state.selectedDay,
                onSelectDay = vm::selectDay,
                onModeChange = vm::selectMode,
                onYearChange = vm::selectYear
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(Formatters.fullDate(state.selectedDay), color = p.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Catatan harian") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { vm.saveDailyNote(state.selectedDay, noteDraft) }) {
                        Text("Simpan Catatan", color = p.success, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (dayTxs.isEmpty()) {
                    Text("Belum ada transaksi pada tanggal ini.", color = p.textMuted, fontSize = 12.sp)
                } else {
                    dayTxs.forEach { tx ->
                        val signColor = when (tx.kind) {
                            TransactionKind.INCOME -> p.success
                            TransactionKind.EXPENSE -> p.danger
                            TransactionKind.TRANSFER -> p.accentBlue
                        }
                        val prefix = when (tx.kind) {
                            TransactionKind.INCOME -> "+"
                            TransactionKind.EXPENSE -> "-"
                            TransactionKind.TRANSFER -> ""
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.category, color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                if (tx.note.isNotBlank()) {
                                    Text(tx.note, color = p.textMuted, fontSize = 11.sp)
                                }
                            }
                            Text(
                                text = "$prefix${Formatters.rupiah(tx.amount)}",
                                color = signColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TabularStyle
                            )
                        }
                    }
                }
            }
        }
    }
    }
    if (confirmDemo) {
        ConfirmDialog(
            title = "Muat contoh data?",
            body = "Contoh data mengganti seluruh data saat ini, termasuk hutang dan catatan yang mungkin sudah ada. Data yang terganti tidak bisa dikembalikan.",
            confirmLabel = "Muat Contoh Data",
            onDismiss = { confirmDemo = false },
            onConfirm = {
                confirmDemo = false
                vm.loadDemoData()
            }
        )
    }

}

@Composable
private fun TransactionsScreen(state: LedgerUiState, onRequestDelete: (Transaction) -> Unit) {
    val p = LocalGitHubPalette.current
    val vaultNames = remember(state.snapshot.vaults) { state.snapshot.vaults.associate { it.id to it.name } }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.snapshot.transactions.isEmpty()) {
            item { Text("Belum ada transaksi.", color = p.textMuted, fontSize = 13.sp) }
        } else {
            items(state.snapshot.transactions, key = { it.id }, contentType = { "transaction" }) { tx ->
                val color = when (tx.kind) {
                    TransactionKind.INCOME -> p.success
                    TransactionKind.EXPENSE -> p.danger
                    TransactionKind.TRANSFER -> p.accentBlue
                }
                val prefix = when (tx.kind) {
                    TransactionKind.INCOME -> "+"
                    TransactionKind.EXPENSE -> "-"
                    TransactionKind.TRANSFER -> ""
                }
                val vaultLabel = if (tx.kind == TransactionKind.TRANSFER) {
                    "${vaultNames[tx.vaultId] ?: "-"} -> ${vaultNames[tx.targetVaultId] ?: "-"}"
                } else {
                    vaultNames[tx.vaultId] ?: "-"
                }
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.category, color = p.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("${Formatters.shortDate(tx.dateEpochDay)} · $vaultLabel", color = p.textMuted, fontSize = 11.sp)
                            if (tx.note.isNotBlank()) {
                                Text(tx.note, color = p.textMuted, fontSize = 11.sp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "$prefix${Formatters.rupiah(tx.amount)}",
                                color = color,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                style = TabularStyle
                            )
                            if (tx.linkedDebtId == null && tx.linkedPaymentId == null) {
                                IconButton(onClick = { onRequestDelete(tx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus Transaksi", tint = p.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultsScreen(
    state: LedgerUiState,
    onOpenAddVault: () -> Unit,
    onRequestArchive: (Vault) -> Unit
) {
    val p = LocalGitHubPalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Vault (Rekening & Cash)", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                TextButton(onClick = onOpenAddVault) {
                    Text("+ Tambah", color = p.success)
                }
            }
        }
        items(state.snapshot.vaults, key = { it.id }, contentType = { "vault" }) { v ->
            val bal = state.vaultBalances[v.id] ?: 0L
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            if (v.archived) "${v.name} (Arsip)" else v.name,
                            color = if (v.archived) p.textMuted else p.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(v.kind.name, color = p.textMuted, fontSize = 11.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Formatters.rupiah(bal), color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, style = TabularStyle)
                        if (!v.archived) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { onRequestArchive(v) }) {
                                Text("Arsipkan", color = p.danger, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsScreen(
    state: LedgerUiState,
    vm: LedgerViewModel,
    onOpenAddDebt: () -> Unit,
    onPayDebt: (DebtSummary) -> Unit,
    onRequestDeleteDebt: (DebtSummary) -> Unit
) {
    val p = LocalGitHubPalette.current
    val summaries = state.debtSummaries

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Hutang & Piutang", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                TextButton(onClick = onOpenAddDebt) {
                    Text("+ Tambah", color = p.success)
                }
            }
        }
        if (summaries.isEmpty()) {
            item { Text("Belum ada catatan hutang atau piutang.", color = p.textMuted, fontSize = 13.sp) }
        } else {
            items(summaries, key = { it.debt.id }, contentType = { "debt" }) { sum ->
                val isOwe = sum.debt.direction == DebtDirection.OWE
                val badgeText = when {
                    sum.isSettled -> "Lunas"
                    sum.isOverdue -> "Telat"
                    sum.isDueSoon -> "Jatuh Tempo"
                    else -> "Aktif"
                }
                val badgeColor = when {
                    sum.isSettled -> p.success
                    sum.isOverdue -> p.danger
                    sum.isDueSoon -> p.warning
                    else -> p.accentBlue
                }
                val payments = state.paymentsByDebt[sum.debt.id].orEmpty()
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                sum.debt.counterparty,
                                color = p.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(if (isOwe) "Hutang saya" else "Piutang saya", color = p.textMuted, fontSize = 11.sp)
                        }
                        Text(
                            badgeText,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, badgeColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .background(badgeColor.copy(alpha = 0.12f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Sisa: ${Formatters.rupiah(sum.remaining)}", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, style = TabularStyle)
                        Text("Total: ${Formatters.rupiah(sum.debt.principalAmount)}", color = p.textMuted, fontSize = 12.sp, style = TabularStyle)
                    }
                    sum.debt.dueEpochDay?.let {
                        Spacer(Modifier.height(4.dp))
                        Text("Jatuh tempo: ${Formatters.fullDate(it)}", color = p.textMuted, fontSize = 11.sp)
                    }
                    if (payments.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.bgCanvas.copy(alpha = 0.6f))
                                .border(0.75.dp, p.glassBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            payments.forEach { pay ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${Formatters.shortDate(pay.dateEpochDay)} · ${Formatters.rupiah(pay.amount)}",
                                        color = p.textMuted,
                                        fontSize = 11.sp,
                                        style = TabularStyle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    TextButton(onClick = { vm.deleteDebtPayment(pay.id) }) {
                                        Text("Batalkan Cicilan", color = p.danger, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!sum.isSettled) {
                            OutlinedButton(onClick = { onPayDebt(sum) }, shape = RoundedCornerShape(10.dp)) {
                                Text("Cicil / Lunasi", color = p.success, fontSize = 12.sp)
                            }
                        }
                        TextButton(onClick = { onRequestDeleteDebt(sum) }) {
                            Text("Hapus Hutang", color = p.danger, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val p = LocalGitHubPalette.current
    GlassCard(modifier = modifier, padding = 12) {
        Text(label, color = p.textMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TabularStyle)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVaultDialog(onDismiss: () -> Unit, onSave: (String, VaultKind, Long) -> Unit) {
    val p = LocalGitHubPalette.current
    var name by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("0") }
    var kind by remember { mutableStateOf(VaultKind.BANK) }
    val parsedBalance = if (balanceText.isEmpty()) 0L else balanceText.toLongOrNull()
    val valid = name.trim().isNotEmpty() && parsedBalance != null
    var submitted by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(18.dp),
        title = { Text("Tambah Vault") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama (mis. BCA, Cash)") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter(Char::isDigit) },
                    label = { Text("Saldo awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    VaultKind.entries.forEach { k ->
                        TextButton(onClick = { kind = k }) {
                            Text(
                                k.name,
                                color = if (kind == k) p.success else p.textMuted,
                                fontWeight = if (kind == k) FontWeight.Bold else FontWeight.Normal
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
                Text("Simpan Vault", color = if (valid && !submitted) p.success else p.textMuted, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTransactionDialog(
    state: LedgerUiState,
    onDismiss: () -> Unit,
    onSave: (TransactionKind, Long, Long, String, String?, String, String) -> Unit
) {
    val p = LocalGitHubPalette.current
    val activeVaults = remember(state.snapshot.vaults) { state.snapshot.vaults.filter { !it.archived } }
    var kind by remember { mutableStateOf(TransactionKind.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var sourceId by remember { mutableStateOf(activeVaults.firstOrNull()?.id ?: "") }
    var targetId by remember { mutableStateOf(activeVaults.getOrNull(1)?.id ?: "") }
    var submitted by remember { mutableStateOf(false) }
    LaunchedEffect(activeVaults) {
        if (activeVaults.none { it.id == sourceId }) {
            sourceId = activeVaults.firstOrNull()?.id ?: ""
        }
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
        shape = RoundedCornerShape(18.dp),
        title = { Text("Catat Transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TransactionKind.entries.forEach { k ->
                        TextButton(onClick = { kind = k }) {
                            Text(
                                k.name,
                                fontSize = 11.sp,
                                color = if (kind == k) p.success else p.textMuted,
                                fontWeight = if (kind == k) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                if (activeVaults.isNotEmpty()) {
                    Text("Sumber Vault:", fontSize = 11.sp, color = p.textMuted)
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
                        Text("Tujuan Vault:", fontSize = 11.sp, color = p.textMuted)
                        if (targets.isEmpty()) {
                            Text("Tambahkan minimal 2 Vault aktif untuk transfer.", fontSize = 11.sp, color = p.warning)
                        } else {
                            VaultPicker(
                                vaults = targets,
                                selectedId = targetId,
                                onSelect = { chosen -> if (chosen != null) targetId = chosen }
                            )
                        }
                    }
                } else {
                    Text("Tambahkan minimal 1 Vault dulu.", color = p.warning, fontSize = 12.sp)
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
                        state.selectedDay,
                        sourceId,
                        if (kind == TransactionKind.TRANSFER) targetId else null,
                        category,
                        note
                    )
                }
            ) {
                Text("Simpan Transaksi", color = if (valid && !submitted) p.success else p.textMuted, fontWeight = FontWeight.SemiBold)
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
        if (linkedVaultId != null && activeVaults.none { it.id == linkedVaultId }) {
            linkedVaultId = null
        }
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
        shape = RoundedCornerShape(18.dp),
        title = { Text("Tambah Hutang / Piutang") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { direction = DebtDirection.OWE }) {
                        Text(
                            "Hutang Saya",
                            color = if (direction == DebtDirection.OWE) p.danger else p.textMuted,
                            fontWeight = if (direction == DebtDirection.OWE) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    TextButton(onClick = { direction = DebtDirection.OWED }) {
                        Text(
                            "Piutang",
                            color = if (direction == DebtDirection.OWED) p.success else p.textMuted,
                            fontWeight = if (direction == DebtDirection.OWED) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = { Text("Nama orang / pihak") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter(Char::isDigit) },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = dueDaysText,
                    onValueChange = { dueDaysText = it.filter(Char::isDigit) },
                    label = { Text("Jatuh tempo (hari dari sekarang, opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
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
                    val due = parsedDueDays?.let { java.time.LocalDate.now().toEpochDay() + it }
                    onSave(direction, counterparty, principal, due, note, linkedVaultId)
                }
            ) {
                Text("Simpan Hutang", color = if (valid && !submitted) p.success else p.textMuted, fontWeight = FontWeight.SemiBold)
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
        if (vaultId != null && activeVaults.none { it.id == vaultId }) {
            vaultId = activeVaults.firstOrNull()?.id
        }
    }
    val amount = amountText.toLongOrNull() ?: 0L
    val valid = amount in 1L..summary.remaining

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.glassElevated,
        titleContentColor = p.textPrimary,
        textContentColor = p.textMuted,
        shape = RoundedCornerShape(18.dp),
        title = { Text("Bayar: ${summary.debt.counterparty}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sisa: ${Formatters.rupiah(summary.remaining)}", fontSize = 12.sp, style = TabularStyle, color = p.textMuted)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal bayar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    colors = glassFieldColors(p),
                    shape = RoundedCornerShape(12.dp)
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
                Text("Simpan Pembayaran", color = if (valid && !submitted) p.success else p.textMuted, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = p.textMuted) } }
    )
}
