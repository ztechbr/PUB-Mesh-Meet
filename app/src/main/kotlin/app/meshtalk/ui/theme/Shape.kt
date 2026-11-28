package app.meshtalk.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Corner radii from ADR-0019. */
object MeshShapes {
    val ProfileCard = RoundedCornerShape(24.dp)
    val Card = RoundedCornerShape(16.dp)
    val Button = RoundedCornerShape(16.dp)
    val Input = RoundedCornerShape(14.dp)
    val Chip = RoundedCornerShape(24.dp)
    val Pill = RoundedCornerShape(50)
}

val MeshTalkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = MeshShapes.Input,
    medium = MeshShapes.Card,
    large = MeshShapes.ProfileCard,
    extraLarge = RoundedCornerShape(28.dp),
)
