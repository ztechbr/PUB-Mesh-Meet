package app.meshtalk.data.repo

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import app.meshtalk.data.db.ConversationEntity
import app.meshtalk.data.db.ConversationKind
import app.meshtalk.data.db.MeshTalkDatabase
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.service.MeshController
import app.meshtalk.service.MeshService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** FR-022: delete all data and identity, then start over at onboarding. */
@Singleton
class DataWiper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: MeshTalkDatabase,
    private val identity: IdentityRepository,
    private val mesh: MeshController,
) {
    suspend fun wipeEverything() = withContext(Dispatchers.IO) {
        mesh.stop()
        MeshService.stop(context)
        db.clearAllTables()
        db.conversationDao().insertIgnore(
            ConversationEntity(ConversationEntity.CHANNEL_ID, ConversationKind.CHANNEL, peerId = null, lastMessageAt = null),
        )
        identity.deleteAll()
        NotificationManagerCompat.from(context).cancelAll()
    }

    /** FR-022: delete one private conversation and its messages. */
    suspend fun deleteConversation(conversationId: String) {
        db.conversationDao().deleteDirect(conversationId)
    }
}
