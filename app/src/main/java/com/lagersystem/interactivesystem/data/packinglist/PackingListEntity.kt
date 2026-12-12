package com.lagersystem.interactivesystem.data.packinglist

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "packing_lists")
data class PackingListEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val warehouseId: Long,
    val title: String,
    val createdBy: String,
    val items: List<PackingListItem>,
    val timestamp: Long = System.currentTimeMillis()
)
