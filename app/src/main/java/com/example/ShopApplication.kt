package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.db.ShopDatabase
import com.example.data.repository.ShopRepository

class ShopApplication : Application() {
    
    val database by lazy {
        Room.databaseBuilder(
            this,
            ShopDatabase::class.java,
            "shop_database"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    val repository by lazy {
        ShopRepository(database.shopDao())
    }
}
