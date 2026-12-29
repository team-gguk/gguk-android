package team.mino.core.data.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.data.BuildConfig
import team.mino.core.data.network.dto.response.ErrorResponse
import team.mino.core.data.network.extension.convertDomainException
import team.mino.core.data.network.plugin.minoIdentityProofPlugin
import team.mino.core.data.session.SessionToken
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/**
 * 신원 증명의 첨부, 갱신 뒤 재전송, 늦은 응답 폐기를 판정한다. 계약 A-1~A-8은
 * `docs/specs/anonymous-auth-session/contracts/identity-proof-attachment.md` §2가 소유한다.
 *
 * 동시 갱신의 직렬화와 세션의 유지·종료는 `SessionManagerTest`가 확인한다.
 */
class IdentityProofAttachmentTest {
    private var handler: MockRequestHandler = { respondOk() }
    private val engine = MockEngine { request -> handler(request) }
    private val tokenProvider = FakeSessionTokenProvider(SessionToken(SESSION_ID, ACCESS_TOKEN))

    private val client =
        HttpClient(engine) {
            installDefaults()
            // 기본 클라이언트처럼 예외 변환 뒤에 설치한다 (A-9).
            install(minoIdentityProofPlugin(tokenProvider))
        }

    // region 첨부

    @Test
    fun `A-1 TS-013 꾹 서버 요청에는 현재 세션의 access 토큰이 Bearer 헤더로 실린다`() =
        runTest {
            client.get(minoUrl())

            assertEquals(listOf(bearer(ACCESS_TOKEN)), sentAuthorizations())
        }

    @Test
    fun `A-1 TS-016 외부 서버 요청에는 신원 증명이 실리지 않는다`() =
        runTest {
            client.get(externalUrl())

            assertEquals(listOf(null), sentAuthorizations())
        }

    @Test
    fun `A-1 외부 서버 요청은 세션이 없어도 나간다`() =
        runTest {
            tokenProvider.token = null

            client.get(externalUrl())

            assertEquals(listOf(null), sentAuthorizations())
        }

    @Test
    fun `A-1 외부 서버가 만료로 답해도 갱신하거나 신원 증명을 실어 다시 보내지 않는다`() =
        runTest {
            handler = { respondUnauthorized(TOKEN_EXPIRED) }

            val error = failureOf { client.get(externalUrl()) }

            assertEquals(HttpStatusCode.Unauthorized.value, (error as MinoDomainException.Http).code)
            assertEquals(listOf(null), sentAuthorizations())
            assertTrue(tokenProvider.rejectedAccessTokens.isEmpty())
        }

    @Test
    fun `A-1 꾹 서버 안에서 리다이렉트해도 신원 증명은 한 번만 실린다`() =
        runTest {
            val target = "${minoUrl()}/moved"
            handler = { request -> if (request.url.toString() == target) respondOk() else respondRedirect(target) }

            client.get(minoUrl())

            assertEquals(listOf(bearer(ACCESS_TOKEN), bearer(ACCESS_TOKEN)), sentAuthorizations())
        }

    @Test
    fun `A-2 외부 서버로 리다이렉트해도 신원 증명이 따라가지 않는다`() =
        runTest {
            handler = { request -> if (request.url.host == minoHost) respondRedirect(externalUrl()) else respondOk() }

            client.get(minoUrl())

            assertEquals(
                Url(externalUrl()).host,
                engine.requestHistory
                    .last()
                    .url.host,
            )
            assertEquals(listOf(bearer(ACCESS_TOKEN), null), sentAuthorizations())
        }

    @Test
    fun `A-3 세션이 없으면 요청을 내보내지 않고 Auth를 던진다`() =
        runTest {
            tokenProvider.token = null

            val error = failureOf { client.get(minoUrl()) }

            assertTrue("$error", error is MinoDomainException.Auth)
            assertTrue(engine.requestHistory.isEmpty())
        }

    @Test
    fun `A-4 TS-014 플러그인은 Authorization 외에 헤더를 더하지 않는다`() =
        runTest {
            client.get(minoUrl())
            HttpClient(engine) { installDefaults() }.get(minoUrl())

            val (withPlugin, baseline) = engine.requestHistory
            assertEquals(setOf(HttpHeaders.Authorization), withPlugin.headers.names() - baseline.headers.names())
            assertEquals(listOf(bearer(ACCESS_TOKEN), null), sentAuthorizations())
        }

