package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.studio.model.KineticFont

// --- Arabic Display & Bold ---
val CairoFamily = FontFamily(Font(R.font.cairo, FontWeight.Normal), Font(R.font.cairo, FontWeight.Bold))
val AlexandriaFamily = FontFamily(Font(R.font.alexandria, FontWeight.Normal), Font(R.font.alexandria, FontWeight.Bold))
val TajawalFamily = FontFamily(Font(R.font.tajawal, FontWeight.Normal), Font(R.font.tajawal, FontWeight.Bold))
val ChangaFamily = FontFamily(Font(R.font.changa, FontWeight.Normal), Font(R.font.changa, FontWeight.Bold))
val LalezarFamily = FontFamily(Font(R.font.lalezar, FontWeight.Normal), Font(R.font.lalezar, FontWeight.Bold))
val ReadexProFamily = FontFamily(Font(R.font.readex_pro, FontWeight.Normal), Font(R.font.readex_pro, FontWeight.Bold))
val IbmPlexSansArabicFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold)
)
val RubikFamily = FontFamily(Font(R.font.rubik, FontWeight.Normal), Font(R.font.rubik, FontWeight.Bold))

// --- Arabic Editorial & Classic ---
val AmiriFamily = FontFamily(Font(R.font.amiri, FontWeight.Normal), Font(R.font.amiri, FontWeight.Bold))
val ReemKufiFamily = FontFamily(Font(R.font.reem_kufi, FontWeight.Normal), Font(R.font.reem_kufi, FontWeight.Bold))
val ArefRuqaaFamily = FontFamily(Font(R.font.aref_ruqaa, FontWeight.Normal), Font(R.font.aref_ruqaa, FontWeight.Bold))
val MarkaziTextFamily = FontFamily(Font(R.font.markazi_text, FontWeight.Normal), Font(R.font.markazi_text, FontWeight.Bold))

// --- English Cinema, Editorial & Bold ---
val MontserratFamily = FontFamily(
    Font(R.font.montserrat, FontWeight.Normal),
    Font(R.font.montserrat, FontWeight.Medium),
    Font(R.font.montserrat, FontWeight.SemiBold),
    Font(R.font.montserrat, FontWeight.Bold),
    Font(R.font.montserrat, FontWeight.ExtraBold)
)
val AntonFamily = FontFamily(Font(R.font.anton, FontWeight.Normal), Font(R.font.anton, FontWeight.Bold))
val BebasNeueFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal), Font(R.font.bebas_neue, FontWeight.Bold))
val OswaldFamily = FontFamily(Font(R.font.oswald, FontWeight.Normal), Font(R.font.oswald, FontWeight.Bold))
val CinzelFamily = FontFamily(Font(R.font.cinzel, FontWeight.Normal), Font(R.font.cinzel, FontWeight.Bold))
val PlayfairDisplayFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Bold)
)
val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Bold)
)
val SyneFamily = FontFamily(Font(R.font.syne, FontWeight.Normal), Font(R.font.syne, FontWeight.Bold))
val InterFamily = FontFamily(Font(R.font.inter, FontWeight.Normal), Font(R.font.inter, FontWeight.Bold))

// --- UI Monospace ---
val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

fun kineticFontFamily(font: KineticFont): FontFamily = when (font) {
    KineticFont.CAIRO -> CairoFamily
    KineticFont.ALEXANDRIA -> AlexandriaFamily
    KineticFont.TAJAWAL -> TajawalFamily
    KineticFont.CHANGA -> ChangaFamily
    KineticFont.LALEZAR -> LalezarFamily
    KineticFont.READEX_PRO -> ReadexProFamily
    KineticFont.IBM_PLEX_SANS_ARABIC -> IbmPlexSansArabicFamily
    KineticFont.RUBIK -> RubikFamily
    KineticFont.AMIRI -> AmiriFamily
    KineticFont.REEM_KUFI -> ReemKufiFamily
    KineticFont.AREF_RUQAA -> ArefRuqaaFamily
    KineticFont.MARKAZI_TEXT -> MarkaziTextFamily
    KineticFont.MONTSERRAT -> MontserratFamily
    KineticFont.ANTON -> AntonFamily
    KineticFont.BEBAS_NEUE -> BebasNeueFamily
    KineticFont.OSWALD -> OswaldFamily
    KineticFont.CINZEL -> CinzelFamily
    KineticFont.PLAYFAIR_DISPLAY -> PlayfairDisplayFamily
    KineticFont.SPACE_GROTESK -> SpaceGroteskFamily
    KineticFont.SYNE -> SyneFamily
    KineticFont.INTER -> InterFamily
}

val StudioTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 13.sp
    )
)
