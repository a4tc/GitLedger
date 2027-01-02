package com.gitledger.app.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gitledger.app.data.LedgerRepository
import com.gitledger.app.data.SummaryWidgetConfigStore
import com.gitledger.app.domain.CalendarMode
import com.gitledger.app.domain.DayCell
import com.gitledger.app.domain.Debt
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtPayment
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.JsonCodec
import com.gitledger.app.domain.LedgerEngine
import com.gitledger.app.domain.LedgerInvariants
import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.SnapshotDiff
import com.gitledger.app.domain.SummaryWidgetConfig
import com.gitledger.app.domain.SummaryWidgetConfigCodec
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class AppTab {
    OVERVIEW,
    TRANSACTIONS,
    VAULTS,
    SETTINGS
}

enum class TransactionFilter {
    ALL,
    INCOME,
    EXPENSE,
    DEBTS
}

sealed interface LoadState {
    data object Loading : LoadState
    data object Ready : LoadState
    data class Failed(val message: String, val canExportRaw: Boolean) : LoadState
}

data class LedgerUiState(
    val loadState: LoadState = LoadState.Loading,
    val snapshot: LedgerSnapshot = LedgerSnapshot(),
    val activeTab: AppTab = AppTab.OVERVIEW,
    val darkTheme: Boolean = true,
    val calendarMode: CalendarMode = CalendarMode.NET,
    val year: Int = LocalDate.now().year,
    val selectedMonth: Int = LocalDate.now().monthValue,
    val selectedDay: Long = LocalDate.now().toEpochDay(),
    val txFilter: TransactionFilter = TransactionFilter.ALL,
    val balanceVisible: Boolean = true,
    val selectedVaultId: String? = null,
    val lastUpdatedTime: String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
    val vaultBalances: Map<String, Long> = emptyMap(),
    val availableCash: Long = 0L,
    val totalOwe: Long = 0L,
    val totalOwed: Long = 0L,
    val netWorth: Long = 0L,
    val debtSummaries: List<DebtSummary> = emptyList(),
    val paymentsByDebt: Map<String, List<DebtPayment>> = emptyMap(),
    val calendarWeeks: List<List<DayCell>> = emptyList(),
    val summaryWidgetConfig: SummaryWidgetConfig = SummaryWidgetConfig.default(),
    val pendingImport: LedgerSnapshot? = null,
    val message: String? = null
)

