package com.symmetry.ordereat.trial

import com.symmetry.ordereat.domain.model.AppSettings
import com.symmetry.ordereat.domain.model.OrderLine
import com.symmetry.ordereat.domain.model.OrderSession
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.model.SessionStatus
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.UploadOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

// 階段 B 的假資料，階段 C 接上真的資料層後整個檔案刪除

private fun fake(id: String, name: String, vararg categories: String, menuUrl: String = "") = Restaurant(
    id = id,
    name = name,
    categories = categories.toList(),
    phone = "02-0000-0000",
    address = "台北市",
    note = "",
    menuPhotoUrl = null,
    menuUrl = menuUrl,
)

private val restaurants = listOf(
    fake("f1", "測試燒臘", "飯", "燒臘"),
    fake("f2", "測試牛肉麵", "麵"),
    fake("f3", "測試小館", "飯", "麵"),
    fake("f4", "測試手搖飲", "飲料", menuUrl = "https://example.com/menu"),
)

class FakeMenuRepository : MenuRepository {
    override fun observeRestaurants(): Flow<List<Restaurant>> = flowOf(restaurants)
    override fun observeRestaurant(id: String): Flow<Restaurant?> = flowOf(restaurants.find { it.id == id })
    override fun observeMenu(restaurantId: String): Flow<RestaurantMenu> = flowOf(RestaurantMenu.Empty)
    override suspend fun uploadMenuPhoto(restaurantId: String, imageUri: String) = notInTrial()
}

class FakeSettingsRepository : SettingsRepository {
    override val settings = MutableStateFlow(
        AppSettings(excludeRecentEnabled = true, excludeDays = AppSettings.DEFAULT_EXCLUDE_DAYS, lastSyncAt = null),
    )

    override suspend fun setExcludeRecentEnabled(enabled: Boolean) = settings.update { it.copy(excludeRecentEnabled = enabled) }
    override suspend fun setExcludeDays(days: Int) = settings.update {
        it.copy(excludeDays = days.coerceIn(AppSettings.MIN_EXCLUDE_DAYS, AppSettings.MAX_EXCLUDE_DAYS))
    }
    override suspend fun setOpenerName(name: String) = settings.update { it.copy(openerName = name) }
}

/** 昨天吃過「測試燒臘」，用來看「排除最近吃過」 */
class FakeSessionRepository(clock: AppClock) : SessionRepository {
    private val sessions = listOf(
        OrderSession(
            id = "s1",
            date = clock.today().minus(1, DateTimeUnit.DAY),
            mealType = "午餐",
            restaurantId = "f1",
            restaurantName = "測試燒臘",
            note = "",
            status = SessionStatus.SUBMITTED,
            submittedAt = 1L,
            isRemoteOnly = false,
            remoteTotal = 0,
            lines = emptyList(),
        ),
    )

    override fun observeSessions(): Flow<List<OrderSession>> = flowOf(sessions)
    override fun observeSession(id: String): Flow<OrderSession?> = flowOf(sessions.find { it.id == id })
    override suspend fun createSession(date: LocalDate, mealType: String, restaurant: Restaurant): String = notInTrial()
    override suspend fun upsertLine(line: OrderLine) = notInTrial()
    override suspend fun removeLine(sessionId: String, lineId: String) = notInTrial()
    override suspend fun updateNote(sessionId: String, note: String) = notInTrial()
    override suspend fun deleteSession(sessionId: String): Result<Unit> = notInTrial()
    override suspend fun submit(sessionId: String): UploadOutcome = notInTrial()
    override suspend fun openForJoin(sessionId: String, openedBy: String): UploadOutcome = notInTrial()
    override suspend fun closeJoin(sessionId: String): UploadOutcome = notInTrial()
}

private fun notInTrial(): Nothing = error("iOS 試做版沒有這個功能")
