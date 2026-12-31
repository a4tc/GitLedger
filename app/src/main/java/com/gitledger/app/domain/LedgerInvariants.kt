package com.gitledger.app.domain

import java.math.BigInteger

/**
 * Single source of truth for a coherent [LedgerSnapshot].
 *
 * The engine validates every snapshot it returns and the JSON codec validates
 * every snapshot it decodes, so import cannot create a state the engine itself
 * would refuse to produce. Historical transactions on an archived vault stay
 * valid; archiving only blocks recording new transactions (engine rule).
 */
object LedgerInvariants {

    fun validate(snapshot: LedgerSnapshot): ValidationError? {
        val vaultById = HashMap<String, Vault>()
        for (vault in snapshot.vaults) {
            if (vault.id.isBlank() || vault.name.isBlank() || vault.openingBalance < 0L) {
                return ValidationError("Invalid vault entry")
            }
            if (vaultById.put(vault.id, vault) != null) return ValidationError("Duplicate vault ID")
        }

        val debtById = HashMap<String, Debt>()
        for (debt in snapshot.debts) {
            if (debt.id.isBlank() || debt.counterparty.isBlank() || debt.principalAmount <= 0L) {
                return ValidationError("Invalid debt entry")
            }
            if (debt.dueEpochDay != null && debt.dueEpochDay < debt.createdEpochDay) {
                return ValidationError("Debt due date cannot precede creation date")
            }
            if (debt.linkedVaultId != null && debt.linkedVaultId !in vaultById) {
                return ValidationError("Invalid debt vault reference")
            }
            if (debtById.put(debt.id, debt) != null) return ValidationError("Duplicate debt ID")
        }

        val paymentById = HashMap<String, DebtPayment>()
        val paidByDebt = HashMap<String, BigInteger>()
        for (payment in snapshot.payments) {
            if (payment.id.isBlank() || payment.amount <= 0L) {
                return ValidationError("Invalid payment entry")
            }
            val debt = debtById[payment.debtId]
                ?: return ValidationError("Invalid payment debt reference")
            if (payment.dateEpochDay < debt.createdEpochDay) {
                return ValidationError("Payment date cannot precede debt creation date")
            }
            if (payment.vaultId != null && payment.vaultId !in vaultById) {
                return ValidationError("Invalid payment vault reference")
            }
            // Vault-leg consistency: a debt whose cash leg was tracked at
            // inception must settle through a vault, otherwise remaining
            // falls with no cash movement and net worth moves for free.
            // An untracked (pre-existing) debt may still settle through a
            // vault; that also preserves net worth.
            if (debt.linkedVaultId != null && payment.vaultId == null) {
                return ValidationError("Payment on a vault-linked debt requires a vault")
            }
            if (paymentById.put(payment.id, payment) != null) {
                return ValidationError("Duplicate payment ID")
            }
            paidByDebt[payment.debtId] =
                (paidByDebt[payment.debtId] ?: BigInteger.ZERO) + BigInteger.valueOf(payment.amount)
        }
        for (debt in snapshot.debts) {
            val paid = paidByDebt[debt.id] ?: BigInteger.ZERO
            if (paid > BigInteger.valueOf(debt.principalAmount)) {
                return ValidationError("Payment total exceeds debt principal")
            }
        }

        val noteDates = HashSet<Long>()
        for (note in snapshot.notes) {
            if (note.content.isBlank()) return ValidationError("Invalid daily note entry")
            if (!noteDates.add(note.dateEpochDay)) return ValidationError("Duplicate daily note date")
        }

        val txIds = HashSet<String>()
        val initTxByDebt = HashMap<String, MutableList<Transaction>>()
        val txByPayment = HashMap<String, MutableList<Transaction>>()
        for (tx in snapshot.transactions) {
            if (tx.id.isBlank() || tx.category.isBlank() || tx.amount <= 0L) {
                return ValidationError("Invalid transaction entry")
            }
            if (!txIds.add(tx.id)) return ValidationError("Duplicate transaction ID")
            if (tx.vaultId !in vaultById) return ValidationError("Invalid transaction vault reference")
            if (tx.kind == TransactionKind.TRANSFER) {
                val target = tx.targetVaultId
                if (target == null || target !in vaultById || target == tx.vaultId) {
                    return ValidationError("Invalid transfer target")
                }
            } else if (tx.targetVaultId != null) {
                return ValidationError("Non-transfer transaction cannot have target vault")
            }
            if (tx.linkedDebtId != null && tx.linkedDebtId !in debtById) {
                return ValidationError("Invalid transaction debt reference")
            }
            if (tx.linkedPaymentId != null && tx.linkedPaymentId !in paymentById) {
                return ValidationError("Invalid transaction payment reference")
            }
            when {
                tx.linkedPaymentId != null ->
                    txByPayment.getOrPut(tx.linkedPaymentId) { ArrayList() }.add(tx)
                tx.linkedDebtId != null ->
                    initTxByDebt.getOrPut(tx.linkedDebtId) { ArrayList() }.add(tx)
            }
        }

        // Debt inception leg: exactly one coherent init transaction iff the
        // debt is vault-linked, none otherwise.
        for (debt in snapshot.debts) {
            val initTxs = initTxByDebt[debt.id].orEmpty()
            if (debt.linkedVaultId == null) {
                if (initTxs.isNotEmpty()) {
                    return ValidationError("Unlinked debt cannot have an inception transaction")
                }
                continue
            }
            if (initTxs.size != 1) {
                return ValidationError("Vault-linked debt requires exactly one inception transaction")
            }
            val tx = initTxs.single()
            val expectedKind =
                if (debt.direction == DebtDirection.OWE) TransactionKind.INCOME else TransactionKind.EXPENSE
            if (tx.kind != expectedKind || tx.amount != debt.principalAmount ||
                tx.dateEpochDay != debt.createdEpochDay || tx.vaultId != debt.linkedVaultId
            ) {
                return ValidationError("Debt inception transaction does not match debt")
            }
        }

        // Payment leg: exactly one coherent transaction iff the payment went
        // through a vault, none otherwise.
        for (payment in snapshot.payments) {
            val debt = debtById.getValue(payment.debtId)
            val paymentTxs = txByPayment[payment.id].orEmpty()
            if (payment.vaultId == null) {
                if (paymentTxs.isNotEmpty()) {
                    return ValidationError("Vault-less payment cannot have a transaction")
                }
                continue
            }
            if (paymentTxs.size != 1) {
                return ValidationError("Vault payment requires exactly one transaction")
            }
            val tx = paymentTxs.single()
            val expectedKind =
                if (debt.direction == DebtDirection.OWE) TransactionKind.EXPENSE else TransactionKind.INCOME
            if (tx.linkedDebtId != payment.debtId || tx.kind != expectedKind ||
                tx.amount != payment.amount || tx.dateEpochDay != payment.dateEpochDay ||
                tx.vaultId != payment.vaultId
            ) {
                return ValidationError("Payment transaction does not match payment")
            }
        }

        return null
    }
}
