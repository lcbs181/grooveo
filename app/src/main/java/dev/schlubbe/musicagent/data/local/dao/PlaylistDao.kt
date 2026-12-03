package dev.schlubbe.musicagent.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import dev.schlubbe.musicagent.data.local.entity.PlaylistEntity

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    val trackCount: Int,
    // first song's cover, the fallback when the playlist has no own picture
    val firstThumbnailUrl: String? = null,
)

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT playlists.*, (
            SELECT COUNT(*) FROM playlist_tracks WHERE playlist_tracks.playlistId = playlists.id
        ) AS trackCount, (
            SELECT thumbnailUrl FROM playlist_tracks
            WHERE playlist_tracks.playlistId = playlists.id AND thumbnailUrl IS NOT NULL
            ORDER BY position LIMIT 1
        ) AS firstThumbnailUrl
        FROM playlists ORDER BY createdAt DESC
        """,
    )
    suspend fun getAllWithCounts(): List<PlaylistWithCount>

    @Query(
        """
        SELECT playlists.*, (
            SELECT COUNT(*) FROM playlist_tracks WHERE playlist_tracks.playlistId = playlists.id
        ) AS trackCount, (
            SELECT thumbnailUrl FROM playlist_tracks
            WHERE playlist_tracks.playlistId = playlists.id AND thumbnailUrl IS NOT NULL
            ORDER BY position LIMIT 1
        ) AS firstThumbnailUrl
        FROM playlists WHERE id = :id
        """,
    )
    suspend fun getByIdWithCount(id: String): PlaylistWithCount?

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getById(id: String): PlaylistEntity?

    @Insert
    suspend fun insert(playlist: PlaylistEntity)

    @Query(
        """
        UPDATE playlists
        SET name = :name, description = :description, accentColorKey = :accentColorKey, moodTags = :moodTags
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(id: String, name: String, description: String?, accentColorKey: String?, moodTags: String?)

    @Query("UPDATE playlists SET coverPath = :coverPath WHERE id = :id")
    suspend fun updateCover(id: String, coverPath: String?)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: String)
}
