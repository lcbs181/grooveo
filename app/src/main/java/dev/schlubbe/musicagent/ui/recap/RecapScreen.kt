package dev.schlubbe.musicagent.ui.recap

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import dev.schlubbe.musicagent.R
import dev.schlubbe.musicagent.data.recommend.DayPart
import dev.schlubbe.musicagent.ui.icons.phosphorIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.random.Random

// "Von der Nacht bis zum Sonnenaufgang": every story page is a little lighter
// than the one before, the last one is the sunrise over the sea.
private val Night = Color(0xFF08121F)
private val DeepSea = Color(0xFF0C2340)
private val Ocean = Color(0xFF1665C8)
private val Sky = Color(0xFF8CC3F4)
private val Rose = Color(0xFFF28AA0)
private val Peach = Color(0xFFF7B58A)
private val Sun = Color(0xFFFFC56B)
private val Foam = Color(0xFFF4F8FC)

private val Anton = FontFamily(Font(R.font.anton_regular))
private val Display = TextStyle(fontFamily = Anton, letterSpacing = 0.sp, lineHeight = 0.92.em)

private const val PAGE_MS = 8_000
private val GERMAN = Locale.GERMANY

@Composable
fun RecapScreen(
    onClose: () -> Unit,
    onPlaying: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    viewModel: RecapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize().background(Night)) {
        when {
            state.loading -> Unit
            !state.hasEnough -> NotYet(state.year, onClose)
            else -> Story(state, viewModel, onClose, onPlaying, onOpenPlaylist)
        }
    }
}

private enum class Page { INTRO, MINUTES, ARTISTS, TRACKS, MOMENTS, OUTRO }

@Composable
private fun Story(
    state: RecapUiState,
    viewModel: RecapViewModel,
    onClose: () -> Unit,
    onPlaying: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    val pages = remember(state) {
        Page.entries.filter {
            when (it) {
                Page.ARTISTS -> state.topArtists.isNotEmpty()
                Page.MOMENTS -> state.topMonth != null
                else -> true
            }
        }
    }
    var index by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }

    var shown by remember { mutableIntStateOf(-1) }
    // Each page runs for PAGE_MS, holding still while paused; the last one stays.
    LaunchedEffect(index, paused) {
        if (shown != index) {
            progress.snapTo(0f)
            shown = index
        }
        if (paused) return@LaunchedEffect
        val left = ((1f - progress.value) * PAGE_MS).toInt()
        progress.animateTo(1f, tween(left, easing = LinearEasing))
        if (index < pages.lastIndex) index++
    }
    fun go(to: Int) {
        if (to < 0 || to > pages.lastIndex) {
            if (to > pages.lastIndex) onClose()
            return
        }
        index = to
        paused = false
    }

    val page = pages[index]
    Box(
        Modifier
            .fillMaxSize()
            .background(backgroundFor(page))
            .pointerInput(pages.size) {
                // A tap on the left third goes back, anywhere else forward; holding pauses.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // null: still held after 220 ms; false: a button took the tap
                    val up = withTimeoutOrNull(220) { waitForUpOrCancellation() != null }
                    if (up == true) {
                        go(if (down.position.x < size.width / 3f) index - 1 else index + 1)
                    } else if (up == null) {
                        paused = true
                        waitForUpOrCancellation()
                        paused = false
                    }
                }
            },
    ) {
        Grain()
        when (page) {
            Page.INTRO -> IntroPage(state.year)
            Page.MINUTES -> MinutesPage(state)
            Page.ARTISTS -> ArtistsPage(state)
            Page.TRACKS -> TracksPage(state) { viewModel.play(it); onPlaying() }
            Page.MOMENTS -> MomentsPage(state)
            Page.OUTRO -> OutroPage(state, viewModel::savePlaylist, onOpenPlaylist)
        }
        Header(pages.size, index, progress.value, onClose)
    }
}

private fun backgroundFor(page: Page): Brush = when (page) {
    Page.INTRO -> Brush.verticalGradient(listOf(Night, Night))
    Page.MINUTES -> Brush.verticalGradient(listOf(Night, DeepSea))
    Page.ARTISTS -> Brush.verticalGradient(listOf(Night, Color(0xFF14213F)))
    Page.TRACKS -> Brush.verticalGradient(listOf(DeepSea, Night))
    Page.MOMENTS -> Brush.verticalGradient(listOf(DeepSea, Color(0xFF173A66)))
    Page.OUTRO -> Brush.verticalGradient(listOf(Color(0xFF173A66), Color(0xFF6E5A8C), Rose, Peach))
}

