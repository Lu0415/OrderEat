package com.symmetry.ordereat.data

import com.symmetry.ordereat.data.local.AppPreferences
import com.symmetry.ordereat.data.local.OrderEatDatabase
import com.symmetry.ordereat.data.photo.MenuPhotoStore
import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.remote.OrderEatApi
import com.symmetry.ordereat.data.repository.MemberRepositoryImpl
import com.symmetry.ordereat.data.repository.MenuRepositoryImpl
import com.symmetry.ordereat.data.repository.SessionRepositoryImpl
import com.symmetry.ordereat.data.repository.SettingsRepositoryImpl
import com.symmetry.ordereat.data.repository.SyncRepositoryImpl
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MemberRepository
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.SyncRepository
import io.ktor.client.HttpClient
import kotlinx.serialization.json.Json

/** 組裝整個資料層。平台差異（資料庫位置、網路引擎、上傳排程、照片）由外面傳入，全 App 只建立一個 */
class DataLayer internal constructor(
    database: OrderEatDatabase,
    preferences: AppPreferences,
    httpClient: HttpClient,
    apiConfig: ApiConfig,
    clock: AppClock,
    scheduler: UploadScheduler,
    photoStore: MenuPhotoStore,
) {
    private val api = OrderEatApi(
        client = httpClient,
        json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        },
        config = apiConfig,
    )
    private val menuImpl =
        MenuRepositoryImpl(database.masterDataDao(), database.pendingPhotoDao(), api, photoStore, clock, scheduler)
    private val memberImpl = MemberRepositoryImpl(database.memberDao(), api, preferences, clock, scheduler)
    private val sessionImpl = SessionRepositoryImpl(database.sessionDao(), database.memberDao(), api, clock, scheduler)

    val menu: MenuRepository = menuImpl
    val members: MemberRepository = memberImpl
    val sessions: SessionRepository = sessionImpl
    val settings: SettingsRepository = SettingsRepositoryImpl(preferences)
    val sync: SyncRepository = SyncRepositoryImpl(
        api = api,
        masterDao = database.masterDataDao(),
        memberDao = database.memberDao(),
        sessionDao = database.sessionDao(),
        photoDao = database.pendingPhotoDao(),
        prefs = preferences,
        clock = clock,
        scheduler = scheduler,
        sessions = sessionImpl,
        apiConfig = apiConfig,
    )

    /** 背景補送待上傳的訂單、成員名單、菜單照片；回傳是否全部成功 */
    suspend fun uploadPending(): Boolean {
        // 三種都要跑，不因前一個失敗而跳過
        val results = listOf(
            sessionImpl.uploadPendingSessions(),
            memberImpl.uploadIfDirty(),
            menuImpl.uploadPendingPhotos(),
        )
        return results.all { it }
    }
}
