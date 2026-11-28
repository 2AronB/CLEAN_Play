package dev.clean.play.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.LiarsDice

// Colours (D-040). The start screen and lobby share one calm palette; each game has its
// own mood on the same layout: card-table green, dice-cup terracotta, bomb-squad steel.
// Every mood has a light and a dark version, and text colours are chosen to stay readable
// on the surface they sit on.

/** One palette, in both themes. */
class Mood(val light: ColorScheme, val dark: ColorScheme) {
    @Composable
    fun colors(): ColorScheme = if (isSystemInDarkTheme()) dark else light

    companion object {
        val Shell = Mood(
            light = tones(
                false, primary = 0xFF46458C, onPrimary = 0xFFFFFFFF, container = 0xFFE2E0FF, onContainer = 0xFF17164D,
                accent = 0xFFA6402B, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDAD2, onAccentContainer = 0xFF3D0700,
                page = 0xFFFBF8F3, raised = 0xFFF1ECE4, high = 0xFFE6DFD4, ink = 0xFF1E1B18, soft = 0xFF5C554D, line = 0xFF8A8178,
            ),
            dark = tones(
                true, primary = 0xFFC4C2FF, onPrimary = 0xFF1C1B5E, container = 0xFF34337A, onContainer = 0xFFE2E0FF,
                accent = 0xFFFFB4A3, onAccent = 0xFF5F1505, accentContainer = 0xFF7D2B19, onAccentContainer = 0xFFFFDAD2,
                page = 0xFF151316, raised = 0xFF211F23, high = 0xFF2D2A30, ink = 0xFFECE6EA, soft = 0xFFC6BEC6, line = 0xFF968E96,
            ),
        )
        val Eights = Mood(
            light = tones(
                false, primary = 0xFF1E6B43, onPrimary = 0xFFFFFFFF, container = 0xFFBDE8CC, onContainer = 0xFF06381F,
                accent = 0xFFB3261E, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDAD5, onAccentContainer = 0xFF410001,
                page = 0xFFF3F7F2, raised = 0xFFE4EDE4, high = 0xFFD5E2D6, ink = 0xFF17201A, soft = 0xFF4A5A4E, line = 0xFF7A8B7E,
            ),
            dark = tones(
                true, primary = 0xFF8ED7A9, onPrimary = 0xFF00391E, container = 0xFF1D5236, onContainer = 0xFFBDE8CC,
                accent = 0xFFFFB4A9, onAccent = 0xFF690003, accentContainer = 0xFF7A2A22, onAccentContainer = 0xFFFFDAD5,
                page = 0xFF0E1712, raised = 0xFF18241C, high = 0xFF223127, ink = 0xFFE1EBE3, soft = 0xFFB5C7B9, line = 0xFF81948A,
            ),
        )
        val Dice = Mood(
            light = tones(
                false, primary = 0xFF9C4318, onPrimary = 0xFFFFFFFF, container = 0xFFFFDBC8, onContainer = 0xFF380F00,
                accent = 0xFF1F6468, onAccent = 0xFFFFFFFF, accentContainer = 0xFFC5ECEE, onAccentContainer = 0xFF002022,
                page = 0xFFFBF4EA, raised = 0xFFF3E6D4, high = 0xFFE9D8C1, ink = 0xFF231A12, soft = 0xFF5F4E3F, line = 0xFF917C68,
            ),
            dark = tones(
                true, primary = 0xFFFFB690, onPrimary = 0xFF552000, container = 0xFF7A3210, onContainer = 0xFFFFDBC8,
                accent = 0xFF8FD3D7, onAccent = 0xFF00363A, accentContainer = 0xFF1F4E52, onAccentContainer = 0xFFC5ECEE,
                page = 0xFF1A130D, raised = 0xFF271D15, high = 0xFF34281E, ink = 0xFFF1E3D6, soft = 0xFFD3BFAD, line = 0xFF9B8877,
            ),
        )
        val Defuse = Mood(
            light = tones(
                false, primary = 0xFF25608F, onPrimary = 0xFFFFFFFF, container = 0xFFCDE5FF, onContainer = 0xFF001D33,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFEFF3F7, raised = 0xFFE0E7EE, high = 0xFFD0DAE4, ink = 0xFF151C23, soft = 0xFF47535F, line = 0xFF76838F,
            ),
            dark = tones(
                true, primary = 0xFF98CBFF, onPrimary = 0xFF003353, container = 0xFF174A73, onContainer = 0xFFCDE5FF,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF0D1319, raised = 0xFF172029, high = 0xFF222D38, ink = 0xFFDFE6EE, soft = 0xFFB4C1CE, line = 0xFF7F8C99,
            ),
        )

        val Impostor = Mood(
            light = tones(
                false, primary = 0xFF7B3F8C, onPrimary = 0xFFFFFFFF, container = 0xFFF6D9FF, onContainer = 0xFF30063E,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFAF5FB, raised = 0xFFF0E6F2, high = 0xFFE4D6E7, ink = 0xFF1F1621, soft = 0xFF5A4A5E, line = 0xFF8B7A8F,
            ),
            dark = tones(
                true, primary = 0xFFE3B5F0, onPrimary = 0xFF48155A, container = 0xFF5E2A6E, onContainer = 0xFFF6D9FF,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF161117, raised = 0xFF221B24, high = 0xFF2E2530, ink = 0xFFEEE3EF, soft = 0xFFCDBDD0, line = 0xFF978A9A,
            ),
        )

        val Vote = Mood(
            light = tones(
                false, primary = 0xFF006A60, onPrimary = 0xFFFFFFFF, container = 0xFF9EF2E4, onContainer = 0xFF00201C,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFF4FBF8, raised = 0xFFE5F0EC, high = 0xFFD6E5E0, ink = 0xFF161D1B, soft = 0xFF3F4946, line = 0xFF6F7976,
            ),
            dark = tones(
                true, primary = 0xFF82D5C8, onPrimary = 0xFF003731, container = 0xFF005047, onContainer = 0xFF9EF2E4,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF0E1513, raised = 0xFF19211F, high = 0xFF232B29, ink = 0xFFDDE4E1, soft = 0xFFBEC9C5, line = 0xFF899390,
            ),
        )

        val Telephone = Mood(
            light = tones(
                false, primary = 0xFF3B5BA9, onPrimary = 0xFFFFFFFF, container = 0xFFDBE1FF, onContainer = 0xFF00174B,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFAF8FF, raised = 0xFFEEEDF7, high = 0xFFE2E1EC, ink = 0xFF1A1B21, soft = 0xFF45464F, line = 0xFF767680,
            ),
            dark = tones(
                true, primary = 0xFFB3C5FF, onPrimary = 0xFF002B75, container = 0xFF224290, onContainer = 0xFFDBE1FF,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF121318, raised = 0xFF1E1F25, high = 0xFF292A30, ink = 0xFFE3E2E9, soft = 0xFFC5C6D0, line = 0xFF8F909A,
            ),
        )

        val Bluff = Mood(
            light = tones(
                false, primary = 0xFF7A5900, onPrimary = 0xFFFFFFFF, container = 0xFFFFDF9E, onContainer = 0xFF261A00,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFFF8F0, raised = 0xFFF4EBDD, high = 0xFFE8DDCB, ink = 0xFF1F1B13, soft = 0xFF4E4639, line = 0xFF807667,
            ),
            dark = tones(
                true, primary = 0xFFF5BF48, onPrimary = 0xFF402D00, container = 0xFF5C4300, onContainer = 0xFFFFDF9E,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF17130B, raised = 0xFF231F16, high = 0xFF2F2A20, ink = 0xFFEBE1D4, soft = 0xFFD1C5B4, line = 0xFF9A8F80,
            ),
        )

        val Bid = Mood(
            light = tones(
                false, primary = 0xFFA4262C, onPrimary = 0xFFFFFFFF, container = 0xFFFFDAD7, onContainer = 0xFF410005,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFFF8F7, raised = 0xFFF7E9E7, high = 0xFFEDD8D5, ink = 0xFF231918, soft = 0xFF534341, line = 0xFF857371,
            ),
            dark = tones(
                true, primary = 0xFFFFB3AE, onPrimary = 0xFF680011, container = 0xFF8C1520, onContainer = 0xFFFFDAD7,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF1A1110, raised = 0xFF271D1C, high = 0xFF342827, ink = 0xFFF1DEDC, soft = 0xFFD8C2BF, line = 0xFFA08C8A,
            ),
        )

        val Charades = Mood(
            light = tones(
                false, primary = 0xFFA2316B, onPrimary = 0xFFFFFFFF, container = 0xFFFFD8E7, onContainer = 0xFF3E0021,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFFF8F9, raised = 0xFFF6E8EC, high = 0xFFEBD8DE, ink = 0xFF22191C, soft = 0xFF574148, line = 0xFF8A7178,
            ),
            dark = tones(
                true, primary = 0xFFFFB0CC, onPrimary = 0xFF620A3B, container = 0xFF831D53, onContainer = 0xFFFFD8E7,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF191113, raised = 0xFF261C1F, high = 0xFF33272A, ink = 0xFFEFDFE2, soft = 0xFFDBBFC6, line = 0xFFA38A90,
            ),
        )

        val Heist = Mood(
            light = tones(
                false, primary = 0xFF4C662B, onPrimary = 0xFFFFFFFF, container = 0xFFCDEDA3, onContainer = 0xFF102000,
                accent = 0xFFB3261E, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDAD6, onAccentContainer = 0xFF410002,
                page = 0xFFF9FAEF, raised = 0xFFEEEFE3, high = 0xFFE2E3D8, ink = 0xFF1A1C16, soft = 0xFF44483D, line = 0xFF75796C,
            ),
            dark = tones(
                true, primary = 0xFFB1D18A, onPrimary = 0xFF1F3701, container = 0xFF354E16, onContainer = 0xFFCDEDA3,
                accent = 0xFFFFB4AB, onAccent = 0xFF690005, accentContainer = 0xFF93000A, onAccentContainer = 0xFFFFDAD6,
                page = 0xFF12140E, raised = 0xFF1E201A, high = 0xFF282B24, ink = 0xFFE2E3D8, soft = 0xFFC5C8BA, line = 0xFF8F9285,
            ),
        )

        val Hearts = Mood(
            light = tones(
                false, primary = 0xFF8F2A44, onPrimary = 0xFFFFFFFF, container = 0xFFFFD9DF, onContainer = 0xFF3F0014,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFFF8F8, raised = 0xFFF5E9EB, high = 0xFFEBD9DC, ink = 0xFF22191B, soft = 0xFF524346, line = 0xFF857376,
            ),
            dark = tones(
                true, primary = 0xFFFFB1C0, onPrimary = 0xFF5E1128, container = 0xFF762039, onContainer = 0xFFFFD9DF,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF1A1112, raised = 0xFF271D1F, high = 0xFF342829, ink = 0xFFF0DEE0, soft = 0xFFD6C1C4, line = 0xFF9F8C8F,
            ),
        )

        val Herd = Mood(
            light = tones(
                false, primary = 0xFF00658E, onPrimary = 0xFFFFFFFF, container = 0xFFC7E7FF, onContainer = 0xFF001E2E,
                accent = 0xFF4C662B, onAccent = 0xFFFFFFFF, accentContainer = 0xFFCDEDA3, onAccentContainer = 0xFF102000,
                page = 0xFFF6FAFE, raised = 0xFFE8EFF5, high = 0xFFDBE3EA, ink = 0xFF171C1F, soft = 0xFF41484D, line = 0xFF71787E,
            ),
            dark = tones(
                true, primary = 0xFF84CFFF, onPrimary = 0xFF00344C, container = 0xFF004C6C, onContainer = 0xFFC7E7FF,
                accent = 0xFFB1D18A, onAccent = 0xFF1F3701, accentContainer = 0xFF354E16, onAccentContainer = 0xFFCDEDA3,
                page = 0xFF0F1417, raised = 0xFF1B2023, high = 0xFF252B2E, ink = 0xFFDFE3E7, soft = 0xFFC1C7CE, line = 0xFF8B9198,
            ),
        )

        val Categories = Mood(
            light = tones(
                false, primary = 0xFF5A6400, onPrimary = 0xFFFFFFFF, container = 0xFFDDEC7A, onContainer = 0xFF1A1E00,
                accent = 0xFF8A5300, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFFBFAEE, raised = 0xFFEFEFE0, high = 0xFFE3E3D4, ink = 0xFF1B1C14, soft = 0xFF46483A, line = 0xFF777868,
            ),
            dark = tones(
                true, primary = 0xFFC1D061, onPrimary = 0xFF2E3300, container = 0xFF434B00, onContainer = 0xFFDDEC7A,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF13140C, raised = 0xFF1F2017, high = 0xFF2A2B21, ink = 0xFFE4E3D5, soft = 0xFFC7C7B5, line = 0xFF919282,
            ),
        )

        val Crew = Mood(
            light = tones(
                false, primary = 0xFF006876, onPrimary = 0xFFFFFFFF, container = 0xFFA2EEFF, onContainer = 0xFF001F25,
                accent = 0xFFA15C00, onAccent = 0xFFFFFFFF, accentContainer = 0xFFFFDDB5, onAccentContainer = 0xFF2C1700,
                page = 0xFFF5FAFB, raised = 0xFFE7F0F2, high = 0xFFD9E4E7, ink = 0xFF161D1F, soft = 0xFF3F484B, line = 0xFF6F797C,
            ),
            dark = tones(
                true, primary = 0xFF82D3E2, onPrimary = 0xFF00363E, container = 0xFF004F59, onContainer = 0xFFA2EEFF,
                accent = 0xFFFFB95C, onAccent = 0xFF4A2800, accentContainer = 0xFF693C00, onAccentContainer = 0xFFFFDDB5,
                page = 0xFF0E1416, raised = 0xFF1A2123, high = 0xFF242B2D, ink = 0xFFDEE3E5, soft = 0xFFBFC8CB, line = 0xFF899295,
            ),
        )

        fun of(gameId: String?): Mood = when (gameId) {
            CrazyEights.id -> Eights
            LiarsDice.id -> Dice
            dev.clean.play.game.Defuse.id -> Defuse
            dev.clean.play.game.Impostor.id -> Impostor
            dev.clean.play.game.Vote.id -> Vote
            dev.clean.play.game.Charades.id -> Charades
            dev.clean.play.game.BidGame.id -> Bid
            dev.clean.play.game.Bluff.id -> Bluff
            dev.clean.play.game.Telephone.id -> Telephone
            dev.clean.play.game.Heist.id -> Heist
            dev.clean.play.game.Herd.id -> Herd
            dev.clean.play.game.Categories.id -> Categories
            dev.clean.play.game.Hearts.id -> Hearts
            dev.clean.play.game.Crew.id -> Crew
            else -> Shell
        }
    }
}

