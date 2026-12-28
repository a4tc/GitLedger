package com.gitledger.app.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gitledger.app.data.LedgerRepository
import com.gitledger.app.domain.CalendarMode
import com.gitledger.app.domain.DayCell
import com.gitledger.app.domain.Debt
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtPayment
import com.gitledger.app.domain.DebtSummary
import com.gitledger.app.domain.JsonCodec
import com.gitledger.app.domain.LedgerEngine
import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import kotlinx.coroutines.CancellationException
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
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class AppTab {
    OVERVIEW,
    TRANSACTIONS,
    VAULTS,
    DEBTS
}

data class LedgerUiState(
    val snapshot: LedgerSnapshot = LedgerSnapshot(),
    val activeTab: AppTab = AppTab.OVERVIEW,
    val darkTheme: Boolean = true,
    val calendarMode: CalendarMode = CalendarMode.NET,
    val year: Int = LocalDate.now().year,
    val selectedDay: Long = LocalDate.now().toEpochDay(),
    val vaultBalances: Map<String, Long> = emptyMap(),
    val availableCash: Long = 0L,
    val totalOwe: Long = 0L,
    val totalOwed: Long = 0L,
    val netWorth: Long = 0L,
    val debtSummaries: List<DebtSummary> = emptyList(),
    val paymentsByDebt: Map<String, List<DebtPayment>> = emptyMap(),
    val calendarWeeks: List<List<DayCell>> = emptyList(),
    val message: String? = null
)

class LedgerViewModel(private val repo: LedgerRepository) : ViewModel() {

    private val writeMutex = Mutex()
    private val deriveGen = AtomicLong(0L)
    private val _state = MutableStateFlow(LedgerUiState())
    val state: StateFlow<LedgerUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repo.observeSnapshot().collect { snap ->
                applyDerived(snap = snap)
            }
        }
    }

    private suspend fun applyDerived(
        snap: LedgerSnapshot? = null,
        year: Int? = null,
        mode: CalendarMode? = null,
        message: String? = null
    ) {
        val gen = deriveGen.incrementAndGet()
        val cur = _state.value
        val targetSnap = snap ?: cur.snapshot
        val targetYear = year ?: cur.year
        val targetMode = mode ?: cur.calendarMode
        val computed = withContext(Dispatchers.Default) {
            derive(targetSnap, targetYear, targetMode)
        }
        if (deriveGen.get() != gen) return
        _state.update { latest ->
            latest.copy(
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
    fun toggleTheme() = _state.update { it.copy(darkTheme = !it.darkTheme) }

    fun selectMode(mode: CalendarMode) {
        _state.update { it.copy(calendarMode = mode) }
        viewModelScope.launch { applyDerived(mode = mode) }
    }

    fun selectYear(year: Int) {
        val clamped = year.coerceIn(2000, 2100)
        _state.update { it.copy(year = clamped) }
        viewModelScope.launch { applyDerived(year = clamped) }
    }

    fun selectDay(epochDay: Long) = _state.update { it.copy(selectedDay = epochDay) }
    fun clearMessage() = _state.update { it.copy(message = null) }
    fun reportError(text: String) = _state.update { it.copy(message = text) }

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
            LedgerResult.Ok(LedgerEngine.upsertDailyNote(it, dateEpochDay, content))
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

    suspend fun exportJson(): String = writeMutex.withLock {
        JsonCodec.encode(_state.value.snapshot)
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
                    writeMutex.withLock {
                        when (val res = JsonCodec.decode(raw)) {
                            is LedgerResult.Ok -> persistAndApply(res.value, "Backup berhasil diimpor")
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
            writeMutex.withLock {
                when (val res = JsonCodec.decode(raw)) {
                    is LedgerResult.Ok -> persistAndApply(res.value, "Backup berhasil diimpor")
                    is LedgerResult.Err -> _state.update { it.copy(message = res.error.message) }
                }
            }
        }
    }

    fun loadDemoData() {
        mutate("Contoh data dimuat") {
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
            s = LedgerEngine.upsertDailyNote(s, today, "Cek jatuh tempo patungan kos minggu ini.")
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

    private fun mutate(okMsg: String, transform: (LedgerSnapshot) -> LedgerResult<LedgerSnapshot>) {
        viewModelScope.launch {
            writeMutex.withLock {
                val current = _state.value.snapshot
                when (val res = transform(current)) {
                    is LedgerResult.Ok -> persistAndApply(res.value, okMsg)
                    is LedgerResult.Err -> _state.update { it.copy(message = res.error.message) }
                }
            }
        }
    }

    private suspend fun persistAndApply(next: LedgerSnapshot, okMsg: String) {
        try {
            repo.saveSnapshot(next)
            applyDerived(snap = next, message = okMsg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(message = "Gagal menyimpan data: ${e.message ?: "kesalahan penyimpanan"}") }
        }
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
    }
}

class LedgerViewModelFactory(private val repo: LedgerRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return LedgerViewModel(repo) as T
    }
}
