package com.example

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.CampusFitRepository
import com.example.model.ActivityType
import com.example.ui.CampusFitApp
import com.example.ui.CampusFitViewModel
import com.example.ui.theme.CampusFitTheme
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CampusFitRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var prefs: SharedPreferences
    private lateinit var repository: CampusFitRepository
    private val utc = TimeZone.getTimeZone("UTC")
    private var fakeNowMillis: Long = 0L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs = context.getSharedPreferences(CampusFitRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        repository = CampusFitRepository(prefs)
        fakeNowMillis = millisAt(2026, Calendar.DECEMBER, 31, 9, 0)
    }

    private fun newViewModel(): CampusFitViewModel {
        return CampusFitViewModel(
            repository = repository,
            nowMillisProvider = { fakeNowMillis },
            timeZoneProvider = { utc },
        )
    }

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
    }

    @Test
    fun appName_isCampusFit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CampusFit", context.getString(R.string.app_name))
    }

    @Test
    fun startsEmpty_withDefaultGoal30Minutes() {
        val vm = newViewModel()
        val state = vm.uiState.value
        assertEquals(30, state.dailyGoalMinutes)
        assertEquals(0, state.todayActiveMinutes)
        assertEquals(0, state.todayWaterMl)
        assertTrue(state.todayEntries.isEmpty())
        assertFalse(state.canUndoWaterToday)
        assertEquals(7, state.weekDays.size)
        assertTrue(state.isWeekEmpty)
        assertEquals(0, state.weeklyActiveMinutes)
        assertTrue(state.weekDays.all { it.activeMinutes == 0 && it.waterMl == 0 })
    }

    @Test
    fun walking12PlusBadminton18_reaches30_deleteWalkLeaves18_twoWaterThenUndoLeaves250() {
        val vm = newViewModel()

        // Log 12 min walking
        assertTrue(vm.logActivity(ActivityType.WALKING, 12))
        fakeNowMillis += 60_000L
        // Log 18 min badminton
        assertTrue(vm.logActivity(ActivityType.BADMINTON, 18))

        assertEquals(30, vm.uiState.value.todayActiveMinutes)
        assertEquals(1.0f, vm.uiState.value.goalProgressFraction, 0.0001f)
        assertEquals(2, vm.uiState.value.todayEntries.size)

        // Delete the walk
        val walkEntry = vm.uiState.value.todayEntries.first { it.type == ActivityType.WALKING }
        vm.deleteActivity(walkEntry.id)
        assertEquals(18, vm.uiState.value.todayActiveMinutes)
        assertEquals(1, vm.uiState.value.todayEntries.size)

        // Undo deleting the walk restores 30
        assertTrue(vm.undoDeleteActivity())
        assertEquals(30, vm.uiState.value.todayActiveMinutes)

        // Delete it again so final check leaves 18
        vm.deleteActivity(walkEntry.id)
        assertEquals(18, vm.uiState.value.todayActiveMinutes)

        // Two water taps -> 500 mL, then Undo -> 250 mL
        vm.addWater()
        fakeNowMillis += 10_000L
        vm.addWater()
        assertEquals(500, vm.uiState.value.todayWaterMl)
        assertEquals(2, vm.uiState.value.todayWaterCount)
        assertTrue(vm.undoLastWaterToday())
        assertEquals(250, vm.uiState.value.todayWaterMl)
        assertEquals(1, vm.uiState.value.todayWaterCount)

        // Relaunching a fresh ViewModel reads persisted SharedPreferences state
        val relaunched = newViewModel()
        assertEquals(18, relaunched.uiState.value.todayActiveMinutes)
        assertEquals(250, relaunched.uiState.value.todayWaterMl)
        assertEquals(1, relaunched.uiState.value.todayEntries.size)
        assertEquals(ActivityType.BADMINTON, relaunched.uiState.value.todayEntries.first().type)
    }

    @Test
    fun overGoal_showsActualTotalWhileCappingProgressRingAt100Percent() {
        val vm = newViewModel()
        vm.updateDailyGoal(30)
        vm.logActivity(ActivityType.GYM, 45)
        val state = vm.uiState.value
        assertEquals(45, state.todayActiveMinutes)
        assertEquals(1.0f, state.goalProgressFraction, 0.0001f)
        assertEquals(150, state.goalPercent)
    }

    @Test
    fun midnightRollover_refreshesTodayAndKeepsPriorDayInWeek() {
        val vm = newViewModel()
        vm.logActivity(ActivityType.CYCLING, 20)
        vm.addWater()
        assertEquals("2026-12-31", vm.uiState.value.todayDateKey)
        assertEquals(20, vm.uiState.value.todayActiveMinutes)
        assertEquals(250, vm.uiState.value.todayWaterMl)

        // Advance clock past local midnight to Jan 1, 2027
        fakeNowMillis = millisAt(2027, Calendar.JANUARY, 1, 0, 1)
        vm.refreshDate()

        val afterMidnight = vm.uiState.value
        assertEquals("2027-01-01", afterMidnight.todayDateKey)
        assertEquals(0, afterMidnight.todayActiveMinutes)
        assertEquals(0, afterMidnight.todayWaterMl)
        assertFalse(afterMidnight.canUndoWaterToday)
        assertEquals(20, afterMidnight.weeklyActiveMinutes)
        assertEquals(250, afterMidnight.weeklyWaterMl)

        // Selecting Dec 31 in Week tab reveals yesterday's entry and water
        vm.selectWeekDay("2026-12-31")
        val dec31 = vm.uiState.value.selectedDaySummary
        assertEquals("2026-12-31", dec31?.dateKey)
        assertEquals(20, dec31?.activeMinutes)
        assertEquals(250, dec31?.waterMl)
        assertEquals(1, dec31?.activities?.size)
    }

    @Test
    fun corruptedJson_fallsBackGracefullyWithoutCrashing() {
        prefs.edit()
            .putString("activity_entries_json", "{not valid json")
            .putString("water_entries_json", "[{\"bad\":1}]")
            .putInt("daily_goal_minutes", -5)
            .commit()

        val loaded = repository.load()
        assertEquals(30, loaded.dailyGoalMinutes)
        assertTrue(loaded.activityEntries.isEmpty())
        assertTrue(loaded.waterEntries.isEmpty())
    }

    @Test
    fun clearAll_removesAllEntriesAndResetsGoalTo30() {
        val vm = newViewModel()
        vm.updateDailyGoal(45)
        vm.logActivity(ActivityType.OTHER, 25)
        vm.addWater()

        vm.clearAll()

        val state = vm.uiState.value
        assertEquals(30, state.dailyGoalMinutes)
        assertEquals(0, state.todayActiveMinutes)
        assertEquals(0, state.todayWaterMl)
        assertTrue(state.todayEntries.isEmpty())
        assertTrue(state.isWeekEmpty)
    }

    @Test
    fun uiFlow_logWalking12AndBadminton18_deleteWalk_waterTwoTapsUndo_andWeekTab() {
        val vm = newViewModel()
        composeRule.setContent {
            CampusFitTheme {
                CampusFitApp(viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // Initially empty: 0 active, 0 mL, Goal 30
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("0")
        composeRule.onNodeWithTag("daily_goal_text", useUnmergedTree = true).assertTextContains("30", substring = true)
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_water_card")
        composeRule.onNodeWithTag("today_water_total_text").assertTextContains("0 mL")
        composeRule.onNodeWithTag("undo_water_button").assertIsNotEnabled()

        // Open Log activity sheet and test inline validation for invalid input
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("log_activity_cta")
        composeRule.onNodeWithTag("log_activity_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("activity_minutes_input").performTextInput("0")
        composeRule.onNodeWithTag("save_activity_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter whole minutes from 1 to 1440.").assertIsDisplayed()

        // Fix to 12 minutes Walking and save
        composeRule.onNodeWithTag("activity_minutes_input").performTextClearance()
        composeRule.onNodeWithTag("activity_minutes_input").performTextInput("12")
        composeRule.onNodeWithTag("save_activity_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_progress_card")
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("12")

        // Log 18 minutes Badminton
        fakeNowMillis += 60_000L
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("log_activity_cta")
        composeRule.onNodeWithTag("log_activity_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("activity_chip_badminton").performClick()
        composeRule.onNodeWithTag("activity_minutes_input").performTextInput("18")
        composeRule.onNodeWithTag("save_activity_button").performClick()
        composeRule.waitForIdle()

        // Reaches 30 min goal
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_progress_card")
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("30")
        composeRule.onNodeWithTag("today_goal_status_text", useUnmergedTree = true).assertTextContains("Goal reached")

        // Delete the Walking entry -> leaves 18 min
        val walkEntry = vm.uiState.value.todayEntries.first { it.type == ActivityType.WALKING }
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey(walkEntry.id)
        composeRule.onNodeWithTag("delete_entry_${walkEntry.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_progress_card")
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("18")

        // Two water taps -> 500 mL, then Undo -> 250 mL
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_water_card")
        composeRule.onNodeWithTag("add_water_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_water_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_water_total_text").assertTextContains("500 mL")

        composeRule.onNodeWithTag("undo_water_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_water_total_text").assertTextContains("250 mL")

        // Switch to Week tab and verify weekly total + selected day water
        composeRule.onNodeWithTag("nav_tab_week").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weekly_total_minutes_text").assertTextContains("18")
        composeRule.onNodeWithTag("week_scroll_list").performScrollToKey("selected_day_header")
        composeRule.onNodeWithTag("selected_day_water_text").assertTextContains("250 mL")
    }

    @Test
    fun uiFlow_clearAllConfirmation_cancelKeepsData_confirmClears() {
        val vm = newViewModel()
        vm.logActivity(ActivityType.WALKING, 15)
        composeRule.setContent {
            CampusFitTheme {
                CampusFitApp(viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("clear_all_toolbar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cancel_clear_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("15")

        composeRule.onNodeWithTag("clear_all_toolbar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_clear_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("today_active_minutes_value", useUnmergedTree = true).assertTextContains("0")
        composeRule.onNodeWithTag("today_scroll_list").performScrollToKey("today_empty_state")
        composeRule.onNodeWithTag("today_empty_state").assertIsDisplayed()
    }
}
