package com.gitledger.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction as RoomTransaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vaults")
data class VaultEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val openingBalance: Long,
    val archived: Boolean
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val amount: Long,
    val dateEpochDay: Long,
    val vaultId: String,
    val targetVaultId: String?,
    val category: String,
    val note: String,
    val linkedDebtId: String?,
    val linkedPaymentId: String?
)

@Entity(tableName = "daily_notes")
data class DailyNoteEntity(
    @PrimaryKey val dateEpochDay: Long,
    val content: String
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey val id: String,
    val direction: String,
    val counterparty: String,
    val principalAmount: Long,
    val createdEpochDay: Long,
    val dueEpochDay: Long?,
    val note: String,
    val linkedVaultId: String?
)

@Entity(tableName = "debt_payments")
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val amount: Long,
    val dateEpochDay: Long,
    val vaultId: String?,
    val note: String
)

data class RawLedgerSnapshot(
    val vaults: List<VaultEntity>,
    val transactions: List<TransactionEntity>,
    val notes: List<DailyNoteEntity>,
    val debts: List<DebtEntity>,
    val payments: List<DebtPaymentEntity>
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM vaults ORDER BY name ASC, id ASC")
    fun observeVaults(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM daily_notes ORDER BY dateEpochDay ASC")
    fun observeNotes(): Flow<List<DailyNoteEntity>>

    @Query("SELECT * FROM debts ORDER BY createdEpochDay DESC, id DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY dateEpochDay DESC, id DESC")
    fun observePayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM vaults ORDER BY name ASC, id ASC")
    suspend fun getVaults(): List<VaultEntity>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM daily_notes ORDER BY dateEpochDay ASC")
    suspend fun getNotes(): List<DailyNoteEntity>

    @Query("SELECT * FROM debts ORDER BY createdEpochDay DESC, id DESC")
    suspend fun getDebts(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getPayments(): List<DebtPaymentEntity>

    @RoomTransaction
    suspend fun loadSnapshot(): RawLedgerSnapshot = RawLedgerSnapshot(
        vaults = getVaults(),
        transactions = getTransactions(),
        notes = getNotes(),
        debts = getDebts(),
        payments = getPayments()
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaults(items: List<VaultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(items: List<DailyNoteEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebts(items: List<DebtEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(items: List<DebtPaymentEntity>)

    @Query("DELETE FROM vaults")
    suspend fun clearVaults()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM daily_notes")
    suspend fun clearNotes()

    @Query("DELETE FROM debts")
    suspend fun clearDebts()

    @Query("DELETE FROM debt_payments")
    suspend fun clearPayments()

    @RoomTransaction
    suspend fun replaceSnapshot(
        vaults: List<VaultEntity>,
        transactions: List<TransactionEntity>,
        notes: List<DailyNoteEntity>,
        debts: List<DebtEntity>,
        payments: List<DebtPaymentEntity>
    ) {
        clearPayments()
        clearDebts()
        clearTransactions()
        clearNotes()
        clearVaults()
        if (vaults.isNotEmpty()) insertVaults(vaults)
        if (transactions.isNotEmpty()) insertTransactions(transactions)
        if (notes.isNotEmpty()) insertNotes(notes)
        if (debts.isNotEmpty()) insertDebts(debts)
        if (payments.isNotEmpty()) insertPayments(payments)
    }
    @Query("DELETE FROM vaults WHERE id IN (:ids)")
    suspend fun deleteVaults(ids: List<String>)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteTransactions(ids: List<String>)

    @Query("DELETE FROM daily_notes WHERE dateEpochDay IN (:days)")
    suspend fun deleteNotes(days: List<Long>)

    @Query("DELETE FROM debts WHERE id IN (:ids)")
    suspend fun deleteDebts(ids: List<String>)

    @Query("DELETE FROM debt_payments WHERE id IN (:ids)")
    suspend fun deletePayments(ids: List<String>)

    /**
     * Diff persistence: one transaction touching only changed rows.
     * Deletes run children-first, upserts parents-first, so the order stays
     * safe if foreign keys are added in a later schema version.
     */
    @RoomTransaction
    suspend fun applyChange(
        upsertVaults: List<VaultEntity>,
        deleteVaultIds: List<String>,
        upsertTransactions: List<TransactionEntity>,
        deleteTransactionIds: List<String>,
        upsertNotes: List<DailyNoteEntity>,
        deleteNoteDays: List<Long>,
        upsertDebts: List<DebtEntity>,
        deleteDebtIds: List<String>,
        upsertPayments: List<DebtPaymentEntity>,
        deletePaymentIds: List<String>
    ) {
        if (deletePaymentIds.isNotEmpty()) deletePayments(deletePaymentIds)
        if (deleteTransactionIds.isNotEmpty()) deleteTransactions(deleteTransactionIds)
        if (deleteDebtIds.isNotEmpty()) deleteDebts(deleteDebtIds)
        if (deleteNoteDays.isNotEmpty()) deleteNotes(deleteNoteDays)
        if (deleteVaultIds.isNotEmpty()) deleteVaults(deleteVaultIds)
        if (upsertVaults.isNotEmpty()) insertVaults(upsertVaults)
        if (upsertDebts.isNotEmpty()) insertDebts(upsertDebts)
        if (upsertPayments.isNotEmpty()) insertPayments(upsertPayments)
        if (upsertTransactions.isNotEmpty()) insertTransactions(upsertTransactions)
        if (upsertNotes.isNotEmpty()) insertNotes(upsertNotes)
    }
}


@Database(
    entities = [
        VaultEntity::class,
        TransactionEntity::class,
        DailyNoteEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GitLedgerDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao

    companion object {
        @Volatile
        private var instance: GitLedgerDatabase? = null

        fun get(context: Context): GitLedgerDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GitLedgerDatabase::class.java,
                    "gitledger.db"
                ).build().also { instance = it }
            }
        }
    }
}
