package team.mino.feature.room.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository

/** `:feature:room` 테스트용 [SessionRepository] 테스트 더블. 이 모듈은 세션을 읽기만 하므로 나머지는 부르면 터진다. */
internal class FakeSessionRepository : SessionRepository {
    val state = MutableStateFlow<SessionState>(SessionState.Active(type = SessionType.MEMBER, id = "session-1"))

    override fun observeState(): Flow<SessionState> = state

    override suspend fun currentState(): SessionState = state.value

    override suspend fun startGuestSession(): Unit = error("unused")

    override suspend fun resumeLegacySession(): Unit = error("unused")

    override suspend fun login(credential: SocialCredential): Unit = error("로그인은 로그인 화면이 한다")

    override suspend fun logout(): Unit = error("unused")

    override suspend fun withdraw(): Unit = error("unused")

    override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
}
