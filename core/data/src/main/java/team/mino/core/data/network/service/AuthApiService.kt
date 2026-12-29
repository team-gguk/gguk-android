package team.mino.core.data.network.service

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import team.mino.core.data.network.di.SessionlessClient
import team.mino.core.data.network.dto.request.LoginRequest
import team.mino.core.data.network.dto.request.RefreshRequest
import team.mino.core.data.network.dto.response.AuthTokenResponse
import team.mino.core.data.network.dto.response.MinoResponse
import javax.inject.Inject

/**
 * 세션을 발급하고 바꾸고 끝내는 엔드포인트를 호출하는 서비스. 계약은
 * `docs/specs/anonymous-auth-session/contracts/auth-api.md`가 소유한다.
 *
 * 신원 증명을 자동으로 붙이지 않는 [SessionlessClient]를 쓰므로 토큰을 인자로 받는다. 예외는
 * `convertDomainException`이 `MinoDomainException`으로 바꿔 던지므로 여기서 잡지 않는다.
 */
internal class AuthApiService @Inject constructor(
    @SessionlessClient private val client: HttpClient,
) {
    /** 비회원 세션을 발급한다. [legacyIdToken]이 있으면 그 예전 세션의 사용자를 이어받는다. */
    suspend fun issueGuest(legacyIdToken: String? = null): AuthTokenResponse =
        client
            .post("api/v1/auth/guest") {
                legacyIdToken?.let(::bearerAuth)
            }.body<MinoResponse<AuthTokenResponse>>()
            .data

    /** 소셜 계정으로 로그인한다. [guestAccessToken]이 있으면 그 비회원의 기록을 옮긴 뒤 응답한다. */
    suspend fun login(
        request: LoginRequest,
        guestAccessToken: String?,
    ): AuthTokenResponse =
        client
            .post("api/v1/auth/login") {
                // 기록 이전이 끝나야 응답이 오므로 OkHttp 기본값(10초)보다 오래 기다린다 (research.md R-026).
                timeout { socketTimeoutMillis = LOGIN_RESPONSE_TIMEOUT_MILLIS }
                guestAccessToken?.let(::bearerAuth)
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body<MinoResponse<AuthTokenResponse>>()
            .data

    suspend fun refresh(refreshToken: String): AuthTokenResponse =
        client
            .post("api/v1/auth/refresh") {
                contentType(ContentType.Application.Json)
                setBody(RefreshRequest(refreshToken))
            }.body<MinoResponse<AuthTokenResponse>>()
            .data

    /** 이 기기의 세션만 끝낸다. */
    suspend fun logout(accessToken: String) {
        client.post("api/v1/auth/logout") { bearerAuth(accessToken) }
    }

    /** 회원에서 탈퇴한다. `user` 태그지만 세션 잠금 안에서 불러야 하므로 [UserApiService]가 아니라 여기 둔다. */
    suspend fun withdraw(accessToken: String) {
        client.delete("api/v1/users/me") { bearerAuth(accessToken) }
    }

    private companion object {
        const val LOGIN_RESPONSE_TIMEOUT_MILLIS = 60_000L
    }
}
