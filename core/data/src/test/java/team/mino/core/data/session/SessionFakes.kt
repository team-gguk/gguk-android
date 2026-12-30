package team.mino.core.data.session

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import team.mino.core.data.BuildConfig
import team.mino.core.data.auth.LegacyAuthProvider
import team.mino.core.data.network.extension.convertDomainException
import team.mino.core.domain.model.SessionEndReason
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList

/** 메모리에만 보관하는 [SessionStore]. 쓰기의 순서를 [events]에 남기고, 쓰기 직전에 [onWrite]를 부른다. */
internal class FakeSessionStore(
    private val events: MutableList<String>,
) : SessionStore {
    private val session = MutableStateFlow<StoredSession?>(null)

    val stored: StoredSession? get() = session.value
    var endReason: SessionEndReason? = null
        private set
    var onWrite: suspend () -> Unit = {}

    /** 이미 저장되어 있던 세션을 준비한다. 쓰기로 세지 않는다. */
    fun given(stored: StoredSession?) {
        session.value = stored
        endReason = null
    }

    override fun observeSession(): Flow<StoredSession?> = session

    override suspend fun saveSession(session: StoredSession) {
        onWrite()
        events += SAVE
        endReason = null
        this.session.value = session
    }

    override suspend fun endSession(reason: SessionEndReason) {
        onWrite()
        events += END
        endReason = reason
        session.value = null
    }

    override suspend fun consumeEndReason(): SessionEndReason? = endReason.also { endReason = null }

    companion object {
        const val SAVE = "save"
        const val END = "end"
    }
}

/** Firebase에 남은 예전 세션. 캐시된 토큰과 새로 받은 토큰을 다른 값으로 준다. */
internal class FakeLegacyAuthProvider(
    private val events: MutableList<String>,
) : LegacyAuthProvider {
    var exists = false
    var tokenError: Throwable? = null

    override fun hasSession(): Boolean = exists

    override suspend fun getIdToken(forceRefresh: Boolean): String {
        tokenError?.let { throw it }
        return if (forceRefresh) FRESH_TOKEN else CACHED_TOKEN
    }

    override fun signOut() {
        events += SIGN_OUT
        exists = false
    }

    companion object {
        const val SIGN_OUT = "signOut"
        const val CACHED_TOKEN = "legacy-cached"
        const val FRESH_TOKEN = "legacy-fresh"
    }
}

/** 인증 API의 응답. */
internal sealed interface Reply {
    data class Tokens(
        val access: String,
        val refresh: String,
    ) : Reply

    data object Ok : Reply

    data class Failure(
        val status: HttpStatusCode,
        val errorCode: String,
    ) : Reply

    /** 상태 코드만 있고 본문을 해석할 수 없는 실패. */
    data class Unreadable(
        val status: HttpStatusCode,
    ) : Reply

    data object Offline : Reply
}

internal data class RecordedRequest(
    val path: String,
    val authorization: String?,
    val body: String,
)

/** 응답을 붙잡아 두는 문. 요청이 도착한 것을 확인한 뒤 원하는 때에 응답을 보낸다. */
internal class ResponseGate {
    val arrived = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
}

/** 경로마다 준비한 응답을 차례로 돌려주는 인증 서버. 준비하지 않은 요청이 오면 테스트를 실패시킨다. */
internal class FakeAuthServer {
    private val replies = ConcurrentLinkedQueue<Pair<String, Reply>>()
    private val recorded = CopyOnWriteArrayList<RecordedRequest>()

    @Volatile
    private var gate: ResponseGate? = null

    val requests: List<RecordedRequest> get() = recorded

    /** `@SessionlessClient`와 예외 변환, 본문 형식이 같은 클라이언트. */
    val client: HttpClient =
        HttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath.substringAfter("api/v1/")
                recorded +=
                    RecordedRequest(
                        path = path,
                        authorization = request.headers[HttpHeaders.Authorization],
                        body = request.body.toByteArray().decodeToString(),
                    )
                gate?.let {
                    it.arrived.complete(Unit)
                    it.release.await()
                }
                val reply = replies.firstOrNull { it.first == path } ?: throw AssertionError("준비하지 않은 요청: $path")
                replies.remove(reply)
                val (status, body) = reply.second.toStatusAndBody()
                respond(
                    content = body,
                    status = status,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
        ) {
            expectSuccess = true
            convertDomainException()
            defaultRequest { url(BuildConfig.API_BASE_URL) }
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            install(HttpTimeout)
        }

    fun reply(
        path: String,
        vararg replies: Reply,
    ) {
        replies.forEach { this.replies += path to it }
    }

    /** 이후의 모든 응답을 문이 열릴 때까지 붙잡는다. */
    fun holdResponses(): ResponseGate = ResponseGate().also { gate = it }

    fun requestsTo(path: String): List<RecordedRequest> = recorded.filter { it.path == path }

    private fun Reply.toStatusAndBody(): Pair<HttpStatusCode, String> =
        when (this) {
            is Reply.Tokens ->
                HttpStatusCode.OK to
                    """
                    {"data":{"accessToken":"$access","refreshToken":"$refresh",
                    "accessExpiresAt":"2026-12-29T00:30:00Z","refreshExpiresAt":"2036-12-29T00:00:00Z"}}
                    """.trimIndent()
            Reply.Ok -> HttpStatusCode.OK to """{"data":null}"""
            is Reply.Failure -> status to """{"errorCode":"$errorCode","message":"실패"}"""
            is Reply.Unreadable -> status to "<html></html>"
            Reply.Offline -> throw IOException("연결할 수 없다")
        }

    companion object {
        const val GUEST = "auth/guest"
        const val LOGIN = "auth/login"
        const val REFRESH = "auth/refresh"
        const val LOGOUT = "auth/logout"
        const val WITHDRAW = "users/me"
    }
}
