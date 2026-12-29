package com.symmetry.ordereat.presentation

import com.symmetry.ordereat.domain.model.AppSettings
import com.symmetry.ordereat.domain.model.OrderLine
import com.symmetry.ordereat.domain.model.OrderSession
import com.symmetry.ordereat.domain.model.Restaurant
import com.symmetry.ordereat.domain.model.RestaurantMenu
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MenuRepository
import com.symmetry.ordereat.domain.repository.SessionRepository
import com.symmetry.ordereat.domain.repository.SettingsRepository
import com.symmetry.ordereat.domain.repository.UploadOutcome
import com.symmetry.ordereat.domain.restaurant
import com.symmetry.ordereat.domain.session
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.presentation.picker.PickerEffect
import com.symmetry.ordereat.presentation.picker.PickerIntent
import com.symmetry.ordereat.presentation.picker.PickerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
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
class PickerViewModelTest {

    private val today = LocalDate(2026, 10, 7)
    private val rice = restaurant("a", "飯")
    private val drink = restaurant("b", "飲料")
    private val sessions = FakeSessions(listOf(session("a", today)))
    private val settings = FakeSettings()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(canStartSession: Boolean = true) = PickerViewModel(
        mealType = "午餐",
        pickRandomRestaurant = PickRandomRestaurantUseCase(),
        createSession = CreateSessionUseCase(sessions, clock),
        settingsRepository = settings,
        clock = clock,
        menuRepository = FakeMenu(listOf(rice, drink)),
        sessionRepository = sessions,
        canStartSession = canStartSession,
    )

    @Test
    fun rollSkipsRecentlyEatenRestaurant() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(rice.name), vm.state.value.excludedNames)

        vm.onIntent(PickerIntent.Roll)
        assertTrue(vm.state.value.rolling)
        advanceUntilIdle()
        assertFalse(vm.state.value.rolling)
        assertEquals(drink, vm.state.value.picked)
    }

    @Test
    fun rollAsksBeforeIgnoringExclusion() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(PickerIntent.ToggleCategory("飯"))
        vm.onIntent(PickerIntent.Roll)
        assertTrue(vm.state.value.showAllExcludedDialog)

        vm.onIntent(PickerIntent.RollIgnoringExclude)
        advanceUntilIdle()
        assertFalse(vm.state.value.showAllExcludedDialog)
        assertEquals(rice, vm.state.value.picked)
    }

    @Test
    fun excludeSettingsAreSaved() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(PickerIntent.SetExcludeEnabled(false))
        vm.onIntent(PickerIntent.ChangeExcludeDays(1))
        advanceUntilIdle()
        assertFalse(vm.state.value.excludeEnabled)
        assertEquals(AppSettings.DEFAULT_EXCLUDE_DAYS + 1, vm.state.value.excludeDays)
    }

    @Test
    fun manualPickCreatesSessionAndNavigates() = runTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onIntent(PickerIntent.PickManually(drink))
        assertEquals(PickerEffect.NavigateToOrder("new"), vm.effect.first())
        assertEquals(listOf(drink), sessions.created)
    }

    @Test
    fun pickOnlyModeNeverCreatesSession() = runTest {
        val vm = viewModel(canStartSession = false)
        advanceUntilIdle()
        vm.onIntent(PickerIntent.PickManually(drink))
        vm.onIntent(PickerIntent.Confirm)
        advanceUntilIdle()
        assertEquals(drink, vm.state.value.picked)
        assertEquals(emptyList(), sessions.created)
        assertNull(vm.state.value.rollingName)
    }

    private val clock = object : AppClock {
        override fun today() = this@PickerViewModelTest.today
        override fun nowMillis() = 0L
    }

    private class FakeMenu(private val list: List<Restaurant>) : MenuRepository {
        override fun observeRestaurants() = flowOf(list)
        override fun observeRestaurant(id: String) = flowOf(list.find { it.id == id })
        override fun observeMenu(restaurantId: String) = flowOf(RestaurantMenu.Empty)
        override suspend fun uploadMenuPhoto(restaurantId: String, imageUri: String): UploadOutcome = error("not used")
    }

    private class FakeSettings : SettingsRepository {
        override val settings = MutableStateFlow(AppSettings(true, AppSettings.DEFAULT_EXCLUDE_DAYS, null))
        override suspend fun setExcludeRecentEnabled(enabled: Boolean) = settings.update { it.copy(excludeRecentEnabled = enabled) }
        override suspend fun setExcludeDays(days: Int) = settings.update { it.copy(excludeDays = days) }
        override suspend fun setOpenerName(name: String) = error("not used")
    }

    private class FakeSessions(private val list: List<OrderSession>) : SessionRepository {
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
}
