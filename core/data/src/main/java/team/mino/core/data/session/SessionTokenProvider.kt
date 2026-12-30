package team.mino.core.data.session

/**
 * 서버 요청에 붙일 토큰의 출처. 계약은
 * `docs/specs/anonymous-auth-session/contracts/identity-proof-attachment.md` §1이 소유한다.
 */
internal interface SessionTokenProvider {
    /** 현재 세션의 토큰. 꾹 세션이 없으면 `null`이다. 네트워크 왕복이 없다. */
    suspend fun current(): SessionToken?

    /**
     * 서버가 거절한 [rejected]를 대신할 토큰을 돌려준다. 다른 호출이 이미 갱신했으면 그 토큰을 준다.
     *
     * 세션이 없거나 바뀌었거나 갱신이 최종 거부되면 `MinoDomainException.Auth`를 던진다.
     */
    suspend fun refresh(rejected: SessionToken): SessionToken
}

/** 요청 하나에 쓰는 토큰. [sessionId]는 앱이 만든 값이며 서버로 보내지 않는다. */
internal class SessionToken(
    val sessionId: String,
    val accessToken: String,
)
