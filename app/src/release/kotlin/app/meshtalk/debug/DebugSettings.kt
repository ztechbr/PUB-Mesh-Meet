package app.meshtalk.debug

import android.content.Context
import android.content.Intent
import app.meshtalk.core.routing.MeshRouter

/** Release builds always use the 24-hour lifetime (FR-012). */
object DebugSettings {
    @Suppress("UNUSED_PARAMETER")
    fun readFrom(context: Context, intent: Intent?) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun lifetimeMs(context: Context): Long = MeshRouter.LIFETIME_MS
}