    @Test
    fun `A-4 TS-014 플러그인은 주소와 본문을 그대로 내보낸다`() =
        runTest {
            val url = "${minoUrl()}?cursor=20"

            postJson(url)

            val sent = engine.requestHistory.single()
            assertEquals(url, sent.url.toString())
            assertEquals(BODY, sent.bodyText())
        }

    @Test
    fun `TS-038 세션이 바뀐 뒤의 요청에는 새 세션의 토큰이 실린다`() =
        runTest {
            client.get(minoUrl())
            tokenProvider.token = OTHER_SESSION

            client.get(minoUrl())

            assertEquals(listOf(bearer(ACCESS_TOKEN), bearer(OTHER_SESSION.accessToken)), sentAuthorizations())
        }

    // endregion

    // region 갱신과 재전송

    @Test
    fun `A-5 TS-017 TOKEN_EXPIRED면 갱신한 토큰으로 같은 요청을 다시 보내 성공한다`() = assertRenewedAndResent(TOKEN_EXPIRED)

    @Test
    fun `A-5 TS-017 UNAUTHORIZED면 갱신한 토큰으로 같은 요청을 다시 보내 성공한다`() = assertRenewedAndResent(UNAUTHORIZED)

    private fun assertRenewedAndResent(errorCode: String) =
        runTest {
            handler = { request ->
                if (request.isSentWith(ACCESS_TOKEN)) respondUnauthorized(errorCode) else respondOk(RESPONSE)
            }

            val response = postJson(minoUrl())

            assertEquals(RESPONSE, response.bodyAsText())
            assertEquals(listOf(ACCESS_TOKEN), tokenProvider.rejectedAccessTokens)
            assertEquals(
                listOf(bearer(ACCESS_TOKEN), bearer(tokenProvider.renewedAccessToken)),
                sentAuthorizations(),
            )
            val (first, resent) = engine.requestHistory
            assertEquals(first.method, resent.method)
            assertEquals(first.url, resent.url)
            assertEquals(BODY, resent.bodyText())
        }

    @Test
    fun `A-5 다시 보낸 요청도 401이면 더 갱신하지 않고 그대로 돌려준다`() =
        runTest {
            handler = { respondUnauthorized(TOKEN_EXPIRED) }

            val error = failureOf { client.get(minoUrl()) }

            assertEquals(TOKEN_EXPIRED, error.unauthorizedErrorCode())
            assertEquals(2, engine.requestHistory.size)
            assertEquals(1, tokenProvider.rejectedAccessTokens.size)
        }

    @Test
    fun `A-6 USER_NOT_REGISTERED는 갱신하지 않고 호출자가 본문을 읽을 수 있다`() =
        runTest {
            handler = { respondUnauthorized(USER_NOT_REGISTERED) }

            val error = failureOf { client.get(minoUrl()) }

            assertEquals(USER_NOT_REGISTERED, error.unauthorizedErrorCode())
            assertSentOnceWithoutRefresh()
        }

    @Test
    fun `A-6 본문을 해석할 수 없는 401은 갱신하지 않고 그대로 돌려준다`() =
        runTest {
            handler = { respond(content = "<html></html>", status = HttpStatusCode.Unauthorized) }

            val error = failureOf { client.get(minoUrl()) }

            assertEquals(HttpStatusCode.Unauthorized.value, (error as MinoDomainException.Http).code)
            assertSentOnceWithoutRefresh()
        }

    @Test
    fun `A-7 갱신이 최종 거부되면 다시 보내지 않고 Auth를 던진다`() =
        assertRefreshFailurePropagates(MinoDomainException.Auth(IllegalStateException("최종 거부")))

    @Test
    fun `A-7 EC-008 연결 문제로 갱신하지 못하면 다시 보내지 않고 Network를 던진다`() =
        assertRefreshFailurePropagates(MinoDomainException.Network(IOException("연결할 수 없다")))

    private fun assertRefreshFailurePropagates(refreshError: MinoDomainException) =
        runTest {
            handler = { respondUnauthorized(TOKEN_EXPIRED) }
            tokenProvider.refreshError = refreshError

            val error = failureOf { client.get(minoUrl()) }

            assertEquals(refreshError.javaClass, error?.javaClass)
            assertEquals(1, engine.requestHistory.size)
        }

    // endregion

    // region 늦은 응답

    @Test
    fun `A-8 EC-018 응답을 기다리는 사이 세션이 바뀌면 응답을 버리고 Auth를 던진다`() =
        assertLateResponseDiscarded(OTHER_SESSION) { respondOk() }

    @Test
    fun `A-8 EC-018 응답을 기다리는 사이 세션이 끝나면 응답을 버리고 Auth를 던진다`() = assertLateResponseDiscarded(null) { respondOk() }

