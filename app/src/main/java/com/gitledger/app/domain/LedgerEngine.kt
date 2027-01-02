package com.gitledger.app.domain

import java.math.BigInteger
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

object LedgerEngine {

    private const val DUE_SOON_DAYS = 7L

    /** Every snapshot the engine returns must satisfy the shared invariants. */
    private fun checked(next: LedgerSnapshot): LedgerResult<LedgerSnapshot> {
        val error = LedgerInvariants.validate(next)
        return if (error == null) LedgerResult.Ok(next) else LedgerResult.Err(error)
    }

    fun addVault(snapshot: LedgerSnapshot, vault: Vault): LedgerResult<LedgerSnapshot> {
        if (vault.id.isBlank()) return LedgerResult.Err(ValidationError("Vault ID cannot be blank"))
        if (vault.name.isBlank()) return LedgerResult.Err(ValidationError("Vault name cannot be blank"))
        if (vault.openingBalance < 0L) return LedgerResult.Err(ValidationError("Opening balance cannot be negative"))
        if (snapshot.vaults.any { it.id == vault.id }) return LedgerResult.Err(ValidationError("Duplicate vault ID"))
        return checked(snapshot.copy(vaults = snapshot.vaults + vault))
    }

    fun archiveVault(snapshot: LedgerSnapshot, vaultId: String): LedgerResult<LedgerSnapshot> {
        if (snapshot.vaults.none { it.id == vaultId }) return LedgerResult.Err(ValidationError("Vault not found"))
        val updated = snapshot.vaults.map { if (it.id == vaultId) it.copy(archived = true) else it }
        return checked(snapshot.copy(vaults = updated))
    }

    fun unarchiveVault(snapshot: LedgerSnapshot, vaultId: String): LedgerResult<LedgerSnapshot> {
        if (snapshot.vaults.none { it.id == vaultId }) return LedgerResult.Err(ValidationError("Vault not found"))
        val updated = snapshot.vaults.map { if (it.id == vaultId) it.copy(archived = false) else it }
        return checked(snapshot.copy(vaults = updated))
    }

