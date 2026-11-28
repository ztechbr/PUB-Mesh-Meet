package app.meshtalk.di

import android.content.Context
import app.meshtalk.core.routing.Clock
import app.meshtalk.core.transport.Transport
import app.meshtalk.data.db.ConversationDao
import app.meshtalk.data.db.MeshTalkDatabase
import app.meshtalk.data.db.MessageDao
import app.meshtalk.data.db.PeerDao
import app.meshtalk.data.db.RelayItemDao
import app.meshtalk.data.db.SeenPacketDao
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.data.identity.ProfileStore
import app.meshtalk.data.repo.ChatRepository
import app.meshtalk.data.repo.MessageRepository
import app.meshtalk.transport.nearby.NearbyTransport
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MeshTalkDatabase = MeshTalkDatabase.build(context)

    @Provides fun peerDao(db: MeshTalkDatabase): PeerDao = db.peerDao()
    @Provides fun conversationDao(db: MeshTalkDatabase): ConversationDao = db.conversationDao()
    @Provides fun messageDao(db: MeshTalkDatabase): MessageDao = db.messageDao()
    @Provides fun relayItemDao(db: MeshTalkDatabase): RelayItemDao = db.relayItemDao()
    @Provides fun seenPacketDao(db: MeshTalkDatabase): SeenPacketDao = db.seenPacketDao()

    @Provides fun clock(): Clock = Clock.System
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun transport(impl: NearbyTransport): Transport
    @Binds abstract fun profileStore(impl: IdentityRepository): ProfileStore
    @Binds abstract fun chatRepository(impl: MessageRepository): ChatRepository
}
