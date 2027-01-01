package team.mino.feature.onboarding.fake

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository

/** 온보딩은 세션을 읽기만 한다. 다른 함수를 부르면 터진다. */
internal class FakeSessionRepository(
    var state: SessionState,
) : SessionRepository {
    override suspend fun currentState(): SessionState = state

    override fun observeState(): Flow<SessionState> = error("unused")

    override suspend fun startGuestSession(): Unit = error("unused")

    override suspend fun resumeLegacySession(): Unit = error("unused")

    override suspend fun login(credential: SocialCredential): Unit = error("unused")

    override suspend fun logout(): Unit = error("unused")

    override suspend fun withdraw(): Unit = error("unused")

    override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
}
