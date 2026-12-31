package team.mino.feature.profile.main.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.SaveProfileUseCase
import team.mino.core.domain.usecase.ValidateNicknameUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.domainErrorEmitter
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import team.mino.feature.profile.ProfileMain
import team.mino.feature.profile.main.model.ProfileEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * 프로필 설정 화면의 ViewModel.
 *
 * 진입점은 화면으로 드릴링하지 않고 여기서 라우트 인자로 복원해 상태의 초기값으로 넣는다.
 *
 * 저장 실패는 SideEffect가 아니라 [DomainErrorEmitter]로 나간다 — 채널이 ViewModel 인스턴스별이라
 * `ProfileRoute`가 직접 수집한다.
 *
 * 저장된 프로필의 구독과 갱신도 여기서 건다. 화면은 조회를 걸지 않는다.
 */
@HiltViewModel
internal class ProfileViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val validateNickname: ValidateNicknameUseCase,
        private val saveProfile: SaveProfileUseCase,
        private val profileRepository: ProfileRepository,
        private val sessionRepository: SessionRepository,
    ) :
    ViewModel(),
        MviContainer<ProfileUiState, ProfileSideEffect> by mviContainer(
            ProfileUiState(
                entryPoint = ProfileEntryPoint.from(savedStateHandle[KEY_ENTRY_POINT]),
            ),
        ),
        DomainErrorEmitter by domainErrorEmitter() {
        init {
            if (state.value.entryPoint == ProfileEntryPoint.MyPage) observeSavedProfile()
            observeSession()
        }

        /**
         * 저장된 값을 계속 구독해 화면을 채운다. 온보딩의 폼은 언제나 빈 채로 시작하므로 부르지 않는다.
         *
         * 갱신은 첫 값이 없을 때 한 번만 건다. 그 뒤의 `null`은 세션이 끝나며 비워진 것이라 무시하고,
         * 이동은 `SessionGuard`가 맡는다.
         */
        private fun observeSavedProfile() {
            launchSafely {
                profileRepository.observeProfile().withIndex().collect { (index, saved) ->
                    when {
                        saved != null -> applySavedProfile(saved)
                        index == 0 -> launch { refreshSavedProfile() }
                    }
                }
            }
        }

        /**
         * 비교 기준을 바꾸고, 사용자가 고치지 않았으면 입력도 함께 바꾼다. 고쳤는지는 바뀌기 전의 기준으로 가른다.
         *
         * 채운 값은 사용자의 입력이 아니므로 손댄 것으로 치지 않는다.
         */
        private fun applySavedProfile(saved: Profile) {
            updateState {
                if (isUnedited) {
                    copy(
                        nickname = saved.nickname,
                        avatar = saved.avatar,
                        isNicknameValid = validateNickname(saved.nickname),
                        isNicknameTouched = false,
                        savedProfile = saved,
                    )
                } else {
                    copy(savedProfile = saved)
                }
            }
        }

        /**
         * 성공한 값은 구독으로 흘러온다. 실패는 알리지 않는다 — 이 화면의 오류 통로는 저장 실패 문구로 이어져,
         * 누르지도 않은 저장이 실패했다고 보이게 된다. 저장은 비활성인 채로 남고 뒤로 나갈 수 있다.
         */
        private suspend fun refreshSavedProfile() {
            runCatchingDomain { profileRepository.refreshProfile() }
                .onDomainFailure {
                    // 화면 계약 §5의 3이 알리지 않기로 정한 실패라, 결과를 버리는 대신 빈 소비로 드러낸다.
                }
        }

        /** 이 화면에 머문 채 회원이 될 수 있어 계속 구독한다. 입력하던 값은 건드리지 않는다. */
        private fun observeSession() {
            launchSafely {
                sessionRepository.observeState().collect { session ->
                    updateState { copy(isGuest = (session as? SessionState.Active)?.type == SessionType.GUEST) }
                }
            }
        }

        fun processIntent(intent: ProfileIntent) {
            when (intent) {
                is ProfileIntent.NicknameChanged -> changeNickname(intent.value)
                is ProfileIntent.AvatarSelected -> selectAvatar(intent.avatar)
                ProfileIntent.ClearClicked -> clear()
                ProfileIntent.SaveClicked -> save()
                ProfileIntent.LoginClicked -> openLogin()
                ProfileIntent.BackClicked -> goBack()
                ProfileIntent.LeaveConfirmed -> confirmLeave()
                ProfileIntent.LeaveDismissed -> dismissLeaveDialog()
            }
        }

        /**
         * 입력을 막거나 자르지 않고 그대로 담는다. 상한을 넘긴 값도 화면에 보이면서 오류가 되며,
         * 길이는 [ValidateNicknameUseCase]가 판정한다.
         */
        private fun changeNickname(value: String) {
            updateState {
                copy(
                    nickname = value,
                    isNicknameValid = validateNickname(value),
                    isNicknameTouched = true,
                )
            }
        }

        private fun selectAvatar(avatar: ProfileAvatar) {
            updateState { copy(avatar = avatar) }
        }

        /**
         * 입력을 진입 직후와 같은 상태로 되돌린다. `isNicknameTouched`까지 함께 내려야 지운 직후에
         * 오류 문구가 뜨지 않는다. 저장 중에는 무시한다.
         */
        private fun clear() {
            if (state.value.isSaving) return

            updateState {
                copy(
                    nickname = "",
                    avatar = ProfileAvatar.Default,
                    isNicknameValid = false,
                    isNicknameTouched = false,
                )
            }
        }

        /**
         * 저장 중에 들어온 저장은 버린다 — 가드는 코루틴 밖에서 걸어야 두 번째 요청이 시작조차 하지 못한다.
         *
         * 아바타는 선택 입력이라 고르지 않은 채로도 저장된다. 그때는 상태의 처음 값인
         * [ProfileAvatar.Default]가 그대로 나간다.
         *
         * 성공하면 저장 중인 채로 둔다. 화면이 닫히는 동안 다시 저장되지 않게 한다.
         * 실패하면 저장 중 표시만 되돌리고 입력값은 손대지 않아 사용자가 그대로 다시 시도할 수 있다.
         */
        private fun save() {
            val current = state.value
            if (current.isSaving || !current.isSaveEnabled) return

            updateState { copy(isSaving = true) }
            launchSafely {
                val progressJob = launch {
                    delay(SAVE_PROGRESS_DELAY)
                    updateState { copy(isSaveProgressVisible = true) }
                }
                val result = runCatchingDomain {
                    saveProfile(
                        rawNickname = current.nickname,
                        avatar = current.avatar,
                        mode = current.entryPoint.saveMode,
                    )
                }
                progressJob.cancel()

                result
                    .onSuccess { postSideEffect(ProfileSideEffect.SaveCompleted) }
                    .onDomainFailure { error ->
                        updateState { copy(isSaving = false, isSaveProgressVisible = false) }
                        emitDomainError(error)
                    }
            }
        }

        /** 저장 중에 계정이 바뀌면 프로필이 엇갈려 저장되므로 무시한다. */
        private fun openLogin() {
            if (state.value.isSaving) return

            sendEffect(ProfileSideEffect.OpenLogin)
        }

        /**
         * 온보딩은 프로필 없이 지나갈 수 없어 닫지 않는다. 화면이 남으므로 저장 중이어도 저장은 이어진다.
         *
         * 마이페이지는 저장 중이면 무시한다. 확인창으로 저장되지 않는다고 안내한 뒤에 저장이 끝날 수 있다.
         */
        private fun goBack() {
            val current = state.value
            when (current.entryPoint) {
                ProfileEntryPoint.Onboarding -> sendEffect(ProfileSideEffect.MoveToBackground)
                ProfileEntryPoint.MyPage ->
                    when {
                        current.isSaving -> Unit
                        current.hasChanges -> updateState { copy(isLeaveDialogVisible = true) }
                        else -> sendEffect(ProfileSideEffect.Close)
                    }
            }
        }

        private fun confirmLeave() {
            dismissLeaveDialog()
            sendEffect(ProfileSideEffect.Close)
        }

        private fun dismissLeaveDialog() {
            updateState { copy(isLeaveDialogVisible = false) }
        }

        private fun sendEffect(effect: ProfileSideEffect) {
            launchSafely { postSideEffect(effect) }
        }

        private companion object {
            val SAVE_PROGRESS_DELAY = 1.seconds

            // `toRoute()`는 Bundle을 거쳐 JVM 테스트에서 진입 경로를 고정할 수 없어 이름으로 읽는다.
            val KEY_ENTRY_POINT = ProfileMain::entryPoint.name
        }
    }
