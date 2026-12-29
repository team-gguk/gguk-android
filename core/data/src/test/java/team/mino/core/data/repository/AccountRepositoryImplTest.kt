package team.mino.core.data.repository

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.data.datasource.AccountRemoteDataSourceImpl
import team.mino.core.data.network.IDENTITIES_PATH
import team.mino.core.data.network.USERS_ME_PATH
import team.mino.core.data.network.errorBody
import team.mino.core.data.network.jsonEngine
import team.mino.core.data.network.profileBodyWithIdentities
import team.mino.core.data.network.userApiService
import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.AccountRepository
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/**
 * 서버 응답을 공개 계약([AccountRepository])의 결과로 옮기는 규칙을 확인한다. 응답 해석이 어느 층에 있든
 * 결과가 같아야 하므로 fake 없이 HTTP 응답부터 통과시킨다.
 *
 * 계약은 `docs/specs/account-management/contracts/`의 `account-repository.md`와 `identities-api.md`가 소유한다.
 */
class AccountRepositoryImplTest {
    private fun repository(engine: MockEngine): AccountRepository =
        AccountRepositoryImpl(AccountRemoteDataSourceImpl(userApiService(engine)))

    // region getLoginMethods

    @Test
    fun `FR-001 연결된 수단을 애플까지 모두 연결한 순서로 돌려준다`() =
        runTest {
            var requested: HttpRequestData? = null
            val body =
                profileBodyWithIdentities(
                    "apple" to "2026-12-03T00:00:00.000Z",
                    "kakao" to "2026-12-01T00:00:00.000Z",
                    "google" to "2026-12-02T00:00:00.000Z",
                )

            val methods = repository(jsonEngine(body) { requested = it }).getLoginMethods()

            assertEquals(listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE, LoginMethod.APPLE), methods)
            assertEquals(HttpMethod.Get, requested?.method)
            assertEquals(USERS_ME_PATH, requested?.url?.encodedPath)
        }

    @Test
    fun `FR-001 모르는 종류의 수단은 빼고 돌려준다`() =
        runTest {
            val body =
                profileBodyWithIdentities(
                    "naver" to "2026-12-01T00:00:00.000Z",
                    "kakao" to "2026-12-02T00:00:00.000Z",
                )

            assertEquals(listOf(LoginMethod.KAKAO), repository(jsonEngine(body)).getLoginMethods())
        }

    @Test
    fun `FR-001 프로필 등록 전이면 빈 목록이다`() =
        runTest {
            val engine = jsonEngine(errorBody("USER_NOT_REGISTERED"), HttpStatusCode.Unauthorized)

            assertEquals(emptyList<LoginMethod>(), repository(engine).getLoginMethods())
        }

    @Test
    fun `FR-001 다른 401은 빈 목록으로 뭉개지 않고 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("UNAUTHORIZED"), HttpStatusCode.Unauthorized)

            assertHttpFailure(401) { repository(engine).getLoginMethods() }
        }

    @Test
    fun `FR-001 통신이 끊기면 Network로 던진다`() =
        runTest {
            val engine = MockEngine { throw IOException("offline") }

            val failure = runCatching { repository(engine).getLoginMethods() }.exceptionOrNull()

            assertTrue("실제: $failure", failure is MinoDomainException.Network)
        }

    // endregion

    // region link

    @Test
    fun `FR-014 구글을 연결하면 제공자와 ID 토큰을 보내고 LINKED를 돌려준다`() =
        runTest {
            assertLinks(SocialLoginProvider.GOOGLE, serverName = "google")
        }

    @Test
    fun `FR-014 카카오를 연결하면 제공자와 ID 토큰을 보내고 LINKED를 돌려준다`() =
        runTest {
            assertLinks(SocialLoginProvider.KAKAO, serverName = "kakao")
        }

    @Test
    fun `FR-019 다른 꾹 계정에 연결된 소셜 계정이면 USED_BY_OTHER_ACCOUNT다`() =
        runTest {
            val engine = jsonEngine(errorBody("IDENTITY_ALREADY_LINKED"), HttpStatusCode.Conflict)

            assertEquals(LinkLoginMethodResult.USED_BY_OTHER_ACCOUNT, repository(engine).link(CREDENTIAL))
        }

    @Test
    fun `FR-015 같은 종류가 이미 연결돼 있으면 ALREADY_LINKED다`() =
        runTest {
            val engine = jsonEngine(errorBody("PROVIDER_ALREADY_LINKED"), HttpStatusCode.Conflict)

            assertEquals(LinkLoginMethodResult.ALREADY_LINKED, repository(engine).link(CREDENTIAL))
        }

    @Test
    fun `FR-018 모르는 errorCode의 409는 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("SOMETHING_NEW"), HttpStatusCode.Conflict)

            assertHttpFailure(409) { repository(engine).link(CREDENTIAL) }
        }

    @Test
    fun `FR-018 소셜 토큰이 거부되면 401을 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("INVALID_SOCIAL_TOKEN"), HttpStatusCode.Unauthorized)

            assertHttpFailure(401) { repository(engine).link(CREDENTIAL) }
        }

    @Test
    fun `FR-018 소셜 서비스 장애로 연결하지 못하면 502를 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("PROVIDER_UNAVAILABLE"), HttpStatusCode.BadGateway)

            assertHttpFailure(502) { repository(engine).link(CREDENTIAL) }
        }

    // endregion

    // region unlink

    @Test
    fun `FR-016 해제하면 그 수단의 경로로 DELETE를 보낸다`() =
        runTest {
            val serverNames =
                mapOf(LoginMethod.KAKAO to "kakao", LoginMethod.GOOGLE to "google", LoginMethod.APPLE to "apple")

            serverNames.forEach { (method, serverName) ->
                var requested: HttpRequestData? = null

                repository(jsonEngine(UNUSED_BODY) { requested = it }).unlink(method)

                assertEquals(HttpMethod.Delete, requested?.method)
                assertEquals("$IDENTITIES_PATH/$serverName", requested?.url?.encodedPath)
            }
        }

    /** 던지지 않으면 성공이다. */
    @Test
    fun `FR-016 이미 해제된 수단이면 성공으로 본다`() =
        runTest {
            val engine = jsonEngine(errorBody("IDENTITY_NOT_FOUND"), HttpStatusCode.NotFound)

            repository(engine).unlink(LoginMethod.KAKAO)
        }

    @Test
    fun `EC-013 마지막 수단이면 409를 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("LAST_IDENTITY"), HttpStatusCode.Conflict)

            assertHttpFailure(409) { repository(engine).unlink(LoginMethod.KAKAO) }
        }

    @Test
    fun `FR-018 해제에 실패하면 던진다`() =
        runTest {
            val engine = jsonEngine(errorBody("INTERNAL_ERROR"), HttpStatusCode.InternalServerError)

            assertHttpFailure(500) { repository(engine).unlink(LoginMethod.KAKAO) }
        }

    // endregion

    private suspend fun assertLinks(
        provider: SocialLoginProvider,
        serverName: String,
    ) {
        var requested: HttpRequestData? = null
        val engine = jsonEngine(UNUSED_BODY, HttpStatusCode.Created) { requested = it }

        val result = repository(engine).link(SocialCredential(provider, "social-token"))

        assertEquals(LinkLoginMethodResult.LINKED, result)
        assertEquals(HttpMethod.Post, requested?.method)
        assertEquals(IDENTITIES_PATH, requested?.url?.encodedPath)
        assertEquals(
            Json.parseToJsonElement("""{"provider":"$serverName","idToken":"social-token"}"""),
            Json.parseToJsonElement((requested?.body as TextContent).text),
        )
    }

    private suspend fun assertHttpFailure(
        code: Int,
        call: suspend () -> Unit,
    ) {
        val failure = runCatching { call() }.exceptionOrNull()

        assertEquals("실제: $failure", code, (failure as? MinoDomainException.Http)?.code)
    }

    private companion object {
        val CREDENTIAL = SocialCredential(SocialLoginProvider.GOOGLE, "social-token")

        /** 추가와 해제의 성공 본문은 쓰지 않는다는 계약이라, 스키마를 만족하지 않는 본문을 준다. */
        const val UNUSED_BODY = "{}"
    }
}
