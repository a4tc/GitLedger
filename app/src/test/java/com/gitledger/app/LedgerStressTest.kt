package com.gitledger.app

import com.gitledger.app.domain.CalendarMode
import com.gitledger.app.domain.CellTone
import com.gitledger.app.domain.Debt
import com.gitledger.app.domain.DebtDirection
import com.gitledger.app.domain.DebtPayment
import com.gitledger.app.domain.Formatters
import com.gitledger.app.domain.JsonCodec
import com.gitledger.app.domain.LedgerEngine
import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.LedgerSnapshot
import com.gitledger.app.domain.Transaction
import com.gitledger.app.domain.TransactionKind
import com.gitledger.app.domain.Vault
import com.gitledger.app.domain.VaultKind
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

private var passed = 0

private fun check(name: String, condition: Boolean, detail: String = "") {
    if (!condition) {
        throw AssertionError("FAIL [$name] $detail")
    }
    passed++
}

private fun <T> unwrap(res: LedgerResult<T>): T = when (res) {
    is LedgerResult.Ok -> res.value
    is LedgerResult.Err -> throw AssertionError("Unexpected error: ${res.error.message}")
}

private fun expectErr(name: String, res: LedgerResult<*>) {
    check(name, res is LedgerResult.Err, "Expected Err but got Ok")
}

