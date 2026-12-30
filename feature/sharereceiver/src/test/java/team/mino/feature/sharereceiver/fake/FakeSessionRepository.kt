package team.mino.feature.sharereceiver.fake

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository

/**
 * `:feature:sharereceiver` 테스트용 [SessionRepository] 테스트 더블.
 *
 * **[currentState] 말고는 부르면 터진다.** 이 진입점은 세션을 확인만 한다(인증 세션 계약 S-6). 발급이나
 * 이어받기를 불러도 성공하면 화면은 정상으로 보이므로, 상태가 아니라 호출 자체를 실패로 만든다.
 */
internal class FakeSessionRepository(
    var state: SessionState = SessionState.Active(type = SessionType.GUEST, id = "session-1"),
) : SessionRepository {
    /** 세션 확인이 실제로 조회 경로를 지났는지 본다. */
    var currentStateCallCount: Int = 0
        private set

    override suspend fun currentState(): SessionState {
        currentStateCallCount++
        return state
    }

    override fun observeState(): Flow<SessionState> = error("unused")

    override suspend fun startGuestSession(): Unit = error("공유 수신은 비회원 세션을 발급하지 않는다")

    override suspend fun resumeLegacySession(): Unit = error("공유 수신은 예전 세션을 이어받지 않는다")

    override suspend fun login(credential: SocialCredential): Unit = error("unused")

    override suspend fun logout(): Unit = error("unused")

    override suspend fun withdraw(): Unit = error("unused")

    override suspend fun consumeEndReason(): SessionEndReason? = error("종료 이유는 로그인 화면이 꺼낸다")
}
