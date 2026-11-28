package app.meshtalk.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import app.meshtalk.core.model.PeerId
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.identity.Profile
import app.meshtalk.data.identity.ProfileStore
import app.meshtalk.data.repo.ChatHeader
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.data.repo.ChatRepository
import app.meshtalk.data.repo.MeshNotRunningException
import app.meshtalk.ui.chat.ChatViewModel
import app.meshtalk.ui.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** T029: User Story 1 ViewModels. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTests {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    // ---- Onboarding --------------------------------------------------------------------------

    private class FakeProfileStore : ProfileStore {
        val state = MutableStateFlow(Profile(displayName = null, backgroundRelayEnabled = true, onboardingCompleted = false))
        override val profile: Flow<Profile> = state
        override suspend fun localPeerId() = PeerId("a3f90000000000000000000000000000")
        override suspend fun setDisplayName(name: String) = state.update { it.copy(displayName = name.trim()) }
        override suspend fun setBackgroundRelayEnabled(enabled: Boolean) = state.update { it.copy(backgroundRelayEnabled = enabled) }
        override suspend fun completeOnboarding() = state.update { it.copy(onboardingCompleted = true) }
    }

    @Test
    fun `onboarding validates the display name`() = runTest(dispatcher) {
        val vm = OnboardingViewModel(FakeProfileStore())
        advanceUntilIdle()
        assertEquals("#A3F9", vm.state.value.shortId)
        assertFalse(vm.state.value.isNameValid)

        vm.onNameChange("   ")
        assertFalse(vm.state.value.isNameValid)
        vm.onNameChange("x".repeat(33))
        assertFalse(vm.state.value.isNameValid)
        vm.onNameChange("x".repeat(32))
        assertTrue(vm.state.value.isNameValid)
    }

    @Test
    fun `onboarding saves name, background choice and completion`() = runTest(dispatcher) {
        val store = FakeProfileStore()
        val vm = OnboardingViewModel(store)
        advanceUntilIdle()

        var saved = false
        vm.onNameChange("  Ana ")
        vm.saveName { saved = true }
        advanceUntilIdle()
        assertTrue(saved)
        assertEquals("Ana", store.state.value.displayName)

        assertTrue("background relaying is on by default", vm.state.value.backgroundRelayEnabled)
        vm.onBackgroundRelayChange(false)
        vm.finish {}
        advanceUntilIdle()
        assertFalse(store.state.value.backgroundRelayEnabled)
        assertTrue(store.state.value.onboardingCompleted)
    }

    @Test
    fun `invalid name is never saved`() = runTest(dispatcher) {
        val store = FakeProfileStore()
        val vm = OnboardingViewModel(store)
        advanceUntilIdle()
        vm.onNameChange("")
        vm.saveName { error("must not be called") }
        advanceUntilIdle()
        assertNull(store.state.value.displayName)
    }

    // ---- Chat --------------------------------------------------------------------------------

    private class FakeChatRepository : ChatRepository {
        val sent = mutableListOf<Pair<String, String>>()
        var failWith: Exception? = null
        var active: String? = "unset"
        var readCount = 0
        val messages = MutableStateFlow<List<ChatMessage>>(emptyList())

        override fun messages(conversationId: String) = messages
        override fun header(conversationId: String) = flowOf(ChatHeader("Ben", "#B0B0", false, null))
        override suspend fun send(conversationId: String, text: String) {
            failWith?.let { throw it }
            sent += conversationId to text
            messages.update { it + ChatMessage("id${it.size}", text.trim(), true, MessageStatus.SENDING, 0L) }
        }
        val resent = mutableListOf<String>()
        override suspend fun resend(conversationId: String, messageId: String) { resent += messageId }
        override suspend fun markRead(conversationId: String) { readCount++ }
        override fun setActiveConversation(conversationId: String?) { active = conversationId }
    }

    private fun chatVm(repo: ChatRepository) =
        ChatViewModel(SavedStateHandle(mapOf(ChatViewModel.ARG_CONVERSATION_ID to "dm:b0b0")), repo)

    @Test
    fun `send is blocked for empty or over-long text`() = runTest(dispatcher) {
        val repo = FakeChatRepository()
        val vm = chatVm(repo)

        vm.onTextChange("   ")
        assertFalse(vm.composer.value.canSend)
        vm.send()

        vm.onTextChange("x".repeat(1001))
        assertFalse(vm.composer.value.canSend)
        assertTrue(vm.composer.value.showCounter)
        vm.send()
        advanceUntilIdle()
        assertTrue(repo.sent.isEmpty())

        vm.onTextChange("x".repeat(899))
        assertFalse(vm.composer.value.showCounter)
        vm.onTextChange("x".repeat(900))
        assertTrue(vm.composer.value.showCounter)
        assertTrue(vm.composer.value.canSend)
    }

    @Test
    fun `sending clears the composer and shows the message as Sending`() = runTest(dispatcher) {
        val repo = FakeChatRepository()
        val vm = chatVm(repo)
        assertEquals("dm:b0b0", repo.active)

        vm.messages.test {
            assertEquals(emptyList<ChatMessage>(), awaitItem())
            vm.onTextChange("hello")
            vm.send()
            val updated = awaitItem()
            assertEquals("hello", updated.single().text)
            assertEquals(MessageStatus.SENDING, updated.single().status)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("dm:b0b0" to "hello"), repo.sent)
        assertEquals("", vm.composer.value.text)
        assertTrue(repo.readCount > 0)
    }

    @Test
    fun `resend asks the repository for a new copy`() = runTest(dispatcher) {
        val repo = FakeChatRepository()
        val vm = chatVm(repo)
        vm.resend("old-id")
        advanceUntilIdle()
        assertEquals(listOf("old-id"), repo.resent)
    }

    @Test
    fun `send failure keeps the text and shows an error`() = runTest(dispatcher) {
        val repo = FakeChatRepository().apply { failWith = MeshNotRunningException() }
        val vm = chatVm(repo)
        vm.onTextChange("hello")
        vm.send()
        advanceUntilIdle()
        assertEquals("hello", vm.composer.value.text)
        assertTrue(vm.composer.value.error!!.isNotEmpty())
        assertFalse(vm.composer.value.sending)
    }
}
