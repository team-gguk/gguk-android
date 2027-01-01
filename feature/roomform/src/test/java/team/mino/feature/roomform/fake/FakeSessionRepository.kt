package team.mino.feature.roomform.fake

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository

/** 진입 판정은 세션을 읽기만 한다. 나머지를 부르면 실패한다. */
internal class FakeSessionRepository(
    private val state: SessionState,
) : SessionRepository {
    override suspend fun currentState(): SessionState = state

    override fun observeState(): Flow<SessionState> = notUsed()

    override suspend fun startGuestSession(): Unit = notUsed()

    override suspend fun resumeLegacySession(): Unit = notUsed()

    override suspend fun login(credential: SocialCredential): Unit = notUsed()

    override suspend fun logout(): Unit = notUsed()

    override suspend fun withdraw(): Unit = notUsed()

    override suspend fun consumeEndReason(): SessionEndReason? = notUsed()

    private fun notUsed(): Nothing = error("진입 판정은 이 함수를 쓰지 않는다.")
}
