package app.meshtalk.debug

import android.content.Context
import android.content.Intent
import app.meshtalk.core.routing.MeshRouter

/**
 * T053 / quickstart V7 (debug builds only): shorten the message lifetime to test expiry.
 *   adb shell am start -n app.meshtalk/.MainActivity --el lifetimeOverrideMs 120000
 * Pass 0 to go back to 24 hours.
 */
object DebugSettings {
    private const val PREFS = "meshtalk_debug"
    private const val KEY = "lifetime_override_ms"
    const val EXTRA = "lifetimeOverrideMs"

    fun readFrom(context: Context, intent: Intent?) {
        if (intent?.hasExtra(EXTRA) != true) return
        val value = intent.getLongExtra(EXTRA, 0L).coerceIn(0L, MeshRouter.LIFETIME_MS)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY, value).apply()
    }

    fun lifetimeMs(context: Context): Long {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, 0L)
        return if (value > 0) value else MeshRouter.LIFETIME_MS
    }
}
