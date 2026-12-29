package team.mino.core.data.repository

import kotlinx.coroutines.flow.Flow
import team.mino.core.data.session.SessionManager
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository
import javax.inject.Inject

/** 토큰을 다루는 [SessionManager]를 토큰 없는 도메인 표면으로 드러낸다. */
internal class SessionRepositoryImpl @Inject constructor(
    private val sessionManager: SessionManager,
) : SessionRepository {
    override fun observeState(): Flow<SessionState> = sessionManager.observeState()

    override suspend fun currentState(): SessionState = sessionManager.currentState()

    override suspend fun startGuestSession() = sessionManager.startGuestSession()

    override suspend fun resumeLegacySession() = sessionManager.resumeLegacySession()

    override suspend fun login(credential: SocialCredential) = sessionManager.login(credential)

    override suspend fun logout() = sessionManager.logout()

    override suspend fun withdraw() = sessionManager.withdraw()

    override suspend fun consumeEndReason(): SessionEndReason? = sessionManager.consumeEndReason()
}
