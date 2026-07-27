package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.CartItemDao
import com.example.data.dao.DeliveryOrderDao
import com.example.data.dao.MenuItemDao
import com.example.data.dao.RevenueDao
import com.example.data.dao.TableDao
import com.example.data.entity.CartItemEntity
import com.example.data.entity.DeliveryOrderEntity
import com.example.data.entity.MenuItemEntity
import com.example.data.entity.RevenueRecordEntity
import com.example.data.entity.TableEntity

@Database(
    entities = [
        TableEntity::class,
        MenuItemEntity::class,
        CartItemEntity::class,
        RevenueRecordEntity::class,
        DeliveryOrderEntity::class
    ],
    version = 2, // Upgraded version for new schema
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun tableDao(): TableDao
    abstract fun menuItemDao(): MenuItemDao
    abstract fun cartItemDao(): CartItemDao
    abstract fun revenueDao(): RevenueDao
    abstract fun deliveryOrderDao(): DeliveryOrderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pos_database"
                )
                .fallbackToDestructiveMigration() // Easiest migration for development
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
