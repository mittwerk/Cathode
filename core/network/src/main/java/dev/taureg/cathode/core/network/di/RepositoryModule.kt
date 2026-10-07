/*
 * Copyright (c) 2025-2026 mittwerk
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

package dev.taureg.cathode.core.network.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.taureg.cathode.core.domain.AuthRepository
import dev.taureg.cathode.core.domain.ChannelRepository
import dev.taureg.cathode.core.domain.CommentRepository
import dev.taureg.cathode.core.domain.PlaylistRepository
import dev.taureg.cathode.core.domain.VideoRepository
import dev.taureg.cathode.core.network.ChannelRepositoryImpl
import dev.taureg.cathode.core.network.CommentRepositoryImpl
import dev.taureg.cathode.core.network.PlaylistRepositoryImpl
import dev.taureg.cathode.core.network.VideoRepositoryImpl
import dev.taureg.cathode.core.network.auth.AuthRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindVideoRepository(videoRepositoryImpl: VideoRepositoryImpl): VideoRepository

    @Binds
    @Singleton
    abstract fun bindCommentRepository(commentRepositoryImpl: CommentRepositoryImpl): CommentRepository

    @Binds
    @Singleton
    abstract fun bindPlaylistRepository(playlistRepositoryImpl: PlaylistRepositoryImpl): PlaylistRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(authRepositoryImpl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindChannelRepository(channelRepositoryImpl: ChannelRepositoryImpl): ChannelRepository
}
