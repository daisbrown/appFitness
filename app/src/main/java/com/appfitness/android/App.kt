package com.appfitness.android

import android.app.Application
import com.appfitness.android.ai.AiRunner
import com.appfitness.android.data.FoodDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FoodDb.get(this@App).dao().failStaleSending()
            } finally {
                AiRunner.ready.complete(Unit)
            }
        }
    }
}
