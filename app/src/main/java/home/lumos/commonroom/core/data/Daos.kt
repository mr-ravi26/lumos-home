package home.lumos.commonroom.core.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {
    @Query("SELECT * FROM family_members ORDER BY position, id") fun members(): Flow<List<FamilyMember>>
    @Upsert suspend fun saveMember(member: FamilyMember)
    @Upsert suspend fun saveMembers(members: List<FamilyMember>)
    @Delete suspend fun deleteMember(member: FamilyMember)
    @Query("SELECT * FROM profiles ORDER BY id") fun profiles(): Flow<List<Profile>>
    @Upsert suspend fun saveProfile(profile: Profile)
    @Delete suspend fun deleteProfile(profile: Profile)
}

@Dao
interface SceneDao {
    @Query("SELECT * FROM scenes ORDER BY position, name") fun scenes(): Flow<List<Scene>>
    @Query("SELECT * FROM scenes WHERE id = :id") suspend fun scene(id: String): Scene?
    @Upsert suspend fun save(scene: Scene)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seed(scenes: List<Scene>)
}

@Dao
interface GalleryDao {
    @Query("SELECT * FROM artworks ORDER BY takenAt IS NULL, takenAt, id") fun artworks(): Flow<List<Artwork>>
    @Query("SELECT * FROM artworks WHERE favourite = 1 ORDER BY takenAt IS NULL, takenAt, id")
    fun favourites(): Flow<List<Artwork>>
    @Query(
        "SELECT a.* FROM artworks a JOIN album_artworks x ON x.artworkId = a.id " +
            "WHERE x.albumId = :albumId ORDER BY x.position",
    )
    fun inAlbum(albumId: Long): Flow<List<Artwork>>
    /** IGNORE keeps favourites and captions when a folder is indexed again. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun index(artworks: List<Artwork>): List<Long>
    @Upsert suspend fun save(artwork: Artwork)
    @Query("UPDATE artworks SET missing = :missing WHERE id = :id") suspend fun setMissing(id: Long, missing: Boolean)
    @Query("SELECT * FROM albums ORDER BY position, name") fun albums(): Flow<List<Album>>
    @Insert suspend fun createAlbum(album: Album): Long
    @Upsert suspend fun saveAlbum(album: Album)
    @Delete suspend fun deleteAlbum(album: Album)
    @Query("DELETE FROM album_artworks WHERE albumId = :albumId") suspend fun clearAlbum(albumId: Long)
    @Insert suspend fun addToAlbum(items: List<AlbumArtwork>)

    @Transaction
    suspend fun setAlbumContents(albumId: Long, artworkIds: List<Long>) {
        clearAlbum(albumId)
        addToAlbum(artworkIds.distinct().mapIndexed { i, id -> AlbumArtwork(albumId, id, i) })
    }
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE") fun tracks(): Flow<List<Track>>
    @Query("SELECT * FROM tracks WHERE favourite = 1 ORDER BY title COLLATE NOCASE") fun favourites(): Flow<List<Track>>
    @Query("SELECT * FROM tracks WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun recent(limit: Int = 50): Flow<List<Track>>
    @Query("SELECT t.* FROM tracks t JOIN playlist_tracks p ON p.trackId = t.id WHERE p.playlistId = :id ORDER BY p.position")
    suspend fun tracksIn(id: Long): List<Track>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun index(tracks: List<Track>): List<Long>
    @Upsert suspend fun save(track: Track)
    @Query("UPDATE tracks SET lastPlayedAt = :at WHERE id = :id") suspend fun markPlayed(id: Long, at: Long)
    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE") fun playlists(): Flow<List<Playlist>>
    @Insert suspend fun createPlaylist(playlist: Playlist): Long
    @Upsert suspend fun savePlaylist(playlist: Playlist)
    @Delete suspend fun deletePlaylist(playlist: Playlist)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id") suspend fun clearPlaylist(id: Long)
    @Insert suspend fun addToPlaylist(items: List<PlaylistTrack>)

    @Transaction
    suspend fun setPlaylistContents(id: Long, trackIds: List<Long>) {
        clearPlaylist(id)
        addToPlaylist(trackIds.mapIndexed { i, track -> PlaylistTrack(playlistId = id, trackId = track, position = i) })
    }
}

@Dao
interface LauncherDao {
    @Query("SELECT * FROM app_shortcuts ORDER BY position") fun shortcuts(): Flow<List<AppShortcut>>
    @Upsert suspend fun saveShortcuts(shortcuts: List<AppShortcut>)
    @Query("DELETE FROM app_shortcuts WHERE packageName = :packageName") suspend fun removeShortcut(packageName: String)
    @Query("SELECT * FROM widgets") fun widgets(): Flow<List<WidgetConfig>>
    @Upsert suspend fun saveWidget(widget: WidgetConfig)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedWidgets(widgets: List<WidgetConfig>)
    @Query("SELECT * FROM spells ORDER BY position") fun spells(): Flow<List<SpellMapping>>
    @Upsert suspend fun saveSpell(spell: SpellMapping)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seedSpells(spells: List<SpellMapping>)
    /** Renames a shortcut only if the family has not renamed it themselves. */
    @Query("UPDATE spells SET plainLabel = :label WHERE actionId = :id AND plainLabel = :old") suspend fun renameSpell(id: String, old: String, label: String)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY position, id") fun routines(): Flow<List<Routine>>
    @Upsert suspend fun save(routine: Routine)
    @Delete suspend fun delete(routine: Routine)
    @Query("SELECT COUNT(*) FROM routines") suspend fun count(): Int
    @Insert suspend fun insertAll(routines: List<Routine>)
    @Query("SELECT * FROM reminders ORDER BY dueAt") fun reminders(): Flow<List<Reminder>>
    @Upsert suspend fun saveReminder(reminder: Reminder)
    @Delete suspend fun deleteReminder(reminder: Reminder)
}
