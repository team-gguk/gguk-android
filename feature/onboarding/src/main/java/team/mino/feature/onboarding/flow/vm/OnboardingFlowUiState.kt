package team.mino.feature.onboarding.flow.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.domain.model.OnboardingStep

/**
 * 온보딩 플로우의 상태. 필드는 `docs/specs/onboarding-flow/data-model.md` §3이 소유한다.
 *
 * 단계 수나 진행률은 두지 않는다(UX-006).
 *
 * @property isLoading 시작할 단계를 정하는 중.
 * @property createdRoomId 온보딩에서 만든 공동방.
 * @property invitedRoomId 초대로 참여한 방. 튜토리얼을 마친 뒤의 도착지다.
 */
internal data class OnboardingFlowUiState(
    val isLoading: Boolean = true,
    val step: OnboardingStep = OnboardingStep.PROFILE,
    val createdRoomId: String? = null,
    val invitedRoomId: String? = null,
    val invitation: InvitationStatus = InvitationStatus.Idle,
) : UiState
