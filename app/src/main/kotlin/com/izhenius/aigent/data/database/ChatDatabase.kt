package com.izhenius.aigent.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.izhenius.aigent.data.database.converter.RoomTypeConverters
import com.izhenius.aigent.data.database.dao.ChatDao
import com.izhenius.aigent.data.database.entity.ChatMessage

@Database(
    entities = [ChatMessage::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(RoomTypeConverters::class)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
}

