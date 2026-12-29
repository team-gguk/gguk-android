package team.mino.core.data.network.dto.request

import kotlinx.serialization.Serializable

/**
 * 소셜 로그인(`POST /api/v1/auth/login`) 요청.
 *
 * [provider]는 서버가 정한 제공자 문자열(`google`·`kakao`)이다. DTO는 도메인 타입을 알지 못하므로 변환은 호출자가 한다.
 */
@Serializable
internal data class LoginRequest(
    val provider: String,
    val idToken: String,
) {
    /** 로그나 오류 기록에 [idToken]이 남지 않게 가린다. */
    override fun toString(): String = "LoginRequest(provider=$provider, idToken=***)"
}

/** 토큰 갱신(`POST /api/v1/auth/refresh`) 요청. */
@Serializable
internal data class RefreshRequest(
    val refreshToken: String,
) {
    /** 로그나 오류 기록에 토큰이 남지 않게 가린다. */
    override fun toString(): String = "RefreshRequest(refreshToken=***)"
}
