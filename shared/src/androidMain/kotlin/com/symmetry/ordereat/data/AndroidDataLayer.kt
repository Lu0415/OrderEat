package com.symmetry.ordereat.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.symmetry.ordereat.data.local.AppPreferences
import com.symmetry.ordereat.data.local.OrderEatDatabase
import com.symmetry.ordereat.data.photo.MenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.domain.repository.AppClock
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

// 名稱不能改，改了會讀不到手機上的現有設定
private val Context.dataStore by preferencesDataStore(name = "order_eat")

fun createDataLayer(
    context: Context,
    apiConfig: ApiConfig,
    clock: AppClock,
    scheduler: UploadScheduler,
    photoStore: MenuPhotoStore,
    logRequests: Boolean,
): DataLayer = DataLayer(
    // 不指定 driver，沿用 Android 內建的 SQLite，和改版前相同
    database = Room.databaseBuilder(context, OrderEatDatabase::class.java, OrderEatDatabase.FILE_NAME)
        .addMigrations(*OrderEatDatabase.MIGRATIONS)
        .build(),
    preferences = AppPreferences(context.dataStore),
    httpClient = createHttpClient(logRequests),
    apiConfig = apiConfig,
    clock = clock,
    scheduler = scheduler,
    photoStore = photoStore,
)

private fun createHttpClient(logRequests: Boolean): HttpClient {
    val okHttp = OkHttpClient.Builder()
        // Apps Script 冷啟動可能要好幾秒，上傳照片更久
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .apply {
            if (logRequests) {
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()
    return HttpClient(OkHttp) {
        followRedirects = false
        engine { preconfigured = okHttp }
    }
}
