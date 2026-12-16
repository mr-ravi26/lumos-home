package home.lumos.commonroom.core.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProfileType { ADULT, CHILD, GUEST }
enum class CropMode { FIT, FILL, BLURRED_FILL }
enum class SourceType { BUNDLED, LOCAL, PROVIDER }
enum class RepeatSetting { OFF, ONE, ALL }
enum class Repeats(val label: String) { NEVER("Never"), DAILY("Every day"), WEEKLY("Every week"), MONTHLY("Every month"), YEARLY("Every year") }
enum class WidgetPosition { TOP_START, TOP_END, BOTTOM_START, BOTTOM_END }

@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: ProfileType,
    val sceneId: String? = null,
    val playlistId: Long? = null,
    val largeFocusTargets: Boolean = false,
)

@Entity(
    tableName = "family_members",
    foreignKeys = [ForeignKey(Profile::class, ["id"], ["profileId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("profileId")],
)
data class FamilyMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val avatarUri: String? = null,
    val roleLabel: String? = null,
    val profileId: Long? = null,
    val position: Int = 0,
)

/** Bundled scenes use stable string ids so that routines survive an app upgrade. */
@Entity(tableName = "scenes")
data class Scene(
    @PrimaryKey val id: String,
    val name: String,
    val artworkId: Long? = null,
    val backgroundColor: Long,
    val accentColor: Long,
    val effect: String? = null,
    val playlistId: Long? = null,
    val position: Int = 0,
)

@Entity(tableName = "artworks", indices = [Index("uri", unique = true), Index("takenAt")])
data class Artwork(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val sourceType: SourceType,
    val width: Int = 0,
    val height: Int = 0,
    val cropMode: CropMode = CropMode.BLURRED_FILL,
    val favourite: Boolean = false,
    val caption: String? = null,
    val takenAt: Long? = null,
    /** Set when the file was moved or access was revoked (GAL-06). */
    val missing: Boolean = false,
)

@Entity(tableName = "albums")
data class Album(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int = 0,
)

@Entity(
    tableName = "album_artworks",
    primaryKeys = ["albumId", "artworkId"],
    foreignKeys = [
        ForeignKey(Album::class, ["id"], ["albumId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Artwork::class, ["id"], ["artworkId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("artworkId")],
)
data class AlbumArtwork(val albumId: Long, val artworkId: Long, val position: Int)

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shuffle: Boolean = false,
    val repeat: RepeatSetting = RepeatSetting.ALL,
    val autoplay: Boolean = false,
)

@Entity(tableName = "tracks", indices = [Index("uri", unique = true)])
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val sourceType: SourceType,
    val title: String,
    val artist: String? = null,
    val durationMs: Long = 0,
    val favourite: Boolean = false,
    val lastPlayedAt: Long? = null,
    val missing: Boolean = false,
)

/** Uses its own key because a playlist may contain the same track twice. */
@Entity(
    tableName = "playlist_tracks",
    foreignKeys = [
        ForeignKey(Playlist::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Track::class, ["id"], ["trackId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("playlistId"), Index("trackId")],
)
data class PlaylistTrack(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
)

@Entity(tableName = "app_shortcuts")
data class AppShortcut(
    @PrimaryKey val packageName: String,
    val labelOverride: String? = null,
    val category: String? = null,
    val favourite: Boolean = false,
    val hidden: Boolean = false,
    val position: Int = 0,
)

@Entity(tableName = "widgets")
data class WidgetConfig(
    @PrimaryKey val id: String,
    val visible: Boolean,
    val position: WidgetPosition,
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean = false,
    /** Minutes after local midnight; null means manual activation only. */
    val startMinute: Int? = null,
    /** Bit 0 is Monday, bit 6 is Sunday. */
    val daysMask: Int = 0x7F,
    val sceneId: String? = null,
    val playlistId: Long? = null,
    /** False by default: a routine never starts audio unless configured (AUT-04). */
    val startAudio: Boolean = false,
    val volumePercent: Int? = null,
    val artMode: Boolean = false,
    val showDock: Boolean = true,
    val position: Int = 0,
)

@Entity(tableName = "spells")
data class SpellMapping(
    @PrimaryKey val actionId: String,
    val label: String,
    val plainLabel: String,
    val keyCode: Int? = null,
    val longPress: Boolean = false,
    val enabled: Boolean = true,
    val position: Int = 0,
)

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** The time first chosen; repeats are counted from here. */
    val startAt: Long,
    val dueAt: Long,
    val repeats: Repeats = Repeats.NEVER,
    /** Set when someone answered "later". */
    val snoozedUntil: Long? = null,
)
