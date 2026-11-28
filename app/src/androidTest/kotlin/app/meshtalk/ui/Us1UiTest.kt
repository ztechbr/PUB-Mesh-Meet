package app.meshtalk.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.meshtalk.ui.chat.ChatComposer
import app.meshtalk.ui.chat.ComposerState
import app.meshtalk.ui.nearby.NearbyContent
import app.meshtalk.ui.onboarding.NameContent
import app.meshtalk.ui.theme.MeshTalkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T042: User Story 1 UI contract checks (contracts/ui-screens.md). */
@RunWith(AndroidJUnit4::class)
class Us1UiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun continueIsDisabledWhileNameIsInvalid() {
        rule.setContent {
            MeshTalkTheme { NameContent(name = "", shortId = "#A3F9", isValid = false, onNameChange = {}, onContinue = {}) }
        }
        rule.onNodeWithTag("continue").assertIsNotEnabled()
    }

    @Test
    fun continueIsEnabledForValidName() {
        rule.setContent {
            MeshTalkTheme { NameContent(name = "Ana", shortId = "#A3F9", isValid = true, onNameChange = {}, onContinue = {}) }
        }
        rule.onNodeWithTag("continue").assertIsEnabled()
        rule.onNodeWithText("Others will see you as Ana #A3F9").assertIsDisplayed()
    }

    @Test
    fun nearbyShowsSearchingStateWhenEmpty() {
        rule.setContent { MeshTalkTheme { NearbyContent(peers = emptyList(), onOpenPeer = {}) } }
        rule.onNodeWithText("Searching for people nearby…").assertIsDisplayed()
    }

    @Test
    fun composerShowsCounterAndBlocksOverLongMessages() {
        rule.setContent {
            MeshTalkTheme { ChatComposer(state = ComposerState(text = "x".repeat(1001)), onTextChange = {}, onSend = {}) }
        }
        rule.onNodeWithTag("char_counter").assertIsDisplayed()
        rule.onNodeWithText("1001 / 1000").assertIsDisplayed()
        rule.onNodeWithTag("send").assertIsNotEnabled()
    }

    @Test
    fun connectionStatusIsTextNotJustColour() {
        rule.setContent {
            MeshTalkTheme { app.meshtalk.ui.components.ConnectionStatus(app.meshtalk.ui.components.ConnectionKind.SEARCHING, "Searching for phones…") }
        }
        rule.onNodeWithText("Searching for phones…").assertIsDisplayed()
    }

    @Test
    fun nearbyRadarIsDescribedForScreenReaders() {
        rule.setContent { MeshTalkTheme { NearbyContent(peers = emptyList(), onOpenPeer = {}) } }
        rule.onNodeWithTag("mesh_radar").assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("not distance or direction", substring = true)).assertExists()
    }

    @Test
    fun composerHidesCounterForShortMessages() {
        rule.setContent {
            MeshTalkTheme { ChatComposer(state = ComposerState(text = "hello"), onTextChange = {}, onSend = {}) }
        }
        rule.onNodeWithTag("char_counter").assertDoesNotExist()
        rule.onNodeWithTag("send").assertIsEnabled()
    }
}
