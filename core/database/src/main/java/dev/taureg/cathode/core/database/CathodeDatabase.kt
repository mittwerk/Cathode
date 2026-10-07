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

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoEntity::class,
        RemoteKey::class,
        CommentEntity::class,
        VideoDetailsEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        SubscriptionEntity::class,
    ],
    version = 13,
    exportSchema = true,
)
abstract class CathodeDatabase : RoomDatabase() {
    abstract val videoDao: VideoDao
    abstract val remoteKeyDao: RemoteKeyDao
    abstract val commentDao: CommentDao
    abstract val videoDetailsDao: VideoDetailsDao
    abstract val playlistDao: PlaylistDao
    abstract val subscriptionDao: SubscriptionDao
}
