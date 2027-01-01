package team.mino.feature.onboarding.fake

import team.mino.core.domain.model.OnboardingStep

/**
 * 가짜 저장소들이 함께 적는 호출 기록. 온보딩 기록, 기억한 초대, 서버 요청 사이의 순서를 한 목록에서 본다.
 *
 * 읽기(`getProgress`, `getInviteCode`, `currentState`)는 적지 않는다. 몇 번 읽는지는 계약이 아니다.
 */
internal class CallLog {
    private val recorded = mutableListOf<Call>()

    val calls: List<Call> get() = recorded.toList()

    fun record(call: Call) {
        recorded += call
    }

    fun clear() {
        recorded.clear()
    }
}

internal sealed interface Call {
    data object Reset : Call

    data class SetCurrentStep(
        val step: OnboardingStep,
    ) : Call

    data class SetCreatedRoomId(
        val roomId: String,
    ) : Call

    data class SetInvitedRoomId(
        val roomId: String,
    ) : Call

    data object MarkCompleted : Call

    data class ForgetInvitation(
        val inviteCode: String,
    ) : Call

    data object ClearInvitation : Call

    data class PreviewInvitation(
        val inviteCode: String,
    ) : Call

    data class JoinRoom(
        val roomId: String,
        val inviteCode: String,
    ) : Call

    data class GetRoom(
        val roomId: String,
    ) : Call
}
