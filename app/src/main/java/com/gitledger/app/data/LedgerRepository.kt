package com.gitledger.app.data

import com.gitledger.app.domain.DailyNote
import com.gitledger.app.domain.Debt
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtPayment
import com.gitledger.app.domain.LedgerSnapshot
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

    private fun RawLedgerSnapshot.toDomain(): LedgerSnapshot = LedgerSnapshot(
        vaults = vaults.map { Vault(it.id, it.name, VaultKind.entries.firstOrNull { e -> e.name == it.kind } ?: VaultKind.CASH, it.openingBalance, it.archived) },
        transactions = transactions.map {
            Transaction(
                it.id,
                TransactionKind.entries.firstOrNull { e -> e.name == it.kind } ?: TransactionKind.EXPENSE,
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
                DebtDirection.entries.firstOrNull { e -> e.name == it.direction } ?: DebtDirection.OWE,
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

    suspend fun saveSnapshot(snapshot: LedgerSnapshot) {
        dao.replaceSnapshot(
            vaults = snapshot.vaults.map { VaultEntity(it.id, it.name, it.kind.name, it.openingBalance, it.archived) },
            transactions = snapshot.transactions.map {
                TransactionEntity(
                    it.id,
                    it.kind.name,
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
            notes = snapshot.notes.map { DailyNoteEntity(it.dateEpochDay, it.content) },
            debts = snapshot.debts.map {
                DebtEntity(
                    it.id,
                    it.direction.name,
                    it.counterparty,
                    it.principalAmount,
                    it.createdEpochDay,
                    it.dueEpochDay,
                    it.note,
                    it.linkedVaultId
                )
            },
            payments = snapshot.payments.map { DebtPaymentEntity(it.id, it.debtId, it.amount, it.dateEpochDay, it.vaultId, it.note) }
        )
    }
}
