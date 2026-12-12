package com.lagersystem.interactivesystem.data.packinglist

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PackingListDao {
    @Query("SELECT * FROM packing_lists WHERE warehouseId = :warehouseId ORDER BY timestamp DESC")
    fun getPackingLists(warehouseId: Long): Flow<List<PackingListEntity>>

    @Query("SELECT * FROM packing_lists")
    suspend fun getAllPackingListsSync(): List<PackingListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackingList(packingList: PackingListEntity)

    @Delete
    suspend fun deletePackingList(packingList: PackingListEntity)

    @Query("DELETE FROM packing_lists WHERE id = :id")
    suspend fun deletePackingListById(id: String)

    @Query("DELETE FROM packing_lists")
    suspend fun deleteAll()
}
