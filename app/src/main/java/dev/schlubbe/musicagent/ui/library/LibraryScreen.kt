package dev.schlubbe.musicagent.ui.library
import dev.schlubbe.musicagent.ui.components.EmptyState
import dev.schlubbe.musicagent.ui.theme.LocalChromeInset
import dev.schlubbe.musicagent.ui.theme.dawnContainer
import dev.schlubbe.musicagent.BuildConfig
import dev.schlubbe.musicagent.ui.downloads.DownloadsSearchRow
import dev.schlubbe.musicagent.ui.downloads.DownloadFilter
import dev.schlubbe.musicagent.ui.components.TagChips
import dev.schlubbe.musicagent.data.tags.TrackTags
import dev.schlubbe.musicagent.ui.components.ANALYZE_LABEL
import dev.schlubbe.musicagent.ui.components.AnalyzeMenuItem
import dev.schlubbe.musicagent.ui.components.LocalTrackAnalyzer

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dev.schlubbe.musicagent.data.local.entity.DownloadState
import dev.schlubbe.musicagent.data.local.entity.FollowedArtistEntity
import dev.schlubbe.musicagent.data.local.entity.SavedPlaylistEntity
import dev.schlubbe.musicagent.data.local.entity.TrackEntity
import dev.schlubbe.musicagent.data.remote.dto.LikeOutDto
import dev.schlubbe.musicagent.data.remote.dto.PlaylistOutDto
import dev.schlubbe.musicagent.data.remote.dto.toTrackResultDto
import dev.schlubbe.musicagent.ui.components.CanopyButton
import dev.schlubbe.musicagent.ui.components.CanopyButtonVariant
import dev.schlubbe.musicagent.ui.components.CanopyIconButton
import dev.schlubbe.musicagent.ui.components.PullRefresh
import dev.schlubbe.musicagent.ui.components.TrackThumbnail
import dev.schlubbe.musicagent.ui.icons.phosphorIcon
import dev.schlubbe.musicagent.ui.playlist.AddToPlaylistDialog
import dev.schlubbe.musicagent.ui.theme.Canopy
import dev.schlubbe.musicagent.ui.theme.CanopyPillShape
import dev.schlubbe.musicagent.ui.theme.CanopyShapes
import dev.schlubbe.musicagent.ui.theme.accentColorFor
import dev.schlubbe.musicagent.ui.util.rememberResponsiveDimens
import dev.schlubbe.musicagent.ui.util.shareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onDownloadPlayed: () -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSavedPlaylistClick: (source: String, sourceId: String) -> Unit,
    onArtistSelected: (source: String, sourceId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onSpotifyImport: () -> Unit = {},
    onOpenPodcasts: () -> Unit = {},
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val downloads by viewModel.downloads.collectAsState()
    // Coming back from a playlist (renamed, new cover, tracks added) - the list is
    // a one-shot load, not a live query, so re-read it on every return.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refreshPlaylists()
        onPauseOrDispose { }
    }
    val likedTrackIds by viewModel.likedTrackIds.collectAsState()
    val downloadedTrackIds by viewModel.downloadedTrackIds.collectAsState()
    val nowPlayingTrackId by viewModel.nowPlayingTrackId.collectAsState()
    val followedArtists by viewModel.followedArtists.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val tagsByTrack by viewModel.tagsByTrack.collectAsState()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(uiState.artistNavTarget) {
        uiState.artistNavTarget?.let { (source, sourceId) ->
            onArtistSelected(source, sourceId)
            viewModel.onArtistNavigated()
        }
    }
    LaunchedEffect(uiState.artistLookupError) {
        uiState.artistLookupError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.onArtistLookupErrorShown()
        }
    }
    LaunchedEffect(uiState.downloadPlaylistMessage) {
        uiState.downloadPlaylistMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.onDownloadPlaylistMessageShown()
        }
    }

    // HOME is the landing menu; the other three are chevron-row sub-views that each
    // push their own back header without leaving the Library nav-graph destination -
    // the system back gesture/button needs to return to the landing menu first.
    BackHandler(enabled = uiState.selectedTab != LibraryTab.HOME) {
        viewModel.backToHome()
    }

    Scaffold(containerColor = dawnContainer, contentWindowInsets = WindowInsets(0)) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            PullRefresh(onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                when (uiState.selectedTab) {
                    LibraryTab.HOME -> LibraryHomeContent(
                        uiState = uiState,
                        recentlyPlayed = recentlyPlayed,
                        likedCount = likedTrackIds.size,
                        followedCount = followedArtists.size,
                        onOpenFollowing = { viewModel.openSection(LibraryTab.FOLLOWING) },
                        downloadedCount = downloads.count { it.entity.state == DownloadState.COMPLETED },
                        onOpenSettings = onOpenSettings,
                        onSpotifyImport = onSpotifyImport,
                        onOpenPodcasts = onOpenPodcasts,
                        onOpenLikes = { viewModel.openSection(LibraryTab.LIKES) },
                        onOpenPlaylists = { viewModel.openSection(LibraryTab.PLAYLISTS) },
                        onOpenDownloads = { viewModel.openSection(LibraryTab.DOWNLOADS) },
                        onRecentlyPlayedClick = { track ->
                            viewModel.onRecentlyPlayedClicked(track)
                            onDownloadPlayed()
                        },
                        onRecentlyPlayedAddToPlaylist = { viewModel.onAddToPlaylistClicked(it.toTrackResultDto()) },
                        onRecentlyPlayedAddToQueue = { viewModel.onAddToQueueClicked(it.toTrackResultDto()) },
                        onRecentlyPlayedArtistClick = { viewModel.onTrackArtistClicked(it.toTrackResultDto()) },
                        onRecentlyPlayedRemove = { viewModel.forgetPlayed(it) },
                    )
                    LibraryTab.LIKES -> Column(modifier = Modifier.fillMaxSize()) {
                        LibrarySubViewHeader(title = "Favoriten", onBack = viewModel::backToHome)
                        LikesTab(
                            uiState = uiState,
                            // reads tagsByTrack too: collected above, so a new tag refilters
                            visibleLikes = remember(uiState, tagsByTrack, downloadedTrackIds) { viewModel.visibleLikes() },
                            tagChips = remember(uiState.likes, tagsByTrack) {
                                TrackTags.top(uiState.likes.mapNotNull { tagsByTrack["${it.track.source}:${it.track.sourceId}"] })
                            },
                            downloadedTrackIds = downloadedTrackIds,
                            nowPlayingTrackId = nowPlayingTrackId,
                            onLikedTrackClick = { like ->
                                viewModel.playLikedTrack(like)
                                onDownloadPlayed()
                            },
                            onPlayAll = { shuffle ->
                                viewModel.playAllLikes(shuffle)
                                onDownloadPlayed()
                            },
                            viewModel = viewModel,
                        )
                    }
                    LibraryTab.PLAYLISTS -> Column(modifier = Modifier.fillMaxSize()) {
                        LibrarySubViewHeader(title = "Playlists", onBack = viewModel::backToHome)
                        PlaylistsTab(
                            uiState = uiState,
                            onPlaylistClick = onPlaylistClick,
                            onSavedPlaylistClick = onSavedPlaylistClick,
                            onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                        )
                    }
                    LibraryTab.FOLLOWING -> Column(modifier = Modifier.fillMaxSize()) {
                        LibrarySubViewHeader(title = "Folge ich", onBack = viewModel::backToHome)
                        FollowingTab(followedArtists, onArtistClick = { onArtistSelected(it.source, it.sourceId) })
                    }
                    LibraryTab.DOWNLOADS -> Column(modifier = Modifier.fillMaxSize()) {
                        LibrarySubViewHeader(title = "Downloads", onBack = viewModel::backToHome)
                        DownloadsTab(downloads, likedTrackIds, tagsByTrack, uiState.downloadsFilter, onDownloadPlayed, viewModel)
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
            },
        )
    }

    uiState.trackPendingPlaylistAdd?.let {
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onDismiss = viewModel::dismissAddToPlaylist,
            onPlaylistPicked = viewModel::onPlaylistPicked,
            onCreatePlaylist = viewModel::onCreatePlaylistAndAdd,
        )
    }
}

