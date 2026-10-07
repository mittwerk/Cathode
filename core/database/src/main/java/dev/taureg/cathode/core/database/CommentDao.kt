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

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for local caching and querying of PeerTube video comments and reply threads.
 */
@Dao
interface CommentDao {

    /**
     * Inserts or updates a batch of comments.
     */
    @Upsert
    suspend fun upsertAll(comments: List<CommentEntity>)

    /**
     * Inserts or updates a single comment (e.g., after successful posting or local edit).
     */
    @Upsert
    suspend fun upsert(comment: CommentEntity)

    /**
     * Provides a [PagingSource] of top-level comments for a video, ordered by creation time.
     */
    @Query("SELECT * FROM comments WHERE videoUuid = :videoUuid ORDER BY createdAt DESC")
    fun getCommentsByVideo(videoUuid: String): PagingSource<Int, CommentEntity>

    /**
     * Retrieves all comments for a video as a one-shot list (useful for export or tests).
     */
    @Query("SELECT * FROM comments WHERE videoUuid = :videoUuid ORDER BY createdAt DESC")
    suspend fun getCommentsByVideoList(videoUuid: String): List<CommentEntity>

    /**
     * Retrieves child replies for a specific parent comment within a thread.
     */
    @Query("SELECT * FROM comments WHERE inReplyToCommentId = :parentCommentId ORDER BY createdAt ASC")
    fun getRepliesForComment(parentCommentId: Int): Flow<List<CommentEntity>>

    /**
     * Observes a single comment and its reactions.
     */
    @Query("SELECT * FROM comments WHERE id = :commentId")
    fun observeCommentById(commentId: Int): Flow<CommentEntity?>

    /**
     * Retrieves a single comment by ID.
     */
    @Query("SELECT * FROM comments WHERE id = :commentId")
    suspend fun getCommentById(commentId: Int): CommentEntity?

    /**
     * Deletes all cached comments for a given video.
     */
    @Query("DELETE FROM comments WHERE videoUuid = :videoUuid")
    suspend fun clearCommentsByVideo(videoUuid: String)

    /**
     * Deletes a specific comment by ID.
     */
    @Query("DELETE FROM comments WHERE id = :commentId")
    suspend fun deleteCommentById(commentId: Int)

    /**
     * Atomically clears existing comments for a video and inserts a fresh batch.
     * Essential for [androidx.paging.RemoteMediator] refresh actions.
     */
    @Transaction
    suspend fun refreshComments(videoUuid: String, comments: List<CommentEntity>) {
        clearCommentsByVideo(videoUuid)
        upsertAll(comments)
    }
}