@Composable
private fun Header(count: Int, index: Int, progress: Float, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(count) { i ->
                val fill = when {
                    i < index -> 1f
                    i == index -> progress
                    else -> 0f
                }
                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Foam.copy(alpha = 0.3f))) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxHeight().background(Foam))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("DAWN MUSIC", color = Foam, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
            Icon(
                phosphorIcon("x"),
                contentDescription = "Schließen",
                tint = Foam,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClose).padding(8.dp),
            )
        }
    }
}

/** Film grain over every page, like a printed poster. */
@Composable
private fun BoxScope.Grain() {
    val noise = remember { noiseTile() }
    Box(
        Modifier.matchParentSize().drawWithCache {
            val brush = ShaderBrush(ImageShader(noise, TileMode.Repeated, TileMode.Repeated))
            onDrawBehind { drawRect(brush, alpha = 0.09f) }
        },
    )
}

private fun noiseTile(): ImageBitmap {
    val size = 128
    val rnd = Random(2026)
    val px = IntArray(size * size) {
        val v = rnd.nextInt(256)
        val a = rnd.nextInt(90)
        (a shl 24) or (v shl 16) or (v shl 8) or v
    }
    return android.graphics.Bitmap.createBitmap(px, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** 0 → 1 over [ms] after [delayMs], started when the page appears. */
@Composable
private fun appear(delayMs: Int = 0, ms: Int = 600): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        a.animateTo(1f, tween(ms, easing = FastOutSlowInEasing))
    }
    return a.value
}

private fun Modifier.rise(t: Float, dy: Float = 40f) = graphicsLayer {
    alpha = t
    translationY = (1f - t) * dy * density
}

// ---------------------------------------------------------------- pages

/** Three sunrise bands grow in from the edges, the year appears in the gap, and
 * the cassette drops in. */
@Composable
private fun IntroPage(year: Int) {
    val bands = appear(0, 900)
    val title = appear(700, 700)
    val tape = appear(1500, 900)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.075f
            val x0 = size.width / 2 - w * 1.5f
            val gapTop = size.height * 0.36f
            val gapBottom = size.height * 0.64f
            listOf(Ocean, Rose, Sun).forEachIndexed { i, c ->
                val x = x0 + i * w
                drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(x, 0f), size = androidx.compose.ui.geometry.Size(w, gapTop * bands))
                val h = (size.height - gapBottom) * bands
                drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(x, size.height - h), size = androidx.compose.ui.geometry.Size(w, h))
            }
        }
        Row(Modifier.graphicsLayer { alpha = title; scaleX = 0.9f + 0.1f * title; scaleY = 0.9f + 0.1f * title }, verticalAlignment = Alignment.CenterVertically) {
            SideLabel("DEIN JAHR")
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 10.dp)) {
                Text("$year", style = Display, fontSize = 112.sp, color = Foam)
                Text("AM MEER", style = Display, fontSize = 64.sp, color = Foam)
            }
            SideLabel("IST DA")
        }
        Image(
            painterResource(R.drawable.dawn_recap_cassette),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 90.dp)
                .fillMaxWidth(0.85f)
                .graphicsLayer {
                    alpha = tape
                    translationY = -(1f - tape) * 260f * density
                    rotationZ = -8f + 8f * (1f - tape)
                },
        )
    }
}

