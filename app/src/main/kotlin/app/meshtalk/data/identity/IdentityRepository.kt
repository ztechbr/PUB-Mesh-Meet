package app.meshtalk.data.identity

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.meshtalk.core.crypto.IdentityKeys
import app.meshtalk.core.model.DisplayName
import app.meshtalk.core.model.PeerId
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** data-model.md LocalIdentity, minus the keys (which never leave [IdentityRepository]). */
data class Profile(
    val displayName: String?,
    val backgroundRelayEnabled: Boolean,
    val onboardingCompleted: Boolean,
)

interface ProfileStore {
    val profile: Flow<Profile>
    suspend fun localPeerId(): PeerId
    suspend fun setDisplayName(name: String)
    suspend fun setBackgroundRelayEnabled(enabled: Boolean)
    suspend fun completeOnboarding()
}

private val Context.profileDataStore by preferencesDataStore(name = "meshtalk_profile")

/**
 * FR-003 to FR-005: the identity is created on first launch and kept until the user deletes all
 * data. Private keys are encrypted with an Android Keystore-backed Tink AEAD (research.md R4).
 */
@Singleton
class IdentityRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProfileStore {
    private val store = context.profileDataStore
    private val mutex = Mutex()

    @Volatile
    private var cached: IdentityKeys? = null

    @Volatile
    private var aeadCache: Aead? = null

    private fun aead(): Aead = aeadCache ?: synchronized(this) {
        aeadCache ?: run {
            AeadConfig.register()
            AndroidKeysetManager.Builder()
                .withSharedPref(context, KEYSET_NAME, KEYSET_PREFS)
                .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
                .withMasterKeyUri(MASTER_KEY_URI)
                .build()
                .keysetHandle
                .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
        }.also { aeadCache = it }
    }

    override val profile: Flow<Profile> = store.data.map { prefs ->
        Profile(
            displayName = prefs[DISPLAY_NAME],
            backgroundRelayEnabled = prefs[BACKGROUND_RELAY] ?: true, // FR-024 (clarified): on by default
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: false,
        )
    }

    suspend fun keys(): IdentityKeys = cached ?: mutex.withLock {
        cached ?: loadOrCreate().also { cached = it }
    }

    override suspend fun localPeerId(): PeerId = keys().peerId

    override suspend fun setDisplayName(name: String) {
        val valid = requireNotNull(DisplayName.validate(name)) { "Name must be 1–${DisplayName.MAX_LENGTH} characters" }
        store.edit { it[DISPLAY_NAME] = valid }
    }

    override suspend fun setBackgroundRelayEnabled(enabled: Boolean) {
        store.edit { it[BACKGROUND_RELAY] = enabled }
    }

    override suspend fun completeOnboarding() {
        store.edit { it[ONBOARDING_COMPLETED] = true }
    }

    /**
     * FR-022: deletes the identity and profile. The device gets a brand-new identity on the next
     * launch. Conversations are wiped separately by DataWiper.
     */
    suspend fun deleteAll() = mutex.withLock {
        withContext(Dispatchers.IO) {
            store.edit { it.clear() }
            context.getSharedPreferences(KEYSET_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
            runCatching {
                java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MASTER_KEY_ALIAS)
            }
            cached = null
            aeadCache = null
        }
    }

    private suspend fun loadOrCreate(): IdentityKeys = withContext(Dispatchers.IO) {
        val stored = store.data.first()[IDENTITY_KEYS]
        if (stored != null) {
            IdentityKeys.fromBytes(aead().decrypt(Base64.decode(stored, Base64.NO_WRAP), ASSOCIATED_DATA))
        } else {
            IdentityKeys.generate().also { keys ->
                val sealed = aead().encrypt(keys.toBytes(), ASSOCIATED_DATA)
                store.edit { it[IDENTITY_KEYS] = Base64.encodeToString(sealed, Base64.NO_WRAP) }
            }
        }
    }

    private companion object {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val BACKGROUND_RELAY = booleanPreferencesKey("background_relay_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val IDENTITY_KEYS = stringPreferencesKey("identity_keys")

        const val KEYSET_NAME = "meshtalk_master_keyset"
        const val KEYSET_PREFS = "meshtalk_keys"
        const val MASTER_KEY_ALIAS = "meshtalk_master_key"
        const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        val ASSOCIATED_DATA = "meshtalk-identity-v1".toByteArray()
    }
}
