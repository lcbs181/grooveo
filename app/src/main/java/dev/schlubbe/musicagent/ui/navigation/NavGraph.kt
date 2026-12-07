package dev.schlubbe.musicagent.ui.navigation
import dev.schlubbe.musicagent.ui.theme.LocalChromeInset
import androidx.compose.ui.graphics.Color
import dev.schlubbe.musicagent.ui.theme.DawnSky
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.schlubbe.musicagent.BuildConfig
import dev.schlubbe.musicagent.ui.onboarding.DawnOnboardingScreen
import dev.schlubbe.musicagent.ui.theme.LocalGlassState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import dev.schlubbe.musicagent.ui.components.LocalTrackAnalyzer
import dev.schlubbe.musicagent.ui.components.rememberTrackAnalyzer

import android.net.Uri
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.schlubbe.musicagent.ui.account.AccountScreen
import dev.schlubbe.musicagent.ui.artist.ArtistFollowersScreen
import dev.schlubbe.musicagent.ui.artist.ArtistScreen
import dev.schlubbe.musicagent.ui.assistant.AssistantScreen
import dev.schlubbe.musicagent.ui.components.CanopyOverlayHost
import dev.schlubbe.musicagent.ui.components.CanopyOverlayState
import dev.schlubbe.musicagent.ui.components.LocalCanopyOverlay
import dev.schlubbe.musicagent.ui.components.MiniPlayerBar
import dev.schlubbe.musicagent.ui.downloads.DownloadsScreen
import dev.schlubbe.musicagent.ui.home.HomeScreen
import dev.schlubbe.musicagent.ui.library.LibraryScreen
import dev.schlubbe.musicagent.ui.player.AudioConfettiHost
import dev.schlubbe.musicagent.ui.player.AudioConfettiState
import dev.schlubbe.musicagent.ui.player.LocalAudioConfetti
import dev.schlubbe.musicagent.ui.player.PlayerScreen
import dev.schlubbe.musicagent.ui.player.PlayerViewModel
import dev.schlubbe.musicagent.ui.playlist.PlaylistDetailScreen
import dev.schlubbe.musicagent.ui.playlist.RemotePlaylistDetailScreen
import dev.schlubbe.musicagent.ui.search.SearchScreen
import dev.schlubbe.musicagent.ui.icons.phosphorIcon
import dev.schlubbe.musicagent.ui.onboarding.OnboardingScreen
import dev.schlubbe.musicagent.ui.onboarding.OnboardingViewModel
import dev.schlubbe.musicagent.ui.onboarding.TastePickerScreen
import dev.schlubbe.musicagent.ui.settings.EqualizerScreen
import dev.schlubbe.musicagent.ui.settings.SettingsScreen
import dev.schlubbe.musicagent.ui.spotify.SpotifyImportScreen
import dev.schlubbe.musicagent.ui.theme.Canopy
import dev.schlubbe.musicagent.ui.update.UpdateDialog
import dev.schlubbe.musicagent.ui.util.rememberResponsiveDimens
import dev.schlubbe.musicagent.ui.update.UpdateViewModel
import dev.schlubbe.musicagent.ui.whatsnew.WhatsNewScreen

// Backend-less variant: no login/register/Feed routes at all (see
// data/repository/AuthRepository's silent service-account login for how analytics
// events still reach the backend without a visible login screen).
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SEARCH = "search"
    const val PLAYER = "player"
    const val SETTINGS = "settings"
    const val LIBRARY = "library"
    const val ACCOUNT = "account"
    const val DOWNLOADS = "downloads"
    const val ASSISTANT = "assistant"
    const val EQUALIZER = "equalizer"
    const val TASTE_PICKER = "taste_picker"
    const val WHATS_NEW = "whats_new"
    const val SPOTIFY_IMPORT = "spotify_import"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val ARTIST_DETAIL = "artist/{source}/{sourceId}"
    const val ARTIST_FOLLOWERS = "artist/{source}/{sourceId}/followers"
    const val REMOTE_PLAYLIST_DETAIL = "remote_playlist/{source}/{sourceId}"
    const val PODCASTS = "podcasts"
    const val ADVENT = "advent"
    const val RECAP = "recap"
    const val PODCAST_DETAIL = "podcast/{showId}"

    fun playlistDetail(playlistId: String) = "playlist/$playlistId"
    fun artistDetail(source: String, sourceId: String) = "artist/$source/${Uri.encode(sourceId)}"
    fun artistFollowers(source: String, sourceId: String) = "artist/$source/${Uri.encode(sourceId)}/followers"
    fun remotePlaylistDetail(source: String, sourceId: String) = "remote_playlist/$source/${Uri.encode(sourceId)}"
    fun podcastDetail(showId: String) = "podcast/${Uri.encode(showId)}"
}

