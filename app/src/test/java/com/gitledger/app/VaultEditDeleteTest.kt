package com.gitledger.app

import com.gitledger.app.domain.LedgerEngine
import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VaultEditDeleteTest {

    private val today = LocalDate.now().toEpochDay()

    private fun snap(): LedgerSnapshot {
        var s = LedgerSnapshot()
        s = (LedgerEngine.addVault(s, Vault("bca", "BCA", VaultKind.BANK, 1_000_000)) as LedgerResult.Ok).value
        s = (LedgerEngine.addVault(s, Vault("cash", "Cash", VaultKind.CASH, 0)) as LedgerResult.Ok).value
        return s
    }

    @Test
    fun updateChangesNameKindAndOpeningBalance() {
        val r = LedgerEngine.updateVault(snap(), "bca", "  Mandiri  ", VaultKind.E_WALLET, 2_500_000)
        val v = (r as LedgerResult.Ok).value.vaults.first { it.id == "bca" }
        assertEquals("Mandiri", v.name)
        assertEquals(VaultKind.E_WALLET, v.kind)
        assertEquals(2_500_000L, v.openingBalance)
    }

    @Test
    fun updateRejectsBlankNameNegativeBalanceAndMissingVault() {
        assertTrue(LedgerEngine.updateVault(snap(), "bca", "  ", VaultKind.BANK, 0) is LedgerResult.Err)
        assertTrue(LedgerEngine.updateVault(snap(), "bca", "X", VaultKind.BANK, -1) is LedgerResult.Err)
        assertTrue(LedgerEngine.updateVault(snap(), "ghost", "X", VaultKind.BANK, 0) is LedgerResult.Err)
    }

    @Test
    fun editingOpeningBalanceShiftsVaultBalance() {
        val s = (LedgerEngine.updateVault(snap(), "bca", "BCA", VaultKind.BANK, 3_000_000) as LedgerResult.Ok).value
        assertEquals(3_000_000L, LedgerEngine.vaultBalance(s, "bca"))
    }

    @Test
    fun deleteUnreferencedVaultSucceeds() {
        val r = LedgerEngine.deleteVault(snap(), "cash")
        val s = (r as LedgerResult.Ok).value
        assertFalse(s.vaults.any { it.id == "cash" })
    }

    @Test
    fun deleteVaultWithTransactionIsBlocked() {
        var s = snap()
        s = (LedgerEngine.addTransaction(
            s,
            Transaction("t1", TransactionKind.EXPENSE, 10_000, today, "bca", null, "Makan")
        ) as LedgerResult.Ok).value
        assertTrue(LedgerEngine.deleteVault(s, "bca") is LedgerResult.Err)
    }

    @Test
    fun deleteVaultAsTransferTargetIsBlocked() {
        var s = snap()
        s = (LedgerEngine.addTransaction(
            s,
            Transaction("t2", TransactionKind.TRANSFER, 10_000, today, "bca", "cash", "Transfer")
        ) as LedgerResult.Ok).value
        assertTrue(LedgerEngine.deleteVault(s, "cash") is LedgerResult.Err)
    }

    @Test
    fun deleteMissingVaultFails() {
        assertTrue(LedgerEngine.deleteVault(snap(), "ghost") is LedgerResult.Err)
    }
}
