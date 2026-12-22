package com.idoz.taskmanager.ui.badges

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.idoz.taskmanager.ui.home.rememberDecorScroll
import com.idoz.taskmanager.R
import com.idoz.taskmanager.core.BadgeCell
import com.idoz.taskmanager.core.BadgeFamily
import com.idoz.taskmanager.core.BadgeYear
import com.idoz.taskmanager.ui.theme.Ink
import com.idoz.taskmanager.ui.theme.palette
import androidx.compose.runtime.ReadOnlyComposable

const val TAG_BADGES_COUNT = "badges_count"
const val TAG_BADGES_HERITAGE = "badges_heritage"
const val TAG_BADGES_PAST = "badges_past"

internal val BadgeMuted: Color
    @Composable @ReadOnlyComposable get() = palette.note
internal val BadgeBorder: Color
    @Composable @ReadOnlyComposable get() = if (palette.dark) palette.chip else Color(0xFFE1E4EA)
internal val BadgeChip: Color
    @Composable @ReadOnlyComposable get() = palette.field
internal val ButtonBorder: Color
    @Composable @ReadOnlyComposable get() = palette.border

/** Tag d'une case de la galerie : « badge_S01_2027 » (année 0 = Héritage). */
fun badgeTag(code: String, year: Int) = "badge_${code}_$year"

/**
 * Galerie des badges (BAD-04, maquette validée) : série de l'année (socle puis surprises),
 * Héritage dès le 1er badge Héritage gagné, années passées. [year] non nul : écran d'une
 * année passée (même présentation, sans Héritage ni années passées).
 */
@Composable
fun BadgesScreen(
    viewModel: BadgesViewModel,
    year: Int?,
    onBack: () -> Unit,
    onOpenYear: (Int) -> Unit,
) {
    val gallery by viewModel.gallery.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberDecorScroll()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.common_back), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.ink)
        }
        Text(stringResource(R.string.badges_title), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink)
        val g = gallery ?: return@Column
        val series = if (year == null) g.current else g.past.firstOrNull { it.year == year } ?: return@Column
        YearHeader(series)
        Section(stringResource(R.string.badges_yearly), series.yearly, dark = false, onOpen = viewModel::openSheet)
        if (series.surprises.isNotEmpty()) {
            Section(stringResource(R.string.badges_surprises), series.surprises, dark = false, onOpen = viewModel::openSheet)
        }
        if (year == null) {
            if (g.showHeritage) Heritage(g.heritage, onOpen = viewModel::openSheet)
            if (g.past.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(stringResource(R.string.badges_past_years))
                    g.past.forEach { past -> PastYear(past) { onOpenYear(past.year) } }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun YearHeader(series: BadgeYear) {
    Row(
        Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text("${series.year}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink)
        Text(
            stringResource(if (series.earnedCount > 1) R.string.badges_count_many else R.string.badges_count_one, series.earnedCount, series.total),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = BadgeMuted,
            modifier = Modifier.testTag(TAG_BADGES_COUNT),
        )
    }
}

@Composable
private fun Label(text: String, color: Color = BadgeMuted) =
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)

@Composable
private fun Section(title: String, cells: List<BadgeCell>, dark: Boolean, onOpen: (BadgeCell) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Label(title)
        Grid(cells, dark, onOpen)
    }
}

@Composable
private fun Heritage(cells: List<BadgeCell>, onOpen: (BadgeCell) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Ink, RoundedCornerShape(16.dp)).testTag(TAG_BADGES_HERITAGE)
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(stringResource(R.string.badges_heritage), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(stringResource(R.string.badges_heritage_since), fontSize = 13.sp, color = Color(0xFFD5D9E3))
        }
        Grid(cells, dark = true, onOpen = onOpen)
    }
}

/** Grille de 4 : badge gagné = visuel + nom (touchable), sinon silhouette grise sans nom. */
@Composable
private fun Grid(cells: List<BadgeCell>, dark: Boolean, onOpen: (BadgeCell) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { cell ->
                    val tap = if (cell.earned) Modifier.clickable { onOpen(cell) } else Modifier
                    Column(
                        Modifier.weight(1f).heightIn(min = 44.dp).then(tap).testTag(badgeTag(cell.def.code, cell.year)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        BadgeArt(
                            cell.def,
                            earned = cell.earned,
                            size = 76.dp,
                            description = if (cell.earned) null else lockedLabel(cell),
                        )
                        if (cell.earned) {
                            Text(
                                cell.def.name,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (dark) Color.White else palette.ink,
                            )
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun lockedLabel(cell: BadgeCell) = when (cell.def.family) {
    BadgeFamily.YEARLY -> stringResource(R.string.badges_locked_yearly)
    BadgeFamily.SURPRISE -> stringResource(R.string.badges_locked_surprise)
    BadgeFamily.HERITAGE -> stringResource(R.string.badges_locked_heritage)
}

@Composable
private fun PastYear(series: BadgeYear, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.card,
        border = BorderStroke(1.dp, BadgeBorder),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(TAG_BADGES_PAST),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val count = stringResource(if (series.earnedCount > 1) R.string.badges_past_many else R.string.badges_past_one, series.earnedCount)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${series.year}") }
                    append(count)
                },
                fontSize = 15.sp,
                color = palette.ink,
            )
            Text("›", fontSize = 15.sp, color = BadgeMuted)
        }
    }
}

@Composable
internal fun Modifier.card() =
    background(palette.card, RoundedCornerShape(16.dp)).border(1.dp, BadgeBorder, RoundedCornerShape(16.dp))
