package team.mino.core.domain.usecase

import kotlinx.coroutines.CancellationException
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.LoginResult
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * 로그인하고, 전후의 서버 user id를 비교해 계정을 구분한다(`docs/specs/login/research.md` R-006).
 *
 * 로그인의 실패는 그대로 전파한다. 전후 조회의 실패는 구분만 [LoginAccountKind.UNKNOWN]으로 만든다.
 */
class LoginUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(credential: SocialCredential): LoginResult {
        val userIdBefore = userIdOrNull()
        sessionRepository.login(credential)
        val userIdAfter = userIdOrNull()

        return LoginResult(
            accountKind =
                when {
                    userIdBefore == null || userIdAfter == null -> LoginAccountKind.UNKNOWN
                    userIdBefore == userIdAfter -> LoginAccountKind.NEW
                    else -> LoginAccountKind.EXISTING
                },
        )
    }

    private suspend fun userIdOrNull(): String? =
        try {
            profileRepository.currentUserId()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 이미 끝난 로그인을 안내 문구용 조회 때문에 실패로 만들지 않는다. 넓게 잡는 것은 의도한 예외다
            // (`docs/adr/2026-12-29-social-login-broad-catch-exception.md`).
            null
        }
}