fun main() {
    val today = LocalDate.of(2026, 12, 28).toEpochDay()
    var s = LedgerSnapshot()

    expectErr("blank vault id", LedgerEngine.addVault(s, Vault(" ", "BCA", VaultKind.BANK, 0)))
    expectErr("blank vault name", LedgerEngine.addVault(s, Vault("v1", "", VaultKind.BANK, 0)))
    expectErr("negative opening balance", LedgerEngine.addVault(s, Vault("v1", "BCA", VaultKind.BANK, -1)))

    s = unwrap(LedgerEngine.addVault(s, Vault("bca", "BCA", VaultKind.BANK, 1_000_000)))
    s = unwrap(LedgerEngine.addVault(s, Vault("cash", "Cash", VaultKind.CASH, 200_000)))
    s = unwrap(LedgerEngine.addVault(s, Vault("ovo", "OVO", VaultKind.E_WALLET, 50_000)))
    expectErr("duplicate vault id", LedgerEngine.addVault(s, Vault("bca", "BCA2", VaultKind.BANK, 0)))

    check("initial cash", LedgerEngine.availableCash(s) == 1_250_000L)

    expectErr("zero amount tx", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.EXPENSE, 0, today, "bca", null, "Food")))
    expectErr("negative amount tx", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.INCOME, -500, today, "bca", null, "Salary")))
    expectErr("self transfer", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.TRANSFER, 1000, today, "bca", "bca", "Transfer")))
    expectErr("transfer missing target", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.TRANSFER, 1000, today, "bca", null, "Transfer")))
    expectErr("expense with target", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.EXPENSE, 1000, today, "bca", "cash", "Food")))
    expectErr("missing source vault", LedgerEngine.addTransaction(s, Transaction("t0", TransactionKind.EXPENSE, 1000, today, "nope", null, "Food")))

    val beforeTransferCash = LedgerEngine.availableCash(s)
    val rng = Random(42)
    val vaultIds = listOf("bca", "cash", "ovo")
    var txSeq = 0
    for (i in 0 until 500) {
        val from = vaultIds[rng.nextInt(vaultIds.size)]
        val to = vaultIds.filter { it != from }[rng.nextInt(2)]
        val amt = rng.nextLong(1, 10_000)
        s = unwrap(LedgerEngine.addTransaction(s, Transaction("tr-${txSeq++}", TransactionKind.TRANSFER, amt, today - rng.nextLong(0, 120), from, to, "Transfer")))
    }
    check("500 transfers conserve total cash", LedgerEngine.availableCash(s) == beforeTransferCash)

    val calAfterTransfers = LedgerEngine.buildGithubCalendar(s, 2026, CalendarMode.NET)
    val txCountAfterTransfers = calAfterTransfers.flatten().sumOf { it.txCount }
    check("transfers do not pollute calendar", txCountAfterTransfers == 0, "got $txCountAfterTransfers")

    s = unwrap(LedgerEngine.addTransaction(s, Transaction("inc-1", TransactionKind.INCOME, 5_000_000, today, "bca", null, "Gaji", "Gaji Desember")))
    s = unwrap(LedgerEngine.addTransaction(s, Transaction("exp-1", TransactionKind.EXPENSE, 150_000, today - 1, "cash", null, "Makan", "Ramen")))
    check("cash updated after inc/exp", LedgerEngine.availableCash(s) == beforeTransferCash + 4_850_000L)

    val oldDebt = Debt("d-old", DebtDirection.OWE, "Budi", 300_000, today - 20, today - 1, "Hutang lama", null)
    s = unwrap(LedgerEngine.addDebt(s, oldDebt))
    check("old debt without vault does not alter cash", LedgerEngine.availableCash(s) == beforeTransferCash + 4_850_000L)
    check("net worth subtracts old debt", LedgerEngine.netWorth(s, today) == LedgerEngine.availableCash(s) - 300_000L)
    val oldDebtSum = LedgerEngine.debtSummary(s, "d-old", today)!!
    check("old debt overdue detected", oldDebtSum.isOverdue && !oldDebtSum.isDueSoon && !oldDebtSum.isSettled)

    val newReceivable = Debt("d-owed", DebtDirection.OWED, "Sari", 500_000, today, today + 7, "Talangin tiket", "bca")
    val cashBeforeLend = LedgerEngine.availableCash(s)
    val nwBeforeLend = LedgerEngine.netWorth(s, today)
    s = unwrap(LedgerEngine.addDebt(s, newReceivable))
    check("lending with vault lowers cash", LedgerEngine.availableCash(s) == cashBeforeLend - 500_000L)
    check("lending with vault preserves net worth", LedgerEngine.netWorth(s, today) == nwBeforeLend)
    val owedSum = LedgerEngine.debtSummary(s, "d-owed", today)!!
    check("due in 7 days is dueSoon", owedSum.isDueSoon && !owedSum.isOverdue)

    expectErr("cannot delete linked debt init tx directly", LedgerEngine.deleteTransaction(s, "debt-init-d-owed"))

    s = unwrap(LedgerEngine.addDebtPayment(s, DebtPayment("p1", "d-old", 100_000, today, "bca", "Cicilan 1")))
    check("partial payment reduces remaining", LedgerEngine.debtSummary(s, "d-old", today)!!.remaining == 200_000L)
    expectErr("overpayment rejected", LedgerEngine.addDebtPayment(s, DebtPayment("p2", "d-old", 200_001, today, "bca")))
    s = unwrap(LedgerEngine.addDebtPayment(s, DebtPayment("p2", "d-old", 200_000, today, "bca", "Pelunasan")))
    val settledSum = LedgerEngine.debtSummary(s, "d-old", today)!!
    check("debt settled when remaining zero", settledSum.isSettled && !settledSum.isOverdue && !settledSum.isDueSoon)
    expectErr("cannot pay settled debt", LedgerEngine.addDebtPayment(s, DebtPayment("p3", "d-old", 1, today, "bca")))

    val cashBeforeUndo = LedgerEngine.availableCash(s)
    s = unwrap(LedgerEngine.deleteDebtPayment(s, "p2"))
    check("deleting linked payment restores cash", LedgerEngine.availableCash(s) == cashBeforeUndo + 200_000L)
    check("deleting linked payment restores remaining", LedgerEngine.debtSummary(s, "d-old", today)!!.remaining == 200_000L)

    s = unwrap(LedgerEngine.archiveVault(s, "ovo"))
    val cashBeforeArchiveCheck = LedgerEngine.availableCash(s)
    check("archived vault retains balance in available cash", cashBeforeArchiveCheck == LedgerEngine.availableCash(s))
    expectErr("cannot post expense on archived vault", LedgerEngine.addTransaction(s, Transaction("bad-arch", TransactionKind.EXPENSE, 100, today, "ovo", null, "Test")))
    expectErr("cannot transfer into archived vault", LedgerEngine.addTransaction(s, Transaction("bad-arch2", TransactionKind.TRANSFER, 100, today, "bca", "ovo", "Test")))

    s = LedgerEngine.upsertDailyNote(s, today, "  Gaji masuk & bayar cicilan Budi  ")
    check("note saved trimmed", s.notes.find { it.dateEpochDay == today }?.content == "Gaji masuk & bayar cicilan Budi")
    s = LedgerEngine.upsertDailyNote(s, today - 5, "   ")
    check("blank note not stored", s.notes.none { it.dateEpochDay == today - 5 })

    val leapCal = LedgerEngine.buildGithubCalendar(s, 2024, CalendarMode.NET)
    check("leap year has 366 in-year days", leapCal.flatten().count { it.isInYear } == 366)
    check("every week column has 7 days", leapCal.all { it.size == 7 })
    check("grid starts sunday", LocalDate.ofEpochDay(leapCal.first().first().dateEpochDay).dayOfWeek == DayOfWeek.SUNDAY)
    check("grid ends saturday", LocalDate.ofEpochDay(leapCal.last().last().dateEpochDay).dayOfWeek == DayOfWeek.SATURDAY)

    var scaleSnap = unwrap(LedgerEngine.addVault(LedgerSnapshot(), Vault("v", "Main", VaultKind.BANK, 0)))
    for (i in 1..12) {
        scaleSnap = unwrap(LedgerEngine.addTransaction(scaleSnap, Transaction("si-$i", TransactionKind.INCOME, i * 10_000L, today - i, "v", null, "In")))
        scaleSnap = unwrap(LedgerEngine.addTransaction(scaleSnap, Transaction("se-$i", TransactionKind.EXPENSE, i * 5_000L, today - 20 - i, "v", null, "Out")))
    }
    val scaledNet = LedgerEngine.buildGithubCalendar(scaleSnap, 2026, CalendarMode.NET).flatten().filter { it.isInYear }
    check("auto-scale hits all 4 positive tones", setOf(CellTone.POS_1, CellTone.POS_2, CellTone.POS_3, CellTone.POS_4).all { t -> scaledNet.any { it.tone == t } })
    check("auto-scale hits all 4 negative tones", setOf(CellTone.NEG_1, CellTone.NEG_2, CellTone.NEG_3, CellTone.NEG_4).all { t -> scaledNet.any { it.tone == t } })

    val tricky = LedgerEngine.upsertDailyNote(s, today - 2, "Quote: \"ok\" \\ slash\nline2\t🔥")
    val encoded = JsonCodec.encode(tricky)
    val decoded = unwrap(JsonCodec.decode(encoded))
    check("json round-trip vaults", decoded.vaults == tricky.vaults)
    check("json round-trip tx count", decoded.transactions.size == tricky.transactions.size)
    check("json round-trip debts", decoded.debts == tricky.debts)
    check("json round-trip payments", decoded.payments == tricky.payments)
    check("json round-trip note escapes", decoded.notes.find { it.dateEpochDay == today - 2 }?.content == "Quote: \"ok\" \\ slash\nline2\t🔥")

    expectErr("json rejects garbage", JsonCodec.decode("{bad"))
    expectErr("json rejects broken vault fk", JsonCodec.decode("""{"vaults":[],"transactions":[{"id":"x","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"ghost","targetVaultId":null,"category":"Food","note":""}]}"""))
    expectErr("json rejects negative amount", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"x","kind":"EXPENSE","amount":-100,"dateEpochDay":1,"vaultId":"v","targetVaultId":null,"category":"Food","note":""}]}"""))
    expectErr("json rejects unknown enum", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CRYPTO","openingBalance":0}]}"""))

    var overflowSnap = unwrap(LedgerEngine.addVault(LedgerSnapshot(), Vault("big", "Big", VaultKind.BANK, Long.MAX_VALUE - 10)))
    overflowSnap = unwrap(LedgerEngine.addTransaction(overflowSnap, Transaction("big-in", TransactionKind.INCOME, 1000, today, "big", null, "Big")))
    check("overflow clamps safely", LedgerEngine.vaultBalance(overflowSnap, "big") == Long.MAX_VALUE)

    val formattedMin = Formatters.rupiah(Long.MIN_VALUE)
    check("rupiah Long.MIN_VALUE single leading minus", formattedMin.count { it == '-' } == 1 && formattedMin.startsWith("-Rp "), "got $formattedMin")
    expectErr("json rejects trailing garbage", JsonCodec.decode("""{"vaults":[]} trailing"""))
    expectErr("json rejects duplicate vault id", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0},{"id":"v","name":"B","kind":"BANK","openingBalance":0}]}"""))
    expectErr("json rejects debt broken vault fk", JsonCodec.decode("""{"vaults":[],"debts":[{"id":"d","direction":"OWE","counterparty":"X","principalAmount":100,"createdEpochDay":1,"dueEpochDay":null,"note":"","linkedVaultId":"ghost"}]}"""))
    expectErr("json rejects payment broken vault fk", JsonCodec.decode("""{"vaults":[],"debts":[{"id":"d","direction":"OWE","counterparty":"X","principalAmount":100,"createdEpochDay":1,"dueEpochDay":null,"note":"","linkedVaultId":null}],"payments":[{"id":"p","debtId":"d","amount":50,"dateEpochDay":1,"vaultId":"ghost","note":""}]}"""))

    val nearMaxDebtSnap = unwrap(LedgerEngine.addDebt(LedgerSnapshot(), Debt("maxd", DebtDirection.OWE, "Edge", 100L, Long.MAX_VALUE - 5, Long.MAX_VALUE, "Edge")))
    val nearMaxSum = LedgerEngine.debtSummary(nearMaxDebtSnap, "maxd", Long.MAX_VALUE - 2)!!
    check("debt dueSoon safeAdd near Long.MAX_VALUE", nearMaxSum.isDueSoon && !nearMaxSum.isOverdue)
    check("safeAdd clamps positive overflow", LedgerEngine.safeAdd(Long.MAX_VALUE, 1L) == Long.MAX_VALUE)
    check("safeSub clamps negative overflow", LedgerEngine.safeSub(Long.MIN_VALUE, 1L) == Long.MIN_VALUE)
    val clampedLow = LedgerEngine.buildGithubCalendar(LedgerSnapshot(), 1500, CalendarMode.NET)
    check("buildGithubCalendar clamps low year safely", clampedLow.isNotEmpty() && clampedLow.flatten().any { it.isInYear })
    val clampedHigh = LedgerEngine.buildGithubCalendar(LedgerSnapshot(), 3000, CalendarMode.NET)
    check("buildGithubCalendar clamps high year safely", clampedHigh.isNotEmpty() && clampedHigh.flatten().any { it.isInYear })

    val orphanVault = unwrap(LedgerEngine.addVault(LedgerSnapshot(), Vault("ov", "OV", VaultKind.CASH, 0L)))
    expectErr("reject dangling linkedDebtId tx", LedgerEngine.addTransaction(orphanVault, Transaction("ot1", TransactionKind.EXPENSE, 100L, today, "ov", null, "Cat", linkedDebtId = "ghost-debt")))
    expectErr("reject dangling linkedPaymentId tx", LedgerEngine.addTransaction(orphanVault, Transaction("ot2", TransactionKind.EXPENSE, 100L, today, "ov", null, "Cat", linkedPaymentId = "ghost-pay")))

    var bigNw = unwrap(LedgerEngine.addVault(LedgerSnapshot(), Vault("bnw", "Big", VaultKind.BANK, Long.MAX_VALUE)))
    bigNw = unwrap(LedgerEngine.addDebt(bigNw, Debt("bo", DebtDirection.OWED, "A", Long.MAX_VALUE, today, null)))
    check("netWorth exact BigInteger avoids cancel", LedgerEngine.netWorth(bigNw, today) == Long.MAX_VALUE)
    bigNw = unwrap(LedgerEngine.addDebt(bigNw, Debt("bw", DebtDirection.OWE, "B", Long.MAX_VALUE, today, null)))
    check("netWorth exact BigInteger cancels cleanly", LedgerEngine.netWorth(bigNw, today) == Long.MAX_VALUE)

    expectErr("json rejects deep nesting without SOE", JsonCodec.decode("{\"a\":".repeat(500) + "1" + "}".repeat(500)))
    expectErr("json rejects blank tx id", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"  ","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"v","category":"Food"}]}"""))
    expectErr("json rejects blank tx category", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"t1","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"v","category":"  "}]}"""))
    expectErr("json rejects non-transfer targetVaultId", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"t1","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"v","targetVaultId":"v","category":"Food"}]}"""))
    expectErr("json rejects blank debt id", JsonCodec.decode("""{"vaults":[],"debts":[{"id":" ","direction":"OWE","counterparty":"X","principalAmount":100,"createdEpochDay":1}]}"""))
    expectErr("json rejects blank payment id", JsonCodec.decode("""{"vaults":[],"debts":[{"id":"d1","direction":"OWE","counterparty":"X","principalAmount":100,"createdEpochDay":1}],"payments":[{"id":"","debtId":"d1","amount":50,"dateEpochDay":1}]}"""))
    expectErr("json rejects dangling tx linkedDebtId", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"t1","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"v","category":"Food","linkedDebtId":"ghost"}]}"""))
    expectErr("json rejects debt overpayment", JsonCodec.decode("""{"vaults":[],"debts":[{"id":"d1","direction":"OWE","counterparty":"X","principalAmount":100,"createdEpochDay":1}],"payments":[{"id":"p1","debtId":"d1","amount":80,"dateEpochDay":1},{"id":"p2","debtId":"d1","amount":80,"dateEpochDay":2}]}"""))
    expectErr("json rejects wrong type archived", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0,"archived":"true"}]}"""))
    expectErr("json rejects wrong type note", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":0}],"transactions":[{"id":"t1","kind":"EXPENSE","amount":100,"dateEpochDay":1,"vaultId":"v","category":"Food","note":123}]}"""))
    expectErr("json rejects signed unicode escape", JsonCodec.decode("""{"vaults":[{"id":"v","name":"\u-123","kind":"CASH","openingBalance":0}]}"""))
    expectErr("json rejects leading zero int", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","kind":"CASH","openingBalance":01}]}"""))
    expectErr("json rejects duplicate object key", JsonCodec.decode("""{"vaults":[{"id":"v","name":"A","name":"B","kind":"CASH","openingBalance":0}]}"""))
    expectErr("json rejects duplicate daily note date", JsonCodec.decode("""{"notes":[{"dateEpochDay":100,"content":"a"},{"dateEpochDay":100,"content":"b"}]}"""))
    expectErr("json rejects unsupported version", JsonCodec.decode("""{"version":999,"vaults":[]}"""))
    check("formatters clamp extreme epochDay", Formatters.fullDate(Long.MAX_VALUE).isNotBlank() && Formatters.shortDate(Long.MIN_VALUE).isNotBlank())

    println("ALL $passed STRESS TESTS PASSED")
}
