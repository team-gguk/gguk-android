package team.mino.core.domain.usecase

import team.mino.core.domain.repository.PushRegistrationRepository
import javax.inject.Inject

/**
 * 앱 시작(Splash)·세션과 프로필의 변화(`PushSessionObserver`)·토큰 갱신 콜백·마이페이지 알림 권한 허용,
 * 네 호출 지점이 공유하는 단일 진입점. 등록할 수 있는지는 호출자가 확인하지 않는다
 * (`docs/specs/push-notification/research.md` R-018).
 *
 * 무인자다 — 갱신 콜백이 새 토큰 값을 넘겨받더라도 그 값을 쓰지 않고 다시 조회한다
 * (`docs/specs/push-notification/research.md` D5).
 */
class RegisterPushTokenUseCase @Inject constructor(
    private val pushRegistrationRepository: PushRegistrationRepository,
) {
    suspend operator fun invoke() = pushRegistrationRepository.registerCurrentToken()
}
