package app.meshtalk.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PeerEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        RelayItemEntity::class,
        SeenPacketEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MeshTalkDatabase : RoomDatabase() {
    abstract fun peerDao(): PeerDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun relayItemDao(): RelayItemDao
    abstract fun seenPacketDao(): SeenPacketDao

    companion object {
        fun build(context: Context): MeshTalkDatabase =
            Room.databaseBuilder(context, MeshTalkDatabase::class.java, "meshtalk.db")
                .addCallback(SeedChannel)
                .build()

        /** Exactly one shared Nearby channel always exists (FR-017, clarified). */
        private object SeedChannel : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "INSERT OR IGNORE INTO conversation (id, kind, peerId, lastMessageAt, unreadCount) " +
                        "VALUES ('${ConversationEntity.CHANNEL_ID}', 'CHANNEL', NULL, NULL, 0)",
                )
            }
        }
    }
}
