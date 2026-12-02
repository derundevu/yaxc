package io.github.derundevu.yaxc.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface ConfigDao {
    @Query("SELECT * FROM configs WHERE id = 1")
    suspend fun get(): Config?

    @Insert
    suspend fun insert(config: Config)

    @Update
    suspend fun update(config: Config)

    @Query("""
        UPDATE configs SET routing = :routing, routing_mode = :mode
        WHERE id = 1 AND (routing != :routing OR routing_mode != :mode)
    """)
    suspend fun updateRouting(routing: String, mode: Int): Int
}
