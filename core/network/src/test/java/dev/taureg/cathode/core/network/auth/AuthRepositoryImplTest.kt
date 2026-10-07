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

package dev.taureg.cathode.core.network.auth

import arrow.core.None
import arrow.core.Some
import de.jensklingenberg.ktorfit.ktorfit
import dev.taureg.cathode.core.common.AppError
import dev.taureg.cathode.core.domain.testing.FakeSettingsRepository
import dev.taureg.cathode.core.network.createPeerTubeApi
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test

class AuthRepositoryImplTest {

    private lateinit var settingsRepository: FakeSettingsRepository
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        settingsRepository = FakeSettingsRepository()
    }

    private fun createRepository(mockEngine: MockEngine): AuthRepositoryImpl {
        val httpClient = HttpClient(mockEngine) {
            install(ContentNegotiation) {
                json(json)
            }
        }
        val ktorfit = ktorfit {
            baseUrl("https://peertube.example/")
            httpClient(httpClient)
        }
        val api = ktorfit.createPeerTubeApi()
        return AuthRepositoryImpl(api, settingsRepository, json)
    }

    @Test
    fun `login with blank username returns Validation error`() = runTest {
        val mockEngine = MockEngine { respond("", HttpStatusCode.OK) }
        val repository = createRepository(mockEngine)

        val result = repository.login("", "password123")
        result.isLeft() shouldBe true
        result.leftOrNull().shouldBeInstanceOf<AppError.Validation>()
    }

    @Test
    fun `login with blank password returns Validation error`() = runTest {
        val mockEngine = MockEngine { respond("", HttpStatusCode.OK) }
        val repository = createRepository(mockEngine)

        val result = repository.login("user", "  ")
        result.isLeft() shouldBe true
        result.leftOrNull().shouldBeInstanceOf<AppError.Validation>()
    }

    @Test
    fun `login success requests client and token and saves token to settings`() = runTest {
        var capturedBody: String? = null
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/v1/oauth-clients/local" -> {
                    respond(
                        content = """{"client_id": "test-client-id", "client_secret": "test-client-secret"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                "/api/v1/users/token" -> {
                    capturedBody = request.body.toByteArray().decodeToString()
                    respond(
                        content = """{"token_type": "Bearer", "access_token": "secret-jwt-token-123"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val repository = createRepository(mockEngine)
        val result = repository.login("myuser", "mypassword")

        result.isRight() shouldBe true
        settingsRepository.userTokenState.value shouldBe Some("secret-jwt-token-123")
        capturedBody?.contains("client_id=test-client-id") shouldBe true
        capturedBody?.contains("grant_type=password") shouldBe true
        capturedBody?.contains("response_type=code") shouldBe true
        capturedBody?.contains("username=myuser") shouldBe true
        capturedBody?.contains("password=mypassword") shouldBe true
    }

    @Test
    fun `login failure on invalid credentials returns AuthError with message`() = runTest {
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/v1/oauth-clients/local" -> {
                    respond(
                        content = """{"client_id": "test-client-id", "client_secret": "test-client-secret"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                "/api/v1/users/token" -> {
                    respond(
                        content = """{"error": "invalid_grant", "error_description": "Invalid username or password"}""",
                        status = HttpStatusCode.BadRequest,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val repository = createRepository(mockEngine)
        val result = repository.login("myuser", "wrongpassword")

        result.isLeft() shouldBe true
        val error = result.leftOrNull()
        error.shouldBeInstanceOf<AppError.AuthError>()
        error.message shouldBe "Invalid username or password"
        settingsRepository.userTokenState.value shouldBe None
    }

    @Test
    fun `login failure with invalid_grant code without description maps to friendly message`() =
        runTest {
            val mockEngine = MockEngine { request ->
                when (request.url.encodedPath) {
                    "/api/v1/oauth-clients/local" -> {
                        respond(
                            content = """{"client_id": "test-client-id", "client_secret": "test-client-secret"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString()
                            )
                        )
                    }

                    "/api/v1/users/token" -> {
                        respond(
                            content = """{"error": "invalid_grant"}""",
                            status = HttpStatusCode.BadRequest,
                            headers = headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString()
                            )
                        )
                    }

                    else -> respond("Not found", HttpStatusCode.NotFound)
                }
            }

            val repository = createRepository(mockEngine)
            val result = repository.login("myuser", "wrongpassword")

            result.isLeft() shouldBe true
            val error = result.leftOrNull()
            error.shouldBeInstanceOf<AppError.AuthError>()
            error.message shouldBe "Invalid username or password"
        }

    @Test
    fun `login with missing_two_factor response returns AuthError with isTwoFactorRequired = true`() =
        runTest {
            val mockEngine = MockEngine { request ->
                when (request.url.encodedPath) {
                    "/api/v1/oauth-clients/local" -> {
                        respond(
                            content = """{"client_id": "test-client-id", "client_secret": "test-client-secret"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString()
                            )
                        )
                    }

                    "/api/v1/users/token" -> {
                        respond(
                            content = """{"code": "missing_two_factor", "detail": "Missing two factor header", "status": 401}""",
                            status = HttpStatusCode.Unauthorized,
                            headers = headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString()
                            )
                        )
                    }

                    else -> respond("Not found", HttpStatusCode.NotFound)
                }
            }

            val repository = createRepository(mockEngine)
            val result = repository.login("myuser", "mypassword")

            result.isLeft() shouldBe true
            val error = result.leftOrNull()
            error.shouldBeInstanceOf<AppError.AuthError>()
            error.isTwoFactorRequired shouldBe true
        }

    @Test
    fun `login with otp sends x-peertube-otp header and succeeds`() = runTest {
        var capturedOtpHeader: String? = null
        val mockEngine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/v1/oauth-clients/local" -> {
                    respond(
                        content = """{"client_id": "test-client-id", "client_secret": "test-client-secret"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                "/api/v1/users/token" -> {
                    capturedOtpHeader = request.headers["x-peertube-otp"]
                    respond(
                        content = """{"token_type": "Bearer", "access_token": "secret-jwt-token-2fa"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(
                            HttpHeaders.ContentType,
                            ContentType.Application.Json.toString()
                        )
                    )
                }

                else -> respond("Not found", HttpStatusCode.NotFound)
            }
        }

        val repository = createRepository(mockEngine)
        val result = repository.login("myuser", "mypassword", otp = "123456")

        result.isRight() shouldBe true
        capturedOtpHeader shouldBe "123456"
        settingsRepository.userTokenState.value shouldBe Some("secret-jwt-token-2fa")
    }

    @Test
    fun `logout clears token in settings`() = runTest {
        settingsRepository.userTokenState.value = Some("existing-token")
        val mockEngine = MockEngine { respond("", HttpStatusCode.OK) }
        val repository = createRepository(mockEngine)

        val result = repository.logout()

        result.isRight() shouldBe true
        settingsRepository.userTokenState.value shouldBe None
    }
}
