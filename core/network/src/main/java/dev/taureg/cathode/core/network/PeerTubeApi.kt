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

package dev.taureg.cathode.core.network

import de.jensklingenberg.ktorfit.http.Body
import de.jensklingenberg.ktorfit.http.DELETE
import de.jensklingenberg.ktorfit.http.Field
import de.jensklingenberg.ktorfit.http.FormUrlEncoded
import de.jensklingenberg.ktorfit.http.GET
import de.jensklingenberg.ktorfit.http.Header
import de.jensklingenberg.ktorfit.http.Headers
import de.jensklingenberg.ktorfit.http.POST
import de.jensklingenberg.ktorfit.http.PUT
import de.jensklingenberg.ktorfit.http.Path
import de.jensklingenberg.ktorfit.http.Query
import dev.taureg.cathode.core.common.AppConstants
import dev.taureg.cathode.core.network.dto.auth.OAuthClientResponse
import dev.taureg.cathode.core.network.dto.channel.ChannelDetailsDto
import dev.taureg.cathode.core.network.dto.channel.SubscribeRequest
import dev.taureg.cathode.core.network.dto.channel.SubscriptionsResponse
import dev.taureg.cathode.core.network.dto.comment.CommentListDto
import dev.taureg.cathode.core.network.dto.comment.PostCommentRequest
import dev.taureg.cathode.core.network.dto.comment.PostCommentResponse
import dev.taureg.cathode.core.network.dto.rating.RatingRequest
import dev.taureg.cathode.core.network.dto.rating.UserRatingResponse
import dev.taureg.cathode.core.network.dto.videodetails.VideoDetails
import dev.taureg.cathode.core.network.dto.videolist.VideoList
import io.ktor.client.statement.HttpResponse
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface PeerTubeApi {
    @GET("api/v1/videos")
    suspend fun getVideos(
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String = "-publishedAt",
        @Query("isLocal") isLocal: Boolean = true,
        @Query("nsfw") nsfw: String = "false",
    ): VideoList

    @GET("api/v1/videos/{id}")
    suspend fun getVideoDetails(
        @Path("id") id: String,
    ): VideoDetails

    @GET("api/v1/video-channels/{channelHandle}")
    suspend fun getChannelDetails(
        @Path("channelHandle") channelHandle: String,
    ): ChannelDetailsDto

    @GET("api/v1/video-channels/{channelHandle}/videos")
    suspend fun getChannelVideos(
        @Path("channelHandle") channelHandle: String,
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String = "-publishedAt",
    ): VideoList

    @GET("api/v1/users/me/subscriptions")
    suspend fun getUserSubscriptions(
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 100,
        @Query("sort") sort: String = "-createdAt",
        @Header("Authorization") authorization: String? = null,
    ): SubscriptionsResponse

    @Headers("Content-Type: application/json")
    @POST("api/v1/users/me/subscriptions")
    suspend fun subscribeToChannel(
        @Body request: SubscribeRequest,
        @Header("Authorization") authorization: String? = null,
    ): HttpResponse

    @DELETE("api/v1/users/me/subscriptions/{uri}")
    suspend fun unsubscribeFromChannel(
        @Path("uri") uri: String,
        @Header("Authorization") authorization: String? = null,
    ): HttpResponse

    @GET("api/v1/users/me/subscriptions/videos")
    suspend fun getUserSubscriptionVideos(
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String = "-publishedAt",
        @Header("Authorization") authorization: String? = null,
    ): VideoList

    @GET("api/v1/videos/{id}/related")
    suspend fun getRelatedVideos(
        @Path("id") id: String,
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
    ): VideoList

    @GET("api/v1/search/videos")
    suspend fun searchVideos(
        @Query("search") query: String,
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String? = null,
        @Query("isLocal") isLocal: Boolean? = null,
    ): VideoList

    @GET("api/v1/videos/{id}/comment-threads")
    suspend fun getCommentThreads(
        @Path("id") id: String,
        @Query("start") start: Int = 0,
        @Query("count") count: Int = 15,
        @Query("sort") sort: String = "-createdAt",
    ): CommentListDto

    @Headers("Content-Type: application/json")
    @POST("api/v1/videos/{id}/comment-threads")
    suspend fun postCommentThread(
        @Path("id") id: String,
        @Body request: PostCommentRequest,
        @Header("Authorization") authorization: String? = null,
    ): PostCommentResponse

    @Headers("Content-Type: application/json")
    @POST("api/v1/videos/{id}/comments/{commentId}")
    suspend fun postCommentReply(
        @Path("id") id: String,
        @Path("commentId") commentId: Int,
        @Body request: PostCommentRequest,
        @Header("Authorization") authorization: String? = null,
    ): PostCommentResponse

    @DELETE("api/v1/videos/{id}/comments/{commentId}")
    suspend fun deleteComment(
        @Path("id") id: String,
        @Path("commentId") commentId: Int,
        @Header("Authorization") authorization: String? = null,
    ): HttpResponse

    @Headers("Content-Type: application/json")
    @PUT("api/v1/videos/{id}/rate")
    suspend fun rateVideo(
        @Path("id") id: String,
        @Body request: RatingRequest,
        @Header("Authorization") authorization: String? = null,
    ): HttpResponse

    @GET("api/v1/users/me/videos/{id}/rating")
    suspend fun getUserVideoRating(
        @Path("id") id: String,
        @Header("Authorization") authorization: String? = null,
    ): UserRatingResponse

    @GET("api/v1/oauth-clients/local")
    suspend fun getOAuthClient(): OAuthClientResponse

    @FormUrlEncoded
    @POST("api/v1/users/token")
    suspend fun requestToken(
        @Field("client_id") clientId: String,
        @Field("client_secret") clientSecret: String,
        @Field("grant_type") grantType: String = "password",
        @Field("response_type") responseType: String = "code",
        @Field("username") username: String,
        @Field("password") password: String,
        @Header("x-peertube-otp") otp: String? = null,
    ): HttpResponse

    @GET("api/v1/config")
    suspend fun checkServerConfig(): HttpResponse

    companion object {
        const val BASE_URL = AppConstants.BASE_URL
    }
}
