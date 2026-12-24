package app.blockgrid

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.blockgrid.data.GameStore
import app.blockgrid.feedback.Haptics
import app.blockgrid.feedback.SoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BlockGridApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val store by lazy {
        GameStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                produceFile = { preferencesDataStoreFile("game") },
            ),
            scope,
        )
    }
    val sounds by lazy { SoundPlayer(this) }
    val haptics by lazy { Haptics(this) }

    override fun onCreate() {
        super.onCreate()
        scope.launch { sounds.load() }
    }
}
