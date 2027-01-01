package team.mino.feature.onboarding.flow.vm

/**
 * 초대 참여의 진행과 결과. 셸이 그래프 위에 겹쳐 그린다. 상태마다의 표시는
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2 「겹쳐 그리는 것」이 소유한다.
 */
internal sealed interface InvitationStatus {
    data object Idle : InvitationStatus

    /** 참여하거나 참여한 방을 확인하는 중이다. [isProgressVisible]이 거짓이어도 입력은 막는다. */
    data class InProgress(
        val isProgressVisible: Boolean,
    ) : InvitationStatus

    /** 다시 시도해도 참여할 수 없는 초대다. */
    data object Unavailable : InvitationStatus

    /** 다시 시도할 수 있는 실패다. */
    data class Failed(
        val isNetworkError: Boolean,
    ) : InvitationStatus
}
