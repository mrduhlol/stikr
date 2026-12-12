package com.stikr.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.stikr.app.ui.theme.StikrTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xxhdpi")
class CollectionInteractionTest : ScreenRenderHarness() {
    @Test fun slideThresholdIsDeliberate() {
        assertFalse(slideConfirmed(94f,100f))
        assertTrue(slideConfirmed(95f,100f))
        assertFalse(slideConfirmed(0f,0f))
    }

    @Test fun sliderIgnoresTapAndReturnsAfterShortOrCancelledDrag() {
        var confirmed=0
        compose.setContent { StikrTheme { Column { SlideExport(onConfirm={confirmed++},modifier=Modifier.fillMaxWidth()) } } }
        val slide=compose.onNodeWithContentDescription("Slide to add to WhatsApp")
        slide.performClickWithoutSemantics()
        assertEquals(0,confirmed)
        slide.performTouchInput { swipe(Offset(20f,centerY),Offset(width*.45f,centerY)) }
        assertEquals(0,confirmed)
        slide.performTouchInput { down(Offset(20f,centerY)); moveTo(Offset(width*.6f,centerY)); cancel() }
        assertEquals(0,confirmed)
        slide.performTouchInput { swipe(Offset(10f, centerY), Offset(width - 10f, centerY)) }
        assertEquals(1,confirmed)
    }

    @Test fun liquidFillCanBeCapturedDuringDragAndClearsOnCancel() {
        var confirmed = 0
        compose.setContent { StikrTheme { SlideExport(onConfirm = { confirmed++ }) } }
        val slide = compose.onNodeWithContentDescription("Slide to add to WhatsApp")
        slide.performTouchInput {
            down(Offset(12f, centerY))
            moveTo(Offset(width * .58f, centerY), delayMillis = 180)
        }
        settle()
        capture("slider-liquid-mid-drag")
        assertEquals(0, confirmed)
        slide.performTouchInput { cancel() }
        settle()
        capture("slider-liquid-cancelled")
        assertEquals(0, confirmed)
        slide.performTouchInput { swipe(Offset(12f, centerY), Offset(width * .45f, centerY)) }
        assertEquals(0, confirmed)
    }

