package team.mino.core.data.network.dto.request

import kotlinx.serialization.Serializable

/** 로그인 수단 추가(`POST /api/v1/users/me/identities`) 요청. [provider]는 서버가 정한 제공자 문자열이다. */
@Serializable
internal data class LinkIdentityRequest(
    val provider: String,
    val idToken: String,
) {
    /** 로그나 오류 기록에 [idToken]이 남지 않게 가린다. */
    override fun toString(): String = "LinkIdentityRequest(provider=$provider, idToken=***)"
}
