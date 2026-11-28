package app.meshtalk.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.meshtalk.data.db.ConversationEntity
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.chat.ChatScreen
import app.meshtalk.ui.chat.ChatViewModel
import app.meshtalk.ui.home.HomeScreen
import app.meshtalk.ui.nearby.NearbyScreen
import app.meshtalk.ui.onboarding.BackgroundScreen
import app.meshtalk.ui.onboarding.NameScreen
import app.meshtalk.ui.onboarding.PermissionsScreen
import app.meshtalk.ui.contact.ContactScreen
import app.meshtalk.ui.contact.ContactViewModel
import app.meshtalk.ui.settings.SettingsScreen

/** Routes from contracts/ui-screens.md. */
object Routes {
    const val ONBOARDING_NAME = "onboarding/name"
    const val ONBOARDING_PERMISSIONS = "onboarding/permissions"
    const val ONBOARDING_BACKGROUND = "onboarding/background"
    const val HOME = "home"
    const val NEARBY = "nearby"
    const val CHAT = "chat/{${ChatViewModel.ARG_CONVERSATION_ID}}"
    const val CONTACT = "contact/{${ContactViewModel.ARG_PEER_ID}}"
    const val SETTINGS = "settings"

    fun chat(conversationId: String) = "chat/${Uri.encode(conversationId)}"
    fun contact(peerId: String) = "contact/$peerId"
}

@Composable
fun MeshTalkNavHost(
    onboardingCompleted: Boolean,
    issue: SystemIssue?,
    onIssueAction: (SystemIssue) -> Unit,
    onPermissionsAnswered: () -> Unit,
    onOnboardingFinished: () -> Unit,
    pendingConversationId: String?,
    onPendingConversationConsumed: () -> Unit,
    onDataWiped: () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    LaunchedEffect(pendingConversationId, onboardingCompleted) {
        if (pendingConversationId != null && onboardingCompleted) {
            navController.navigate(Routes.chat(pendingConversationId)) { launchSingleTop = true }
            onPendingConversationConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (onboardingCompleted) Routes.HOME else Routes.ONBOARDING_NAME,
    ) {
        composable(Routes.ONBOARDING_NAME) {
            NameScreen(onContinue = { navController.navigate(Routes.ONBOARDING_PERMISSIONS) })
        }
        composable(Routes.ONBOARDING_PERMISSIONS) {
            PermissionsScreen(onDone = {
                onPermissionsAnswered()
                navController.navigate(Routes.ONBOARDING_BACKGROUND)
            })
        }
        composable(Routes.ONBOARDING_BACKGROUND) {
            BackgroundScreen(onDone = {
                onOnboardingFinished()
                navController.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
            })
        }
        composable(Routes.HOME) {
            HomeScreen(
                issue = issue,
                onIssueAction = onIssueAction,
                onOpenConversation = { navController.navigate(Routes.chat(it)) },
                onOpenNearby = { navController.navigate(Routes.NEARBY) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.NEARBY) {
            NearbyScreen(
                issue = issue,
                onIssueAction = onIssueAction,
                onBack = { navController.popBackStack() },
                onOpenPeer = { peer ->
                    navController.navigate(Routes.chat(ConversationEntity.directId(peer.peerId.hex)))
                },
            )
        }
        composable(
            Routes.CHAT,
            arguments = listOf(navArgument(ChatViewModel.ARG_CONVERSATION_ID) { type = NavType.StringType }),
        ) {
            ChatScreen(
                issue = issue,
                onIssueAction = onIssueAction,
                onBack = { navController.popBackStack() },
                onOpenContact = { navController.navigate(Routes.contact(it)) },
            )
        }
        composable(
            Routes.CONTACT,
            arguments = listOf(navArgument(ContactViewModel.ARG_PEER_ID) { type = NavType.StringType }),
        ) {
            ContactScreen(
                onBack = { navController.popBackStack() },
                onDeleted = { navController.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() }, onWiped = onDataWiped)
        }
    }
}