@Composable
fun PlayTheme(mood: Mood, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = mood.colors(), content = content)
}

/** [page] is the screen, [raised] a tile on it, [high] a tile on a tile; [ink]/[soft] are text. */
private fun tones(
    dark: Boolean,
    primary: Long, onPrimary: Long, container: Long, onContainer: Long,
    accent: Long, onAccent: Long, accentContainer: Long, onAccentContainer: Long,
    page: Long, raised: Long, high: Long, ink: Long, soft: Long, line: Long,
): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = Color(primary), onPrimary = Color(onPrimary),
    primaryContainer = Color(container), onPrimaryContainer = Color(onContainer),
    secondary = Color(accent), onSecondary = Color(onAccent),
    secondaryContainer = Color(accentContainer), onSecondaryContainer = Color(onAccentContainer),
    tertiary = Color(accent), onTertiary = Color(onAccent),
    tertiaryContainer = Color(accentContainer), onTertiaryContainer = Color(onAccentContainer),
    background = Color(page), onBackground = Color(ink),
    surface = Color(page), onSurface = Color(ink),
    surfaceVariant = Color(raised), onSurfaceVariant = Color(soft),
    surfaceTint = Color(primary),
    surfaceBright = Color(page), surfaceDim = Color(raised),
    surfaceContainerLowest = Color(page), surfaceContainerLow = Color(raised), surfaceContainer = Color(raised),
    surfaceContainerHigh = Color(high), surfaceContainerHighest = Color(high),
    outline = Color(line), // Button outlines and dividers: softer than [line], but still visible on a tile.
    outlineVariant = Color(line).copy(alpha = 0.55f),
)