/** The landing menu: headline, a quick-access card with a chevron row per
 * Library section (each pushes its own back header, see LibraryTab), then the
 * "Kürzlich abgespielt" rail and "Wiedergabeverlauf" list. */
@Composable
private fun LibraryHomeContent(
    uiState: LibraryUiState,
    recentlyPlayed: List<TrackEntity>,
    likedCount: Int,
    followedCount: Int,
    onOpenFollowing: () -> Unit,
    downloadedCount: Int,
    onOpenSettings: () -> Unit,
    onSpotifyImport: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenLikes: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenDownloads: () -> Unit,
    onRecentlyPlayedClick: (TrackEntity) -> Unit,
    onRecentlyPlayedAddToPlaylist: (TrackEntity) -> Unit,
    onRecentlyPlayedAddToQueue: (TrackEntity) -> Unit,
    onRecentlyPlayedArtistClick: (TrackEntity) -> Unit,
    onRecentlyPlayedRemove: (TrackEntity) -> Unit,
) {
    val dimens = rememberResponsiveDimens()

    val playlistCount = uiState.playlists.size + uiState.savedPlaylists.size

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalChromeInset.current)) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = dimens.horizontalPadding, end = dimens.horizontalPadding, top = 22.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Bibliothek", style = MaterialTheme.typography.headlineLarge)
                CanopyIconButton(
                    icon = phosphorIcon("gear-six"),
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    variant = CanopyButtonVariant.Secondary,
                    contentDescription = "Einstellungen",
                )
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = dimens.horizontalPadding)
                    .padding(bottom = 26.dp)
                    .clip(CanopyShapes.medium)
                    .background(Canopy.surface)
                    .border(1.dp, Canopy.divider, CanopyShapes.medium),
            ) {
                QuickAccessRow(
                    icon = phosphorIcon("heart"),
                    label = "Favoriten",
                    subtitle = "$likedCount gelikte Titel",
                    onClick = onOpenLikes,
                )
                QuickAccessRow(
                    icon = phosphorIcon("stack"),
                    label = "Playlists",
                    subtitle = if (playlistCount == 1) "1 Playlist" else "$playlistCount Playlists",
                    onClick = onOpenPlaylists,
                )
                QuickAccessRow(
                    icon = phosphorIcon("download-simple"),
                    label = "Downloads",
                    subtitle = "$downloadedCount Titel offline verfügbar",
                    onClick = onOpenDownloads,
                )
                QuickAccessRow(
                    icon = phosphorIcon("microphone"),
                    label = "Podcasts & Hörbücher",
                    subtitle = "Abonnieren, weiterhören, RSS-Feeds",
                    onClick = onOpenPodcasts,
                )
                QuickAccessRow(
                    icon = phosphorIcon("user-circle"),
                    label = "Folge ich",
                    subtitle = if (followedCount == 1) "1 Künstler" else "$followedCount Künstler",
                    onClick = onOpenFollowing,
                )
                // Dawn Music: the import is easy to find right where the music
                // ends up (the regular flavor has it in Settings only).
                if (BuildConfig.DAWN) {
                    QuickAccessRow(
                        icon = phosphorIcon("arrow-circle-down"),
                        label = "Musik importieren",
                        subtitle = "Von Spotify oder Amazon Music mitnehmen",
                        onClick = onSpotifyImport,
                    )
                }
            }
        }

        if (recentlyPlayed.isEmpty()) {
            item {
                EmptyState("Noch keine Wiedergabe", dimens.horizontalPadding, dev.schlubbe.musicagent.R.drawable.dawn_empty_history)
            }
        } else {
            item {
                Text(
                    "Kürzlich abgespielt",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Canopy.neutral500,
                    modifier = Modifier.padding(start = dimens.horizontalPadding, end = dimens.horizontalPadding, bottom = 8.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = dimens.horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(recentlyPlayed, key = { "rail:${it.id}" }) { track ->
                        RecentlyPlayedAvatar(track = track, onClick = { onRecentlyPlayedClick(track) })
                    }
                }
            }
            item {
                Text(
                    "Wiedergabeverlauf",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Canopy.neutral500,
                    modifier = Modifier.padding(start = dimens.horizontalPadding, end = dimens.horizontalPadding, top = 14.dp, bottom = 6.dp),
                )
            }
            items(recentlyPlayed, key = { "history:${it.id}" }) { track ->
                HistoryRow(
                    track = track,
                    onClick = { onRecentlyPlayedClick(track) },
                    onAddToPlaylistClick = { onRecentlyPlayedAddToPlaylist(track) },
                    onAddToQueueClick = { onRecentlyPlayedAddToQueue(track) },
                    onArtistClick = { onRecentlyPlayedArtistClick(track) },
                    onRemove = { onRecentlyPlayedRemove(track) },
                )
            }
        }
        item { Spacer(modifier = Modifier.height(18.dp)) }
    }
}

