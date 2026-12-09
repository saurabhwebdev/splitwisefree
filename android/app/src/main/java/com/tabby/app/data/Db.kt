package com.tabby.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "groups")
data class GroupRow(
    @PrimaryKey val id: String,
    val name: String,
    /** The group's secret. App-private storage only; backups are off. */
    val key: String,
    val cursor: Long = 0,
    val createdAt: Long,
)

@Entity(tableName = "events", indices = [Index("groupId")])
data class EventRow(
    @PrimaryKey val id: String,
    val groupId: String,
    val json: String,
    val at: Long,
    val sent: Boolean,
)

@Dao
interface TabbyDao {
    @Query("SELECT * FROM groups ORDER BY createdAt DESC") fun groups(): Flow<List<GroupRow>>
    @Query("SELECT * FROM groups") suspend fun allGroups(): List<GroupRow>
    @Query("SELECT * FROM groups WHERE id = :id") suspend fun group(id: String): GroupRow?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertGroup(g: GroupRow)
    @Query("UPDATE groups SET name = :name WHERE id = :id") suspend fun renameGroup(id: String, name: String)
    @Query("UPDATE groups SET cursor = :cursor WHERE id = :id") suspend fun setCursor(id: String, cursor: Long)
    @Query("DELETE FROM groups WHERE id = :id") suspend fun deleteGroup(id: String)

    @Query("SELECT * FROM events") fun allEvents(): Flow<List<EventRow>>
    @Query("SELECT * FROM events") suspend fun allEventsNow(): List<EventRow>
    @Query("SELECT * FROM events WHERE groupId = :groupId") fun events(groupId: String): Flow<List<EventRow>>
    @Query("SELECT * FROM events WHERE groupId = :groupId") suspend fun eventsNow(groupId: String): List<EventRow>
    @Query("SELECT * FROM events WHERE groupId = :groupId AND sent = 0") suspend fun unsent(groupId: String): List<EventRow>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertEvents(rows: List<EventRow>)
    @Query("UPDATE events SET sent = 1 WHERE id IN (:ids)") suspend fun markSent(ids: List<String>)
    @Query("DELETE FROM events WHERE groupId = :groupId") suspend fun deleteEvents(groupId: String)
    @Query("DELETE FROM events") suspend fun deleteAllEvents()
    @Query("DELETE FROM groups") suspend fun deleteAllGroups()
}

@Database(entities = [GroupRow::class, EventRow::class], version = 1, exportSchema = true)
abstract class TabbyDb : RoomDatabase() {
    abstract fun dao(): TabbyDao
    companion object {
        fun open(ctx: Context) = Room.databaseBuilder(ctx, TabbyDb::class.java, "tabby.db").build()
    }
}
