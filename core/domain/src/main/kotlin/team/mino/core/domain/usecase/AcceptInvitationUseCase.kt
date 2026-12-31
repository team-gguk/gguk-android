package team.mino.core.domain.usecase

import team.mino.core.domain.model.InvitationAcceptance
import team.mino.core.errorhandling.MinoDomainException
import javax.inject.Inject

/**
 * 초대 코드로 방에 참여하고, 다시 시도해도 참여할 수 없는 초대를 일시적 실패와 가른다.
 * 일시적 실패는 받은 예외를 그대로 던진다.
 *
 * 온보딩 기록과 기억한 초대는 바꾸지 않는다 — 부르는 쪽의 몫이다. 응답별 결과는
 * `docs/specs/splash-screen/contracts/invitation-acceptance.md` §2가 소유한다.
 */
class AcceptInvitationUseCase @Inject constructor(
    private val joinRoomByInviteCode: JoinRoomByInviteCodeUseCase,
) {
    suspend operator fun invoke(inviteCode: String): InvitationAcceptance =
        try {
            InvitationAcceptance.Joined(joinRoomByInviteCode(inviteCode))
        } catch (e: MinoDomainException.Http) {
            if (e.code !in UNAVAILABLE_CODES) throw e
            InvitationAcceptance.Unavailable
        }

    private companion object {
        val UNAVAILABLE_CODES = setOf(400, 403, 404)
    }
}
