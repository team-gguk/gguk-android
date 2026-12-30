package team.mino.feature.mypage.withdraw.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.usecase.WithdrawUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class WithdrawViewModel
    @Inject
    constructor(
        private val withdraw: WithdrawUseCase,
    ) : ViewModel(),
        MviContainer<WithdrawUiState, WithdrawSideEffect> by mviContainer(WithdrawUiState()),
        DomainErrorEmitter by domainErrorEmitter() {
        fun processIntent(intent: WithdrawIntent) {
            // 탈퇴가 끝날 때까지 다시 누르거나 화면을 벗어나지 못하게 한다.
            if (state.value.isWithdrawing) return

            when (intent) {
                WithdrawIntent.OnBackClick -> launchSafely { postSideEffect(WithdrawSideEffect.NavigateBack) }
                WithdrawIntent.OnAgreementClick -> updateState { copy(isAgreed = !isAgreed) }
                WithdrawIntent.OnWithdrawClick -> if (state.value.isAgreed) startWithdraw()
            }
        }

        /** 성공하면 처리 중인 채로 둔다. 화면 이동은 세션이 끝난 것을 본 `SessionGuard`가 맡는다. */
        private fun startWithdraw() {
            updateState { copy(isWithdrawing = true) }
            launchSafely {
                val progressJob = launch {
                    delay(PROGRESS_DELAY)
                    updateState { copy(isProgressVisible = true) }
                }
                runCatchingDomain { withdraw() }
                    .onDomainFailure { error ->
                        progressJob.cancel()
                        updateState { copy(isWithdrawing = false, isProgressVisible = false) }
                        emitDomainError(error)
                    }
            }
        }

        private companion object {
            val PROGRESS_DELAY = 1.seconds
        }
    }
