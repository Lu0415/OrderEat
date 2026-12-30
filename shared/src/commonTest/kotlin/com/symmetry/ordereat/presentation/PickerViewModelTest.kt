package com.symmetry.ordereat.presentation

import com.symmetry.ordereat.domain.model.AppSettings
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.restaurant
import com.symmetry.ordereat.domain.session
import com.symmetry.ordereat.domain.usecase.CreateSessionUseCase
import com.symmetry.ordereat.domain.usecase.PickRandomRestaurantUseCase
import com.symmetry.ordereat.presentation.picker.PickerEffect
import com.symmetry.ordereat.presentation.picker.PickerIntent
import com.symmetry.ordereat.presentation.picker.PickerViewModel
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
}
