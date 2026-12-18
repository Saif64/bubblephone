package io.github.saif64.bubblephone.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Only what Android has no place for (ADR-002). People are known by [numberKey], so a contact can be renamed freely.

/** Written during or after the call that started at [callAt]. */
@Entity(tableName = "call_note", indices = [Index("person")])
data class CallNote(
    @PrimaryKey val callAt: Long,
    val person: String,
    val text: String,
)

/** One thing to bring up the next time you talk. */
@Entity(tableName = "next_time", indices = [Index("person")])
data class NextTime(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    val text: String,
    /** Ticked during a call. Removed when that call ends. */
    val done: Boolean = false,
)

/** A promise to call back. */
@Entity(tableName = "reminder")
data class Reminder(
    @PrimaryKey val person: String,
    val number: String,
    val at: Long,
)

/** A number kept in this app only, and forgotten at [until]. */
@Entity(tableName = "week_number")
data class WeekNumber(
    @PrimaryKey val person: String,
    val number: String,
    val name: String,
    val until: Long,
)

/** How one person rings. Null means the same as everyone. */
@Entity(tableName = "look")
data class Look(
    @PrimaryKey val person: String,
    val nameOnly: Boolean = false,
    val palette: String? = null,
    val ringtone: String? = null,
    val buzz: String? = null,
    val evenOnSilent: Boolean = false,
    val simId: String? = null,
    /** Where they live, as a time zone such as "America/Toronto". */
    val zone: String? = null,
)

/** A prepaid pack of minutes on one SIM. [endsOn] is the last day it can be used, as an epoch day. */
@Entity(tableName = "pack")
data class Pack(
    @PrimaryKey val simId: String,
    val minutes: Int,
    val startsAt: Long,
    val endsOn: Long,
)

@Dao
interface PhoneDao {
    @Query("SELECT * FROM call_note ORDER BY callAt DESC")
    fun notes(): Flow<List<CallNote>>

    @Query("SELECT * FROM call_note WHERE callAt = :callAt")
    suspend fun note(callAt: Long): CallNote?

    /** The newest note saved with an earlier call with [person], so it comes back on the next one. */
    @Query("SELECT * FROM call_note WHERE person = :person AND callAt < :before ORDER BY callAt DESC LIMIT 1")
    suspend fun lastNote(
        person: String,
        before: Long,
    ): CallNote?

    @Upsert
    suspend fun save(note: CallNote)

    @Query("DELETE FROM call_note WHERE callAt = :callAt")
    suspend fun deleteNote(callAt: Long)

    @Query("SELECT * FROM next_time ORDER BY id")
    fun nextTimes(): Flow<List<NextTime>>

    @Insert
    suspend fun add(item: NextTime)

    @Query("UPDATE next_time SET done = :done WHERE id = :id")
    suspend fun tick(
        id: Long,
        done: Boolean,
    )

    @Query("DELETE FROM next_time WHERE id = :id")
    suspend fun deleteNextTime(id: Long)

    @Query("DELETE FROM next_time WHERE person = :person AND done")
    suspend fun clearTicked(person: String)

    @Query("SELECT * FROM reminder ORDER BY at")
    fun reminders(): Flow<List<Reminder>>

    @Upsert
    suspend fun save(reminder: Reminder)

    @Query("DELETE FROM reminder WHERE person = :person")
    suspend fun deleteReminder(person: String)

    @Query("SELECT * FROM week_number WHERE until > :now ORDER BY until")
    fun weekNumbers(now: Long): Flow<List<WeekNumber>>

    @Query("SELECT name FROM week_number WHERE person = :person")
    suspend fun weekName(person: String): String?

    @Upsert
    suspend fun save(number: WeekNumber)

    @Query("DELETE FROM week_number WHERE person = :person")
    suspend fun deleteWeekNumber(person: String)

    @Query("DELETE FROM week_number WHERE until <= :now")
    suspend fun forgetWeekNumbers(now: Long)

    @Query("SELECT * FROM look")
    fun looks(): Flow<List<Look>>

    @Query("SELECT * FROM look WHERE person = :person")
    suspend fun look(person: String): Look?

    @Upsert
    suspend fun save(look: Look)

    @Query("SELECT * FROM pack")
    fun packs(): Flow<List<Pack>>

    @Upsert
    suspend fun save(pack: Pack)

    @Query("DELETE FROM pack WHERE simId = :simId")
    suspend fun deletePack(simId: String)
}

@Database(
    entities = [CallNote::class, NextTime::class, Reminder::class, WeekNumber::class, Look::class, Pack::class],
    version = 1,
)
abstract class PhoneDatabase : RoomDatabase() {
    abstract fun dao(): PhoneDao

    companion object {
        fun open(context: Context): PhoneDatabase = Room.databaseBuilder(context, PhoneDatabase::class.java, "bubblephone.db").build()
    }
}
