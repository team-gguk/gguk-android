package team.mino.core.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import team.mino.core.data.network.dto.request.AvatarRequest
import team.mino.core.data.network.dto.request.ProfileRequest
import team.mino.core.data.network.extension.convertDomainException
import team.mino.core.data.network.service.UserApiService

/**
 * `user` 태그 테스트가 공유하는 경로·본문. 두 벌로 두면 한쪽만 갱신됐을 때 두 테스트가 서로 다른 서버 계약을
 * 가정한 채 통과한다.
 */
internal const val USERS_PATH = "/api/v1/users"

internal const val USERS_ME_PATH = "/api/v1/users/me"

internal const val IDENTITIES_PATH = "/api/v1/users/me/identities"

internal const val PROFILE_BODY =
    """{"data":{"id":"u-1","nickname":"꾹이","avatar":{"color":"red"},"createdAt":"2026-08-28T00:00:00Z"}}"""

internal fun profileRequest(): ProfileRequest = ProfileRequest(nickname = "꾹이", avatar = AvatarRequest("red"))

/** `provider to linkedAt` 쌍을 [PROFILE_BODY]와 같은 프로필에 실은 `GET /api/v1/users/me` 본문. */
internal fun profileBodyWithIdentities(vararg identities: Pair<String, String>): String {
    val items =
        identities.joinToString(",") { (provider, linkedAt) ->
            """{"provider":"$provider","linkedAt":"$linkedAt"}"""
        }
    return """{"data":{"id":"u-1","nickname":"꾹이","avatar":{"color":"red"},"createdAt":"2026-08-28T00:00:00Z",""" +
        """"identities":[$items]}}"""
}

internal fun errorBody(errorCode: String): String = """{"errorCode":"$errorCode","message":"메시지"}"""

internal fun userApiService(engine: MockEngine): UserApiService =
    UserApiService(
        HttpClient(engine) {
            expectSuccess = true
            convertDomainException()
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        },
    )
