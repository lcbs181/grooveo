package dev.schlubbe.musicagent.ui.player

import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import dev.schlubbe.musicagent.ui.components.rememberArtworkColor
import dev.schlubbe.musicagent.BuildConfig
import dev.schlubbe.musicagent.playback.isPcLive
import dev.schlubbe.musicagent.playback.hasNext
import dev.schlubbe.musicagent.playback.hasPrevious
import dev.schlubbe.musicagent.playback.playBlocked
import dev.schlubbe.musicagent.playback.upNextIndices
import dev.schlubbe.musicagent.ui.components.ANALYZE_LABEL
import dev.schlubbe.musicagent.ui.components.LocalTrackAnalyzer

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import dev.schlubbe.musicagent.data.local.entity.DownloadState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.Player
import coil.compose.AsyncImage
import dev.schlubbe.musicagent.data.remote.dto.TrackResultDto
import dev.schlubbe.musicagent.playback.eq.EqProfile
import dev.schlubbe.musicagent.ui.components.CanopyButtonVariant
import dev.schlubbe.musicagent.ui.components.CanopyChip
import dev.schlubbe.musicagent.ui.components.CanopyIconButton
import dev.schlubbe.musicagent.ui.components.CanopySectionHeader
import dev.schlubbe.musicagent.ui.components.CanopyToggle
import dev.schlubbe.musicagent.ui.components.Confetti
import dev.schlubbe.musicagent.ui.components.TrackThumbnail
import dev.schlubbe.musicagent.ui.components.rememberBreathingScale
import dev.schlubbe.musicagent.ui.components.rememberGlowAlpha
import dev.schlubbe.musicagent.ui.components.rememberHeartPopScale
import dev.schlubbe.musicagent.ui.icons.phosphorIcon
import dev.schlubbe.musicagent.ui.playlist.AddToPlaylistDialog
import dev.schlubbe.musicagent.ui.theme.Canopy
import dev.schlubbe.musicagent.ui.theme.CanopyShapes
import dev.schlubbe.musicagent.ui.util.rememberPremiumHaptics
import dev.schlubbe.musicagent.ui.util.rememberResponsiveDimens
import dev.schlubbe.musicagent.ui.util.shareText
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private fun formatMs(ms: Long): String {
    val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun eqLabel(profile: EqProfile): String = if (profile.enabled) profile.name else "Aus"

/** The Player's artwork is a fixed 232dp square per the handoff (GrooveoApp.dc.html
 * line 293), not a fraction-of-screen-width like the previous Nocturne layout --
 * the glow/scrim/visualizer stack underneath is all sized off this one constant. */
private val PlayerArtSize = 232.dp

/** The 5 decorative visualizer variants (`_ds_bundle.js`'s `VIZ` table) shown under
 * the artwork's bottom scrim. This switch is local-only UI state: PlayerViewModel /
 * SettingsRepository only persist the *seekbar* shape ("Wiedergabestil": waveform vs.
 * bars -- see [Waveform]/[Bars] below), so there is no backing field to wire this
 * purely-decorative choice to, and nothing is lost by not persisting it across
 * process death. */
private data class VizOption(val id: String, val icon: String, val label: String)
private val VizOptions = listOf(
    VizOption("circle", "vinyl-record", "Visualizer: Kreis"),
    VizOption("bars", "chart-bar", "Visualizer: Balken"),
    // The particle orb is the default variant (see PlayerController._vizVariant),
    // so it sits in the middle of the row rather than off to one side.
    VizOption("particles", "sphere", "Visualizer: Partikel"),
    // Design's icon here is "ph-circle-half", which isn't in PhosphorIcon.kt's map
    // (its fallback would silently render a warning-circle glyph) -- "circles-three"
    // is the closest mapped stand-in for a circular/orb concept.
    VizOption("orb", "circles-three", "Visualizer: Kugel"),
    VizOption("pulse", "broadcast", "Visualizer: Puls"),
    // Off: nothing drawn, no spectrum analysis - the cheapest Player screen.
    VizOption("none", "prohibit", "Visualizer aus"),
)

@Composable
fun PlayerScreen(
    onNavigateBack: () -> Unit,
    onArtistSelected: (source: String, sourceId: String) -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val currentDownload by viewModel.currentDownload.collectAsState()
    val isLiked by viewModel.isLiked.collectAsState()
    val artistNavState by viewModel.artistNavState.collectAsState()
    val sleepTimerEndAtMs by viewModel.sleepTimerEndAtMs.collectAsState()
    val eqProfile by viewModel.eqProfile.collectAsState()
    val eqUserPresets by viewModel.eqUserPresets.collectAsState()
    val playerStyle by viewModel.playerStyle.collectAsState()
    val addToPlaylistState by viewModel.addToPlaylistState.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val premiumHaptics = rememberPremiumHaptics()
    val context = LocalContext.current
    val dimens = rememberResponsiveDimens()
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var positionMs by remember { mutableLongStateOf(0L) }
    var polledDurationMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    // Where the user dropped the slider, held until the player reports a position
    // near it - see seekSettled.
    var pendingSeekMs by remember { mutableStateOf<Long?>(null) }
    var pendingSeekAt by remember { mutableLongStateOf(0L) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var sleepTimerRemainingMs by remember { mutableLongStateOf(0L) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showEqMenu by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }
    val vizVariant by viewModel.vizVariant.collectAsState()
    // Not destructured with `by` - a bare State<FloatArray> handle updating ~10-15x/
    // second would otherwise recompose this entire screen at that rate. Passed down
    // as-is so only the Visualizer's own Canvas/graphicsLayer draw phases read
    // `.value`, which redraws without recomposing (see Visualizer.kt's kdoc).
    val visualizerFrame = viewModel.visualizerFrame
    val analyzer = LocalTrackAnalyzer.current
    val confetti = LocalAudioConfetti.current
    var likeTrigger by remember { mutableIntStateOf(0) }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            isActive = sleepTimerEndAtMs != null,
            onDismiss = { showSleepTimerDialog = false },
            onSelect = { minutes ->
                viewModel.startSleepTimer(minutes)
                showSleepTimerDialog = false
            },
            onCancel = {
                viewModel.cancelSleepTimer()
                showSleepTimerDialog = false
            },
        )
    }

    LaunchedEffect(artistNavState.artistNavTarget) {
        artistNavState.artistNavTarget?.let { (source, sourceId) ->
            onArtistSelected(source, sourceId)
            viewModel.onArtistNavigated()
        }
    }
    LaunchedEffect(artistNavState.artistLookupError) {
        artistNavState.artistLookupError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.onArtistLookupErrorShown()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            // While isUnavailable, the MediaController's real position/duration belong
            // to whatever real track (if any) is actually loaded underneath - not the
            // DRM-blocked slot on screen - so show 0 instead of a stale/unrelated value.
            if (!isSeeking) {
                val polled = if (playbackState.isUnavailable) 0L else viewModel.currentPositionMs()
                val target = pendingSeekMs
                if (target == null || seekSettled(polled, target, System.currentTimeMillis() - pendingSeekAt)) {
                    pendingSeekMs = null
                    positionMs = polled
                }
            }
            polledDurationMs = if (playbackState.isUnavailable) 0L else viewModel.currentDurationMs()
            val endAt = viewModel.sleepTimerEndAtMs.value
            sleepTimerRemainingMs = if (endAt != null) (endAt - System.currentTimeMillis()).coerceAtLeast(0L) else 0L
            delay(500)
        }
    }

    // Prefer the search result's own duration metadata: HLS-sourced streams (e.g.
    // SoundCloud) are proxied as an unbounded transcoded pipe, so ExoPlayer's own
    // duration never resolves for them.
    // the stream's own length when known: search metadata can differ (e.g. a YouTube fallback)
    val durationMs = polledDurationMs.takeIf { it > 0 } ?: playbackState.durationMs
    val progress = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    // In play order: the logical queue after the current track, or - with shuffle on -
    // the player's own shuffle order, the one Next, the notification and the crossfade
    // follow (see QueueNavigation).
    val upNextIndices = playbackState.upNextIndices
    val upNext = upNextIndices.map { playbackState.queue[it] }
    // Endless queue: reaching the end of "Als Nächstes" loads the next batch at once.
    val atListEnd by remember { androidx.compose.runtime.derivedStateOf { scrollState.maxValue > 0 && scrollState.value >= scrollState.maxValue - 200 } }
    LaunchedEffect(atListEnd, upNext.size) {
        if (atListEnd && upNext.size <= MAX_RENDERED_UPCOMING) viewModel.loadMoreUpNext()
    }
    // Repeat-all wraps around the queue's ends, so the buttons stay enabled there -
    // the same rule PlayerController.skipToNext/skipToPrevious apply.
    val hasPrevious = playbackState.hasPrevious
    val hasNext = playbackState.hasNext
    val sourceLabel = if (BuildConfig.DAWN) null else when ((playbackState.currentTrackId ?: playbackState.loadingTrackId)?.substringBefore(":")) {
        "soundcloud" -> "SoundCloud"
        "ytmusic" -> "YouTube Music"
        else -> null
    }

    // Dawn Music: the backdrop takes the cover's colour like Spotify's player,
    // lightened towards white (towards the navy background at night) so the text on it stays readable.
    val artworkColor = if (BuildConfig.DAWN) rememberArtworkColor(playbackState.artworkUrl) else null
    val topTint by animateColorAsState(
        artworkColor?.let { if (Canopy.isDark) lerp(it, Canopy.bg, 0.45f) else lerp(it, Color.White, 0.45f) } ?: Canopy.accent200,
        animationSpec = tween(600),
        label = "playerTint",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            // GrooveoApp.dc.html line 282: linear-gradient(180deg, accent-200 0%, bg 55%).
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(0f to topTint, 0.6f to Canopy.bg, 1f to Canopy.bg),
                ),
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CanopyIconButton(
                icon = phosphorIcon("caret-down"),
                onClick = onNavigateBack,
                contentDescription = "Schließen",
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Läuft aus".uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = Canopy.neutral600,
                )
                // Design's second line is the *queue's* source (e.g. a chart or playlist
                // name, "Charts · SoundCloud") - PlaybackUiState has no such concept, only
                // the now-playing track's own source, so that real value is shown instead
                // of inventing a queue title.
                Text(
                    sourceLabel ?: "Wiedergabe",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            // the PC's live mix is no track of its own: like, download, playlist & co. do not apply
            if (playbackState.isPcLive) {
                CanopyIconButton(
                    icon = phosphorIcon("x"),
                    onClick = viewModel::stopListeningToPc,
                    contentDescription = "Nicht mehr am Handy hören",
                )
            } else Box {
                CanopyIconButton(
                    icon = phosphorIcon("dots-three-vertical"),
                    onClick = { showMoreMenu = true },
                    contentDescription = "Mehr",
                )
                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Zu Playlist hinzufügen") },
                        leadingIcon = { Icon(phosphorIcon("plus-circle"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { showMoreMenu = false; viewModel.onAddToPlaylistClicked() },
                        enabled = playbackState.currentTrackId != null,
                    )
                    viewModel.currentTrack()?.let { dev.schlubbe.musicagent.ui.playlist.RemoveFromPlaylistMenuItem(it, onDismissMenu = { showMoreMenu = false }) }
                    if (playbackState.hasLocalDownload) {
                        DropdownMenuItem(
                            text = { Text(ANALYZE_LABEL) },
                            leadingIcon = { Icon(phosphorIcon("waveform"), contentDescription = null, tint = Canopy.accent) },
                            onClick = {
                                showMoreMenu = false
                                playbackState.currentTrackId?.let { analyzer.analyzeIds(listOf(it)) }
                            },
                        )
                    }
                    if (!playbackState.hasLocalDownload) {
                        DropdownMenuItem(
                            text = { Text("Herunterladen") },
                            leadingIcon = { Icon(phosphorIcon("download-simple"), contentDescription = null, tint = Canopy.accent) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.onDownloadClicked()?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                            },
                            enabled = playbackState.currentTrackId != null,
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Zum Künstler") },
                        leadingIcon = { Icon(phosphorIcon("user-circle"), contentDescription = null, tint = Canopy.accent) },
                        onClick = {
                            showMoreMenu = false
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            viewModel.onArtistClicked()
                        },
                        enabled = !playbackState.artist.isNullOrBlank(),
                    )
                    DropdownMenuItem(
                        text = { Text(if (isLiked) "Nicht mehr gefällt mir" else "Gefällt mir") },
                        leadingIcon = { Icon(phosphorIcon("heart", filled = isLiked), contentDescription = null, tint = if (isLiked) Canopy.like else Canopy.accent) },
                        onClick = {
                            showMoreMenu = false
                            haptic.performHapticFeedback(if (isLiked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                            viewModel.toggleLike()
                        },
                    )
                    if (viewModel.pcPaired) {
                        DropdownMenuItem(
                            text = { Text("Am PC weiterspielen") },
                            leadingIcon = { Icon(phosphorIcon("desktop-tower"), contentDescription = null, tint = Canopy.accent) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.continueOnPc { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                            },
                            enabled = playbackState.queue.isNotEmpty(),
                        )
                        DropdownMenuItem(
                            text = { Text("PC-Mix hier hören") },
                            leadingIcon = { Icon(phosphorIcon("headphones"), contentDescription = null, tint = Canopy.accent) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.listenToPc { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Künstler seltener empfehlen") },
                        leadingIcon = { Icon(phosphorIcon("thumbs-down"), contentDescription = null, tint = Canopy.accent) },
                        onClick = {
                            showMoreMenu = false
                            viewModel.dislikeCurrentArtist()?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                        },
                        enabled = !playbackState.artist.isNullOrBlank() && !playbackState.isPcLive,
                    )
                    DropdownMenuItem(
                        text = { Text("Teilen") },
                        leadingIcon = { Icon(phosphorIcon("share-network"), contentDescription = null, tint = Canopy.accent) },
                        onClick = {
                            showMoreMenu = false
                            viewModel.currentTrackWebpageUrl()?.let { context.shareText(it) }
                        },
                        enabled = playbackState.currentTrackId != null,
                    )
                }
            }
        }

        // Everything below the top bar scrolls as one column in the design (`gv-scroll`
        // wraps art through the chip row) - the top bar itself is kept pinned outside the
        // scroll here, which is the more standard player pattern and matches how this
        // screen already behaved before this pass.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = dimens.playerContentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.padding(top = 10.dp), contentAlignment = Alignment.Center) {
                // Both States are read only inside a draw-phase block below (never
                // in this composable's own body), so an animation tick redraws the
                // artwork/glow without recomposing this whole Column - see
                // CanopyMotion.rememberBreathingScale's kdoc for why that matters.
                val breatheScale = rememberBreathingScale(playbackState.isPlaying)
                val glowAlpha = rememberGlowAlpha(playbackState.isPlaying)
                // Canopy.accent is a @Composable property (CompositionLocal-backed) -
                // must be read here, in a real composable context, not inside
                // drawBehind's plain DrawScope lambda below.
                val accentColor = Canopy.accent
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(PlayerArtSize)
                        .graphicsLayer { scaleX = breatheScale.value; scaleY = breatheScale.value },
                ) {
                    // The glow's `inset:-18px` in CSS -> a child 36dp larger than the art,
                    // centered; Box doesn't clip its children by default, so the overflow
                    // paints outside the 232dp footprint without disturbing layout.
                    // No Modifier.blur here: its RenderEffect re-blurred this layer on
                    // every glow animation frame, the single most expensive thing on
                    // the Player screen in a Perfetto trace. A radial gradient fading to
                    // transparent is already soft-edged; the extra outer stop stands in
                    // for the blur's spread.
                    Box(
                        modifier = Modifier
                            .size(PlayerArtSize + 36.dp)
                            .drawBehind {
                                drawRoundRect(
                                    brush = Brush.radialGradient(
                                        0f to accentColor.copy(alpha = glowAlpha.value),
                                        0.7f to accentColor.copy(alpha = glowAlpha.value * 0.35f),
                                        1f to Color.Transparent,
                                    ),
                                    cornerRadius = CornerRadius(34.dp.toPx(), 34.dp.toPx()),
                                )
                            },
                    )
                    AlbumArt(
                        url = playbackState.artworkUrl,
                        modifier = Modifier
                            .size(PlayerArtSize)
                            // Swipe left/right (or a trackpad's two-finger horizontal
                            // scroll, which Compose also surfaces as a horizontal drag)
                            // to skip - matches the design's cover-art gesture rather
                            // than a full ViewPager2-style pager, since this is a single
                            // in-place swap, not a continuously scrollable strip.
                            .pointerInput(hasNext, hasPrevious) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccumulatedPx = 0f },
                                    onDragEnd = {
                                        val thresholdPx = 40.dp.toPx()
                                        if (dragAccumulatedPx <= -thresholdPx && hasNext) {
                                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            viewModel.skipToNext()
                                        } else if (dragAccumulatedPx >= thresholdPx && hasPrevious) {
                                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            viewModel.skipToPrevious()
                                        }
                                        dragAccumulatedPx = 0f
                                    },
                                ) { _, dragAmount -> dragAccumulatedPx += dragAmount }
                            },
                    )
                    // Resolving a track's stream on-device is a real network round trip
                    // (unlike the old backend's near-instant proxy) - without this, tapping
                    // a track just kept showing whatever played before with no visible
                    // change, which read as "my tap didn't register" and prompted a second,
                    // duplicate tap (see PlayerController.pendingTrackKey for the other half
                    // of this fix).
                    if (playbackState.isLoading) {
                        Box(
                            modifier = Modifier
                                .size(PlayerArtSize)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                    // Bottom scrim + Visualizer overlay (GrooveoApp.dc.html lines 296-298):
                    // 104/232 of the art's height, rounded only on the bottom corners.
                    // Dawn Music keeps the cover clean, like Spotify
                    if (vizVariant != "none" && !BuildConfig.DAWN) Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(PlayerArtSize, PlayerArtSize * (104f / 232f))
                            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        // Fills most of the 232x104dp scrim rather than sitting as a
                        // small strip inside it, so every variant's geometry - which is
                        // all expressed as a fraction of the canvas - scales up with it.
                        Visualizer(
                            variant = vizVariant,
                            isPlaying = playbackState.isPlaying,
                            frame = visualizerFrame,
                            onTick = viewModel::pumpVisualizerFrame,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .width(230.dp)
                                .height(102.dp)
                                .reportConfettiAnchor { confetti.playerAnchor = it },
                        )
                    }
                }
            }

            if (!BuildConfig.DAWN) Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VizOptions.forEach { option ->
                    CanopyIconButton(
                        icon = phosphorIcon(option.icon),
                        onClick = { premiumHaptics.select(); viewModel.setVizVariant(option.id) },
                        variant = if (vizVariant == option.id) CanopyButtonVariant.Primary else CanopyButtonVariant.Ghost,
                        size = 34.dp,
                        contentDescription = option.label,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        // Prefer the real title even while loading: PlayerController now
                        // fills it in from the tapped track immediately, so replacing it
                        // with "Wird geladen…" would hide information we already have.
                        // The placeholder is only for the case where we genuinely have
                        // no title yet.
                        playbackState.title
                            ?: if (playbackState.isLoading) "Wird geladen…" else "Kein Titel ausgewählt",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        playbackState.artist ?: "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Canopy.neutral600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 5.dp)
                            .clickable(enabled = !playbackState.artist.isNullOrBlank() && !playbackState.isLoading && !playbackState.isPcLive) {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                viewModel.onArtistClicked()
                            },
                    )
                    // DRM-only SoundCloud track (see PlayerController's isUnavailable kdoc) -
                    // cover/title/artist above still show, but playback is paused here and
                    // won't auto-advance; only a manual skip moves on, matching the disabled
                    // play/pause button below. Not part of the design (a purely local edge
                    // case), styled to match its existing accent-caption treatment.
                    if (playbackState.isUnavailable) {
                        Text(
                            playbackState.unavailableMessage ?: "Titel nicht verfügbar",
                            style = MaterialTheme.typography.bodySmall,
                            color = Canopy.accent,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                // A manual "surface" IconButton rather than [CanopyIconButton]: the design's
                // like control carries its own pop/burst motion (rememberHeartPopScale +
                // Confetti), which needs a custom Modifier on the inner icon that
                // CanopyIconButton's fixed icon slot doesn't expose.
                if (!playbackState.isPcLive) Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Canopy.surface)
                        .border(1.dp, Canopy.divider, CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(if (isLiked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                            if (isLiked) premiumHaptics.unlike() else premiumHaptics.like()
                            if (!isLiked) likeTrigger++
                            viewModel.toggleLike()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val popScale = rememberHeartPopScale(likeTrigger)
                    Icon(
                        phosphorIcon("heart", filled = isLiked),
                        contentDescription = if (isLiked) "Gefällt mir nicht mehr" else "Gefällt mir",
                        tint = if (isLiked) Canopy.like else Canopy.text,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer { scaleX = popScale; scaleY = popScale },
                    )
                    Confetti(trigger = likeTrigger, count = 8)
                }
            }

            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 10.dp).fillMaxWidth()) {
                if (playerStyle == "bars") {
                    Bars(
                        progress = progress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    )
                } else {
                    Waveform(
                        progress = progress,
                        seed = playbackState.currentTrackId?.hashCode() ?: 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    )
                }
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                    onValueChange = {
                        isSeeking = true
                        positionMs = it.toLong()
                    },
                    onValueChangeFinished = {
                        pendingSeekMs = positionMs
                        pendingSeekAt = System.currentTimeMillis()
                        viewModel.seekTo(positionMs)
                        isSeeking = false
                    },
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatMs(positionMs), style = MaterialTheme.typography.labelMedium, color = Canopy.neutral500)
                Text(formatMs(durationMs), style = MaterialTheme.typography.labelMedium, color = Canopy.neutral500)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CanopyIconButton(
                    icon = phosphorIcon("shuffle"),
                    contentDescription = if (playbackState.shuffleEnabled) "Zufallswiedergabe aus" else "Zufallswiedergabe an",
                    onClick = {
                        haptic.performHapticFeedback(
                            if (playbackState.shuffleEnabled) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                        )
                        viewModel.toggleShuffle()
                    },
                    variant = if (playbackState.shuffleEnabled) CanopyButtonVariant.Primary else CanopyButtonVariant.Ghost,
                    size = 44.dp,
                )
                CanopyIconButton(
                    icon = phosphorIcon("skip-back"),
                    contentDescription = "Vorheriger Titel",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        viewModel.skipToPrevious()
                    },
                    enabled = hasPrevious,
                    size = 52.dp,
                )
                // Disabled (skip-only) while isUnavailable - see PlayerController's kdoc
                // on that flag: there is nothing loaded to play/pause for a DRM-blocked
                // track, only skip-back/skip-forward (unaffected above/below) can move
                // the user off of it.
                val transportEnabled = !playbackState.playBlocked
                // Disabled look comes from the colors, not Modifier.alpha: that adds a
                // separate graphics layer, and on a real device the button was once
                // composited without it - accent circle gone, glyph barely visible.
                val transportAlpha = if (transportEnabled) 1f else 0.5f
                val accentFill = Canopy.accent.copy(alpha = transportAlpha)
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(accentFill)
                        .clickable(enabled = transportEnabled) {
                            haptic.performHapticFeedback(
                                if (playbackState.isPlaying) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                            )
                            // Starting playback gets the bright double-tap - the
                            // "yes, here we go" moment; pausing gets a lighter tick,
                            // since a stop is routine, not an achievement.
                            if (playbackState.isPlaying) premiumHaptics.select() else premiumHaptics.success()
                            viewModel.togglePlayPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        phosphorIcon(if (playbackState.showPause) "pause" else "play", filled = true),
                        contentDescription = if (playbackState.showPause) "Pause" else "Play",
                        // The design's play/pause circle uses --accent-900 text on the accent
                        // fill (not white, unlike every other "filled" IconButton), for extra
                        // contrast on its own biggest control.
                        tint = Canopy.onAccent.copy(alpha = transportAlpha),
                        modifier = Modifier.size(30.dp),
                    )
                    // Ring, not a replacement: the control stays recognisable (and
                    // tappable to cancel) while the stream resolves or buffers.
                    if (playbackState.showLoading) {
                        CircularProgressIndicator(
                            color = Canopy.onAccent.copy(alpha = 0.8f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
                CanopyIconButton(
                    icon = phosphorIcon("skip-forward"),
                    contentDescription = "Nächster Titel",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        viewModel.skipToNext()
                    },
                    enabled = hasNext,
                    size = 52.dp,
                )
                CanopyIconButton(
                    icon = phosphorIcon(if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) "repeat-once" else "repeat"),
                    contentDescription = when (playbackState.repeatMode) {
                        Player.REPEAT_MODE_ALL -> "Wiederholen: alle"
                        Player.REPEAT_MODE_ONE -> "Wiederholen: ein Titel"
                        else -> "Wiederholen: aus"
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        viewModel.cycleRepeatMode()
                    },
                    variant = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) CanopyButtonVariant.Primary else CanopyButtonVariant.Ghost,
                    size = 44.dp,
                )
            }

            // Stream/offline card (GrooveoApp.dc.html lines 335-342). The design's toggle
            // assumes a track is always either fully offline or not; this app instead
            // separates "download" (a one-way action, [PlayerViewModel.onDownloadClicked])
            // from "switch source" ([PlayerViewModel.toggleSource], only meaningful once a
            // local copy already exists) - so the trailing control swaps between the two
            // depending on hasLocalDownload, keeping both existing actions reachable.
            if (playbackState.currentTrackId != null && !playbackState.isPcLive) {
                val downloadState = currentDownload?.state
                val isDrmBlocked = playbackState.isUnavailable && playbackState.unavailableMessage?.contains("DRM") == true
                val canStartDownload = !playbackState.hasLocalDownload && !isDrmBlocked &&
                    (downloadState == null || downloadState == DownloadState.FAILED)
                val startDownload = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    viewModel.onDownloadClicked()?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                    Unit
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(CanopyShapes.medium)
                        .background(Canopy.surface)
                        .border(1.dp, Canopy.divider, CanopyShapes.medium)
                        .clickable(enabled = canStartDownload, onClick = startDownload)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        phosphorIcon(if (playbackState.isLocalPlayback) "check-circle" else "cloud", filled = playbackState.isLocalPlayback),
                        contentDescription = null,
                        tint = Canopy.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (playbackState.isLocalPlayback) "Offline verfügbar" else "Wird gestreamt",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            when {
                                // The design's subtitle carries a hardcoded file size
                                // ("Auf dem Gerät gespeichert · 7,4 MB") - PlaybackUiState
                                // has no byte count for the current track, so that stat is
                                // dropped rather than invented (same call made for Home's
                                // like-count card during Phase 2).
                                playbackState.isLocalPlayback -> "Auf dem Gerät gespeichert"
                                playbackState.hasLocalDownload -> "Lokale Kopie verfügbar"
                                isDrmBlocked -> "Nicht herunterladbar (DRM-geschützt)"
                                downloadState == DownloadState.DOWNLOADING -> "Wird heruntergeladen · ${currentDownload?.pct ?: 0} %"
                                downloadState == DownloadState.QUEUED -> "Download wartet …"
                                downloadState == DownloadState.PAUSED -> "Download pausiert · ${currentDownload?.pct ?: 0} %"
                                downloadState == DownloadState.FAILED -> "Download fehlgeschlagen – tippen zum Wiederholen"
                                else -> "Zum Offline-Hören herunterladen"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Canopy.neutral500,
                        )
                    }
                    if (playbackState.hasLocalDownload) {
                        CanopyToggle(
                            checked = playbackState.isLocalPlayback,
                            onCheckedChange = {
                                haptic.performHapticFeedback(
                                    if (playbackState.isLocalPlayback) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                                )
                                viewModel.toggleSource()
                            },
                        )
                    } else if (downloadState == DownloadState.DOWNLOADING || downloadState == DownloadState.QUEUED) {
                        CircularProgressIndicator(
                            progress = { (currentDownload?.pct ?: 0) / 100f },
                            color = Canopy.accent,
                            trackColor = Canopy.neutral200,
                            strokeWidth = 3.dp,
                            modifier = Modifier.padding(6.dp).size(24.dp),
                        )
                    } else if (canStartDownload) {
                        CanopyIconButton(
                            icon = phosphorIcon(if (downloadState == DownloadState.FAILED) "arrow-clockwise" else "download-simple"),
                            onClick = startDownload,
                            size = 36.dp,
                            contentDescription = "Herunterladen",
                        )
                    }
                }
            }

            val sleepChipLabel = if (sleepTimerEndAtMs != null) {
                "Noch ${(sleepTimerRemainingMs / 60_000L) + 1} Min"
            } else {
                "Sleep-Timer"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CanopyChip(
                    label = if (playbackState.currentTrackId?.substringBefore(':')?.let { dev.schlubbe.musicagent.podcast.isPodcastSource(it) } == true) "Text" else "Songtext",
                    active = false,
                    onClick = { showLyricsSheet = true },
                )
                CanopyChip(
                    label = sleepChipLabel,
                    active = sleepTimerEndAtMs != null,
                    onClick = { showSleepTimerDialog = true },
                )
                // equalizer is a technical setting; Dawn Music leaves it out
                if (!BuildConfig.DAWN) Box {
                    CanopyChip(
                        label = "Equalizer: ${eqLabel(eqProfile)}",
                        active = true,
                        onClick = { showEqMenu = true },
                    )
                    DropdownMenu(expanded = showEqMenu, onDismissRequest = { showEqMenu = false }) {
                        // Built-in profiles plus the user's saved ones; the full
                        // parametric editor lives in Einstellungen > Equalizer.
                        (EqProfile.PRESETS + eqUserPresets).forEach { p ->
                            EqPresetMenuItem(p.name, eqProfile.enabled && eqProfile.name == p.name) {
                                showEqMenu = false
                                viewModel.setEqProfile(eqProfile.withPreset(p))
                            }
                        }
                        EqPresetMenuItem("Aus", !eqProfile.enabled) {
                            showEqMenu = false
                            viewModel.setEqProfile(eqProfile.copy(enabled = false))
                        }
                    }
                }
                // The design's "Zur Warteschlange" chip just flashes a toast in the mockup;
                // there's no dedicated queue screen wired into this app's NavGraph (out of
                // scope to add here), so instead it scrolls this same screen down to the
                // "Als Nächstes" list below, which is real, already-working data.
                CanopyChip(
                    label = "Als Nächstes (${upNext.size})",
                    active = false,
                    onClick = {
                        if (upNext.isNotEmpty()) {
                            coroutineScope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                        }
                    },
                )
            }

            if (upNext.isNotEmpty()) {
                CanopySectionHeader(
                    title = "Als Nächstes",
                    action = "Leeren",
                    onActionClick = viewModel::clearUpNext,
                    modifier = Modifier.padding(top = 22.dp),
                )
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    // Reordering moves a track in the logical queue, which the shuffle
                    // order does not follow (the player gives a moved item a new random
                    // place) - so with shuffle on only play and remove are offered.
                    val canReorder = !playbackState.shuffleEnabled
                    upNext.take(MAX_RENDERED_UPCOMING).forEachIndexed { i, track ->
                        val queueIndex = upNextIndices[i]
                        val firstUpcoming = playbackState.queueIndex + 1
                        val lastUpcoming = playbackState.queueIndex + upNext.size
                        UpNextRow(
                            track = track,
                            onClick = { viewModel.playQueueItem(queueIndex) },
                            onPlayNext = { viewModel.moveInQueue(queueIndex, firstUpcoming) }.takeIf { canReorder && queueIndex > firstUpcoming },
                            onMoveUp = { viewModel.moveInQueue(queueIndex, queueIndex - 1) }.takeIf { canReorder && queueIndex > firstUpcoming },
                            onMoveDown = { viewModel.moveInQueue(queueIndex, queueIndex + 1) }.takeIf { canReorder && queueIndex < lastUpcoming },
                            onRemove = { viewModel.removeFromQueue(queueIndex) },
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (addToPlaylistState.pending) {
        AddToPlaylistDialog(
            playlists = addToPlaylistState.playlists,
            onDismiss = viewModel::dismissAddToPlaylist,
            onPlaylistPicked = viewModel::onPlaylistPicked,
            onCreatePlaylist = viewModel::onCreatePlaylistAndAdd,
        )
    }

    if (showLyricsSheet) {
        LyricsSheet(
            title = playbackState.title,
            spoken = playbackState.currentTrackId?.substringBefore(':')?.let { dev.schlubbe.musicagent.podcast.isPodcastSource(it) } == true,
            artist = playbackState.artist,
            state = lyricsState,
            positionMs = positionMs,
            onSeek = { viewModel.seekTo(it) },
            onDismiss = { showLyricsSheet = false },
        )
    }
}

@Composable
private fun EqPresetMenuItem(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(phosphorIcon("sliders-horizontal"), contentDescription = null, tint = Canopy.accent) },
        trailingIcon = {
            if (selected) {
                Icon(phosphorIcon("check-circle", filled = true), contentDescription = null, tint = Canopy.accent)
            }
        },
        onClick = onSelect,
    )
}

private val SLEEP_TIMER_PRESETS_MIN = listOf(15, 30, 45, 60, 90)
private const val SLEEP_TIMER_DEFAULT_MIN = 30

// "Als Nächstes" renders into a plain (non-lazy) Column, so every row in it is
// composed and laid out eagerly regardless of scroll position - fine for a handful
// of upcoming tracks, but on a long queue (a 147-track Favoriten list, say) every
// single track transition was recomposing 100+ off-screen rows at once, a visible
// pause synchronized with every track change. Capping what's actually rendered here
// (the chip/header still show the true total) keeps the existing "one continuous
// scroll down the Player screen" layout instead of restructuring it into its own
// nested lazy list.
private const val MAX_RENDERED_UPCOMING = 30

@Composable
private fun SleepTimerDialog(
    isActive: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep-Timer") },
        text = {
            Column {
                SLEEP_TIMER_PRESETS_MIN.forEach { minutes ->
                    ListItem(
                        headlineContent = { Text("$minutes Minuten") },
                        trailingContent = {
                            if (minutes == SLEEP_TIMER_DEFAULT_MIN) {
                                Text("Empfohlen", style = MaterialTheme.typography.labelSmall, color = Canopy.accent)
                            }
                        },
                        modifier = Modifier.clickable { onSelect(minutes) },
                    )
                }
            }
        },
        confirmButton = {
            if (isActive) {
                TextButton(onClick = onCancel) { Text("Timer beenden") }
            } else {
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )
}

@Composable
private fun UpNextRow(
    track: TrackResultDto,
    onClick: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val dimens = rememberResponsiveDimens()
    var menuExpanded by remember { mutableStateOf(false) }
    ListItem(
        trailingContent = {
            Box {
                CanopyIconButton(
                    icon = phosphorIcon("dots-three-vertical"),
                    onClick = { menuExpanded = true },
                    size = 36.dp,
                    contentDescription = "Warteschlange bearbeiten",
                )
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    @Composable
                    fun item(label: String, icon: String, action: (() -> Unit)?) {
                        if (action == null) return
                        DropdownMenuItem(
                            text = { Text(label) },
                            leadingIcon = { Icon(phosphorIcon(icon), contentDescription = null, tint = Canopy.accent) },
                            onClick = { menuExpanded = false; action() },
                        )
                    }
                    item("Als Nächstes spielen", "skip-forward", onPlayNext)
                    item("Nach oben", "caret-up", onMoveUp)
                    item("Nach unten", "caret-down", onMoveDown)
                    item("Aus Warteschlange entfernen", "x", onRemove)
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { TrackThumbnail(track.thumbnailUrl, size = dimens.listThumbnail) },
        headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(track.artist ?: track.source, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Canopy.neutral500)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    )
}

@Composable
private fun AlbumArt(url: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Canopy.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            // Crop: YouTube thumbnails are 16:9, Fit left coloured bands beside them
            AsyncImage(model = url, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                phosphorIcon("waveform"),
                contentDescription = null,
                tint = Canopy.neutral600,
                modifier = Modifier.fillMaxSize(0.35f),
            )
        }
    }
}

/** The "Balken" (bars) player-style alternative to [Waveform] -- evenly spaced
 * bars of a single fixed height rather than a randomized waveform shape, purely
 * a progress indicator (see the Einstellungen "Wiedergabestil" toggle). */
@Composable
private fun Bars(progress: Float, modifier: Modifier = Modifier) {
    val barCount = 32
    val activeColor = Canopy.accent
    val inactiveColor = Canopy.neutral800

    Canvas(modifier = modifier) {
        val gap = 5.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val activeBars = (progress * barCount).toInt()

        repeat(barCount) { index ->
            drawRoundRect(
                color = if (index < activeBars) activeColor else inactiveColor,
                topLeft = Offset(index * (barWidth + gap), 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

/** A SoundCloud-style static waveform behind the (invisible-tracked) [Slider] —
 * bars are seeded per track so the shape stays stable across recompositions and
 * position updates, rather than re-randomizing every frame. 46 bars per the
 * handoff's "Waveform seek: 46 bars" spec. */
@Composable
private fun Waveform(progress: Float, seed: Int, modifier: Modifier = Modifier) {
    val barCount = 46
    val barHeights = remember(seed) {
        val random = Random(seed)
        List(barCount) { 0.2f + random.nextFloat() * 0.8f }
    }
    val activeColor = Canopy.accent
    val inactiveColor = Canopy.neutral300

    Canvas(modifier = modifier) {
        val gap = 3.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val activeBars = (progress * barCount).toInt()

        barHeights.forEachIndexed { index, heightFraction ->
            val barHeight = (heightFraction * size.height).coerceAtLeast(barWidth)
            val x = index * (barWidth + gap)
            drawRoundRect(
                color = if (index < activeBars) activeColor else inactiveColor,
                topLeft = Offset(x, (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
