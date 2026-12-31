package team.mino.core.domain.model

/**
 * 초대 코드로 방에 참여한 결과. `AcceptInvitationUseCase`의 반환 타입이다.
 *
 * 연결 실패처럼 다시 시도할 수 있는 실패는 이 타입으로 표현하지 않는다 — 예외로 던져진다.
 */
sealed interface InvitationAcceptance {
    /** 참여했다. 이미 그 방의 멤버였던 경우도 같다. */
    data class Joined(val roomId: String) : InvitationAcceptance

    /** 다시 시도해도 참여할 수 없는 초대다. */
    data object Unavailable : InvitationAcceptance
}
