package com.gitledger.app.data

import com.gitledger.app.domain.DailyNote
import com.gitledger.app.domain.Debt
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtPayment
import com.gitledger.app.domain.LedgerChange
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.SnapshotDiff
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

class LedgerRepository(private val dao: LedgerDao) {

    fun observeSnapshot(): Flow<LedgerSnapshot> = merge(
        dao.observeVaults().map { Unit },
        dao.observeTransactions().map { Unit },
        dao.observeNotes().map { Unit },
        dao.observeDebts().map { Unit },
        dao.observePayments().map { Unit }
    )
        .conflate()
        .map { dao.loadSnapshot().toDomain() }
        .distinctUntilChanged()

    // Canonical ordering matches SnapshotDiff.canonical, so a Room reload of
    // our own write compares equal to the authoritative snapshot and the
    // observer echo is skipped.
    private fun RawLedgerSnapshot.toDomain(): LedgerSnapshot = SnapshotDiff.canonical(
        LedgerSnapshot(
            vaults = vaults.map { Vault(it.id, it.name, parseEnum<VaultKind>(it.kind, "vault", it.id), it.openingBalance, it.archived) },
            transactions = transactions.map {
                Transaction(
                    it.id,
                    parseEnum<TransactionKind>(it.kind, "transaction", it.id),
                    it.amount,
                    it.dateEpochDay,
                    it.vaultId,
                    it.targetVaultId,
                    it.category,
                    it.note,
                    it.linkedDebtId,
                    it.linkedPaymentId
                )
            },
            notes = notes.map { DailyNote(it.dateEpochDay, it.content) },
            debts = debts.map {
                Debt(
                    it.id,
                    parseEnum<DebtDirection>(it.direction, "debt", it.id),
                    it.counterparty,
                    it.principalAmount,
                    it.createdEpochDay,
                    it.dueEpochDay,
                    it.note,
                    it.linkedVaultId
                )
            },
            payments = payments.map { DebtPayment(it.id, it.debtId, it.amount, it.dateEpochDay, it.vaultId, it.note) }
        )
    )

    private inline fun <reified T : Enum<T>> parseEnum(value: String, entity: String, id: String): T =
        enumValues<T>().firstOrNull { it.name == value }
            ?: throw IllegalStateException("Corrupted $entity $id: unknown ${T::class.simpleName} '$value'")

    private fun Vault.toEntity() = VaultEntity(id, name, kind.name, openingBalance, archived)

    private fun Transaction.toEntity() = TransactionEntity(
        id, kind.name, amount, dateEpochDay, vaultId, targetVaultId, category, note, linkedDebtId, linkedPaymentId
    )

    private fun DailyNote.toEntity() = DailyNoteEntity(dateEpochDay, content)

    private fun Debt.toEntity() = DebtEntity(
        id, direction.name, counterparty, principalAmount, createdEpochDay, dueEpochDay, note, linkedVaultId
    )

    private fun DebtPayment.toEntity() = DebtPaymentEntity(id, debtId, amount, dateEpochDay, vaultId, note)

    /** Daily mutation path: write only the rows that changed. */
    suspend fun applyChange(change: LedgerChange) {
        if (change.isEmpty) return
        dao.applyChange(
            upsertVaults = change.upsertVaults.map { it.toEntity() },
            deleteVaultIds = change.deleteVaultIds,
            upsertTransactions = change.upsertTransactions.map { it.toEntity() },
            deleteTransactionIds = change.deleteTransactionIds,
            upsertNotes = change.upsertNotes.map { it.toEntity() },
            deleteNoteDays = change.deleteNoteDays,
            upsertDebts = change.upsertDebts.map { it.toEntity() },
            deleteDebtIds = change.deleteDebtIds,
            upsertPayments = change.upsertPayments.map { it.toEntity() },
            deletePaymentIds = change.deletePaymentIds
        )
    }

    /** Full replace: import and demo data only. */
    suspend fun replaceSnapshot(snapshot: LedgerSnapshot) {
        dao.replaceSnapshot(
            vaults = snapshot.vaults.map { it.toEntity() },
            transactions = snapshot.transactions.map { it.toEntity() },
            notes = snapshot.notes.map { it.toEntity() },
            debts = snapshot.debts.map { it.toEntity() },
            payments = snapshot.payments.map { it.toEntity() }
        )
    }
}
