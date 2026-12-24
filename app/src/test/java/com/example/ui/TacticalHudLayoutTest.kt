package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.model.MissionObjective
import com.example.data.model.ObjectiveCategory
import com.example.engine.GameState
import com.example.ui.components.TacticalHUD
import com.example.ui.theme.NanoMarshalTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TacticalHudLayoutTest {
    @get:Rule val composeRule = createComposeRule()

    private fun render(onGrid: () -> Unit = {}) {
        composeRule.setContent {
            NanoMarshalTheme {
                TacticalHUD(
                    gameState = GameState(objectives = listOf(
                        MissionObjective("target", "Eliminate target", "", ObjectiveCategory.ELIMINATE_BOUNTY)
                    )),
                    onMove = { _, _ -> },
                    onAim = { _, _ -> },
                    onAimRelease = {},
                    onToggleStance = {},
                    onSwapWeapon = {},
                    onReload = {},
                    onThrowGadget = {},
                    onPauseToggle = {},
                    onToggleTacticalOverlay = onGrid,
                    perfLine = "UPS 60 | CPU 4.0 /9ms"
                )
            }
        }
    }

    private fun verifyControls() {
        val tags = listOf("move_joystick", "stance_button", "sonar_scan_button",
            "reload_button", "gadget_button", "aim_joystick", "ammo_card", "pause_button",
            "objective_manager_hud", "tactical_details_button")
        tags.forEach { composeRule.onNodeWithTag(it).assertIsDisplayed() }
        val move = composeRule.onNodeWithTag("move_joystick").fetchSemanticsNode().boundsInRoot
        val stance = composeRule.onNodeWithTag("stance_button").fetchSemanticsNode().boundsInRoot
        val sonar = composeRule.onNodeWithTag("sonar_scan_button").fetchSemanticsNode().boundsInRoot
        val gadget = composeRule.onNodeWithTag("gadget_button").fetchSemanticsNode().boundsInRoot
        val aim = composeRule.onNodeWithTag("aim_joystick").fetchSemanticsNode().boundsInRoot
        val objective = composeRule.onNodeWithTag("objective_manager_hud").fetchSemanticsNode().boundsInRoot
        val ammo = composeRule.onNodeWithTag("ammo_card").fetchSemanticsNode().boundsInRoot
        assertTrue("Move should not overlap actions", move.right <= stance.left + 1f)
        assertTrue("Aim should not overlap actions", sonar.right <= aim.left + 1f && gadget.right <= aim.left + 1f)
        assertTrue("Objective should be above the bottom HUD", objective.bottom <= ammo.top + 1f)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-mdpi")
    fun portraitControlsFit() {
        render()
        verifyControls()
    }

    @Test
    @Config(qualifiers = "w568dp-h320dp-mdpi")
    fun landscapeControlsFitAndGridToggleWorks() {
        var toggled = false
        render { toggled = true }
        verifyControls()
        composeRule.onNodeWithTag("tactical_details_button").performClick()
        composeRule.onNodeWithTag("tactical_grid_toggle").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertTrue(toggled) }
    }
}
