package team.mino.core.data.network.dto.response

import kotlinx.serialization.Serializable

/**
 * 발급·로그인·갱신 응답이 공통으로 담는 토큰 쌍.
 *
 * 만료 시각은 ISO-8601 문자열이다. 만료는 서버의 401로 알기 때문에 앱은 쓰지 않는다
 * (`docs/specs/anonymous-auth-session/research.md` R-020).
 */
@Serializable
internal data class AuthTokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAt: String,
    val refreshExpiresAt: String,
) {
    /** 로그나 오류 기록에 토큰이 남지 않게 가린다. */
    override fun toString(): String =
        "AuthTokenResponse(accessToken=***, refreshToken=***, " +
            "accessExpiresAt=$accessExpiresAt, refreshExpiresAt=$refreshExpiresAt)"
}
