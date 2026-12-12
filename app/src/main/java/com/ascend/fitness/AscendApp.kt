package com.ascend.fitness

import android.app.Application
import android.content.Context
import com.ascend.fitness.data.AscendRepository
import com.ascend.fitness.data.db.AppDatabase
import com.ascend.fitness.data.friends.CloudGuild

class AppContainer(context: Context, inMemory: Boolean = false) {
    val db: AppDatabase = AppDatabase.create(context, inMemory)
    val repository = AscendRepository(db)
    val guild = CloudGuild(context)
}

class AscendApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
