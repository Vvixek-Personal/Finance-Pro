package com.agon.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A daily snapshot is verified and restorable from exactly the same list as a manual one. */
object AutoBackupManager {
    private val guard=Mutex()
    suspend fun ensureTodaySnapshot(context:Context) = withContext(Dispatchers.IO) {
        guard.withLock {
            val prefs=context.getSharedPreferences(AppSettingsManager.PREFS_NAME,0)
            if(!prefs.getBoolean("auto_backup_enabled",false))return@withLock
            val today=System.currentTimeMillis().midnight()
            if(prefs.getLong("daily_backup_day",0)==today)return@withLock
            if(LocalRecoveryManager.createSnapshot(context,FinanceDatabase.getDatabase(context))) {
                prefs.edit().putLong("daily_backup_day",today).apply()
            }
        }
    }
}
