package app.meshtalk.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.meshtalk.core.model.PeerId
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability
import app.meshtalk.ui.chat.ChatComposer
import app.meshtalk.ui.chat.ComposerState
import app.meshtalk.ui.chat.NameCollisionBanner
import app.meshtalk.ui.components.MessageBubble
import app.meshtalk.ui.components.PeerRow
import app.meshtalk.ui.nearby.NearbyContent
import app.meshtalk.ui.theme.MeshTalkTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Renders the components that need other people (radar with peers, private chat bubbles) with
 * **sample data in test code only**, to produce screenshots for UI_REFACTOR_REPORT.md. An emulator
 * can't run Nearby Connections, so these views can't be reached in the running app there.
 *
 * Skipped unless run with `-Pandroid.testInstrumentationRunnerArguments.captureScreens=true`.
 */
@RunWith(AndroidJUnit4::class)
class UiPreviewCaptureTest {
    @get:Rule
    val rule = createComposeRule()

    private val enabled = InstrumentationRegistry.getArguments().getString("captureScreens") == "true"

    private fun peer(c: Char, name: String, r: Reachability, verified: Boolean = false, collision: Boolean = false) =
        PeerSummary(PeerId(c.toString().repeat(32)), name, "#${c.uppercaseChar()}${c.uppercaseChar()}${c.uppercaseChar()}${c.uppercaseChar()}", r, verified, collision)

    private val samplePeers = listOf(
        peer('a', "Bea", Reachability.DIRECT, verified = true),
        peer('b', "Carlos", Reachability.DIRECT),
        peer('c', "Dani", Reachability.RELAYED),
        peer('d', "Eli", Reachability.RELAYED),
        peer('e', "Bea", Reachability.RELAYED, collision = true),
    )

    private fun save(name: String) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("ui-previews")!!
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun nearbyWithPeers() {
        assumeTrue(enabled)
        rule.setContent { MeshTalkTheme(darkTheme = true) { Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { NearbyContent(samplePeers, {}, selfName = "Ana") } } }
        rule.waitForIdle()
        save("03b-nearby-with-peers")
    }

    @Test
    fun privateChat() {
        assumeTrue(enabled)
        val now = System.currentTimeMillis()
        val messages = listOf(
            ChatMessage("1", "Hey! Are you at the table by the stage?", false, MessageStatus.RECEIVED, now - 600_000),
            ChatMessage("2", "Yes, the one with the green lamp 🙂", true, MessageStatus.DELIVERED, now - 540_000),
            ChatMessage("3", "Coming over after this song", false, MessageStatus.RECEIVED, now - 300_000),
            ChatMessage("4", "Grab me a lemonade on the way?", true, MessageStatus.SENDING, now - 60_000),
            ChatMessage("5", "Did you get this one?", true, MessageStatus.NOT_DELIVERED, now - 30_000),
        )
        rule.setContent {
            MeshTalkTheme(darkTheme = true) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    NameCollisionBanner("Bea")
                    Column(Modifier.weight(1f)) { messages.forEach { MessageBubble(it, onResend = {}) } }
                    ChatComposer(ComposerState(text = "On my way"), {}, {})
                }
            }
        }
        rule.waitForIdle()
        save("05-chat-private-components")
    }

    @Test
    fun peerCardsLight() {
        assumeTrue(enabled)
        rule.setContent { MeshTalkTheme(darkTheme = false) { Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { samplePeers.forEach { PeerRow(it, {}) } } } }
        rule.waitForIdle()
        save("03c-peer-cards-light")
    }
}
