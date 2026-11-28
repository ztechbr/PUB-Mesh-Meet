package app.meshtalk.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.meshtalk.ui.theme.AvatarPalette
import app.meshtalk.ui.theme.Brand
import app.meshtalk.ui.theme.JakartaSans
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Sizes

fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2)
        else -> "${parts[0].first()}${parts[1].first()}"
    }.uppercase()
}

fun avatarColorFor(seed: String): Color = AvatarPalette[Math.floorMod(seed.hashCode(), AvatarPalette.size)]

/**
 * There are no profile photos in this app (ADR-0019): the avatar shows initials on a tint derived
 * from the peer id, so the same person always gets the same colour.
 */
@Composable
fun ParticipantAvatar(
    name: String,
    seed: String,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.AvatarMedium,
    verified: Boolean = false,
    highlighted: Boolean = false,
) {
    val tint = avatarColorFor(seed)
    Box(modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.7f))), CircleShape)
                .then(if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initialsOf(name),
                color = Brand.Ink,
                style = TextStyle(fontFamily = JakartaSans, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp),
            )
        }
        if (verified) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Verified",
                tint = MeshTalkTheme.colors.success,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.34f).coerceAtLeast(14f).dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

/** Overlapping avatars for a quick "who's here" glance. */
@Composable
fun AvatarStack(people: List<Pair<String, String>>, modifier: Modifier = Modifier, size: Dp = 36.dp, max: Int = 4) {
    Row(modifier) {
        people.take(max).forEachIndexed { i, (name, seed) ->
            ParticipantAvatar(
                name = name,
                seed = seed,
                size = size,
                modifier = Modifier
                    .offset(x = (-10 * i).dp)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}
