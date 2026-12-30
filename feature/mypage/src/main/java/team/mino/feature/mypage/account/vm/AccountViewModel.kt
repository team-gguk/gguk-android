package team.mino.feature.mypage.account.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.repository.AccountRepository
import team.mino.core.domain.usecase.LogoutUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import team.mino.core.navigation.activity.launcher.LoginLauncher
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class AccountViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val logout: LogoutUseCase,
        // Route가 Activity 전환을 실행할 때 쓴다. Composable은 Hilt 주입을 받지 못해 여기서 주입받는다.
        val loginLauncher: LoginLauncher,
    ) : ViewModel(),
        MviContainer<AccountUiState, AccountSideEffect> by mviContainer(AccountUiState()),
        DomainErrorEmitter by domainErrorEmitter() {
        /** 해제 실패. 위임한 `domainErrors`는 로그아웃 실패만 싣는다. */
        val unlinkErrors: DomainErrorEmitter = domainErrorEmitter()

        private var loadJob: Job? = null

        fun processIntent(intent: AccountIntent) {
            // 해제나 로그아웃이 끝날 때까지 다시 확인하거나 화면을 벗어나지 못하게 한다.
            if (state.value.isProcessing) return

            when (intent) {
                AccountIntent.OnScreenResumed, AccountIntent.OnRetryClick -> refreshLoginMethods()
                AccountIntent.OnBackClick -> post(AccountSideEffect.NavigateBack)
                AccountIntent.OnAddMethodClick ->
                    post(AccountSideEffect.NavigateToAddMethod(state.value.addableProviders))
                // 목록은 돌아올 때의 OnScreenResumed가 다시 읽는다.
                is AccountIntent.OnMethodAdded ->
                    intent.provider?.let { post(AccountSideEffect.ShowMethodAdded(it)) }
                is AccountIntent.OnUnlinkClick ->
                    updateState { if (canUnlink) copy(dialog = AccountDialog.Unlink(intent.method)) else this }
                AccountIntent.OnSignOutClick -> updateState { copy(dialog = AccountDialog.SignOut) }
                AccountIntent.OnWithdrawClick -> post(AccountSideEffect.NavigateToWithdraw)
                AccountIntent.OnDialogConfirmed -> confirmDialog()
                AccountIntent.OnDialogDismissed -> updateState { copy(dialog = null) }
            }
        }

        private fun refreshLoginMethods() {
            loadJob?.cancel()
            loadJob = launchSafely { loadLoginMethods() }
        }

        private suspend fun loadLoginMethods() {
            runCatchingDomain { accountRepository.getLoginMethods() }
                .onSuccess { updateState { copy(loginMethods = it, loadError = null) } }
                .onDomainFailure { error -> updateState { copy(loadError = error) } }
        }

        private fun confirmDialog() {
            when (val dialog = state.value.dialog) {
                is AccountDialog.Unlink -> unlink(dialog.method)
                AccountDialog.SignOut -> signOut()
                null -> Unit
            }
        }

        /** 성공과 실패에 상관없이 목록을 다시 읽은 뒤에 끝낸다. 다른 기기에서 바뀐 것도 이때 맞춰진다. */
        private fun unlink(method: LoginMethod) {
            // 해제 전에 보낸 조회가 늦게 끝나 옛 목록으로 덮지 않게 한다.
            loadJob?.cancel()
            val progressJob = startProcessing()
            launchSafely {
                val result = runCatchingDomain { accountRepository.unlink(method) }
                loadLoginMethods()
                finishProcessing(progressJob)
                result
                    .onSuccess { postSideEffect(AccountSideEffect.ShowMethodUnlinked(method)) }
                    .onDomainFailure(unlinkErrors::emitDomainError)
            }
        }

        /** 성공하면 처리 중인 채로 둔다. 화면 이동은 세션이 끝난 것을 본 `SessionGuard`가 맡는다. */
        private fun signOut() {
            val progressJob = startProcessing()
            launchSafely {
                runCatchingDomain { logout() }
                    .onDomainFailure { error ->
                        finishProcessing(progressJob)
                        emitDomainError(error)
                    }
            }
        }

        /** 처리가 길어지면 진행 표시를 켜는 Job을 돌려준다. */
        private fun startProcessing(): Job {
            updateState { copy(isProcessing = true) }
            return launchSafely {
                delay(PROGRESS_DELAY)
                updateState { copy(isProgressVisible = true) }
            }
        }

        private fun finishProcessing(progressJob: Job) {
            progressJob.cancel()
            updateState { copy(dialog = null, isProcessing = false, isProgressVisible = false) }
        }

        private fun post(effect: AccountSideEffect) {
            launchSafely { postSideEffect(effect) }
        }

        private companion object {
            val PROGRESS_DELAY = 1.seconds
        }
    }
