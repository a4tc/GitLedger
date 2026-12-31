package com.gitledger.app.domain

/**
 * Row-level change between two snapshots. Pure domain type so the diff is
 * unit-testable without Room; the data layer maps it to DAO calls.
 */
data class LedgerChange(
    val upsertVaults: List<Vault> = emptyList(),
    val deleteVaultIds: List<String> = emptyList(),
    val upsertTransactions: List<Transaction> = emptyList(),
    val deleteTransactionIds: List<String> = emptyList(),
    val upsertNotes: List<DailyNote> = emptyList(),
    val deleteNoteDays: List<Long> = emptyList(),
    val upsertDebts: List<Debt> = emptyList(),
    val deleteDebtIds: List<String> = emptyList(),
    val upsertPayments: List<DebtPayment> = emptyList(),
    val deletePaymentIds: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = upsertVaults.isEmpty() && deleteVaultIds.isEmpty() &&
            upsertTransactions.isEmpty() && deleteTransactionIds.isEmpty() &&
            upsertNotes.isEmpty() && deleteNoteDays.isEmpty() &&
            upsertDebts.isEmpty() && deleteDebtIds.isEmpty() &&
            upsertPayments.isEmpty() && deletePaymentIds.isEmpty()
}

object SnapshotDiff {

    /**
     * One ordering for every snapshot the app holds, matching the Room DAO
     * ORDER BY clauses. In-memory append order and Room reload order then
     * compare equal, so the observer echo of our own write is skipped
     * instead of triggering a full re-derive.
     */
    fun canonical(snapshot: LedgerSnapshot): LedgerSnapshot = LedgerSnapshot(
        vaults = snapshot.vaults.sortedWith(compareBy<Vault> { it.name }.thenBy { it.id }),
        transactions = snapshot.transactions.sortedWith(
            compareByDescending<Transaction> { it.dateEpochDay }.thenByDescending { it.id }
        ),
        notes = snapshot.notes.sortedBy { it.dateEpochDay },
        debts = snapshot.debts.sortedWith(
            compareByDescending<Debt> { it.createdEpochDay }.thenByDescending { it.id }
        ),
        payments = snapshot.payments.sortedWith(
            compareByDescending<DebtPayment> { it.dateEpochDay }.thenByDescending { it.id }
        )
    )

    fun between(old: LedgerSnapshot, new: LedgerSnapshot): LedgerChange {
        val (upVaults, delVaults) = diffBy(old.vaults, new.vaults) { it.id }
        val (upTxs, delTxs) = diffBy(old.transactions, new.transactions) { it.id }
        val (upNotes, delNotes) = diffBy(old.notes, new.notes) { it.dateEpochDay }
        val (upDebts, delDebts) = diffBy(old.debts, new.debts) { it.id }
        val (upPayments, delPayments) = diffBy(old.payments, new.payments) { it.id }
        return LedgerChange(
            upsertVaults = upVaults, deleteVaultIds = delVaults,
            upsertTransactions = upTxs, deleteTransactionIds = delTxs,
            upsertNotes = upNotes, deleteNoteDays = delNotes,
            upsertDebts = upDebts, deleteDebtIds = delDebts,
            upsertPayments = upPayments, deletePaymentIds = delPayments
        )
    }

    /** In-memory mirror of the DAO applyChange; the property-test oracle. */
    fun apply(old: LedgerSnapshot, change: LedgerChange): LedgerSnapshot = canonical(
        LedgerSnapshot(
            vaults = applyBy(old.vaults, change.upsertVaults, change.deleteVaultIds) { it.id },
            transactions = applyBy(old.transactions, change.upsertTransactions, change.deleteTransactionIds) { it.id },
            notes = applyBy(old.notes, change.upsertNotes, change.deleteNoteDays) { it.dateEpochDay },
            debts = applyBy(old.debts, change.upsertDebts, change.deleteDebtIds) { it.id },
            payments = applyBy(old.payments, change.upsertPayments, change.deletePaymentIds) { it.id }
        )
    )

    private fun <T, K> diffBy(
        old: List<T>,
        new: List<T>,
        key: (T) -> K
    ): Pair<List<T>, List<K>> {
        val oldByKey = old.associateBy(key)
        val newKeys = new.mapTo(HashSet()) { key(it) }
        val upserts = new.filter { oldByKey[key(it)] != it }
        val deletes = old.filter { key(it) !in newKeys }.map(key)
        return upserts to deletes
    }

    private fun <T, K> applyBy(
        old: List<T>,
        upserts: List<T>,
        deleteKeys: List<K>,
        key: (T) -> K
    ): List<T> {
        val deleteSet = deleteKeys.toHashSet()
        val upsertByKey = upserts.associateBy(key)
        val kept = old.filter { key(it) !in deleteSet }.map { upsertByKey[key(it)] ?: it }
        val keptKeys = kept.mapTo(HashSet()) { key(it) }
        return kept + upserts.filter { key(it) !in keptKeys }
    }
}
