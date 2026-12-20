package com.texfi.w0y.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.texfi.w0y.R
import com.texfi.w0y.data.ListeningStats
import com.texfi.w0y.data.Thumbnails
import com.texfi.w0y.ui.components.CoverImage
import com.texfi.w0y.ui.components.HourlyLine
import com.texfi.w0y.ui.components.ListenChart
import com.texfi.w0y.ui.components.hairStagger
import com.texfi.w0y.ui.icons.HairGlyph
import com.texfi.w0y.ui.icons.HairIcon
import com.texfi.w0y.ui.theme.Contrast
import com.texfi.w0y.ui.theme.GeologicaFamily
import com.texfi.w0y.ui.theme.LocalW0yColors

/**
 * «Итоги» в Hairline New, по мотивам Replay у Apple: большая карточка акцентом с минутами,
 * под ней две маленькие с числами, лидер периода крупно, дальше топы сгруппированными
 * карточками и графики в своих карточках. Ни пиксельных меток, ни сегментных полос.
 */
internal fun LazyListScope.islandStats(stats: ListeningStats, onRecap: () -> Unit, onReset: () -> Unit) {
    item(key = "hero") { StatsHeroCard(stats, Modifier.hairStagger(0)) }
    item(key = "small") {
        val peak = stats.hourly.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }?.index
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(top = 12.dp).hairStagger(1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SmallStat(stats.plays.toString(), stringResource(R.string.stats_plays), Modifier.weight(1f))
            SmallStat(stats.newArtists.toString(), stringResource(R.string.stats_new_artists), Modifier.weight(1f))
            SmallStat(peak?.let { "%02d:00".format(it) } ?: "—", stringResource(R.string.stats_peak_hour), Modifier.weight(1f))
        }
    }
    stats.topArtists.firstOrNull()?.let { top ->
        item(key = "leader") {
            StatsTitle(stringResource(R.string.stats_artists))
            LeaderCard(top.artist, stats.topSongs.firstOrNull { it.first.artist.contains(top.artist) }?.first?.thumbnailUrl ?: stats.topSongs.firstOrNull()?.first?.thumbnailUrl, top.plays)
        }
        if (stats.topArtists.size > 1) {
            item(key = "artists") {
                val lead = stats.topArtists.first().plays.toFloat().coerceAtLeast(1f)
                Group(Modifier.padding(top = 12.dp)) {
                    stats.topArtists.drop(1).forEachIndexed { i, row ->
                        if (i > 0) GroupDivider(52.dp)
                        RankRow(rank = i + 2, title = row.artist, subtitle = null, cover = null, plays = row.plays, share = row.plays / lead)
                    }
                }
            }
        }
    }
    if (stats.topSongs.isNotEmpty()) {
        item(key = "songs") {
            StatsTitle(stringResource(R.string.artist_songs))
            Group {
                stats.topSongs.forEachIndexed { i, (song, plays) ->
                    if (i > 0) GroupDivider(52.dp)
                    RankRow(rank = i + 1, title = song.title, subtitle = song.artist, cover = song.thumbnailUrl, plays = plays, share = null)
                }
            }
        }
    }
    item(key = "charts") {
        StatsTitle(stringResource(R.string.stats_chart_title))
        Group { Box(Modifier.padding(16.dp)) { ListenChart(bars = stats.bars, bucket = stats.bucket) } }
        StatsTitle(stringResource(R.string.stats_hourly_title))
        Group { Box(Modifier.padding(16.dp)) { HourlyLine(stats.hourly) } }
    }
    item(key = "tail") {
        val colors = LocalW0yColors.current
        Spacer(Modifier.height(24.dp))
        Group {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onRecap).padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HairIcon(HairGlyph.STATS, Contrast.ensure(colors.accent, colors.surface), Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(
                    stringResource(R.string.recap_card_label, java.time.LocalDate.now().year).let { t -> if (t == t.uppercase()) t.lowercase().replaceFirstChar { it.uppercaseChar() } else t },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.text,
                    modifier = Modifier.weight(1f),
                )
                HairIcon(HairGlyph.CHEVRON_RIGHT, colors.textMuted, Modifier.size(15.dp))
            }
            GroupDivider(50.dp)
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onReset).padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HairIcon(HairGlyph.TRASH, Color(0xFFFF6B6B), Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.stats_reset).let { t -> if (t == t.uppercase()) t.lowercase().replaceFirstChar { it.uppercaseChar() } else t }, style = MaterialTheme.typography.bodyLarge, color = Color(0xFFFF6B6B))
            }
        }
        Text(
            stringResource(R.string.stats_rule_note) + "\n" + stringResource(R.string.stats_local_note) + if (stats.hasLegacy) "\n" + stringResource(R.string.stats_legacy_note) else "",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp, bottom = 24.dp),
        )
    }
}

