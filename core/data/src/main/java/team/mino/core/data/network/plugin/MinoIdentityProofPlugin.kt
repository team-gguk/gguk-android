package team.mino.core.data.network.plugin

import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.call.save
import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.serialization.ContentConvertException
import team.mino.core.data.BuildConfig
import team.mino.core.data.network.dto.response.ErrorResponse
import team.mino.core.data.session.SessionToken
import team.mino.core.data.session.SessionTokenProvider
import team.mino.core.errorhandling.MinoDomainException

/**
 * Mino 서버로 나가는 요청에만 access 토큰을 싣고, 만료로 거절되면 갱신해 한 번 다시 보낸다.
 * 응답을 기다리는 사이 세션이 바뀌면 응답을 버린다.
 *
 * 계약 A-1~A-9는 docs/specs/anonymous-auth-session/contracts/identity-proof-attachment.md §2가 소유한다.
 * `convertDomainException()` **뒤에** 설치해야 재전송한 결과가 검증된다 (A-9).
 *
 * A-2는 Ktor의 `HttpRedirect`가 담당한다 — authority(host:port)가 바뀌는 리다이렉트에서 `Authorization`을 떼어낸다.
 * 리다이렉트된 요청도 이 플러그인을 다시 지나므로 외부 host에는 토큰이 붙지 않는다.
 * `followRedirects`를 끄거나 `HttpRedirect`를 걷어내면 그 보증이 사라진다.
 */
internal fun minoIdentityProofPlugin(tokenProvider: SessionTokenProvider): ClientPlugin<Unit> =
    createClientPlugin(name = PLUGIN_NAME) {
        on(Send) { request ->
            if (request.url.host != minoHost) return@on proceed(request)

            val token = tokenProvider.current() ?: throw authFailure("세션이 없어 요청을 보내지 않는다")
            val call = proceedWithToken(request, token, tokenProvider)
            if (call.response.status != HttpStatusCode.Unauthorized) return@on call

            // 본문을 읽어 판정한 뒤에도 호출자가 다시 읽을 수 있어야 한다 (A-6).
            val rejected = call.save()
            if (rejected.errorCode() !in RENEWABLE_ERROR_CODES) return@on rejected

            proceedWithToken(request, tokenProvider.refresh(token), tokenProvider)
        }
    }

/** [token]을 실어 보내고, 응답이 왔을 때 세션이 바뀌어 있으면 응답을 버린다 (A-8). */
private suspend fun Send.Sender.proceedWithToken(
    request: HttpRequestBuilder,
    token: SessionToken,
    tokenProvider: SessionTokenProvider,
): HttpClientCall {
    // 리다이렉트와 재전송에서는 이전 토큰이 이미 실려 있으므로 더하지 않고 바꾼다.
    request.headers[HttpHeaders.Authorization] = "Bearer ${token.accessToken}"
    val call = proceed(request)
    if (tokenProvider.current()?.sessionId != token.sessionId) {
        throw authFailure("응답을 기다리는 사이 세션이 끝났거나 바뀌었다")
    }
    return call
}

/** 실패 본문의 `errorCode`. 게이트웨이의 응답처럼 해석할 수 없는 본문이면 `null`이다. */
private suspend fun HttpClientCall.errorCode(): String? =
    try {
        body<ErrorResponse>().errorCode
    } catch (_: NoTransformationFoundException) {
        null
    } catch (_: ContentConvertException) {
        null
    }

private fun authFailure(message: String) = MinoDomainException.Auth(IllegalStateException(message))

private const val PLUGIN_NAME = "MinoIdentityProof"

private val RENEWABLE_ERROR_CODES = setOf("UNAUTHORIZED", "TOKEN_EXPIRED")

/** 판정 기준은 host 하나다 — scheme·port·path는 보지 않는다 (research.md R-009). */
private val minoHost: String = Url(BuildConfig.API_BASE_URL).host
