package com.example.resqv2.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.resqv2.data.local.dao.ConversationDao
import com.example.resqv2.data.local.dao.DeviceDao
import com.example.resqv2.data.local.dao.MessageDao
import com.example.resqv2.data.local.entity.ConversationEntity
import com.example.resqv2.data.local.entity.ConversationParticipantEntity
import com.example.resqv2.data.local.entity.DeviceEntity
import com.example.resqv2.data.local.entity.MessageEntity

@Database(
    entities = [
        DeviceEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        ConversationParticipantEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ResQDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile
        private var INSTANCE: ResQDatabase? = null

        fun getDatabase(context: Context): ResQDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ResQDatabase::class.java,
                    "resq_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
