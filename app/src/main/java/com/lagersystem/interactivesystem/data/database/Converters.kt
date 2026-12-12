package com.lagersystem.interactivesystem.data.database

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.lagersystem.interactivesystem.data.log.ActionType
import com.lagersystem.interactivesystem.data.user.UserRole
import com.lagersystem.interactivesystem.data.packinglist.PackingListItem

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromActionType(value: ActionType) = value.name

    @TypeConverter
    fun toActionType(value: String) = ActionType.valueOf(value)

    @TypeConverter
    fun fromUserRole(value: UserRole) = value.name

    @TypeConverter
    fun toUserRole(value: String) = UserRole.valueOf(value)

    @TypeConverter
    fun fromPackingListItems(items: List<PackingListItem>): String = gson.toJson(items)

    @TypeConverter
    fun toPackingListItems(json: String): List<PackingListItem> {
        return try {
            val type = object : TypeToken<List<PackingListItem>>() {}.type
            gson.fromJson<List<PackingListItem>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
