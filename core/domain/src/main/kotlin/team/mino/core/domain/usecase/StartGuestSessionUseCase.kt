package team.mino.core.domain.usecase

import team.mino.core.domain.repository.SessionRepository
import javax.inject.Inject

class StartGuestSessionUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
) {
    suspend operator fun invoke() = sessionRepository.startGuestSession()
}
