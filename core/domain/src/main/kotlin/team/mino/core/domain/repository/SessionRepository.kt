package team.mino.core.domain.repository

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential

/**
 * 앱이 세션을 읽고 바꾸는 유일한 표면.
 *
 * 함수별 동작, 실패, 호출자가 지킬 조건은
 * `docs/specs/anonymous-auth-session/contracts/session-repository.md`가 소유한다.
 */
interface SessionRepository {
    fun observeState(): Flow<SessionState>

    suspend fun currentState(): SessionState

    suspend fun startGuestSession()

    suspend fun resumeLegacySession()

    suspend fun login(credential: SocialCredential)

    suspend fun logout()

    suspend fun withdraw()

    /** 아직 안내하지 않은 종료 이유를 돌려주고 지운다. 없으면 `null`이다. */
    suspend fun consumeEndReason(): SessionEndReason?
}
