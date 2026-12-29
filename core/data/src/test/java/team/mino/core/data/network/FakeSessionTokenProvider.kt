package team.mino.core.data.network

import team.mino.core.data.session.SessionToken
import team.mino.core.data.session.SessionTokenProvider
import team.mino.core.errorhandling.MinoDomainException

/**
 * 현재 토큰과 갱신 결과를 지정할 수 있는 [SessionTokenProvider].
 *
 * 세션이 끝났거나 바뀐 뒤의 갱신은 실제 계약대로 `Auth`로 실패한다.
 */
internal class FakeSessionTokenProvider(
    var token: SessionToken?,
) : SessionTokenProvider {
    /** 갱신으로 받을 access 토큰. */
    var renewedAccessToken = "renewed-access-token"
    var refreshError: MinoDomainException? = null

    /** 갱신을 요청하며 넘긴 access 토큰. */
    val rejectedAccessTokens = mutableListOf<String>()

    override suspend fun current(): SessionToken? = token

    override suspend fun refresh(rejected: SessionToken): SessionToken {
        rejectedAccessTokens += rejected.accessToken
        refreshError?.let { throw it }
        if (token?.sessionId != rejected.sessionId) {
            throw MinoDomainException.Auth(IllegalStateException("세션이 끝났거나 바뀌었다"))
        }
        return SessionToken(rejected.sessionId, renewedAccessToken).also { token = it }
    }
}
