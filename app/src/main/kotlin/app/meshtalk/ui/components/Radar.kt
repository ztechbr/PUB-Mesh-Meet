package app.meshtalk.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability
import kotlin.math.cos
import kotlin.math.sin

/** Ring for a peer: 0 = inner (direct link), 1 = outer (through other phones), null = not shown. */
fun radarRing(reachability: Reachability): Int? = when (reachability) {
    Reachability.DIRECT -> 0
    Reachability.RELAYED -> 1
    Reachability.UNREACHABLE -> null
}

/** Stable angle from the peer id. It is decoration only and does **not** represent direction. */
fun radarAngleDegrees(peerId: String): Float = Math.floorMod(peerId.hashCode() * 31 + 17, 360).toFloat()

/**
 * Angles for everyone on one ring: ordered by their stable hash angle, then spread evenly so
 * avatars never overlap. The first person keeps their hash angle as the starting point.
 */
fun radarRingAngles(peerIds: List<String>): Map<String, Float> {
    if (peerIds.isEmpty()) return emptyMap()
    val ordered = peerIds.sortedBy { radarAngleDegrees(it) }
    val start = radarAngleDegrees(ordered.first())
    val step = 360f / ordered.size
    return ordered.mapIndexed { i, id -> id to (start + i * step) % 360f }.toMap()
}

fun radarDescription(peers: List<PeerSummary>): String {
    val direct = peers.count { it.reachability == Reachability.DIRECT }
    val relayed = peers.count { it.reachability == Reachability.RELAYED }
    return "Mesh radar: $direct ${if (direct == 1) "person" else "people"} on a direct link, " +
        "$relayed through other phones. Rings show how many phones a message passes through, not distance or direction."
}

/**
 * ADR-0019: radar-style view of the existing reachability data (hopDistance). The only continuous
 * animation in the app; it runs only while this screen is visible and stops when system
 * animations are turned off.
 */
@Composable
fun MeshRadar(
    peers: List<PeerSummary>,
    selfName: String,
    modifier: Modifier = Modifier,
    onPeerClick: (PeerSummary) -> Unit = {},
) {
    val context = LocalContext.current
    val animationsOn = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val sweep by if (animationsOn) {
        rememberInfiniteTransition(label = "radar")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(300f) }
    }
    val primary = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val visible = peers.mapNotNull { p -> radarRing(p.reachability)?.let { p to it } }
    val angles = visible.groupBy({ it.second }, { it.first.peerId.hex }).values.fold(emptyMap<String, Float>()) { acc, ids -> acc + radarRingAngles(ids) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("mesh_radar")
            .semantics { contentDescription = radarDescription(peers) },
        contentAlignment = Alignment.Center,
    ) {
        val diameter = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(primary.copy(alpha = 0.10f), surface.copy(alpha = 0.0f)), center, r), r)
            listOf(0.30f, 0.62f, 0.94f).forEach { f ->
                drawCircle(ringColor, r * f, style = Stroke(width = 1.dp.toPx()))
            }
            rotate(sweep) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, primary.copy(alpha = 0.0f), primary.copy(alpha = 0.16f)), center),
                    startAngle = -60f,
                    sweepAngle = 60f,
                    useCenter = true,
                    topLeft = center.copy(x = center.x - r * 0.94f, y = center.y - r * 0.94f),
                    size = androidx.compose.ui.geometry.Size(r * 1.88f, r * 1.88f),
                )
            }
        }
        ParticipantAvatar(selfName, "self:$selfName", size = 56.dp, highlighted = true)
        visible.forEach { (peer, ring) ->
            val radius = diameter / 2 * (if (ring == 0) 0.46f else 0.78f)
            val angle = Math.toRadians((angles[peer.peerId.hex] ?: radarAngleDegrees(peer.peerId.hex)).toDouble())
            Box(
                Modifier.offset(x = radius * cos(angle).toFloat(), y = radius * sin(angle).toFloat()),
            ) {
                androidx.compose.material3.Surface(
                    onClick = { onPeerClick(peer) },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier.size(48.dp),
                ) {
                    ParticipantAvatar(peer.displayName, peer.peerId.hex, size = 44.dp, verified = peer.verified)
                }
            }
        }
    }
}
