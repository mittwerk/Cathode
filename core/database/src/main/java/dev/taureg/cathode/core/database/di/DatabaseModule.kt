/*
 * Copyright (c) 2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.taureg.cathode.core.database.CathodeDatabase
import dev.taureg.cathode.core.database.CommentDao
import dev.taureg.cathode.core.database.PlaylistDao
import dev.taureg.cathode.core.database.R
import dev.taureg.cathode.core.database.RemoteKeyDao
import dev.taureg.cathode.core.database.SubscriptionDao
import dev.taureg.cathode.core.database.VideoDao
import dev.taureg.cathode.core.database.VideoDetailsDao
import androidx.room.migration.Migration
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DB_NAME = "cathode_db"
    const val WATCH_LATER_PLAYLIST_ID = 1L

    internal val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE video_details ADD COLUMN playbackPosition INTEGER NOT NULL DEFAULT 0")
        }
    }

    internal val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE video_details ADD COLUMN lastWatchedAt INTEGER NOT NULL DEFAULT 0")
        }
    }

    internal val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP INDEX IF EXISTS `index_video_details_lastWatchedAt`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_details_lastWatchedAt` ON `video_details` (`lastWatchedAt` DESC)")
        }
    }

    internal val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE video_details ADD COLUMN likes INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE video_details ADD COLUMN dislikes INTEGER NOT NULL DEFAULT 0")
        }
    }

    internal val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subscriptions` (
                    `channelHandle` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL,
                    `avatarUrl` TEXT,
                    `bannerUrl` TEXT,
                    `description` TEXT NOT NULL,
                    `followersCount` INTEGER NOT NULL,
                    `host` TEXT,
                    `url` TEXT,
                    `subscribedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`channelHandle`)
                )
                """.trimIndent()
            )
            db.execSQL("ALTER TABLE video_details ADD COLUMN channelHandle TEXT")
            db.execSQL("ALTER TABLE videos ADD COLUMN channelHandle TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_videos_channelHandle` ON `videos` (`channelHandle`)")
        }
    }

    private fun seedWatchLaterPlaylist(db: SupportSQLiteDatabase, context: Context) {
        val now = System.currentTimeMillis()
        val defaultTitle = context.getString(R.string.playlist_watch_later)
        db.execSQL(
            "INSERT OR IGNORE INTO playlists (id, title, description, isLocalOnly, createdAt, updatedAt) VALUES (?, ?, '', 1, ?, ?)",
            arrayOf<Any>(WATCH_LATER_PLAYLIST_ID, defaultTitle, now, now)
        )
    }

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): CathodeDatabase =
        Room.databaseBuilder(
            context,
            CathodeDatabase::class.java,
            DB_NAME,
        )
            .addMigrations(
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedWatchLaterPlaylist(db, context)
                }

                override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                    super.onDestructiveMigration(db)
                    seedWatchLaterPlaylist(db, context)
                }

                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    seedWatchLaterPlaylist(db, context)
                }
            })
            .build()

    @Provides
    @Singleton
    fun provideVideoDao(database: CathodeDatabase): VideoDao = database.videoDao

    @Provides
    @Singleton
    fun provideRemoteKeyDao(database: CathodeDatabase): RemoteKeyDao = database.remoteKeyDao

    @Provides
    @Singleton
    fun provideCommentDao(database: CathodeDatabase): CommentDao = database.commentDao

    @Provides
    @Singleton
    fun provideVideoDetailsDao(database: CathodeDatabase): VideoDetailsDao =
        database.videoDetailsDao

    @Provides
    @Singleton
    fun providePlaylistDao(database: CathodeDatabase): PlaylistDao = database.playlistDao

    @Provides
    @Singleton
    fun provideSubscriptionDao(database: CathodeDatabase): SubscriptionDao =
        database.subscriptionDao
}