/** The "Favoriten" chevron row's own sub-view (was the Likes chip's in-place
 * content). */
@Composable
private fun LikesTab(
    uiState: LibraryUiState,
    visibleLikes: List<LikeOutDto>,
    tagChips: List<String>,
    downloadedTrackIds: Set<String>,
    nowPlayingTrackId: String?,
    onLikedTrackClick: (LikeOutDto) -> Unit,
    onPlayAll: (shuffle: Boolean) -> Unit,
    viewModel: LibraryViewModel,
) {
    val analyzer = LocalTrackAnalyzer.current
    val dimens = rememberResponsiveDimens()
    when {
        uiState.isLoadingLikes && uiState.likes.isEmpty() -> Box(modifier = Modifier.padding(dimens.horizontalPadding)) {
            CircularProgressIndicator(color = Canopy.accent)
        }
        uiState.likes.isEmpty() -> EmptyState(
            "Noch keine Likes – tippe im Player auf das Herz, um Titel hier zu sammeln.",
            dimens.horizontalPadding,
            dev.schlubbe.musicagent.R.drawable.dawn_empty_likes,
        )
        else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalChromeInset.current)) {
            item {
                LikesHeader(
                    trackCount = visibleLikes.size,
                    offlineCount = visibleLikes.count { it.track.trackKey() in downloadedTrackIds },
                    query = uiState.likesQuery,
                    sort = uiState.likesSort,
                    offlineOnly = uiState.likesOfflineOnly,
                    onQueryChange = viewModel::setLikesQuery,
                    onSortChange = viewModel::setLikesSort,
                    onToggleOffline = viewModel::toggleLikesOfflineOnly,
                    onPlay = { onPlayAll(false) },
                    onShuffle = { onPlayAll(true) },
                    onDownloadAll = viewModel::downloadAllLikes,
                    onAnalyze = { analyzer.analyzeIds(visibleLikes.map { it.track.trackKey() }) },
                )
            }
            if (tagChips.isNotEmpty() || uiState.likesTag != null) {
                item {
                    TagChips(
                        tags = tagChips,
                        selected = uiState.likesTag,
                        onSelect = viewModel::setLikesTag,
                        horizontalPadding = dimens.horizontalPadding,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }
            if (visibleLikes.isEmpty()) {
                item {
                    Text(
                        "Keine Treffer",
                        color = Canopy.neutral500,
                        modifier = Modifier.padding(dimens.horizontalPadding),
                    )
                }
            }
            items(visibleLikes, key = { "like:${it.track.id}" }) { like ->
                val track = like.track.toTrackResultDto()
                val isDownloaded = like.track.trackKey() in downloadedTrackIds
                LikeRow(
                    like = like,
                    isDownloaded = isDownloaded,
                    isPlaying = like.track.trackKey() == nowPlayingTrackId,
                    onClick = { onLikedTrackClick(like) },
                    onUnlikeClick = { viewModel.unlike(like) },
                    onAddToPlaylistClick = { viewModel.onAddToPlaylistClicked(track) },
                    onAddToQueueClick = { viewModel.onAddToQueueClicked(track) },
                    onDownloadClick = {
                        if (isDownloaded) viewModel.onDeleteDownloadClicked(track) else viewModel.onDownloadClicked(track)
                    },
                    onArtistClick = { viewModel.onTrackArtistClicked(track) },
                )
            }
        }
    }
}

