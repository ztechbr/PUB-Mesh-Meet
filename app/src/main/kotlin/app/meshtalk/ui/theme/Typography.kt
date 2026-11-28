@file:OptIn(ExperimentalTextApi::class)

package app.meshtalk.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.meshtalk.R

/*
 * ADR-0019: fonts are bundled in res/font (SIL OFL 1.1, see third_party/fonts) so typography works
 * offline. Both are variable fonts; each weight selects the matching `wght` axis value. Missing
 * glyphs fall back to the system font (Roboto).
 */
private fun variable(res: Int, weight: FontWeight) =
    Font(res, weight, FontStyle.Normal, variationSettings = FontVariation.Settings(weight, FontStyle.Normal))

val JakartaSans = FontFamily(
    variable(R.font.plus_jakarta_sans, FontWeight.Medium),
    variable(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    variable(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val Inter = FontFamily(
    variable(R.font.inter, FontWeight.Normal),
    variable(R.font.inter, FontWeight.Medium),
    variable(R.font.inter, FontWeight.SemiBold),
    variable(R.font.inter, FontWeight.Bold),
)

private fun style(family: FontFamily, size: Int, weight: FontWeight, lineHeight: Int, letterSpacing: Double = 0.0) =
    TextStyle(fontFamily = family, fontSize = size.sp, fontWeight = weight, lineHeight = lineHeight.sp, letterSpacing = letterSpacing.sp)

/** Type scale from the UI instruction, mapped onto Material 3 roles. All sizes in sp, so font scaling is respected. */
val MeshTalkTypography = Typography(
    displaySmall = style(JakartaSans, 32, FontWeight.Bold, 40, -0.5),      // hero title
    headlineMedium = style(JakartaSans, 26, FontWeight.Bold, 32, -0.25),   // screen title
    headlineSmall = style(JakartaSans, 24, FontWeight.SemiBold, 30),       // profile name
    titleLarge = style(JakartaSans, 20, FontWeight.SemiBold, 26),          // section heading
    titleMedium = style(JakartaSans, 18, FontWeight.SemiBold, 24),         // card title
    titleSmall = style(Inter, 16, FontWeight.SemiBold, 22),
    bodyLarge = style(Inter, 16, FontWeight.Normal, 24),                   // body text, messages
    bodyMedium = style(Inter, 14, FontWeight.Normal, 20),                  // supporting text
    bodySmall = style(Inter, 13, FontWeight.Normal, 18),
    labelLarge = style(Inter, 15, FontWeight.SemiBold, 20),                // button label
    labelMedium = style(Inter, 12, FontWeight.Medium, 16, 0.2),            // metadata
    labelSmall = style(Inter, 12, FontWeight.Medium, 16, 0.2),
)