private val BigNumber =
    TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 66.sp, letterSpacing = (-2).sp)

/** Главная карточка: минуты огромным числом на плоском акценте. */
@Composable
private fun StatsHeroCard(stats: ListeningStats, modifier: Modifier) {
    val colors = LocalW0yColors.current
    val minutes = if (stats.minutes == 0 && stats.listenedMs > 0) "<1" else "%,d".format(stats.minutes).replace(',', ' ')
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.accent)
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Text(stringResource(R.string.stats_minutes).let { t -> if (t == t.uppercase()) t.lowercase().replaceFirstChar { it.uppercaseChar() } else t }, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.onAccent.copy(alpha = 0.85f))
        Spacer(Modifier.height(6.dp))
        Text(minutes, style = BigNumber, color = colors.onAccent, maxLines = 1)
        val hours = stats.minutes / 60
        if (hours > 0) {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.stats_hours_note, hours), style = MaterialTheme.typography.bodyMedium, color = colors.onAccent.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun SmallStat(value: String, label: String, modifier: Modifier) {
    val colors = LocalW0yColors.current
    Column(
        modifier
            .then(Modifier.fillMaxHeight())
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Text(value, style = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 28.sp), color = colors.text, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label.let { t -> if (t == t.uppercase()) t.lowercase().replaceFirstChar { it.uppercaseChar() } else t }, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Лидер периода: обложка его трека во всю ширину карточки, имя и число поверх снизу. */
@Composable
private fun LeaderCard(artist: String, cover: String?, plays: Int) {
    val colors = LocalW0yColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.text.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(cover, Thumbnails.TILE, Modifier.size(88.dp), circle = true)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("1", style = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp), color = Contrast.ensure(colors.accent, colors.surface))
            Text(artist, style = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp), color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.stats_plays_count, plays), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
    }
}

@Composable
private fun RankRow(rank: Int, title: String, subtitle: String?, cover: String?, plays: Int, share: Float?) {
    val colors = LocalW0yColors.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(rank.toString(), style = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp), color = colors.textMuted, modifier = Modifier.width(24.dp))
        if (cover != null) {
            CoverImage(cover, Thumbnails.ROW, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
        } else {
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (share != null) {
                Spacer(Modifier.height(6.dp))
                // Доля от лидера — плоская тонкая линия.
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.text.copy(alpha = 0.08f))) {
                    Box(Modifier.fillMaxWidth(share.coerceIn(0.03f, 1f)).height(3.dp).background(Contrast.ensure(colors.accent, colors.surface)))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(plays.toString(), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
    }
}

@Composable
private fun StatsTitle(text: String) {
    val t = if (text.any { it.isLetter() } && text == text.uppercase()) text.lowercase().replaceFirstChar { it.uppercaseChar() } else text
    Text(
        t,
        style = TextStyle(fontFamily = GeologicaFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp),
        color = LocalW0yColors.current.text,
        modifier = Modifier.padding(top = 26.dp, bottom = 10.dp),
    )
}

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LocalW0yColors.current.text.copy(alpha = 0.06f))) { content() }
}

@Composable
private fun GroupDivider(start: androidx.compose.ui.unit.Dp) {
    Box(Modifier.padding(start = start).fillMaxWidth().height(1.dp).background(LocalW0yColors.current.text.copy(alpha = 0.07f)))
}
