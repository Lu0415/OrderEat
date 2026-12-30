package com.symmetry.ordereat.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.symmetry.ordereat.data.local.AppPreferences
import com.symmetry.ordereat.data.local.OrderEatDatabase
import com.symmetry.ordereat.data.photo.MenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.domain.repository.AppClock
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal fun createDataLayer(apiConfig: ApiConfig, clock: AppClock): DataLayer {
    val directory = appSupportDirectory()
    return DataLayer(
        database = Room.databaseBuilder<OrderEatDatabase>("$directory/${OrderEatDatabase.FILE_NAME}")
            .addMigrations(*OrderEatDatabase.MIGRATIONS)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build(),
        preferences = AppPreferences(
            PreferenceDataStoreFactory.createWithPath { "$directory/order_eat.preferences_pb".toPath() },
        ),
        httpClient = HttpClient(Darwin) {
            followRedirects = false
            install(HttpTimeout) { socketTimeoutMillis = 60_000 }
        },
        apiConfig = apiConfig,
        clock = clock,
        scheduler = NoUploadScheduler,
        photoStore = NoPhotoStore,
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun appSupportDirectory(): String = requireNotNull(
    NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )?.path,
)

/** iOS 試做版只讀不送，沒有東西要上傳 */
private object NoUploadScheduler : UploadScheduler {
    override fun schedule() = Unit
}

private object NoPhotoStore : MenuPhotoStore {
    override suspend fun save(imageUri: String, fileName: String): String = error("iOS 試做版不支援上傳照片")
    override suspend fun readBase64(path: String): String? = null
    override suspend fun delete(path: String) = Unit
}