    @Test fun sliderConfirmsTowardEndInRtl() {
        var confirmed = 0
        compose.setContent {
            StikrTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SlideExport(onConfirm = { confirmed++ })
                }
            }
        }
        val slide = compose.onNodeWithContentDescription("Slide to add to WhatsApp")
        slide.performTouchInput { swipe(Offset(10f, centerY), Offset(width - 10f, centerY)) }
        assertEquals(0, confirmed)
        slide.performTouchInput { swipe(Offset(width - 10f, centerY), Offset(10f, centerY)) }
        assertEquals(1, confirmed)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun keyboardFocusCanConfirmExport() {
        var confirmed = 0
        val focus = FocusRequester()
        compose.setContent {
            StikrTheme { SlideExport(onConfirm = { confirmed++ }, modifier = Modifier.focusRequester(focus)) }
        }
        compose.runOnIdle { focus.requestFocus() }
        compose.onNodeWithContentDescription("Slide to add to WhatsApp").assertIsFocused()
            .performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, confirmed)
    }

    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    @Test fun homeCreationMenuFitsAtLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.65f)) {
                StikrTheme { HomeScreen(emptyList(), {}, {}, {}, { _, _, _, _ -> }, {}) }
            }
        }
        compose.onNode(hasText("Create") and hasClickAction()).performClick()
        val pack = compose.onNode(hasText("Create a sticker pack") and hasClickAction()).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val single = compose.onNode(hasText("Create a sticker") and hasClickAction()).assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(pack.bottom <= single.top)
        assertEquals(pack.left, single.left, 0.1f)
        assertEquals(pack.right, single.right, 0.1f)
        assertTrue(pack.height > 0f)
        captureDialog("collection-home-compact-large-text")
    }

    @Test fun accessibilityConfirmationAndBusyStateAreExplicit() {
        var confirmed=0
        val busy=androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { StikrTheme { SlideExport(busy=busy.value,onConfirm={confirmed++}) } }
        val actions=compose.onNodeWithContentDescription("Slide to add to WhatsApp").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals("Confirm add to WhatsApp",actions.single().label)
        compose.runOnIdle { actions.single().action() }
        assertEquals(1,confirmed)
        compose.runOnIdle { busy.value=true }
        compose.onNodeWithContentDescription("Preparing pack for WhatsApp").assertIsNotEnabled()
    }

    @Test fun singlesExcludeStartersAndOpenCenteredExportAfterLongPress() {
        val pack=packFixture(count=3).copy(isSingles=true,starterStickers=listOf("s1.webp","s2.webp"))
        compose.setContent { StikrTheme { HomeScreen(listOf(pack),{},{},{},{_,_,_,_->},{}) } }
        settle()
        val create=compose.onNodeWithText("Create").fetchSemanticsNode().boundsInRoot
        val singlesTab = compose.onNode(hasText("Singles") and hasClickAction())
        val library = singlesTab.fetchSemanticsNode().boundsInRoot
        assertTrue(create.bottom<library.top)
        compose.onNodeWithContentDescription("Single sticker").assertDoesNotExist()
        singlesTab.performClick()
        compose.onNodeWithText("1 saved").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Single sticker").assertCountEquals(1)
        compose.onNodeWithContentDescription("Single sticker").performTouchInput { longClick() }
        compose.onNodeWithText("Add to WhatsApp").performClick()
        compose.onNodeWithText("Take your singles along.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Slide to add to WhatsApp").assertIsEnabled()
        captureDialog("single-centered-export")
    }

    @Test fun singleDeleteRequiresConfirmation() {
        var deleted=""
        val pack=packFixture(count=1).copy(isSingles=true)
        compose.setContent { StikrTheme { HomeScreen(listOf(pack),{},{},{},{_,_,_,_->},{},onDeleteSingle={id,file->deleted="$id/$file"}) } }
        settle()
        compose.onNode(hasText("Singles") and hasClickAction()).performClick()
        compose.onNodeWithContentDescription("Single sticker").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals("",deleted)
        compose.onNodeWithText("Keep sticker").performClick()
        assertEquals("",deleted)
        compose.onNodeWithContentDescription("Single sticker").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals("pack-1/s1.webp",deleted)
    }

    private fun SemanticsNodeInteraction.performClickWithoutSemantics() = performTouchInput { click() }

    @Test fun homePackQuickActionsPinAndShareTheSelectedPack() {
        val pack = packFixture("ghosts", "Night ghosts", 5)
        val pinnedId = androidx.compose.runtime.mutableStateOf<String?>(null)
        var sharedId: String? = null
        compose.setContent {
            StikrTheme {
                HomeScreen(
                    packs = listOf(pack),
                    onOpenPack = {},
                    onCreatePack = {},
                    onMakeSticker = {},
                    onStartBatch = { _, _, _, _ -> },
                    onShowTour = {},
                    pinnedPackId = pinnedId.value,
                    onPinPack = { pinnedId.value = it },
                    onSharePack = { sharedId = it },
                )
            }
        }
        compose.onNodeWithContentDescription("Actions for Night ghosts").performClick()
        compose.onNodeWithText("Pin pack").performClick()
        compose.onNodeWithText("Pinned").assertIsDisplayed()
        compose.onNodeWithContentDescription("Actions for Night ghosts").performClick()
        compose.onNodeWithText("Share pack").performClick()
        assertEquals(pack.id, sharedId)
    }

    @Test fun approvedHomeSeparatesSinglesAndOpensTheirImportModalOnLongPress() {
        val singles = packFixture("singles", "Stikr", 3).copy(isSingles = true, serialNumber = 1, displayId = "48217903")
        val packs = listOf(packFixture("ghosts", "Night ghosts", 12).copy(serialNumber = 2, displayId = "48217904"), packFixture("friends", "Tiny friends", 8).copy(serialNumber = 3, displayId = "48217905"))
        var imported = false
        compose.setContent {
            StikrTheme { HomeScreen(packs = listOf(singles) + packs, onOpenPack = {}, onCreatePack = {}, onMakeSticker = {}, onStartBatch = { _, _, _, _ -> }, onShowTour = {}, onExportSingles = { imported = true }) }
        }
        settle()
        capture("collection-home-approved")
        compose.onNode(hasText("Singles") and hasClickAction()).performClick()
        compose.onAllNodesWithContentDescription("Single sticker").onFirst().performTouchInput { longClick() }
        compose.onNodeWithText("Add to WhatsApp").performClick()
        compose.onNodeWithText("Take your singles along.").assertIsDisplayed()
        assertFalse(imported)
        captureDialog("collection-single-import")
    }

}
