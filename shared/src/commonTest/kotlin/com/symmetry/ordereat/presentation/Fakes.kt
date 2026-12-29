package com.symmetry.ordereat.presentation

import com.symmetry.ordereat.domain.model.AppSettings
import com.symmetry.ordereat.domain.model.OrderLine
import com.symmetry.ordereat.domain.model.OrderSession
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.SyncRepository
import com.symmetry.ordereat.domain.repository.UploadOutcome
import com.symmetry.ordereat.domain.restaurant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

internal class FakeMenu(private val list: List<Restaurant>, private val menu: RestaurantMenu = RestaurantMenu.Empty) : MenuRepository {
    override fun observeRestaurants() = flowOf(list)
    override fun observeRestaurant(id: String) = flowOf(list.find { it.id == id })
    override fun observeMenu(restaurantId: String) = flowOf(menu)
    override suspend fun uploadMenuPhoto(restaurantId: String, imageUri: String): UploadOutcome = error("not used")
}

internal class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings(true, AppSettings.DEFAULT_EXCLUDE_DAYS, null))
    override suspend fun setExcludeRecentEnabled(enabled: Boolean) = settings.update { it.copy(excludeRecentEnabled = enabled) }
    override suspend fun setExcludeDays(days: Int) = settings.update { it.copy(excludeDays = days) }
    override suspend fun setOpenerName(name: String) = error("not used")
}

internal class FakeSessions(private val list: List<OrderSession>) : SessionRepository {
    val created = mutableListOf<Restaurant>()
    override fun observeSessions(): Flow<List<OrderSession>> = flowOf(list)
    override fun observeSession(id: String): Flow<OrderSession?> = flowOf(null)
    override suspend fun createSession(date: LocalDate, mealType: String, restaurant: Restaurant): String {
        created += restaurant
        return "new"
    }
    override suspend fun upsertLine(line: OrderLine) = error("not used")
    override suspend fun removeLine(sessionId: String, lineId: String) = error("not used")
    override suspend fun updateNote(sessionId: String, note: String) = error("not used")
    override suspend fun deleteSession(sessionId: String): Result<Unit> = error("not used")
    override suspend fun submit(sessionId: String): UploadOutcome = error("not used")
    override suspend fun openForJoin(sessionId: String, openedBy: String): UploadOutcome = error("not used")
    override suspend fun closeJoin(sessionId: String): UploadOutcome = error("not used")
}

internal class FakeSync(private val result: Result<Unit>) : SyncRepository {
    var calls = 0
    override val isBackendConfigured = true
    override suspend fun syncMasterData(): Result<Unit> {
        calls++
        delay(100)
        return result
    }
    override fun observePendingCount() = flowOf(0)
    override fun retryUploadsNow() = Unit
}