private fun dev.schlubbe.musicagent.data.remote.dto.TrackOutDto.trackKey() = "$source:$sourceId"

@Composable
private fun LikesHeader(
    trackCount: Int,
    offlineCount: Int,
    query: String,
    sort: LikesSort,
    offlineOnly: Boolean,
    onQueryChange: (String) -> Unit,
    onSortChange: (LikesSort) -> Unit,
    onToggleOffline: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadAll: () -> Unit,
    onAnalyze: () -> Unit,
) {
    val dimens = rememberResponsiveDimens()
    val allOffline = offlineCount == trackCount
    Column(modifier = Modifier.padding(horizontal = dimens.horizontalPadding).padding(top = 4.dp, bottom = 10.dp)) {
        Text(
            buildString {
                append(if (trackCount == 1) "1 Titel" else "$trackCount Titel")
                if (offlineCount > 0) append(" · $offlineCount offline")
            },
            style = MaterialTheme.typography.bodySmall,
            color = Canopy.neutral500,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CanopyButton(text = "Abspielen", onClick = onPlay, leadingIcon = phosphorIcon("play", filled = true))
            CanopyButton(
                text = "Zufall",
                onClick = onShuffle,
                variant = CanopyButtonVariant.Secondary,
                leadingIcon = phosphorIcon("shuffle"),
            )
            Spacer(modifier = Modifier.weight(1f))
            if (!BuildConfig.DAWN) {
                CanopyIconButton(
                    icon = phosphorIcon("waveform"),
                    onClick = onAnalyze,
                    shape = CircleShape,
                    variant = CanopyButtonVariant.Secondary,
                    contentDescription = ANALYZE_LABEL,
                )
            }
            CanopyIconButton(
                icon = phosphorIcon(if (allOffline) "check-circle" else "download-simple"),
                onClick = onDownloadAll,
                shape = CircleShape,
                variant = CanopyButtonVariant.Secondary,
                contentDescription = if (allOffline) "Alle Favoriten offline verfügbar" else "Alle Favoriten herunterladen",
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("In Favoriten suchen") },
                singleLine = true,
                leadingIcon = { Icon(phosphorIcon("magnifying-glass"), contentDescription = null, tint = Canopy.neutral500, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (query.isBlank()) null else {
                    {
                        CanopyIconButton(
                            icon = phosphorIcon("x"),
                            onClick = { onQueryChange("") },
                            size = 32.dp,
                            contentDescription = "Suche löschen",
                        )
                    }
                },
                shape = CanopyPillShape,
                modifier = Modifier.weight(1f),
            )
            var sortMenu by remember { mutableStateOf(false) }
            Box {
                CanopyIconButton(
                    icon = phosphorIcon("sliders-horizontal"),
                    onClick = { sortMenu = true },
                    shape = CircleShape,
                    variant = CanopyButtonVariant.Secondary,
                    contentDescription = "Sortieren und filtern",
                )
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    LikesSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = {
                                if (option == sort) {
                                    Icon(phosphorIcon("check"), contentDescription = null, tint = Canopy.accent)
                                }
                            },
                            onClick = { sortMenu = false; onSortChange(option) },
                        )
                    }
                    HorizontalDivider(color = Canopy.divider)
                    DropdownMenuItem(
                        text = { Text("Nur offline") },
                        leadingIcon = {
                            if (offlineOnly) Icon(phosphorIcon("check"), contentDescription = null, tint = Canopy.accent)
                        },
                        onClick = { sortMenu = false; onToggleOffline() },
                    )
                }
            }
        }
    }
}

/** The "Playlists" chevron row's own sub-view (was the Playlists chip's in-place
 * content) - the "Neue Playlist" action now lives here, next to the grid it
 * populates, instead of on the landing menu below an unrelated section. */
@Composable
private fun PlaylistsTab(
    uiState: LibraryUiState,
    onPlaylistClick: (String) -> Unit,
    onSavedPlaylistClick: (source: String, sourceId: String) -> Unit,
    onCreatePlaylistClick: () -> Unit,
) {
    val dimens = rememberResponsiveDimens()
    val playlistItems: List<LibraryPlaylistItem> =
        uiState.playlists.map { LibraryPlaylistItem.Local(it) } +
            uiState.savedPlaylists.map { LibraryPlaylistItem.Saved(it) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalChromeInset.current)) {
        when {
            uiState.isLoadingPlaylists -> item {
                CircularProgressIndicator(modifier = Modifier.padding(dimens.horizontalPadding), color = Canopy.accent)
            }
            playlistItems.isEmpty() -> item {
                EmptyState("Noch keine Playlists", dimens.horizontalPadding, dev.schlubbe.musicagent.R.drawable.dawn_empty_playlists)
            }
            else -> items(playlistItems.chunked(2), key = { row -> row.joinToString("|") { it.key } }) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = dimens.horizontalPadding)
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    row.forEach { item ->
                        Box(modifier = Modifier.weight(1f)) {
                            PlaylistGridCard(
                                item = item,
                                onClick = {
                                    when (item) {
                                        is LibraryPlaylistItem.Local -> onPlaylistClick(item.playlist.id)
                                        is LibraryPlaylistItem.Saved -> onSavedPlaylistClick(item.playlist.source, item.playlist.sourceId)
                                    }
                                },
                            )
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            CanopyButton(
                text = "Neue Playlist",
                onClick = onCreatePlaylistClick,
                variant = CanopyButtonVariant.Secondary,
                leadingIcon = phosphorIcon("plus"),
                block = true,
                modifier = Modifier.padding(horizontal = dimens.horizontalPadding).padding(top = 4.dp, bottom = 18.dp),
            )
        }
    }
}

