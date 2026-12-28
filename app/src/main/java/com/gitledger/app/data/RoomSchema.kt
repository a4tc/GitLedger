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
    @Query("SELECT * FROM vaults ORDER BY name ASC")
    fun observeVaults(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM daily_notes")
    fun observeNotes(): Flow<List<DailyNoteEntity>>

    @Query("SELECT * FROM debts ORDER BY createdEpochDay DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY dateEpochDay DESC")
    fun observePayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM vaults ORDER BY name ASC")
    suspend fun getVaults(): List<VaultEntity>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM daily_notes")
    suspend fun getNotes(): List<DailyNoteEntity>

    @Query("SELECT * FROM debts ORDER BY createdEpochDay DESC")
    suspend fun getDebts(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments ORDER BY dateEpochDay DESC")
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
