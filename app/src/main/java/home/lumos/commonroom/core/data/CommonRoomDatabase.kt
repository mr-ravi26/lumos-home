package home.lumos.commonroom.core.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Profile::class, FamilyMember::class, Scene::class, Artwork::class, Album::class, AlbumArtwork::class,
        Playlist::class, Track::class, PlaylistTrack::class, AppShortcut::class, WidgetConfig::class,
        Routine::class, SpellMapping::class, Reminder::class,
    ],
    version = 2,
)
abstract class CommonRoomDatabase : RoomDatabase() {
    abstract fun family(): FamilyDao
    abstract fun scenes(): SceneDao
    abstract fun gallery(): GalleryDao
    abstract fun music(): MusicDao
    abstract fun launcher(): LauncherDao
    abstract fun routines(): RoutineDao

    companion object {
        /** Version 1 had a reminders table that no screen ever wrote to, so there is nothing in it to keep. */
        private val REMINDERS = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE reminders")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `startAt` INTEGER NOT NULL, " +
                        "`dueAt` INTEGER NOT NULL, `repeats` TEXT NOT NULL, `snoozedUntil` INTEGER)",
                )
            }
        }

        fun create(context: Context): CommonRoomDatabase =
            Room.databaseBuilder(context.applicationContext, CommonRoomDatabase::class.java, "common-room.db").addMigrations(REMINDERS).build()
    }
}