    @Test
    fun `A-8 세션이 바뀐 뒤 온 만료 응답으로 요청을 다시 보내지 않는다`() =
        assertLateResponseDiscarded(OTHER_SESSION) { respondUnauthorized(TOKEN_EXPIRED) }

    private fun assertLateResponseDiscarded(
        sessionOnResponse: SessionToken?,
        response: MockRequestHandleScope.() -> HttpResponseData,
    ) = runTest {
        handler = {
            tokenProvider.token = sessionOnResponse
            response()
        }

        val error = failureOf { client.get(minoUrl()) }

        assertTrue("$error", error is MinoDomainException.Auth)
        assertEquals(listOf(bearer(ACCESS_TOKEN)), sentAuthorizations())
    }

    @Test
    fun `A-8 다시 보낸 요청의 응답도 그 사이 세션이 바뀌면 버린다`() =
        runTest {
            handler = { request ->
                if (request.isSentWith(ACCESS_TOKEN)) {
                    respondUnauthorized(TOKEN_EXPIRED)
                } else {
                    tokenProvider.token = OTHER_SESSION
                    respondOk()
                }
            }

            val error = failureOf { client.get(minoUrl()) }

            assertTrue("$error", error is MinoDomainException.Auth)
            assertEquals(2, engine.requestHistory.size)
        }

    @Test
    fun `A-8 같은 세션에서 토큰만 갱신됐으면 응답을 버리지 않는다`() =
        runTest {
            handler = {
                tokenProvider.token = SessionToken(SESSION_ID, tokenProvider.renewedAccessToken)
                respondOk(RESPONSE)
            }

            assertEquals(RESPONSE, client.get(minoUrl()).bodyAsText())
        }

    // endregion

    private suspend fun postJson(url: String) =
        client.post(url) {
            setBody(TextContent(BODY, ContentType.Application.Json))
        }

    /** 나간 요청마다 실린 `Authorization`. 한 요청에 값이 여럿이면 이어 붙여 드러낸다. */
    private fun sentAuthorizations(): List<String?> =
        engine.requestHistory.map { it.headers.getAll(HttpHeaders.Authorization)?.joinToString() }

    private fun assertSentOnceWithoutRefresh() {
        assertEquals(1, engine.requestHistory.size)
        assertTrue(tokenProvider.rejectedAccessTokens.isEmpty())
    }

    private suspend fun failureOf(request: suspend () -> Unit): Throwable? {
        val error = runCatching { request() }.exceptionOrNull()
        assertTrue("요청이 실패해야 한다", error != null)
        return error
    }

    private suspend fun Throwable?.unauthorizedErrorCode(): String {
        val http = this as MinoDomainException.Http
        assertEquals(HttpStatusCode.Unauthorized.value, http.code)
        return (http.cause as ResponseException).response.body<ErrorResponse>().errorCode
    }

    private companion object {
        const val SESSION_ID = "session-id"
        const val ACCESS_TOKEN = "access-token"
        const val BODY = """{"name":"room"}"""
        const val RESPONSE = "response"
        const val UNAUTHORIZED = "UNAUTHORIZED"
        const val TOKEN_EXPIRED = "TOKEN_EXPIRED"
        const val USER_NOT_REGISTERED = "USER_NOT_REGISTERED"

        val OTHER_SESSION = SessionToken("other-session-id", "other-access-token")

        /** 서버 주소가 바뀌어도 테스트가 그대로 서도록 기준 host는 빌드 설정에서 얻는다. */
        val minoHost: String = Url(BuildConfig.API_BASE_URL).host

        fun minoUrl() = "https://$minoHost/v1/rooms"

        /** 기준 host에 라벨을 덧붙여 어떤 값이 들어와도 반드시 다른 host가 되게 만든다. */
        fun externalUrl() = "https://external-$minoHost/v1/rooms"

        fun bearer(accessToken: String) = "Bearer $accessToken"

        fun HttpRequestData.isSentWith(accessToken: String) = headers[HttpHeaders.Authorization] == bearer(accessToken)

        fun HttpRequestData.bodyText() = (body as TextContent).text

        fun MockRequestHandleScope.respondUnauthorized(errorCode: String): HttpResponseData =
            respond(
                content = """{"errorCode":"$errorCode","message":"실패"}""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )

        fun MockRequestHandleScope.respondRedirect(location: String): HttpResponseData =
            respond(
                content = "",
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location, location),
            )

        fun HttpClientConfig<*>.installDefaults() {
            expectSuccess = true
            convertDomainException()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
    }
}