@Composable
private fun FollowingTab(artists: List<FollowedArtistEntity>, onArtistClick: (FollowedArtistEntity) -> Unit) {
    val dimens = rememberResponsiveDimens()
    if (artists.isEmpty()) {
        Text(
            "Du folgst noch niemandem – tippe auf einer Künstlerseite auf „Folgen“.",
            color = Canopy.neutral500,
            modifier = Modifier.padding(dimens.horizontalPadding),
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalChromeInset.current)) {
        items(artists, key = { "${it.source}:${it.sourceId}" }) { artist ->
            ListItem(
                colors = ListItemDefaults.colors(containerColor = dawnContainer),
                leadingContent = {
                    Box(modifier = Modifier.clip(CircleShape)) {
                        TrackThumbnail(artist.thumbnailUrl, size = dimens.listThumbnail, seed = artist.name)
                    }
                },
                headlineContent = { Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text(if (BuildConfig.DAWN) "Künstler*in" else if (artist.source == "soundcloud") "SoundCloud" else "YT Music", color = Canopy.neutral500)
                },
                trailingContent = {
                    Icon(phosphorIcon("caret-right"), contentDescription = null, tint = Canopy.neutral500, modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.fillMaxWidth().clickable { onArtistClick(artist) },
            )
        }
    }
}

/** One row of the landing menu's quick-access card. [onClick] null renders a
 * disabled row with a "Bald verfügbar" pill instead of a chevron - used only by
 * "Folge ich", which has nowhere real to navigate to yet (see
 * [LibraryHomeContent]'s kdoc). */
@Composable
private fun QuickAccessRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    onClick: (() -> Unit)?,
) {
    val enabled = onClick != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (enabled) Canopy.accent100 else Canopy.neutral200),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) Canopy.accent800 else Canopy.neutral500,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) Canopy.text else Canopy.neutral500,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Canopy.neutral500,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (enabled) {
            Icon(
                phosphorIcon("caret-right"),
                contentDescription = null,
                tint = Canopy.neutral500,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Text(
                "Bald verfügbar",
                style = MaterialTheme.typography.labelMedium,
                color = Canopy.neutral500,
                modifier = Modifier
                    .clip(CanopyPillShape)
                    .border(1.dp, Canopy.divider, CanopyPillShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun RecentlyPlayedAvatar(track: TrackEntity, onClick: () -> Unit) {
    val dimens = rememberResponsiveDimens()
    Column(
        modifier = Modifier
            .width(dimens.resumeThumbnail + 6.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.clip(CircleShape)) {
            TrackThumbnail(track.thumbnailUrl, size = dimens.resumeThumbnail, seed = track.title)
        }
        Text(
            track.title,
            style = MaterialTheme.typography.labelSmall,
            color = Canopy.neutral500,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A real, duration-aware playback-history row - unlike the circular rail above,
 * this shows one row per recently-played track with an "artist · 3:24" subtitle,
 * plus the same kind of overflow menu the Downloads/Likes rows already offer. */
@Composable
private fun HistoryRow(
    track: TrackEntity,
    onClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onArtistClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val dimens = rememberResponsiveDimens()
    var menuExpanded by remember { mutableStateOf(false) }
    val subtitle = listOfNotNull(track.artist, formatTrackDuration(track.durationSec).takeIf { it.isNotEmpty() })
        .joinToString(" · ")
    ListItem(
        colors = ListItemDefaults.colors(containerColor = dawnContainer),
        leadingContent = { TrackThumbnail(track.thumbnailUrl, size = dimens.listThumbnail, seed = track.title) },
        headlineContent = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (subtitle.isBlank()) null else {
            { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Canopy.neutral500) }
        },
        trailingContent = {
            Box {
                CanopyIconButton(icon = phosphorIcon("dots-three"), onClick = { menuExpanded = true }, contentDescription = "Weitere Optionen")
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Zu Playlist hinzufügen") },
                        leadingIcon = { Icon(phosphorIcon("plus-circle"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { menuExpanded = false; onAddToPlaylistClick() },
                    )
                    dev.schlubbe.musicagent.ui.playlist.RemoveFromPlaylistMenuItem(track.toTrackResultDto(), onDismissMenu = { menuExpanded = false })
                    DropdownMenuItem(
                        text = { Text("Zur Warteschlange hinzufügen") },
                        leadingIcon = { Icon(phosphorIcon("list-plus"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { menuExpanded = false; onAddToQueueClick() },
                    )
                    DropdownMenuItem(
                        text = { Text("Zum Künstler") },
                        leadingIcon = { Icon(phosphorIcon("user-circle"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { menuExpanded = false; onArtistClick() },
                    )
                    DropdownMenuItem(
                        text = { Text("Teilen") },
                        leadingIcon = { Icon(phosphorIcon("share-network"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { menuExpanded = false; context.shareText(track.webpageUrl) },
                    )
                    DropdownMenuItem(
                        text = { Text("Aus Verlauf entfernen") },
                        leadingIcon = { Icon(phosphorIcon("trash"), contentDescription = null, tint = Canopy.accent) },
                        onClick = { menuExpanded = false; onRemove() },
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    )
}

private fun formatTrackDuration(sec: Int?): String {
    if (sec == null || sec <= 0) return ""
    return "%d:%02d".format(sec / 60, sec % 60)
}

private fun formatBytes(bytes: Long?): String {
    if (bytes == null || bytes <= 0) return ""
    return when {
        bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
        bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }
}

@Composable
private fun LibrarySubViewHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CanopyIconButton(icon = phosphorIcon("caret-left"), onClick = onBack, iconSize = 20.dp, contentDescription = "Zurück")
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun DownloadsTab(
    downloads: List<DownloadUiItem>,
    likedTrackIds: Set<String>,
    tagsByTrack: Map<String, List<String>>,
    filter: DownloadFilter,
    onDownloadPlayed: () -> Unit,
    viewModel: LibraryViewModel,
) {
    val dimens = rememberResponsiveDimens()
    val unfinished = remember(downloads) { downloads.filter { it.entity.state != DownloadState.COMPLETED } }
    val finished = remember(downloads, filter, likedTrackIds, tagsByTrack) { filter.apply(downloads, likedTrackIds, tagsByTrack) }
    val total = remember(downloads) { downloads.count { it.entity.state == DownloadState.COMPLETED } }
    val tagChips = remember(downloads, tagsByTrack) {
        TrackTags.top(downloads.filter { it.entity.state == DownloadState.COMPLETED }.mapNotNull { tagsByTrack[it.entity.trackId] })
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalChromeInset.current)) {
        if (total > 0) {
            item {
                Column(modifier = Modifier.padding(horizontal = dimens.horizontalPadding).padding(top = 4.dp, bottom = 10.dp)) {
                    Text(
                        if (filter.isFiltered) "${finished.size} von $total Titeln" else if (total == 1) "1 Titel" else "$total Titel",
                        style = MaterialTheme.typography.bodySmall,
                        color = Canopy.neutral500,
                    )
                    DownloadsSearchRow(filter = filter, onChange = viewModel::setDownloadsFilter, modifier = Modifier.padding(top = 12.dp))
                }
            }
            if (tagChips.isNotEmpty() || filter.tag != null) {
                item {
                    TagChips(
                        tags = tagChips,
                        selected = filter.tag,
                        onSelect = { viewModel.setDownloadsFilter(filter.copy(tag = it)) },
                        horizontalPadding = dimens.horizontalPadding,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }
            if (finished.isEmpty()) {
                item { Text("Keine Treffer", color = Canopy.neutral500, modifier = Modifier.padding(dimens.horizontalPadding)) }
            }
        }
        items(unfinished + finished, key = { it.entity.trackId }) { item ->
            DownloadRow(
                item = item,
                isLiked = item.entity.trackId in likedTrackIds,
                onClick = {
                    if (item.entity.state == DownloadState.COMPLETED) {
                        viewModel.playDownload(item)
                        onDownloadPlayed()
                    }
                },
                onLikeClick = { item.track?.let { viewModel.onDownloadLikeToggled(it.toTrackResultDto()) } },
                onAddToPlaylistClick = { item.track?.let { viewModel.onAddToPlaylistClicked(it.toTrackResultDto()) } },
                onAddToQueueClick = { item.track?.let { viewModel.onAddToQueueClicked(it.toTrackResultDto()) } },
                onArtistClick = { item.track?.let { viewModel.onTrackArtistClicked(it.toTrackResultDto()) } },
                onPauseClick = { viewModel.onPauseDownloadClicked(item.entity.trackId) },
                onResumeClick = { viewModel.onResumeDownloadClicked(item.entity.trackId) },
                onRetryClick = { viewModel.onRetryDownloadClicked(item.entity.trackId) },
            )
        }
    }
}

@Composable
private fun DownloadRow(
    item: DownloadUiItem,
    isLiked: Boolean,
    onClick: () -> Unit,
    onLikeClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onArtistClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    val analyzer = LocalTrackAnalyzer.current
    val entity = item.entity
    val track = item.track
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val dimens = rememberResponsiveDimens()
    var menuExpanded by remember { mutableStateOf(false) }
    // Falls back to the persisted percentage (from a prior run, or right before the
    // first live WorkManager progress event arrives) instead of always starting the
    // bar at 0 - matters most for PAUSED, which has no live progress at all.
    val displayPct = item.livePct ?: entity.progressPct

    ListItem(
        colors = ListItemDefaults.colors(containerColor = dawnContainer),
        leadingContent = { TrackThumbnail(track?.thumbnailUrl, size = dimens.listThumbnail, seed = track?.title ?: entity.trackId) },
        headlineContent = {
            Text(track?.title ?: entity.trackId, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            when (entity.state) {
                DownloadState.DOWNLOADING, DownloadState.PAUSED -> Column {
                    Box(
                        modifier = Modifier
                            .width(130.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Canopy.neutral800),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(displayPct / 100f)
                                .height(4.dp)
                                .background(Canopy.accent),
                        )
                    }
                    val sizeText = when {
                        entity.state == DownloadState.PAUSED -> "Pausiert · $displayPct%"
                        entity.totalBytes != null -> "${formatBytes(entity.bytesDownloaded)} / ${formatBytes(entity.totalBytes)}"
                        else -> "$displayPct%"
                    }
                    Text(
                        sizeText,
                        color = Canopy.neutral500,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                DownloadState.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        phosphorIcon("warning-circle"),
                        contentDescription = null,
                        tint = Canopy.neutral500,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        "Fehlgeschlagen",
                        color = Canopy.neutral500,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                DownloadState.COMPLETED -> {
                    val subtitle = listOfNotNull(
                        track?.artist ?: "Heruntergeladen",
                        formatBytes(entity.totalBytes).takeIf { it.isNotEmpty() }
                    ).joinToString(" · ")
                    Text(
                        subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Canopy.neutral500,
                    )
                }
                DownloadState.QUEUED -> Text("Wartet...", fontStyle = FontStyle.Italic, color = Canopy.neutral500)
            }
        },
        trailingContent = when (entity.state) {
            DownloadState.COMPLETED -> if (track == null) null else {
                {
                Row {
                    CanopyIconButton(
                        icon = phosphorIcon("heart", filled = isLiked),
                        onClick = {
                            haptic.performHapticFeedback(if (isLiked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                            onLikeClick()
                        },
                        contentDescription = if (isLiked) "Gefällt mir entfernen" else "Gefällt mir",
                        tint = if (isLiked) Canopy.like else null,
                    )
                    Box {
                        CanopyIconButton(icon = phosphorIcon("dots-three"), onClick = { menuExpanded = true }, contentDescription = "Weitere Optionen")
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (item.entity.state == dev.schlubbe.musicagent.data.local.entity.DownloadState.COMPLETED) {
                                AnalyzeMenuItem { menuExpanded = false; analyzer.analyzeIds(listOf(item.entity.trackId)) }
                            }
                            DropdownMenuItem(
                                text = { Text("Zu Playlist hinzufügen") },
                                leadingIcon = { Icon(phosphorIcon("plus-circle"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; onAddToPlaylistClick() },
                            )
                            item.track?.let { dev.schlubbe.musicagent.ui.playlist.RemoveFromPlaylistMenuItem(it.toTrackResultDto(), onDismissMenu = { menuExpanded = false }) }
                            DropdownMenuItem(
                                text = { Text("Zur Warteschlange hinzufügen") },
                                leadingIcon = { Icon(phosphorIcon("list-plus"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; onAddToQueueClick() },
                            )
                            DropdownMenuItem(
                                text = { Text("Zum Künstler") },
                                leadingIcon = { Icon(phosphorIcon("user-circle"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; onArtistClick() },
                            )
                            DropdownMenuItem(
                                text = { Text("Teilen") },
                                leadingIcon = { Icon(phosphorIcon("share-network"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; context.shareText(track.webpageUrl) },
                            )
                        }
                    }
                }
                }
            }
            DownloadState.DOWNLOADING -> {
                { CanopyIconButton(icon = phosphorIcon("pause"), onClick = onPauseClick, contentDescription = "Download pausieren") }
            }
            DownloadState.PAUSED -> {
                { CanopyIconButton(icon = phosphorIcon("play"), onClick = onResumeClick, contentDescription = "Download fortsetzen") }
            }
            DownloadState.FAILED -> {
                { CanopyIconButton(icon = phosphorIcon("arrow-clockwise"), onClick = onRetryClick, contentDescription = "Erneut versuchen") }
            }
            DownloadState.QUEUED -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = entity.state == DownloadState.COMPLETED, onClick = onClick),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LikeRow(
    like: LikeOutDto,
    isDownloaded: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onUnlikeClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onAddToQueueClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onArtistClick: (String) -> Unit,
) {
    val analyzer = LocalTrackAnalyzer.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val dimens = rememberResponsiveDimens()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onAddToQueueClick()
                Toast.makeText(context, "Zur Warteschlange hinzugefügt", Toast.LENGTH_SHORT).show()
            }
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        backgroundContent = { dev.schlubbe.musicagent.ui.components.QueueSwipeBackdrop(dismissState) },
    ) {
        var menuExpanded by remember { mutableStateOf(false) }
        ListItem(
            colors = ListItemDefaults.colors(containerColor = dawnContainer),
            leadingContent = { TrackThumbnail(like.track.thumbnailUrl, size = dimens.listThumbnail, seed = like.track.title) },
            headlineContent = {
                Text(
                    like.track.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isPlaying) Canopy.accent else Canopy.text,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else null,
                )
            },
            supportingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isDownloaded) {
                        Icon(
                            phosphorIcon("download-simple", filled = true),
                            contentDescription = "Offline verfügbar",
                            tint = Canopy.accent,
                            modifier = Modifier.padding(end = 4.dp).size(13.dp),
                        )
                    }
                    Text(like.track.artist ?: like.track.source, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Canopy.neutral500)
                }
            },
            trailingContent = {
                Row {
                    CanopyIconButton(
                        icon = phosphorIcon("heart", filled = true),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
                            onUnlikeClick()
                        },
                        contentDescription = "Gefällt mir entfernen",
                        tint = Canopy.like,
                    )
                    Box {
                        CanopyIconButton(icon = phosphorIcon("dots-three"), onClick = { menuExpanded = true }, contentDescription = "Weitere Optionen")
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (isDownloaded) {
                                AnalyzeMenuItem { menuExpanded = false; analyzer.analyzeIds(listOf(like.track.trackKey())) }
                            }
                            DropdownMenuItem(
                                text = { Text("Zu Playlist hinzufügen") },
                                leadingIcon = { Icon(phosphorIcon("plus-circle"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; onAddToPlaylistClick() },
                            )
                            dev.schlubbe.musicagent.ui.playlist.RemoveFromPlaylistMenuItem(like.track.toTrackResultDto(), onDismissMenu = { menuExpanded = false })
                            DropdownMenuItem(
                                text = { Text("Zur Warteschlange hinzufügen") },
                                leadingIcon = { Icon(phosphorIcon("list-plus"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; onAddToQueueClick() },
                            )
                            DropdownMenuItem(
                                text = { Text(if (isDownloaded) "Download entfernen" else "Herunterladen") },
                                leadingIcon = {
                                    Icon(phosphorIcon(if (isDownloaded) "trash" else "download-simple"), contentDescription = null, tint = Canopy.accent)
                                },
                                onClick = { menuExpanded = false; onDownloadClick() },
                            )
                            DropdownMenuItem(
                                text = { Text("Nicht mehr gefällt mir") },
                                leadingIcon = { Icon(phosphorIcon("heart", filled = true), contentDescription = null, tint = Canopy.like) },
                                onClick = { menuExpanded = false; onUnlikeClick() },
                            )
                            DropdownMenuItem(
                                text = { Text("Zum Künstler") },
                                leadingIcon = { Icon(phosphorIcon("user-circle"), contentDescription = null, tint = Canopy.accent) },
                                onClick = {
                                    menuExpanded = false
                                    like.track.artist?.let(onArtistClick)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Teilen") },
                                leadingIcon = { Icon(phosphorIcon("share-network"), contentDescription = null, tint = Canopy.accent) },
                                onClick = { menuExpanded = false; context.shareText(like.track.webpageUrl) },
                            )
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
        )
    }
}

/** Either a locally-created playlist (Room, editable, no remote origin) or a
 * public SoundCloud/YouTube playlist the user liked from Search (see
 * SavedPlaylistRepository) - merged into one list per the chosen "Playlists"
 * chip UX (a small badge in the card's meta line to tell them apart, rather
 * than a separate tab). */
private sealed class LibraryPlaylistItem {
    abstract val key: String
    data class Local(val playlist: PlaylistOutDto) : LibraryPlaylistItem() {
        override val key = "local:${playlist.id}"
    }
    data class Saved(val playlist: SavedPlaylistEntity) : LibraryPlaylistItem() {
        override val key = "saved:${playlist.source}:${playlist.sourceId}"
    }
}

/** The design's 2-column playlist card: a square cover, then title + meta.
 * Local (Room) playlists have no real artwork at all, so - per the accent-color
 * system [dev.schlubbe.musicagent.ui.theme.accentColorFor]'s own doc, which
 * names "Library's playlist cards" as one of its four agreeing call sites -
 * they show the flat accent block + stack icon rather than a generated tile.
 * Saved (remote) playlists do have a real thumbnail, so they use
 * [TrackThumbnail] with the title as a generated-artwork fallback seed.
 *
 * The design's offline pill (bottom-left, frosted, "Offline") needs a per-
 * playlist downloaded-track count that no repository exposed to this
 * ViewModel provides (PlaylistOutDto only carries a trackCount int, not track
 * ids, so it can't be intersected with the downloads table) - omitted rather
 * than invented; see the task report. */
@Composable
private fun PlaylistGridCard(item: LibraryPlaylistItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CanopyShapes.medium)
            .background(Canopy.surface)
            .border(1.dp, Canopy.divider, CanopyShapes.medium)
            .clickable(onClick = onClick),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val coverSize = maxWidth
            when (item) {
                is LibraryPlaylistItem.Local -> Box(
                    modifier = Modifier
                        .size(coverSize)
                        .background(accentColorFor(item.playlist.accentColorKey, item.playlist.id)),
                    contentAlignment = Alignment.Center,
                ) {
                    val cover = item.playlist.coverPath
                    val firstThumb = item.playlist.firstThumbnailUrl
                    if (cover != null || firstThumb != null) {
                        coil.compose.AsyncImage(
                            model = cover?.let { java.io.File(it) } ?: firstThumb,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            phosphorIcon("stack"),
                            contentDescription = null,
                            tint = Canopy.text,
                            modifier = Modifier.size(coverSize * 0.22f),
                        )
                    }
                }
                is LibraryPlaylistItem.Saved -> TrackThumbnail(
                    item.playlist.thumbnailUrl,
                    size = coverSize,
                    seed = item.playlist.title,
                )
            }
        }
        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            val title = when (item) {
                is LibraryPlaylistItem.Local -> item.playlist.name
                is LibraryPlaylistItem.Saved -> item.playlist.title
            }
            val meta = when (item) {
                // "Gespeichert" reads correctly here: local playlists live on-device
                // in Room, so they're inherently "saved" - not a fabricated status.
                is LibraryPlaylistItem.Local -> "${item.playlist.trackCount} Titel · Gespeichert"
                is LibraryPlaylistItem.Saved -> {
                    val sourceLabel = if (BuildConfig.DAWN) null else if (item.playlist.source == "soundcloud") "SoundCloud" else "YT Music"
                    listOfNotNull(item.playlist.trackCount?.let { "$it Titel" }, sourceLabel).joinToString(" · ")
                }
            }
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = Canopy.neutral500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neue Playlist") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist-Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) {
                Text("Erstellen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        },
    )
}
