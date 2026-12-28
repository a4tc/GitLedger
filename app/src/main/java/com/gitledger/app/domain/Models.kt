package com.gitledger.app.domain

enum class VaultKind {
    BANK,
    E_WALLET,
    CASH
}

enum class TransactionKind {
    INCOME,
    EXPENSE,
    TRANSFER
}

enum class DebtDirection {
    OWE,
    OWED
}

enum class CalendarMode {
    NET,
    EXPENSE,
    INCOME
}

enum class CellTone {
    EMPTY,
    POS_1,
    POS_2,
    POS_3,
    POS_4,
    NEG_1,
    NEG_2,
    NEG_3,
    NEG_4
}

data class Vault(
    val id: String,
    val name: String,
    val kind: VaultKind,
    val openingBalance: Long,
    val archived: Boolean = false
)

data class Transaction(
    val id: String,
    val kind: TransactionKind,
    val amount: Long,
    val dateEpochDay: Long,
    val vaultId: String,
    val targetVaultId: String? = null,
    val category: String,
    val note: String = "",
    val linkedDebtId: String? = null,
    val linkedPaymentId: String? = null
)

data class DailyNote(
    val dateEpochDay: Long,
    val content: String
)

data class Debt(
    val id: String,
    val direction: DebtDirection,
    val counterparty: String,
    val principalAmount: Long,
    val createdEpochDay: Long,
    val dueEpochDay: Long? = null,
    val note: String = "",
    val linkedVaultId: String? = null
)

data class DebtPayment(
    val id: String,
    val debtId: String,
    val amount: Long,
    val dateEpochDay: Long,
    val vaultId: String? = null,
    val note: String = ""
)

data class DebtSummary(
    val debt: Debt,
    val paid: Long,
    val remaining: Long,
    val isSettled: Boolean,
    val isOverdue: Boolean,
    val isDueSoon: Boolean
)

data class DayCell(
    val dateEpochDay: Long,
    val income: Long,
    val expense: Long,
    val net: Long,
    val txCount: Int,
    val hasNote: Boolean,
    val tone: CellTone,
    val isInYear: Boolean
)

data class LedgerSnapshot(
    val vaults: List<Vault> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val notes: List<DailyNote> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val payments: List<DebtPayment> = emptyList()
)

data class ValidationError(val message: String)

sealed class LedgerResult<out T> {
    data class Ok<T>(val value: T) : LedgerResult<T>()
    data class Err(val error: ValidationError) : LedgerResult<Nothing>()
}