    /**
     * Edit name, kind and opening balance of a vault. Every field is editable;
     * the opening balance is a plain field, so history is re-derived on read.
     */
    fun updateVault(
        snapshot: LedgerSnapshot,
        vaultId: String,
        name: String,
        kind: VaultKind,
        openingBalance: Long,
    ): LedgerResult<LedgerSnapshot> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return LedgerResult.Err(ValidationError("Vault name cannot be blank"))
        if (openingBalance < 0L) return LedgerResult.Err(ValidationError("Opening balance cannot be negative"))
        if (snapshot.vaults.none { it.id == vaultId }) return LedgerResult.Err(ValidationError("Vault not found"))
        val updated = snapshot.vaults.map {
            if (it.id == vaultId) it.copy(name = trimmed, kind = kind, openingBalance = openingBalance) else it
        }
        return checked(snapshot.copy(vaults = updated))
    }

    /**
     * Delete a vault only when nothing references it. A vault with any
     * transaction, transfer leg, debt link or payment must be archived instead,
     * otherwise history would point at a missing vault.
     */
    fun deleteVault(snapshot: LedgerSnapshot, vaultId: String): LedgerResult<LedgerSnapshot> {
        if (snapshot.vaults.none { it.id == vaultId }) return LedgerResult.Err(ValidationError("Vault not found"))
        val referenced = snapshot.transactions.any { it.vaultId == vaultId || it.targetVaultId == vaultId } ||
            snapshot.debts.any { it.linkedVaultId == vaultId } ||
            snapshot.payments.any { it.vaultId == vaultId }
        if (referenced) {
            return LedgerResult.Err(ValidationError("Vault still has history; archive it instead"))
        }
        return checked(snapshot.copy(vaults = snapshot.vaults.filterNot { it.id == vaultId }))
    }

    fun renameVault(snapshot: LedgerSnapshot, vaultId: String, newName: String): LedgerResult<LedgerSnapshot> {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return LedgerResult.Err(ValidationError("Vault name cannot be blank"))
        if (snapshot.vaults.none { it.id == vaultId }) return LedgerResult.Err(ValidationError("Vault not found"))
        val updated = snapshot.vaults.map { if (it.id == vaultId) it.copy(name = trimmed) else it }
        return checked(snapshot.copy(vaults = updated))
    }

    /** Edit a manual transaction in place; id and list position are preserved. */
    fun editTransaction(snapshot: LedgerSnapshot, updated: Transaction): LedgerResult<LedgerSnapshot> {
        val existing = snapshot.transactions.find { it.id == updated.id }
            ?: return LedgerResult.Err(ValidationError("Transaction not found"))
        if (existing.linkedDebtId != null || existing.linkedPaymentId != null ||
            updated.linkedDebtId != null || updated.linkedPaymentId != null
        ) {
            return LedgerResult.Err(ValidationError("Linked debt transactions cannot be edited directly"))
        }
        if (updated.amount <= 0L) return LedgerResult.Err(ValidationError("Amount must be greater than zero"))
        if (updated.category.isBlank()) return LedgerResult.Err(ValidationError("Category cannot be blank"))
        val source = snapshot.vaults.find { it.id == updated.vaultId }
            ?: return LedgerResult.Err(ValidationError("Source vault not found"))
        // Correcting a transaction already on an archived vault stays allowed;
        // moving one onto an archived vault is a new posting and is blocked.
        if (source.archived && updated.vaultId != existing.vaultId) {
            return LedgerResult.Err(ValidationError("Cannot record transaction on archived vault"))
        }
        if (updated.kind == TransactionKind.TRANSFER) {
            val targetId = updated.targetVaultId
                ?: return LedgerResult.Err(ValidationError("Transfer requires target vault"))
            if (targetId == updated.vaultId) return LedgerResult.Err(ValidationError("Cannot transfer to the same vault"))
            val target = snapshot.vaults.find { it.id == targetId }
                ?: return LedgerResult.Err(ValidationError("Target vault not found"))
            if (target.archived && targetId != existing.targetVaultId) {
                return LedgerResult.Err(ValidationError("Cannot transfer to archived vault"))
            }
        } else if (updated.targetVaultId != null) {
            return LedgerResult.Err(ValidationError("Non-transfer transaction cannot have target vault"))
        }
        val txs = snapshot.transactions.map { if (it.id == updated.id) updated else it }
        return checked(snapshot.copy(transactions = txs))
    }

    fun addTransaction(snapshot: LedgerSnapshot, tx: Transaction): LedgerResult<LedgerSnapshot> =
        addTransactionInternal(snapshot, tx, allowArchivedSource = false)

    // Debt settlement may use an archived vault: archiving blocks new
    // discretionary transactions, but must never lock an existing debt
    // whose only vault was archived. Inception/manual txs stay blocked.
    private fun addTransactionInternal(
        snapshot: LedgerSnapshot,
        tx: Transaction,
        allowArchivedSource: Boolean
    ): LedgerResult<LedgerSnapshot> {
        if (tx.id.isBlank()) return LedgerResult.Err(ValidationError("Transaction ID cannot be blank"))
        if (tx.amount <= 0L) return LedgerResult.Err(ValidationError("Amount must be greater than zero"))
        if (tx.category.isBlank()) return LedgerResult.Err(ValidationError("Category cannot be blank"))
        if (snapshot.transactions.any { it.id == tx.id }) return LedgerResult.Err(ValidationError("Duplicate transaction ID"))
        val source = snapshot.vaults.find { it.id == tx.vaultId }
            ?: return LedgerResult.Err(ValidationError("Source vault not found"))
        if (source.archived && !allowArchivedSource) return LedgerResult.Err(ValidationError("Cannot record transaction on archived vault"))
        if (tx.kind == TransactionKind.TRANSFER) {
            val targetId = tx.targetVaultId
                ?: return LedgerResult.Err(ValidationError("Transfer requires target vault"))
            if (targetId == tx.vaultId) return LedgerResult.Err(ValidationError("Cannot transfer to the same vault"))
            val target = snapshot.vaults.find { it.id == targetId }
                ?: return LedgerResult.Err(ValidationError("Target vault not found"))
            if (target.archived) return LedgerResult.Err(ValidationError("Cannot transfer to archived vault"))
        } else if (tx.targetVaultId != null) {
            return LedgerResult.Err(ValidationError("Non-transfer transaction cannot have target vault"))
        }
        if (tx.linkedDebtId != null && snapshot.debts.none { it.id == tx.linkedDebtId }) {
            return LedgerResult.Err(ValidationError("Linked debt not found"))
        }
        if (tx.linkedPaymentId != null && snapshot.payments.none { it.id == tx.linkedPaymentId }) {
            return LedgerResult.Err(ValidationError("Linked payment not found"))
        }
        return checked(snapshot.copy(transactions = snapshot.transactions + tx))
    }

    fun addTransactions(
        snapshot: LedgerSnapshot,
        txs: List<Transaction>
    ): LedgerResult<LedgerSnapshot> {
        if (txs.isEmpty()) return checked(snapshot)
        val ids = HashSet<String>(snapshot.transactions.size + txs.size)
        for (tx in snapshot.transactions) ids.add(tx.id)
        val vaultsById = snapshot.vaults.associateBy { it.id }
        val debtIds = snapshot.debts.mapTo(HashSet()) { it.id }
        val paymentIds = snapshot.payments.mapTo(HashSet()) { it.id }
        for (tx in txs) {
            if (tx.id.isBlank()) return LedgerResult.Err(ValidationError("Transaction ID cannot be blank"))
            if (tx.amount <= 0L) return LedgerResult.Err(ValidationError("Amount must be greater than zero"))
            if (tx.category.isBlank()) return LedgerResult.Err(ValidationError("Category cannot be blank"))
            if (!ids.add(tx.id)) return LedgerResult.Err(ValidationError("Duplicate transaction ID"))
            val source = vaultsById[tx.vaultId]
                ?: return LedgerResult.Err(ValidationError("Source vault not found"))
            if (source.archived) return LedgerResult.Err(ValidationError("Cannot record transaction on archived vault"))
            if (tx.kind == TransactionKind.TRANSFER) {
                val targetId = tx.targetVaultId
                    ?: return LedgerResult.Err(ValidationError("Transfer requires target vault"))
                if (targetId == tx.vaultId) return LedgerResult.Err(ValidationError("Cannot transfer to the same vault"))
                val target = vaultsById[targetId]
                    ?: return LedgerResult.Err(ValidationError("Target vault not found"))
                if (target.archived) return LedgerResult.Err(ValidationError("Cannot transfer to archived vault"))
            } else if (tx.targetVaultId != null) {
                return LedgerResult.Err(ValidationError("Non-transfer transaction cannot have target vault"))
            }
            if (tx.linkedDebtId != null && tx.linkedDebtId !in debtIds) {
                return LedgerResult.Err(ValidationError("Linked debt not found"))
            }
            if (tx.linkedPaymentId != null && tx.linkedPaymentId !in paymentIds) {
                return LedgerResult.Err(ValidationError("Linked payment not found"))
            }
        }
        return checked(snapshot.copy(transactions = snapshot.transactions + txs))
    }


    fun deleteTransaction(snapshot: LedgerSnapshot, txId: String): LedgerResult<LedgerSnapshot> {
        val target = snapshot.transactions.find { it.id == txId }
            ?: return LedgerResult.Err(ValidationError("Transaction not found"))
        if (target.linkedPaymentId != null) {
            return LedgerResult.Err(ValidationError("Delete the linked debt payment instead"))
        }
        if (target.linkedDebtId != null) {
            return LedgerResult.Err(ValidationError("Delete the linked debt record instead"))
        }
        return checked(snapshot.copy(transactions = snapshot.transactions.filterNot { it.id == txId }))
    }

    fun upsertDailyNote(
        snapshot: LedgerSnapshot,
        dateEpochDay: Long,
        rawContent: String
    ): LedgerResult<LedgerSnapshot> {
        val trimmed = rawContent.trim()
        val others = snapshot.notes.filterNot { it.dateEpochDay == dateEpochDay }
        val next = if (trimmed.isEmpty()) {
            snapshot.copy(notes = others)
        } else {
            snapshot.copy(notes = others + DailyNote(dateEpochDay, trimmed))
        }
        // Same gate as every other mutation: never persist a snapshot that
        // violates invariants just because only a note changed.
        return checked(next)
    }

    fun addDebt(snapshot: LedgerSnapshot, debt: Debt): LedgerResult<LedgerSnapshot> {
        if (debt.id.isBlank()) return LedgerResult.Err(ValidationError("Debt ID cannot be blank"))
        if (debt.counterparty.isBlank()) return LedgerResult.Err(ValidationError("Counterparty cannot be blank"))
        if (debt.principalAmount <= 0L) return LedgerResult.Err(ValidationError("Principal must be greater than zero"))
        if (snapshot.debts.any { it.id == debt.id }) return LedgerResult.Err(ValidationError("Duplicate debt ID"))
        if (debt.dueEpochDay != null && debt.dueEpochDay < debt.createdEpochDay) {
            return LedgerResult.Err(ValidationError("Debt due date cannot precede creation date"))
        }
        var next = snapshot.copy(debts = snapshot.debts + debt)
        if (debt.linkedVaultId != null) {
            val txKind = if (debt.direction == DebtDirection.OWE) TransactionKind.INCOME else TransactionKind.EXPENSE
            val tx = Transaction(
                id = "debt-init-${debt.id}",
                kind = txKind,
                amount = debt.principalAmount,
                dateEpochDay = debt.createdEpochDay,
                vaultId = debt.linkedVaultId,
                category = if (debt.direction == DebtDirection.OWE) "Pinjaman Masuk" else "Piutang Keluar",
                note = debt.note.ifBlank { debt.counterparty },
                linkedDebtId = debt.id
            )
            when (val res = addTransaction(next, tx)) {
                is LedgerResult.Ok -> next = res.value
                is LedgerResult.Err -> return res
            }
        }
        return checked(next)
    }

    fun addDebtPayment(snapshot: LedgerSnapshot, payment: DebtPayment): LedgerResult<LedgerSnapshot> {
        if (payment.id.isBlank()) return LedgerResult.Err(ValidationError("Payment ID cannot be blank"))
        if (payment.amount <= 0L) return LedgerResult.Err(ValidationError("Payment amount must be greater than zero"))
        if (snapshot.payments.any { it.id == payment.id }) return LedgerResult.Err(ValidationError("Duplicate payment ID"))
        val summary = debtSummary(snapshot, payment.debtId, payment.dateEpochDay)
            ?: return LedgerResult.Err(ValidationError("Debt not found"))
        if (payment.dateEpochDay < summary.debt.createdEpochDay) {
            return LedgerResult.Err(ValidationError("Payment date cannot precede debt creation date"))
        }
        if (summary.isSettled) return LedgerResult.Err(ValidationError("Debt is already settled"))
        if (payment.amount > summary.remaining) return LedgerResult.Err(ValidationError("Payment exceeds remaining balance"))
        if (summary.debt.linkedVaultId != null && payment.vaultId == null) {
            return LedgerResult.Err(ValidationError("Payment on a vault-linked debt requires a vault"))
        }
        var next = snapshot.copy(payments = snapshot.payments + payment)
        if (payment.vaultId != null) {
            val txKind = if (summary.debt.direction == DebtDirection.OWE) TransactionKind.EXPENSE else TransactionKind.INCOME
            val tx = Transaction(
                id = "debt-pay-${payment.id}",
                kind = txKind,
                amount = payment.amount,
                dateEpochDay = payment.dateEpochDay,
                vaultId = payment.vaultId,
                category = if (summary.debt.direction == DebtDirection.OWE) "Bayar Hutang" else "Terima Piutang",
                note = payment.note.ifBlank { summary.debt.counterparty },
                linkedDebtId = summary.debt.id,
                linkedPaymentId = payment.id
            )
            when (val res = addTransactionInternal(next, tx, allowArchivedSource = true)) {
                is LedgerResult.Ok -> next = res.value
                is LedgerResult.Err -> return res
            }
        }
        return checked(next)
    }

    fun deleteDebtPayment(snapshot: LedgerSnapshot, paymentId: String): LedgerResult<LedgerSnapshot> {
        if (snapshot.payments.none { it.id == paymentId }) return LedgerResult.Err(ValidationError("Payment not found"))
        return checked(
            snapshot.copy(
                payments = snapshot.payments.filterNot { it.id == paymentId },
                transactions = snapshot.transactions.filterNot { it.linkedPaymentId == paymentId }
            )
        )
    }

    fun deleteDebt(snapshot: LedgerSnapshot, debtId: String): LedgerResult<LedgerSnapshot> {
        if (snapshot.debts.none { it.id == debtId }) return LedgerResult.Err(ValidationError("Debt not found"))
        return checked(
            snapshot.copy(
                debts = snapshot.debts.filterNot { it.id == debtId },
                payments = snapshot.payments.filterNot { it.debtId == debtId },
                transactions = snapshot.transactions.filterNot { it.linkedDebtId == debtId }
            )
        )
    }

    fun vaultBalance(snapshot: LedgerSnapshot, vaultId: String): Long {
        val vault = snapshot.vaults.find { it.id == vaultId } ?: return 0L
        var balance = vault.openingBalance
        for (tx in snapshot.transactions) {
            when (tx.kind) {
                TransactionKind.INCOME -> if (tx.vaultId == vaultId) balance = safeAdd(balance, tx.amount)
                TransactionKind.EXPENSE -> if (tx.vaultId == vaultId) balance = safeSub(balance, tx.amount)
                TransactionKind.TRANSFER -> {
                    if (tx.vaultId == vaultId) balance = safeSub(balance, tx.amount)
                    if (tx.targetVaultId == vaultId) balance = safeAdd(balance, tx.amount)
                }
            }
        }
        return balance
    }

    fun availableCash(snapshot: LedgerSnapshot): Long {
        var total = 0L
        for (v in snapshot.vaults) {
            total = safeAdd(total, vaultBalance(snapshot, v.id))
        }
        return total
    }

    fun debtSummary(snapshot: LedgerSnapshot, debtId: String, todayEpochDay: Long): DebtSummary? {
        val debt = snapshot.debts.find { it.id == debtId } ?: return null
        val paid = snapshot.payments
            .asSequence()
            .filter { it.debtId == debtId }
            .fold(0L) { acc, p -> safeAdd(acc, p.amount) }
        val remaining = safeSub(debt.principalAmount, paid).coerceAtLeast(0L)
        val settled = remaining == 0L
        val due = debt.dueEpochDay
        val overdue = !settled && due != null && due < todayEpochDay
        val dueSoon = !settled && due != null && due >= todayEpochDay && due <= safeAdd(todayEpochDay, DUE_SOON_DAYS)
        return DebtSummary(debt, paid, remaining, settled, overdue, dueSoon)
    }

    fun debtSummaries(snapshot: LedgerSnapshot, todayEpochDay: Long): List<DebtSummary> {
        return snapshot.debts.mapNotNull { debtSummary(snapshot, it.id, todayEpochDay) }
    }

    fun totalOweRemaining(snapshot: LedgerSnapshot, todayEpochDay: Long): Long {
        return debtSummaries(snapshot, todayEpochDay)
            .filter { it.debt.direction == DebtDirection.OWE }
            .fold(0L) { acc, s -> safeAdd(acc, s.remaining) }
    }

    fun totalOwedRemaining(snapshot: LedgerSnapshot, todayEpochDay: Long): Long {
        return debtSummaries(snapshot, todayEpochDay)
            .filter { it.debt.direction == DebtDirection.OWED }
            .fold(0L) { acc, s -> safeAdd(acc, s.remaining) }
    }

    fun netWorth(snapshot: LedgerSnapshot, todayEpochDay: Long): Long {
        val exact = BigInteger.valueOf(availableCash(snapshot))
            .add(BigInteger.valueOf(totalOwedRemaining(snapshot, todayEpochDay)))
            .subtract(BigInteger.valueOf(totalOweRemaining(snapshot, todayEpochDay)))
        val max = BigInteger.valueOf(Long.MAX_VALUE)
        val min = BigInteger.valueOf(Long.MIN_VALUE)
        return when {
            exact > max -> Long.MAX_VALUE
            exact < min -> Long.MIN_VALUE
            else -> exact.toLong()
        }
    }

    fun buildGithubCalendar(
        snapshot: LedgerSnapshot,
        year: Int,
        mode: CalendarMode
    ): List<List<DayCell>> {
        val safeYear = year.coerceIn(1970, 2100)
        val jan1 = LocalDate.of(safeYear, 1, 1)
        val dec31 = LocalDate.of(safeYear, 12, 31)
        val start = jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val end = dec31.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))

        val incomeMap = HashMap<Long, Long>()
        val expenseMap = HashMap<Long, Long>()
        val countMap = HashMap<Long, Int>()
        for (tx in snapshot.transactions) {
            if (tx.kind == TransactionKind.TRANSFER) continue
            val day = tx.dateEpochDay
            countMap[day] = (countMap[day] ?: 0) + 1
            if (tx.kind == TransactionKind.INCOME) {
                incomeMap[day] = safeAdd(incomeMap[day] ?: 0L, tx.amount)
            } else {
                expenseMap[day] = safeAdd(expenseMap[day] ?: 0L, tx.amount)
            }
        }
        val noteDays = snapshot.notes.asSequence().filter { it.content.isNotBlank() }.map { it.dateEpochDay }.toSet()

        val yearDates = generateSequence(jan1) { it.plusDays(1) }.takeWhile { !it.isAfter(dec31) }.toList()
        val posValues = ArrayList<Long>()
        val negValues = ArrayList<Long>()
        for (d in yearDates) {
            val epoch = d.toEpochDay()
            val inc = incomeMap[epoch] ?: 0L
            val exp = expenseMap[epoch] ?: 0L
            val net = safeSub(inc, exp)
            when (mode) {
                CalendarMode.NET -> {
                    if (net > 0L) posValues.add(net)
                    else if (net < 0L) negValues.add(safeAbs(net))
                }
                CalendarMode.INCOME -> if (inc > 0L) posValues.add(inc)
                CalendarMode.EXPENSE -> if (exp > 0L) negValues.add(exp)
            }
        }
        posValues.sort()
        negValues.sort()

        val weeks = ArrayList<List<DayCell>>()
        var cursor = start
        while (!cursor.isAfter(end)) {
            val column = ArrayList<DayCell>(7)
            for (row in 0 until 7) {
                val epoch = cursor.toEpochDay()
                val inYear = cursor.year == safeYear
                val inc = incomeMap[epoch] ?: 0L
                val exp = expenseMap[epoch] ?: 0L
                val net = safeSub(inc, exp)
                val tone = if (!inYear) {
                    CellTone.EMPTY
                } else {
                    computeTone(mode, inc, exp, net, posValues, negValues)
                }
                column.add(
                    DayCell(
                        dateEpochDay = epoch,
                        income = inc,
                        expense = exp,
                        net = net,
                        txCount = countMap[epoch] ?: 0,
                        hasNote = epoch in noteDays,
                        tone = tone,
                        isInYear = inYear
                    )
                )
                cursor = cursor.plusDays(1)
            }
            weeks.add(column)
        }
        return weeks
    }

    private fun computeTone(
        mode: CalendarMode,
        income: Long,
        expense: Long,
        net: Long,
        posValues: List<Long>,
        negValues: List<Long>
    ): CellTone {
        return when (mode) {
            CalendarMode.NET -> when {
                net > 0L -> posTone(bucketLevel(net, posValues))
                net < 0L -> negTone(bucketLevel(safeAbs(net), negValues))
                else -> CellTone.EMPTY
            }
            CalendarMode.INCOME -> if (income > 0L) posTone(bucketLevel(income, posValues)) else CellTone.EMPTY
            CalendarMode.EXPENSE -> if (expense > 0L) negTone(bucketLevel(expense, negValues)) else CellTone.EMPTY
        }
    }

    private fun bucketLevel(value: Long, sortedNonZero: List<Long>): Int {
        if (sortedNonZero.isEmpty()) return 1
        val max = sortedNonZero.last()
        if (max <= 0L) return 1
        if (sortedNonZero.size < 4) {
            val ratio = value.toDouble() / max.toDouble()
            return when {
                ratio <= 0.25 -> 1
                ratio <= 0.50 -> 2
                ratio <= 0.75 -> 3
                else -> 4
            }
        }
        val q1 = sortedNonZero[(sortedNonZero.size * 25 - 1) / 100]
        val q2 = sortedNonZero[(sortedNonZero.size * 50 - 1) / 100]
        val q3 = sortedNonZero[(sortedNonZero.size * 75 - 1) / 100]
        return when {
            value <= q1 -> 1
            value <= q2 -> 2
            value <= q3 -> 3
            else -> 4
        }
    }

    private fun posTone(level: Int): CellTone = when (level) {
        1 -> CellTone.POS_1
        2 -> CellTone.POS_2
        3 -> CellTone.POS_3
        else -> CellTone.POS_4
    }

    private fun negTone(level: Int): CellTone = when (level) {
        1 -> CellTone.NEG_1
        2 -> CellTone.NEG_2
        3 -> CellTone.NEG_3
        else -> CellTone.NEG_4
    }

    internal fun safeAdd(a: Long, b: Long): Long {
        return try {
            Math.addExact(a, b)
        } catch (_: ArithmeticException) {
            if (b > 0L) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }

    private fun safeAbs(v: Long): Long = if (v == Long.MIN_VALUE) Long.MAX_VALUE else abs(v)

    internal fun safeSub(a: Long, b: Long): Long {
        return try {
            Math.subtractExact(a, b)
        } catch (_: ArithmeticException) {
            if (b > 0L) Long.MIN_VALUE else Long.MAX_VALUE
        }
    }
}