@Composable
private fun SideLabel(text: String) {
    Box(Modifier.width(26.dp).height(150.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = Foam,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.requiredWidth(150.dp).rotate(-90f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MinutesPage(state: RecapUiState) {
    val a = appear(100)
    val count = appear(400, 1800)
    val b = appear(1900)
    val minutes = (state.totalMinutes * count).toLong()
    val days = state.totalMinutes / (60 * 24)
    val hours = state.totalMinutes / 60
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.dawn_recap_hourglass),
            contentDescription = null,
            modifier = Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.navigationBars).padding(end = 24.dp, bottom = 8.dp).height(250.dp).graphicsLayer { alpha = b; rotationZ = 8f },
        )
        Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 150.dp)) {
            Text("DU HAST", style = Display, fontSize = 40.sp, color = Sky, modifier = Modifier.rise(a))
            Text(NumberFormat.getIntegerInstance(GERMAN).format(minutes), style = Display, fontSize = 96.sp, color = Foam, maxLines = 1)
            Text("MINUTEN", style = Display, fontSize = 64.sp, color = Rose, modifier = Modifier.rise(a))
            Text("Musik gehört.", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Foam, modifier = Modifier.rise(a).padding(top = 8.dp))
            Spacer(Modifier.height(28.dp))
            val sub = when {
                days == 1L -> "Das ist mehr als ein ganzer Tag am Stück."
                days > 1 -> "Das sind mehr als $days ganze Tage am Stück."
                hours == 1L -> "Das ist über eine Stunde voller Musik."
                hours > 1 -> "Das sind über $hours Stunden voller Musik."
                else -> "Jede Minute zählt."
            }
            Text(sub, fontSize = 18.sp, color = Foam.copy(alpha = 0.9f), modifier = Modifier.rise(b))
            Text(
                "${state.trackCount} Songs von ${state.artistCount} ${if (state.artistCount == 1) "Künstler" else "Künstlern"}",
                fontSize = 18.sp,
                color = Peach,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.rise(b).padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PageTitle(top: String, main: String, color: Color) {
    val t = appear(0, 500)
    Column(Modifier.rise(t, 20f)) {
        Text(top, style = Display, fontSize = 40.sp, color = color)
        BasicText(
            main,
            style = Display.copy(color = color),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 32.sp, maxFontSize = 78.sp),
        )
    }
}

@Composable
private fun ArtistsPage(state: RecapUiState) {
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 120.dp)) {
        PageTitle("DEINE TOP", "KÜNSTLER ${state.year}", Rose)
        Spacer(Modifier.height(36.dp))
        state.topArtists.forEachIndexed { i, artist ->
            val t = appear(500 + i * 450)
            RankRow(i + 1, artist.imageUrl, artist.name, "${artist.plays}× gehört", Rose, Modifier.rise(t))
        }
    }
}

@Composable
private fun TracksPage(state: RecapUiState, onPlay: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 120.dp)) {
        PageTitle("DEINE TOP", "SONGS ${state.year}", Sun)
        Spacer(Modifier.height(36.dp))
        state.topTracks.forEachIndexed { i, track ->
            val t = appear(500 + i * 450)
            RankRow(
                i + 1,
                track.thumbnailUrl,
                track.title,
                listOfNotNull(track.artist, state.topTrackPlays.getOrNull(i)?.let { "${it}×" }).joinToString(" · "),
                Sun,
                Modifier.rise(t),
            )
        }
        Spacer(Modifier.height(18.dp))
        Pill("Jetzt anhören", filled = true, light = Sun, modifier = Modifier.rise(appear(2900))) { onPlay(0) }
    }
}

@Composable
private fun RankRow(rank: Int, imageUrl: String?, title: String, subtitle: String, color: Color, modifier: Modifier = Modifier) {
    val big = rank == 1
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("#$rank", style = Display, fontSize = if (big) 44.sp else 36.sp, color = color, modifier = Modifier.width(66.dp))
        val side = if (big) 72.dp else 60.dp
        Box(Modifier.size(side).border(2.dp, color, RoundedCornerShape(6.dp)).padding(2.dp).clip(RoundedCornerShape(4.dp)).background(DeepSea)) {
            if (imageUrl != null) {
                AsyncImage(imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            Text(title, color = color, fontWeight = FontWeight.ExtraBold, fontSize = if (big) 22.sp else 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 1.1.em)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = Foam.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MomentsPage(state: RecapUiState) {
    val month = state.topMonth?.let { java.time.Month.of(it).getDisplayName(JavaTextStyle.FULL_STANDALONE, GERMAN).uppercase(GERMAN) }
    val part = when (state.topDayPart) {
        DayPart.MORNING -> "am Morgen" to "Ein echter Frühaufsteher – wie die Sonne über dem Meer."
        DayPart.DAY -> "tagsüber" to "Musik begleitet dich durch den ganzen Tag."
        DayPart.EVENING -> "am Abend" to "Wenn die Sonne untergeht, drehst du auf."
        DayPart.NIGHT -> "in der Nacht" to "Wenn alle schlafen, hörst du weiter."
        null -> null
    }
    val a = appear(100)
    val b = appear(1200)
    val c = appear(2300)
    val disc = appear(600, 1400)
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.dawn_recap_vinyl),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 40.dp)
                .fillMaxWidth(0.95f)
                .graphicsLayer { alpha = disc; translationX = (1f - disc) * 200f * density },
        )
        Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 140.dp)) {
            Text("DEIN MONAT", style = Display, fontSize = 40.sp, color = Sky, modifier = Modifier.rise(a))
            if (month != null) Text(month, style = Display, fontSize = 84.sp, color = Foam, maxLines = 1, modifier = Modifier.rise(a))
            if (part != null) {
                Spacer(Modifier.height(26.dp))
                Text("Am liebsten hörst du", fontSize = 18.sp, color = Foam.copy(alpha = 0.85f), modifier = Modifier.rise(b))
                Text(part.first.uppercase(GERMAN), style = Display, fontSize = 52.sp, color = Peach, modifier = Modifier.rise(b))
                Text(part.second, fontSize = 17.sp, color = Foam, modifier = Modifier.rise(b).padding(top = 4.dp))
            }
            state.busiestDay?.let { (day, plays) ->
                Spacer(Modifier.height(22.dp))
                Text(
                    "Am ${day.format(DateTimeFormatter.ofPattern("d. MMMM", GERMAN))} liefen $plays Songs – dein Rekordtag.",
                    fontSize = 17.sp,
                    color = Rose,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.rise(c),
                )
            }
        }
    }
}

