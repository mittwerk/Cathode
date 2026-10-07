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

package dev.taureg.cathode.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.database.di.DatabaseModule
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {

    @Test
    fun migration8To9_addsPlaybackPositionColumnWithDefaultZero() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("test_migration_8_9.db")
        dbFile.delete()

        // Create version 8 schema for video_details
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(8) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `video_details` (
                                `uuid` TEXT NOT NULL,
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `durationText` TEXT NOT NULL,
                                `viewsCount` TEXT NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `authorName` TEXT NOT NULL,
                                `authorAvatarUrl` TEXT,
                                `thumbnailUrl` TEXT NOT NULL,
                                `streamUrl` TEXT,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                    }
                })
                .build()
        )

        val db = helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO video_details (`uuid`, `id`, `title`, `description`, `durationText`, `viewsCount`, `publishedAt`, `authorName`, `thumbnailUrl`)
            VALUES ('v-1', 101, 'Title', 'Desc', '10:00', '1K', '2026-01-01', 'Author', 'thumb.jpg')
            """.trimIndent()
        )

        // Execute migration 8 -> 9
        DatabaseModule.MIGRATION_8_9.migrate(db)

        // Verify column exists and has default value 0
        val cursor = db.query("SELECT uuid, playbackPosition FROM video_details WHERE uuid = 'v-1'")
        cursor.moveToFirst() shouldBe true
        cursor.getString(0) shouldBe "v-1"
        cursor.getLong(1) shouldBe 0L
        cursor.close()

        // Verify column can be updated
        db.execSQL("UPDATE video_details SET playbackPosition = 45000 WHERE uuid = 'v-1'")
        val updatedCursor =
            db.query("SELECT playbackPosition FROM video_details WHERE uuid = 'v-1'")
        updatedCursor.moveToFirst() shouldBe true
        updatedCursor.getLong(0) shouldBe 45000L
        updatedCursor.close()

        db.close()
        dbFile.delete()
    }

    @Test
    fun migration9To10_addsLastWatchedAtColumnWithDefaultZero() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("test_migration_9_10.db")
        dbFile.delete()

        // Create version 9 schema for video_details
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(9) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `video_details` (
                                `uuid` TEXT NOT NULL,
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `durationText` TEXT NOT NULL,
                                `viewsCount` TEXT NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `authorName` TEXT NOT NULL,
                                `authorAvatarUrl` TEXT,
                                `thumbnailUrl` TEXT NOT NULL,
                                `streamUrl` TEXT,
                                `playbackPosition` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                    }
                })
                .build()
        )

        val db = helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO video_details (`uuid`, `id`, `title`, `description`, `durationText`, `viewsCount`, `publishedAt`, `authorName`, `thumbnailUrl`, `playbackPosition`)
            VALUES ('v-10', 102, 'Title 10', 'Desc 10', '05:00', '2K', '2026-02-01', 'Author 10', 'thumb10.jpg', 12345)
            """.trimIndent()
        )

        // Execute migration 9 -> 10
        DatabaseModule.MIGRATION_9_10.migrate(db)

        // Verify column exists and has default value 0
        val cursor =
            db.query("SELECT uuid, playbackPosition, lastWatchedAt FROM video_details WHERE uuid = 'v-10'")
        cursor.moveToFirst() shouldBe true
        cursor.getString(0) shouldBe "v-10"
        cursor.getLong(1) shouldBe 12345L
        cursor.getLong(2) shouldBe 0L
        cursor.close()

        // Verify column can be updated
        val now = System.currentTimeMillis()
        db.execSQL("UPDATE video_details SET lastWatchedAt = $now WHERE uuid = 'v-10'")
        val updatedCursor = db.query("SELECT lastWatchedAt FROM video_details WHERE uuid = 'v-10'")
        updatedCursor.moveToFirst() shouldBe true
        updatedCursor.getLong(0) shouldBe now
        updatedCursor.close()

        db.close()
        dbFile.delete()
    }

    @Test
    fun migration10To11_createsIndexOnLastWatchedAt() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("test_migration_10_11.db")
        dbFile.delete()

        // Create version 10 schema for video_details
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(10) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `video_details` (
                                `uuid` TEXT NOT NULL,
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `durationText` TEXT NOT NULL,
                                `viewsCount` TEXT NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `authorName` TEXT NOT NULL,
                                `authorAvatarUrl` TEXT,
                                `thumbnailUrl` TEXT NOT NULL,
                                `streamUrl` TEXT,
                                `playbackPosition` INTEGER NOT NULL DEFAULT 0,
                                `lastWatchedAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                    }
                })
                .build()
        )

        val db = helper.writableDatabase

        // Execute migration 10 -> 11
        DatabaseModule.MIGRATION_10_11.migrate(db)

        // Verify index exists with DESC order matching entity schema
        val cursor =
            db.query("SELECT name, sql FROM sqlite_master WHERE type = 'index' AND name = 'index_video_details_lastWatchedAt'")
        cursor.moveToFirst() shouldBe true
        cursor.getString(0) shouldBe "index_video_details_lastWatchedAt"
        cursor.getString(1).contains("DESC", ignoreCase = true) shouldBe true
        cursor.close()

        db.close()
        dbFile.delete()
    }

    @Test
    fun migration11To12_addsLikesAndDislikesColumns() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("test_migration_11_12.db")
        dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(11) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `video_details` (
                                `uuid` TEXT NOT NULL,
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `durationText` TEXT NOT NULL,
                                `viewsCount` TEXT NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `authorName` TEXT NOT NULL,
                                `authorAvatarUrl` TEXT,
                                `thumbnailUrl` TEXT NOT NULL,
                                `streamUrl` TEXT,
                                `playbackPosition` INTEGER NOT NULL DEFAULT 0,
                                `lastWatchedAt` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                    }
                })
                .build()
        )

        val db = helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO video_details (`uuid`, `id`, `title`, `description`, `durationText`, `viewsCount`, `publishedAt`, `authorName`, `thumbnailUrl`)
            VALUES ('v-11', 111, 'Title 11', 'Desc 11', '03:00', '500', '2026-03-01', 'Author 11', 'thumb11.jpg')
            """.trimIndent()
        )

        DatabaseModule.MIGRATION_11_12.migrate(db)

        val cursor = db.query("SELECT uuid, likes, dislikes FROM video_details WHERE uuid = 'v-11'")
        cursor.moveToFirst() shouldBe true
        cursor.getString(0) shouldBe "v-11"
        cursor.getLong(1) shouldBe 0L
        cursor.getLong(2) shouldBe 0L
        cursor.close()

        db.close()
        dbFile.delete()
    }

    @Test
    fun migration12To13_addsSubscriptionsTableAndChannelHandleColumns() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbFile = context.getDatabasePath("test_migration_12_13.db")
        dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `video_details` (
                                `uuid` TEXT NOT NULL,
                                `id` INTEGER NOT NULL,
                                `title` TEXT NOT NULL,
                                `description` TEXT NOT NULL,
                                `durationText` TEXT NOT NULL,
                                `viewsCount` TEXT NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `authorName` TEXT NOT NULL,
                                `authorAvatarUrl` TEXT,
                                `thumbnailUrl` TEXT NOT NULL,
                                `streamUrl` TEXT,
                                `playbackPosition` INTEGER NOT NULL DEFAULT 0,
                                `lastWatchedAt` INTEGER NOT NULL DEFAULT 0,
                                `likes` INTEGER NOT NULL DEFAULT 0,
                                `dislikes` INTEGER NOT NULL DEFAULT 0,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `videos` (
                                `uuid` TEXT NOT NULL,
                                `name` TEXT NOT NULL,
                                `duration` INTEGER NOT NULL,
                                `thumbnailPath` TEXT NOT NULL,
                                `views` INTEGER NOT NULL,
                                `publishedAt` TEXT NOT NULL,
                                `channelDisplayName` TEXT NOT NULL,
                                `channelAvatarUrl` TEXT,
                                PRIMARY KEY(`uuid`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) {
                    }
                })
                .build()
        )

        val db = helper.writableDatabase
        db.execSQL(
            """
            INSERT INTO video_details (`uuid`, `id`, `title`, `description`, `durationText`, `viewsCount`, `publishedAt`, `authorName`, `thumbnailUrl`)
            VALUES ('v-12', 112, 'Title 12', 'Desc 12', '03:00', '500', '2026-03-01', 'Author 12', 'thumb12.jpg')
            """.trimIndent()
        )
        db.execSQL(
            """
            INSERT INTO videos (`uuid`, `name`, `duration`, `thumbnailPath`, `views`, `publishedAt`, `channelDisplayName`)
            VALUES ('v-12', 'Title 12', 180, 'thumb12.jpg', 500, '2026-03-01', 'Channel 12')
            """.trimIndent()
        )

        DatabaseModule.MIGRATION_12_13.migrate(db)

        // Verify channelHandle on video_details
        val vdCursor = db.query("SELECT uuid, channelHandle FROM video_details WHERE uuid = 'v-12'")
        vdCursor.moveToFirst() shouldBe true
        vdCursor.getString(0) shouldBe "v-12"
        vdCursor.isNull(1) shouldBe true
        vdCursor.close()

        // Verify channelHandle on videos
        val vCursor = db.query("SELECT uuid, channelHandle FROM videos WHERE uuid = 'v-12'")
        vCursor.moveToFirst() shouldBe true
        vCursor.getString(0) shouldBe "v-12"
        vCursor.isNull(1) shouldBe true
        vCursor.close()

        // Verify channelHandle index on videos
        val idxCursor = db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_videos_channelHandle'")
        idxCursor.moveToFirst() shouldBe true
        idxCursor.getString(0) shouldBe "index_videos_channelHandle"
        idxCursor.close()

        // Verify subscriptions table created
        db.execSQL(
            """
            INSERT INTO subscriptions (`channelHandle`, `displayName`, `avatarUrl`, `bannerUrl`, `description`, `followersCount`, `host`, `url`, `subscribedAt`)
            VALUES ('channel_1', 'Display 1', 'avatar.jpg', 'banner.jpg', 'Desc', 42, 'peertube.tv', 'https://peertube.tv/c/1', 1000)
            """.trimIndent()
        )
        val subCursor =
            db.query("SELECT channelHandle, displayName, followersCount FROM subscriptions WHERE channelHandle = 'channel_1'")
        subCursor.moveToFirst() shouldBe true
        subCursor.getString(0) shouldBe "channel_1"
        subCursor.getString(1) shouldBe "Display 1"
        subCursor.getInt(2) shouldBe 42
        subCursor.close()

        db.close()
        dbFile.delete()
    }
}
