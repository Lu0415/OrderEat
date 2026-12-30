package com.symmetry.ordereat.presentation

import com.symmetry.ordereat.domain.model.MenuItem
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.restaurant
import com.symmetry.ordereat.domain.session
import com.symmetry.ordereat.domain.usecase.SyncMasterDataUseCase
import com.symmetry.ordereat.presentation.common.formatTime
import com.symmetry.ordereat.presentation.home.HomeEffect
import com.symmetry.ordereat.presentation.home.HomeIntent
import com.symmetry.ordereat.presentation.home.HomeViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantDetailViewModel
import com.symmetry.ordereat.presentation.restaurants.RestaurantsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SyncAndRestaurantViewModelTest {

    private val today = LocalDate(2026, 10, 7)
    private val restaurants = listOf(restaurant("a", "飯"), restaurant("b", "麵"))

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun home(sync: FakeSync) = HomeViewModel(
        syncMasterData = SyncMasterDataUseCase(sync),
        sessionRepository = FakeSessions(listOf(session("a", today), session("b", LocalDate(2026, 10, 6)))),
        menuRepository = FakeMenu(restaurants),
        settingsRepository = FakeSettings(),
        syncRepository = sync,
        clock = object : AppClock {
            override fun today() = this@SyncAndRestaurantViewModelTest.today
            override fun nowMillis() = 0L
        },
    )

    @Test
    fun syncIgnoresSecondTapWhileRunning() = runTest {
        val sync = FakeSync(Result.success(Unit))
        val vm = home(sync)
        advanceUntilIdle()
        assertEquals(2, vm.state.value.restaurantCount)
        assertEquals(listOf("a"), vm.state.value.todaySessions.map { it.restaurantId })

        vm.onIntent(HomeIntent.Sync)
        vm.onIntent(HomeIntent.Sync)
        assertTrue(vm.state.value.syncing)
        assertEquals(HomeEffect.ShowMessage("菜單已更新"), vm.effect.first())
        assertFalse(vm.state.value.syncing)
        assertEquals(1, sync.calls)
    }

    @Test
    fun syncFailureShowsReason() = runTest {
        val vm = home(FakeSync(Result.failure(Exception("沒有網路"))))
        vm.onIntent(HomeIntent.Sync)
        assertEquals(HomeEffect.ShowMessage("同步失敗：沒有網路"), vm.effect.first())
        assertEquals("沒有網路", vm.state.value.syncError)
    }

    @Test
    fun listAndDetailShowSyncedMenu() = runTest {
        val menu = RestaurantMenu(listOf(MenuItem("m1", "b", "牛肉麵", 150, emptyList())), emptyMap())
        val repository = FakeMenu(restaurants, menu)
        val list = RestaurantsViewModel(repository)
        val detail = RestaurantDetailViewModel("b", repository)
        val missing = RestaurantDetailViewModel("x", repository)
        advanceUntilIdle()
        assertEquals(restaurants, list.state.value.restaurants)
        assertEquals(restaurants[1], detail.state.value.restaurant)
        assertEquals(menu, detail.state.value.menu)
        assertNull(missing.state.value.restaurant)
    }

    @Test
    fun lastSyncTimeUsesTaipeiZone() {
        assertEquals("01/01 00:05", formatTime(1767197109000))
    }
}