@Composable
private fun OutroPage(state: RecapUiState, onSave: () -> Unit, onOpenPlaylist: (String) -> Unit) {
    val context = LocalContext.current
    val a = appear(100)
    val b = appear(900)
    val radio = appear(400, 1100)
    val next = state.year + 1
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(R.drawable.dawn_recap_boombox),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .fillMaxWidth(0.88f)
                .aspectRatio(1.25f)
                .graphicsLayer { alpha = radio; translationY = (1f - radio) * 120f * density },
            contentScale = ContentScale.Fit,
        )
        Column(
            Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("DEIN $next", style = Display, fontSize = 44.sp, color = Foam, modifier = Modifier.rise(a))
            Text("BEGINNT", style = Display, fontSize = 84.sp, color = Foam, modifier = Modifier.rise(a))
            Text("JETZT", style = Display, fontSize = 60.sp, color = Night, modifier = Modifier.rise(a))
            Text(
                "Danke, dass du dieses Jahr mit Dawn Music gehört hast.",
                fontSize = 17.sp,
                color = Night,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp).rise(b),
            )
            Spacer(Modifier.height(22.dp))
            val saved = state.savedPlaylistId
            Row(Modifier.rise(b), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(
                if (saved == null) "Als Playlist speichern" else "Playlist öffnen",
                filled = true,
            ) { if (saved == null) onSave() else onOpenPlaylist(saved) }
            Icon(
                phosphorIcon("share-network"),
                contentDescription = "Teilen",
                tint = Night,
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(25.dp)).border(2.dp, Night, RoundedCornerShape(25.dp)).clickable {
                val text = buildString {
                    append("Mein Jahr ${state.year} mit Dawn Music: ")
                    append(NumberFormat.getIntegerInstance(GERMAN).format(state.totalMinutes)).append(" Minuten Musik.")
                    state.topArtists.firstOrNull()?.let { append("\nMein Top-Künstler: ").append(it.name) }
                    state.topTracks.firstOrNull()?.let { append("\nMein Top-Song: ").append(it.title) }
                }
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.startActivity(Intent.createChooser(send, "Rückblick teilen"))
            }.padding(12.dp),
            )
            }
        }
    }
}

@Composable
private fun Pill(text: String, filled: Boolean, modifier: Modifier = Modifier, light: Color = Foam, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .then(if (filled) Modifier.background(light) else Modifier.border(2.dp, Night, RoundedCornerShape(50)))
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp),
    ) {
        Text(text, color = Night, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
    }
}

@Composable
private fun NotYet(year: Int, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Night, DeepSea)))) {
        Grain()
        Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.dawn_recap_cassette), contentDescription = null, modifier = Modifier.fillMaxWidth(0.7f))
            Text("DEIN $year", style = Display, fontSize = 56.sp, color = Foam, modifier = Modifier.padding(top = 16.dp))
            Text(
                "Hör noch ein paar Songs – dann gibt es hier deinen Jahresrückblick.",
                fontSize = 18.sp,
                color = Foam,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(24.dp))
            Pill("Okay", filled = true, onClick = onClose)
        }
    }
}

/** Home's entry point from 1 December to 15 January, Dawn Music only. */
@Composable
fun RecapBanner(onClick: () -> Unit, modifier: Modifier = Modifier, viewModel: RecapViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    if (state.loading || !state.hasEnough) return
    Box(
        modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Night, DeepSea, Color(0xFF173A66))))
            .clickable(onClick = onClick),
    ) {
        Grain()
        Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 120.dp)) {
            listOf(Ocean, Rose, Sun).forEach { Box(Modifier.width(14.dp).fillMaxHeight().background(it)) }
        }
        Image(
            painterResource(R.drawable.dawn_recap_cassette),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterEnd).size(150.dp).offset(x = 22.dp).rotate(-6f),
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp)) {
            Text("DEIN ${state.year}", style = Display, fontSize = 40.sp, color = Foam)
            Text("AM MEER", style = Display, fontSize = 26.sp, color = Peach)
            Text("Dein Jahresrückblick ist da", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Foam.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
        }
    }
}
