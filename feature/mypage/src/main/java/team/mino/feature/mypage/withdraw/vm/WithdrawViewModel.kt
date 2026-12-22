package team.mino.feature.mypage.withdraw.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import javax.inject.Inject

@HiltViewModel
internal class WithdrawViewModel
    @Inject
    constructor() :
    ViewModel(),
        MviContainer<WithdrawUiState, WithdrawSideEffect> by mviContainer(WithdrawUiState()) {
        fun processIntent(intent: WithdrawIntent) {
            when (intent) {
                WithdrawIntent.OnBackClick -> post(WithdrawSideEffect.NavigateBack)
                WithdrawIntent.OnAgreementClick -> updateState { copy(isAgreed = !isAgreed) }
                // ponytail: 탈퇴 mock — 실제 연동 때 탈퇴 UseCase 호출로 교체한다.
                WithdrawIntent.OnWithdrawClick -> if (state.value.isAgreed) post(WithdrawSideEffect.Withdraw)
            }
        }

        private fun post(effect: WithdrawSideEffect) {
            launchSafely { postSideEffect(effect) }
        }
    }