class LedgerViewModel(
    private val repo: LedgerRepository,
    private val widgetConfigStore: SummaryWidgetConfigStore? = null
) : ViewModel() {

    private val writeMutex = Mutex()
    private val initialLoad = CompletableDeferred<Unit>()
    // Guarded by writeMutex. Null until first Room snapshot; never mutate from placeholder state.
    private var authoritativeSnapshot: LedgerSnapshot? = null
    // Snapshot that failed validation: kept only for raw export / repair guidance.
    private var failedSnapshot: LedgerSnapshot? = null
    private var observeJob: kotlinx.coroutines.Job? = null
    private val _state = MutableStateFlow(
        LedgerUiState(
            summaryWidgetConfig = widgetConfigStore?.load() ?: SummaryWidgetConfig.default()
        )
    )
    val state: StateFlow<LedgerUiState> = _state.asStateFlow()

    init { startObserving() }

    fun retryLoad() {
        if (_state.value.loadState is LoadState.Failed) {
            _state.update { it.copy(loadState = LoadState.Loading, message = null) }
            startObserving()
        }
    }

    private fun startObserving() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            try {
                repo.observeSnapshot().collect { snap ->
                    writeMutex.withLock {
                        if (authoritativeSnapshot == snap) return@withLock
                        val invalid = LedgerInvariants.validate(snap)
                        if (invalid != null) {
                            failedSnapshot = snap
                            failLocked(
                                "Data lama tidak konsisten: ${invalid.message}. " +
                                    "Ekspor data mentah dulu, lalu impor backup yang valid untuk memperbaiki."
                            )
                            return@withLock
                        }
                        failedSnapshot = null
                        authoritativeSnapshot = snap
                        applyDerivedLocked(snap = snap)
                        initialLoad.complete(Unit)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                writeMutex.withLock {
                    failLocked("Gagal memuat data: ${e.message ?: "kesalahan penyimpanan"}. " +
                        "Coba lagi, atau impor backup valid untuk memperbaiki.")
                }
            }
        }
    }

    // Caller holds writeMutex. Settles initialLoad exceptionally so waiters
    // surface the error instead of hanging on the loading gate forever.
    private fun failLocked(message: String) {
        _state.update {
            it.copy(loadState = LoadState.Failed(message, canExportRaw = failedSnapshot != null))
        }
        initialLoad.completeExceptionally(IllegalStateException(message))
    }

    /** True when mutations may proceed; otherwise surfaces the load error. */
    private suspend fun awaitReady(): Boolean {
        try {
            initialLoad.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Load settled as Failed (or a later import/retry recovered it).
        }
        val ls = _state.value.loadState
        if (ls is LoadState.Ready) return true
        if (ls is LoadState.Failed) reportError(ls.message)
        return false
    }

    /** Import/export may run after load settles either way: they are the repair path. */
    private suspend fun awaitSettled() {
        try { initialLoad.await() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }

    // Caller must hold writeMutex: observer, writes, and re-derives are serialized,
    // so a stale snapshot can never overwrite a newer one.
    private suspend fun applyDerivedLocked(
        snap: LedgerSnapshot? = null,
        year: Int? = null,
        mode: CalendarMode? = null,
        message: String? = null
    ) {
        val cur = _state.value
        val targetSnap = snap ?: authoritativeSnapshot ?: cur.snapshot
        val targetYear = year ?: cur.year
        val targetMode = mode ?: cur.calendarMode
        val computed = withContext(Dispatchers.Default) {
            derive(targetSnap, targetYear, targetMode)
        }
        _state.update { latest ->
            latest.copy(
                loadState = if (authoritativeSnapshot != null) LoadState.Ready else latest.loadState,
                snapshot = targetSnap,
                year = targetYear,
                calendarMode = targetMode,
                vaultBalances = computed.vaultBalances,
                availableCash = computed.availableCash,
                totalOwe = computed.totalOwe,
                totalOwed = computed.totalOwed,
                netWorth = computed.netWorth,
                debtSummaries = computed.debtSummaries,
                paymentsByDebt = computed.paymentsByDebt,
                calendarWeeks = computed.calendarWeeks,
                lastUpdatedTime = LocalTime.now().format(timeFmt),
                message = message ?: latest.message
            )
        }
    }

    private data class DerivedValues(
        val vaultBalances: Map<String, Long>,
        val availableCash: Long,
        val totalOwe: Long,
        val totalOwed: Long,
        val netWorth: Long,
        val debtSummaries: List<DebtSummary>,
        val paymentsByDebt: Map<String, List<DebtPayment>>,
        val calendarWeeks: List<List<DayCell>>
    )

    private fun derive(snap: LedgerSnapshot, year: Int, mode: CalendarMode): DerivedValues {
        val today = LocalDate.now().toEpochDay()
        val balances = HashMap<String, Long>(snap.vaults.size)
        var cash = 0L
        for (v in snap.vaults) {
            val bal = LedgerEngine.vaultBalance(snap, v.id)
            balances[v.id] = bal
            cash = LedgerEngine.safeAdd(cash, bal)
        }
        val summaries = LedgerEngine.debtSummaries(snap, today)
        var owe = 0L
        var owed = 0L
        for (s in summaries) {
            if (s.debt.direction == DebtDirection.OWE) {
                owe = LedgerEngine.safeAdd(owe, s.remaining)
            } else {
                owed = LedgerEngine.safeAdd(owed, s.remaining)
            }
        }
        return DerivedValues(
            vaultBalances = balances,
            availableCash = cash,
            totalOwe = owe,
            totalOwed = owed,
            netWorth = LedgerEngine.netWorth(snap, today),
            debtSummaries = summaries,
            paymentsByDebt = snap.payments.groupBy { it.debtId },
            calendarWeeks = LedgerEngine.buildGithubCalendar(snap, year, mode)
        )
    }

    fun selectTab(tab: AppTab) = _state.update { it.copy(activeTab = tab) }
    fun selectTxFilter(filter: TransactionFilter) = _state.update { it.copy(txFilter = filter) }
    fun openDebts() = _state.update { it.copy(activeTab = AppTab.TRANSACTIONS, txFilter = TransactionFilter.DEBTS) }
    fun toggleBalanceVisibility() = _state.update { it.copy(balanceVisible = !it.balanceVisible) }
    fun cycleActiveVault() {
        _state.update { cur ->
            val active = cur.snapshot.vaults.filter { !it.archived }
            if (active.isEmpty()) return@update cur.copy(selectedVaultId = null)
            val idx = active.indexOfFirst { it.id == cur.selectedVaultId }
            val next = when {
                cur.selectedVaultId == null -> active.first().id
                idx >= active.lastIndex -> null
                else -> active[idx + 1].id
            }
            cur.copy(selectedVaultId = next)
        }
    }
    fun shiftMonth(delta: Int) {
        val cur = _state.value
        val shifted = LocalDate.of(cur.year.coerceIn(2000, 2100), cur.selectedMonth.coerceIn(1, 12), 1)
            .plusMonths(delta.toLong())
        val nextYear = shifted.year.coerceIn(2000, 2100)
        val nextMonth = shifted.monthValue
        val nextDay = shifted.toEpochDay()
        _state.update { it.copy(year = nextYear, selectedMonth = nextMonth, selectedDay = nextDay) }
        if (nextYear != cur.year) {
            viewModelScope.launch { writeMutex.withLock { applyDerivedLocked(year = nextYear) } }
        }
    }
    fun toggleTheme() = _state.update { it.copy(darkTheme = !it.darkTheme) }

    fun selectMode(mode: CalendarMode) {
        _state.update { it.copy(calendarMode = mode) }
        viewModelScope.launch { writeMutex.withLock { applyDerivedLocked(mode = mode) } }
    }

    fun selectYear(year: Int) {
        val clamped = year.coerceIn(2000, 2100)
        _state.update { it.copy(year = clamped) }
        viewModelScope.launch { writeMutex.withLock { applyDerivedLocked(year = clamped) } }
    }

    fun selectDay(epochDay: Long) {
        if (_state.value.selectedDay == epochDay) return
        val date = LocalDate.ofEpochDay(epochDay)
        _state.update { it.copy(selectedDay = epochDay, year = date.year, selectedMonth = date.monthValue) }
    }
    fun clearMessage() = _state.update { it.copy(message = null) }
    fun reportError(text: String) = _state.update { it.copy(message = text) }

    fun updateSummaryWidgetConfig(config: SummaryWidgetConfig) {
        val sanitized = config.sanitized()
        widgetConfigStore?.save(sanitized)
        _state.update { it.copy(summaryWidgetConfig = sanitized) }
    }

    fun resetSummaryWidgetConfig() {
        val defaults = widgetConfigStore?.reset() ?: SummaryWidgetConfig.resetToDefault()
        _state.update { it.copy(summaryWidgetConfig = defaults) }
    }

    fun importSummaryWidgetConfigJson(raw: String): Boolean {
        return when (val decoded = SummaryWidgetConfigCodec.decode(raw)) {
            is LedgerResult.Ok -> {
                updateSummaryWidgetConfig(decoded.value)
                _state.update { it.copy(message = "Spec JSON berhasil diterapkan") }
                true
            }
            is LedgerResult.Err -> {
                _state.update { it.copy(message = decoded.error.message) }
                false
            }
        }
    }

    fun addVault(name: String, kind: VaultKind, openingBalance: Long) {
        val v = Vault(UUID.randomUUID().toString(), name.trim(), kind, openingBalance)
        mutate("Vault ditambahkan") { LedgerEngine.addVault(it, v) }
    }

    fun archiveVault(vaultId: String) {
        mutate("Vault diarsipkan") { LedgerEngine.archiveVault(it, vaultId) }
    }

    fun addTransaction(
        kind: TransactionKind,
        amount: Long,
        dateEpochDay: Long,
        vaultId: String,
        targetVaultId: String?,
        category: String,
        note: String
    ) {
        val tx = Transaction(
            id = UUID.randomUUID().toString(),
            kind = kind,
            amount = amount,
            dateEpochDay = dateEpochDay,
            vaultId = vaultId,
            targetVaultId = if (kind == TransactionKind.TRANSFER) targetVaultId else null,
            category = category.trim().ifBlank { kind.name },
            note = note.trim()
        )
        mutate("Transaksi tersimpan") { LedgerEngine.addTransaction(it, tx) }
    }

    fun deleteTransaction(txId: String) {
        mutate("Transaksi dihapus") { LedgerEngine.deleteTransaction(it, txId) }
    }

    fun saveDailyNote(dateEpochDay: Long, content: String) {
        mutate("Catatan harian disimpan") {
            LedgerEngine.upsertDailyNote(it, dateEpochDay, content)
        }
    }

    fun addDebt(
        direction: DebtDirection,
        counterparty: String,
        principal: Long,
        createdEpochDay: Long,
        dueEpochDay: Long?,
        note: String,
        linkedVaultId: String?
    ) {
        val debt = Debt(
            id = UUID.randomUUID().toString(),
            direction = direction,
            counterparty = counterparty.trim(),
            principalAmount = principal,
            createdEpochDay = createdEpochDay,
            dueEpochDay = dueEpochDay,
            note = note.trim(),
            linkedVaultId = linkedVaultId
        )
        mutate("Catatan hutang tersimpan") { LedgerEngine.addDebt(it, debt) }
    }

    fun addDebtPayment(debtId: String, amount: Long, dateEpochDay: Long, vaultId: String?, note: String) {
        val p = DebtPayment(UUID.randomUUID().toString(), debtId, amount, dateEpochDay, vaultId, note.trim())
        mutate("Pembayaran tercatat") { LedgerEngine.addDebtPayment(it, p) }
    }

    fun deleteDebtPayment(paymentId: String) {
        mutate("Cicilan dibatalkan") { LedgerEngine.deleteDebtPayment(it, paymentId) }
    }

    fun deleteDebt(debtId: String) {
        mutate("Hutang dihapus") { LedgerEngine.deleteDebt(it, debtId) }
    }

    suspend fun exportJson(): String {
        awaitSettled()
        return writeMutex.withLock {
            val snap = authoritativeSnapshot ?: failedSnapshot
                ?: throw IllegalStateException("Data belum termuat, tidak ada yang bisa diekspor")
            JsonCodec.encode(snap)
        }
    }

    fun exportBackup(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val payload = exportJson()
                resolver.openOutputStream(uri, "wt")?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                } ?: reportError("Gagal membuka lokasi simpan backup")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportError("Ekspor gagal: ${e.message ?: "akses file ditolak"}")
            }
        }
    }

    fun importBackup(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = resolver.openInputStream(uri)?.use { stream ->
                    readBoundedUtf8(stream, MAX_BACKUP_BYTES)
                }
                if (raw == null) {
                    reportError("Gagal membaca file backup")
                } else if (raw.isBlank()) {
                    reportError("File backup kosong")
                } else {
                    awaitSettled()
                    writeMutex.withLock {
                        when (val res = JsonCodec.decode(raw)) {
                            is LedgerResult.Ok -> stageImportLocked(res.value)
                            is LedgerResult.Err -> _state.update { it.copy(message = res.error.message) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportError("Impor gagal: ${e.message ?: "file tidak dapat dibaca"}")
            }
        }
    }

    fun importJson(raw: String) {
        viewModelScope.launch {
            awaitSettled()
            writeMutex.withLock {
                when (val res = JsonCodec.decode(raw)) {
                    is LedgerResult.Ok -> stageImportLocked(res.value)
                    is LedgerResult.Err -> _state.update { it.copy(message = res.error.message) }
                }
            }
        }
    }

    // Caller holds writeMutex. Import replaces everything: stage for
    // confirmation unless current ledger is empty or load failed (repair).
    private suspend fun stageImportLocked(next: LedgerSnapshot) {
        val current = authoritativeSnapshot
        val currentEmpty = current == null || (current.vaults.isEmpty() && current.transactions.isEmpty() &&
            current.notes.isEmpty() && current.debts.isEmpty() && current.payments.isEmpty())
        if (currentEmpty || _state.value.loadState is LoadState.Failed) {
            persistAndApply(next, "Backup berhasil diimpor", replace = true)
        } else {
            _state.update { it.copy(pendingImport = next) }
        }
    }

    fun confirmImport() {
        val pending = _state.value.pendingImport ?: return
        _state.update { it.copy(pendingImport = null) }
        viewModelScope.launch {
            awaitSettled()
            writeMutex.withLock { persistAndApply(pending, "Backup berhasil diimpor", replace = true) }
        }
    }

    fun cancelImport() = _state.update { it.copy(pendingImport = null) }

    fun unarchiveVault(vaultId: String) {
        mutate("Vault diaktifkan kembali") { LedgerEngine.unarchiveVault(it, vaultId) }
    }

    fun updateVault(vaultId: String, name: String, kind: VaultKind, openingBalance: Long) {
        mutate("Vault diubah") { LedgerEngine.updateVault(it, vaultId, name, kind, openingBalance) }
    }

    fun deleteVault(vaultId: String) {
        mutate("Vault dihapus") { LedgerEngine.deleteVault(it, vaultId) }
    }

    fun renameVault(vaultId: String, newName: String) {
        mutate("Nama vault diubah") { LedgerEngine.renameVault(it, vaultId, newName) }
    }

    fun editTransaction(tx: Transaction) {
        mutate("Transaksi diubah") { LedgerEngine.editTransaction(it, tx) }
    }

    fun loadDemoData() {
        mutate("Contoh data dimuat", replace = true) {
            val today = LocalDate.now().toEpochDay()
            var s = LedgerSnapshot()
            s = (LedgerEngine.addVault(s, Vault("bca", "BCA", VaultKind.BANK, 4_500_000)) as LedgerResult.Ok).value
            s = (LedgerEngine.addVault(s, Vault("cash", "Cash", VaultKind.CASH, 350_000)) as LedgerResult.Ok).value
            s = (LedgerEngine.addVault(s, Vault("ewallet", "GoPay", VaultKind.E_WALLET, 220_000)) as LedgerResult.Ok).value
            val sample = listOf(
                Transaction("d1", TransactionKind.INCOME, 6_500_000, today - 12, "bca", null, "Gaji", "Gaji bulanan"),
                Transaction("d2", TransactionKind.EXPENSE, 85_000, today - 10, "ewallet", null, "Makan", "Makan siang"),
                Transaction("d3", TransactionKind.EXPENSE, 240_000, today - 7, "bca", null, "Belanja", "Kebutuhan rumah"),
                Transaction("d4", TransactionKind.INCOME, 750_000, today - 5, "bca", null, "Freelance", "Revisi desain"),
                Transaction("d5", TransactionKind.EXPENSE, 45_000, today - 3, "cash", null, "Kopi", "Kopi susu"),
                Transaction("d6", TransactionKind.TRANSFER, 300_000, today - 2, "bca", "cash", "Transfer", "Tarik tunai"),
                Transaction("d7", TransactionKind.EXPENSE, 120_000, today - 1, "cash", null, "Transport", "Bensin")
            )
            for (tx in sample) {
                s = (LedgerEngine.addTransaction(s, tx) as LedgerResult.Ok).value
            }
            s = (LedgerEngine.addDebt(s, Debt("dd1", DebtDirection.OWE, "Rina", 400_000, today - 14, today + 5, "Patungan kos", null)) as LedgerResult.Ok).value
            s = (LedgerEngine.addDebt(s, Debt("dd2", DebtDirection.OWED, "Andi", 250_000, today - 9, today - 1, "Talangin makan", null)) as LedgerResult.Ok).value
            s = (LedgerEngine.upsertDailyNote(s, today, "Cek jatuh tempo patungan kos minggu ini.") as LedgerResult.Ok).value
            LedgerResult.Ok(s)
        }
    }

    private fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Ukuran file melebihi batas 10 MB")
            }
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun mutate(
        okMsg: String,
        replace: Boolean = false,
        transform: (LedgerSnapshot) -> LedgerResult<LedgerSnapshot>
    ) {
        viewModelScope.launch {
            if (!awaitReady()) return@launch
            writeMutex.withLock {
                val current = authoritativeSnapshot ?: return@withLock
                when (val res = transform(current)) {
                    is LedgerResult.Ok -> persistAndApply(res.value, okMsg, replace)
                    is LedgerResult.Err -> _state.update { it.copy(message = res.error.message) }
                }
            }
        }
    }

    // Caller holds writeMutex. Daily mutations persist as a row diff against
    // the authoritative snapshot; replace=true (import/demo) rewrites all.
    // Canonical ordering keeps authoritative == Room reload echo.
    private suspend fun persistAndApply(next: LedgerSnapshot, okMsg: String, replace: Boolean = false) {
        try {
            val canonicalNext = SnapshotDiff.canonical(next)
            val current = authoritativeSnapshot
            if (replace || current == null) {
                repo.replaceSnapshot(canonicalNext)
            } else {
                repo.applyChange(SnapshotDiff.between(current, canonicalNext))
            }
            failedSnapshot = null
            authoritativeSnapshot = canonicalNext
            applyDerivedLocked(snap = canonicalNext, message = okMsg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(message = "Gagal menyimpan data: ${e.message ?: "kesalahan penyimpanan"}") }
        }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
        private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

class LedgerViewModelFactory(
    private val repo: LedgerRepository,
    private val widgetConfigStore: SummaryWidgetConfigStore? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return LedgerViewModel(repo, widgetConfigStore) as T
    }
}