private data class BottomNavItem(val route: String, val label: String, val iconName: String)

// Canopy's TabBar. The redesign drops the Konto tab entirely -- this is a
// standalone player with no account -- and promotes Downloads to a top-level
// destination in its place.
// Dawn Music: Spotify's three tabs; downloads live in the Library.
private val BOTTOM_NAV_ITEMS = if (BuildConfig.DAWN) {
    listOf(
        BottomNavItem(Routes.HOME, "Start", "house"),
        BottomNavItem(Routes.SEARCH, "Suchen", "magnifying-glass"),
        BottomNavItem(Routes.LIBRARY, "Bibliothek", "stack"),
    )
} else {
    listOf(
        BottomNavItem(Routes.HOME, "Start", "house"),
        BottomNavItem(Routes.SEARCH, "Suche", "magnifying-glass"),
        BottomNavItem(Routes.LIBRARY, "Bibliothek", "stack"),
        BottomNavItem(Routes.DOWNLOADS, "Downloads", "download-simple"),
        BottomNavItem(Routes.ASSISTANT, "KI", "sparkle"),
    )
}

// The bottom mini-player + nav bar never appears on the full Player screen itself --
// its own controls already fill the screen, so a duplicate mini-player would be
// redundant. Settings and its sub-screens are excluded too: the design shows them
// as full-screen destinations reached by drilling in, with no tab bar.
private val BOTTOM_BAR_HIDDEN_ROUTES = setOf(
    Routes.PLAYER,
    Routes.WHATS_NEW,
    Routes.ONBOARDING,
    Routes.SETTINGS,
    Routes.EQUALIZER,
    Routes.TASTE_PICKER,
    Routes.SPOTIFY_IMPORT,
    Routes.RECAP,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusicAgentNavGraph(
    navController: NavHostController = rememberNavController(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
    onboardingViewModel: OnboardingViewModel = hiltViewModel(),
    sharedLinkNavViewModel: SharedLinkNavViewModel = hiltViewModel(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // while typing to the assistant, the keyboard takes the bar's place
    val typingToAssistant = currentRoute == Routes.ASSISTANT && WindowInsets.isImeVisible
    val showBottomBar = currentRoute !in BOTTOM_BAR_HIDDEN_ROUTES && !typingToAssistant
    val haptic = LocalHapticFeedback.current
    val dimens = rememberResponsiveDimens()

    // Best-effort against the optional service-account-backed real backend (see
    // AuthRepository) - silent no-op if unreachable/not configured, see UpdateDialog.
    LaunchedEffect(Unit) { updateViewModel.checkForUpdate(silent = true) }
    UpdateDialog(updateViewModel)

    // Redirects to onboarding right after the start destination's first frame if this
    // install has never completed it - fires once the DataStore read resolves (null
    // means "still loading", so this deliberately waits rather than flashing Home).
    val shouldShowOnboarding by onboardingViewModel.shouldShowOnboarding.collectAsState()
    LaunchedEffect(shouldShowOnboarding) {
        if (shouldShowOnboarding == true && currentRoute != Routes.ONBOARDING) {
            navController.navigate(Routes.ONBOARDING) {
                popUpTo(Routes.HOME) { inclusive = true }
            }
        }
    }

    // Set by MainActivity once it resolves a shared SoundCloud/YouTube link (see
    // SharedLinkResolver) - a track is already playing by the time this fires, so
    // this just needs to land on the right screen, same as any in-app navigation.
    val pendingSharedLinkRoute by sharedLinkNavViewModel.pendingRoute.collectAsState()
    LaunchedEffect(pendingSharedLinkRoute) {
        val route = pendingSharedLinkRoute ?: return@LaunchedEffect
        navController.navigate(route)
        sharedLinkNavViewModel.consumed()
    }

    val overlayState = remember { CanopyOverlayState() }
    // Shared by the Player screen and the mini player (which report where the spray
    // should come from) and by AudioConfettiHost below (which draws it).
    val confettiState = remember { AudioConfettiState() }
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val trackAnalyzer = rememberTrackAnalyzer()
    val playbackState by playerViewModel.playbackState.collectAsState()
    val vizVariant by playerViewModel.vizVariant.collectAsState()
    // Only the open Player and the pulse variant's mini-player spray draw the
    // spectrum; everywhere else the analysis would run for nothing.
    val visualizerNeeded = (currentRoute == Routes.PLAYER && vizVariant != "none") || vizVariant == "pulse"
    LaunchedEffect(visualizerNeeded) { playerViewModel.setVisualizerDemand(visualizerNeeded) }
    val visualizerFrame = playerViewModel.visualizerFrame
    CompositionLocalProvider(
        LocalCanopyOverlay provides overlayState,
        LocalAudioConfetti provides confettiState,
        LocalTrackAnalyzer provides trackAnalyzer,
    ) {
    val glassState = rememberHazeState()
    var dawnChromeHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Box(modifier = Modifier.fillMaxSize().then(if (BuildConfig.DAWN) Modifier.background(DawnSky) else Modifier)) {
    CompositionLocalProvider(LocalChromeInset provides if (BuildConfig.DAWN && showBottomBar) dawnChromeHeight else 0.dp) {
    Scaffold(
        containerColor = if (BuildConfig.DAWN) Color.Transparent else Canopy.bg,
        bottomBar = {
            if (showBottomBar && !BuildConfig.DAWN) {
                Column {
                    // The mini player floats *above* the bar as its own pill rather
                    // than sitting flush against it, per the design.
                    MiniPlayerBar(onClick = { navController.navigate(Routes.PLAYER) })
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Canopy.divider, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Canopy.surface)
                            .navigationBarsPadding()
                            .padding(vertical = 8.dp),
                    ) {
                        BOTTOM_NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            val tint = if (selected) Canopy.accent else Canopy.neutral400
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    // The clickable (and its default ripple) is bounded to
                                    // whatever it wraps. The top/bottom padding used to live
                                    // on the outer Row, *outside* this clickable, which left a
                                    // dead-space margin above/below each item that wasn't part
                                    // of its touch/ripple region (bug: "touch fields ...
                                    // don't fill the nav bar completely"). Moving the padding
                                    // to after .clickable() here makes it part of the bounds
                                    // clickable reports, so the ripple fills the full item
                                    // height with no visual layout change.
                                    .clickable {
                                        if (currentRoute != item.route) {
                                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                        }
                                        navController.navigate(item.route) {
                                            launchSingleTop = true
                                            restoreState = true
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    phosphorIcon(item.iconName, filled = selected),
                                    contentDescription = item.label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    item.label,
                                    color = tint,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { scaffoldPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = if (BuildConfig.DAWN) {
                // the dawn background is part of the blurred source, so the glass
                // tints with it even where a screen shows nothing behind the bars
                Modifier
                    .hazeSource(glassState)
                    .background(DawnSky)
                    // onboarding draws edge to edge (its photo runs under the status bar)
                    // and pads itself
                    .padding(top = if (currentRoute == Routes.ONBOARDING) 0.dp else scaffoldPadding.calculateTopPadding())
            } else {
                Modifier.padding(scaffoldPadding)
            },
        ) {
            composable(Routes.ONBOARDING) {
                if (BuildConfig.DAWN) {
                    DawnOnboardingScreen(
                        onFinished = {
                            onboardingViewModel.onFinished()
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        },
                        onSpotifyImport = {
                            onboardingViewModel.onFinished()
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                            // Home sits below the import, so "back" or "done" lands there
                            navController.navigate(Routes.SPOTIFY_IMPORT)
                        },
                    )
                    return@composable
                }
                OnboardingScreen(
                    viewModel = onboardingViewModel,
                    onFinished = {
                        onboardingViewModel.onFinished()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onTrackSelected = { navController.navigate(Routes.PLAYER) },
                    onSearchClick = { navController.navigate(Routes.SEARCH) },
                    onSeeAllArtistsClick = { navController.navigate(Routes.LIBRARY) },
                    onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                    onWhatsNewClick = { navController.navigate(Routes.WHATS_NEW) },
                    onOpenAdvent = { navController.navigate(Routes.ADVENT) },
                    onOpenRecap = { navController.navigate(Routes.RECAP) },
                    onPlaylistClick = { navController.navigate(Routes.playlistDetail(it)) },
                    onOpenPodcasts = { navController.navigate(Routes.PODCASTS) },
                    onPodcastShowClick = { navController.navigate(Routes.podcastDetail(it)) },
                    onArtistClick = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    onTrackSelected = { navController.navigate(Routes.PLAYER) },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                    onPlaylistSelected = { source, sourceId ->
                        navController.navigate(Routes.remotePlaylistDetail(source, sourceId))
                    },
                    onPodcastSelected = { navController.navigate(Routes.podcastDetail(it)) },
                    onOpenPodcasts = { navController.navigate(Routes.PODCASTS) },
                )
            }
            composable(Routes.PLAYER) {
                PlayerScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onWhatsNewClick = { navController.navigate(Routes.WHATS_NEW) },
                    onAccountClick = { navController.navigate(Routes.ACCOUNT) },
                    onNavigateToEqualizer = { navController.navigate(Routes.EQUALIZER) },
                    onTastePickerClick = { navController.navigate(Routes.TASTE_PICKER) },
                    onSpotifyImportClick = { navController.navigate(Routes.SPOTIFY_IMPORT) },
                )
            }
            composable(Routes.SPOTIFY_IMPORT) {
                SpotifyImportScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.TASTE_PICKER) {
                TastePickerScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.WHATS_NEW) {
                WhatsNewScreen(onDone = { navController.popBackStack() })
            }
            composable(Routes.ACCOUNT) {
                AccountScreen(
                    onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                )
            }
            composable(Routes.DOWNLOADS) {
                DownloadsScreen(onDownloadPlayed = { navController.navigate(Routes.PLAYER) })
            }
            composable(Routes.ASSISTANT) {
                AssistantScreen(onOpenSettings = { navController.navigate(Routes.SETTINGS) })
            }
            composable(Routes.EQUALIZER) {
                EqualizerScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    onDownloadPlayed = { navController.navigate(Routes.PLAYER) },
                    onPlaylistClick = { playlistId -> navController.navigate(Routes.playlistDetail(playlistId)) },
                    onSavedPlaylistClick = { source, sourceId ->
                        navController.navigate(Routes.remotePlaylistDetail(source, sourceId))
                    },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onSpotifyImport = { navController.navigate(Routes.SPOTIFY_IMPORT) },
                    onOpenPodcasts = { navController.navigate(Routes.PODCASTS) },
                )
            }
            composable(Routes.ADVENT) {
                dev.schlubbe.musicagent.ui.advent.AdventScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onShowSelected = { navController.navigate(Routes.podcastDetail(it)) },
                    onPlaylistSelected = { source, sourceId -> navController.navigate(Routes.remotePlaylistDetail(source, sourceId)) },
                    onPlaying = { navController.navigate(Routes.PLAYER) },
                )
            }
            composable(Routes.RECAP) {
                dev.schlubbe.musicagent.ui.recap.RecapScreen(
                    onClose = { navController.popBackStack() },
                    onPlaying = { navController.navigate(Routes.PLAYER) },
                    onOpenPlaylist = { navController.navigate(Routes.playlistDetail(it)) { popUpTo(Routes.RECAP) { inclusive = true } } },
                )
            }
            composable(Routes.PODCASTS) {
                dev.schlubbe.musicagent.ui.podcast.PodcastsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenAdvent = { navController.navigate(Routes.ADVENT) },
                    onShowSelected = { navController.navigate(Routes.podcastDetail(it)) },
                    onEpisodePlayed = { navController.navigate(Routes.PLAYER) },
                )
            }
            composable(
                Routes.PODCAST_DETAIL,
                arguments = listOf(navArgument("showId") { type = NavType.StringType }),
            ) {
                dev.schlubbe.musicagent.ui.podcast.PodcastDetailScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onEpisodePlayed = { navController.navigate(Routes.PLAYER) },
                )
            }
            composable(
                Routes.PLAYLIST_DETAIL,
                arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
            ) {
                PlaylistDetailScreen(
                    onTrackSelected = { navController.navigate(Routes.PLAYER) },
                    onNavigateBack = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack() },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                )
            }
            composable(
                Routes.ARTIST_DETAIL,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("sourceId") { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val artistSource = backStackEntry.arguments?.getString("source").orEmpty()
                val artistSourceId = backStackEntry.arguments?.getString("sourceId").orEmpty()
                ArtistScreen(
                    source = artistSource,
                    sourceId = artistSourceId,
                    onTrackSelected = { navController.navigate(Routes.PLAYER) },
                    onFollowersSelected = {
                        navController.navigate(Routes.artistFollowers(artistSource, artistSourceId))
                    },
                    onPlaylistSelected = { playlistSource, playlistSourceId ->
                        navController.navigate(Routes.remotePlaylistDetail(playlistSource, playlistSourceId))
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onArtistSelected = { otherSource, otherId ->
                        navController.navigate(Routes.artistDetail(otherSource, otherId))
                    },
                    onShowSelected = { navController.navigate(Routes.podcastDetail(it)) },
                )
            }
            composable(
                Routes.ARTIST_FOLLOWERS,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("sourceId") { type = NavType.StringType },
                ),
            ) {
                ArtistFollowersScreen(
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                    onNavigateBack = { navController.popBackStack() },
                )
            }
            composable(
                Routes.REMOTE_PLAYLIST_DETAIL,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("sourceId") { type = NavType.StringType },
                ),
            ) {
                RemotePlaylistDetailScreen(
                    onTrackSelected = { navController.navigate(Routes.PLAYER) },
                    onNavigateBack = { navController.popBackStack() },
                    onArtistSelected = { source, sourceId ->
                        navController.navigate(Routes.artistDetail(source, sourceId))
                    },
                )
            }
        }
    }
    }
        if (BuildConfig.DAWN && showBottomBar) {
            CompositionLocalProvider(LocalGlassState provides glassState) {
                DawnBottomChrome(
                    items = BOTTOM_NAV_ITEMS.map { DawnTab(it.route, it.label, it.iconName) },
                    currentRoute = currentRoute,
                    onMiniPlayerClick = { navController.navigate(Routes.PLAYER) },
                    onTabClick = { route ->
                        if (currentRoute != route) haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        navController.navigate(route) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { dawnChromeHeight = with(density) { it.height.toDp() } },
                )
            }
        }
        // Window-level, above every screen and the bottom bar, so a follow spray
        // covers the whole display rather than being clipped to its button.
        CanopyOverlayHost(overlayState)
        // Same reasoning, for the pulse visualizer's audio-reactive spray: with the
        // Player open it fans out from the visualizer across the screen; with it
        // closed it fires upward out of the mini player's play and like buttons.
        AudioConfettiHost(
            state = confettiState,
            variant = vizVariant,
            isPlaying = playbackState.isPlaying,
            frame = visualizerFrame,
            playerOpen = currentRoute == Routes.PLAYER,
            onTick = playerViewModel::pumpVisualizerFrame,
        )
    }
    }
}
