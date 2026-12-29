package team.mino.feature.roomform.entry.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.architecture.MviContainer
import team.mino.core.common.android.architecture.mviContainer
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ONBOARDING
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ROOM_ID
import team.mino.feature.roomform.form.vm.RoomFormOutcome
import javax.inject.Inject

/**
 * 폼을 열기 전에 로그인이 필요한지 가른다. 진입 인자는 Activity의 Intent에서 온다.
 *
 * 온보딩의 비회원에게는 로그인을 묻지 않고 건너뛴 것으로 끝낸다. 온보딩은 취소를 받으면 폼을 다시 열어,
 * 시트를 띄우면 닫을 때마다 되풀이된다(docs/specs/login/research.md R-004).
 *
 * 로그인 시트를 연 뒤나 폼을 연 뒤에 프로세스가 죽을 수 있어 두 사실을 [SavedStateHandle]에 남긴다.
 * 남기지 않으면 되살아난 화면이 로그인 시트를 한 번 더 연다.
 */
@HiltViewModel
internal class RoomFormEntryViewModel
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        private val sessionRepository: SessionRepository,
    ) :
    ViewModel(),
        MviContainer<RoomFormEntryUiState, RoomFormEntrySideEffect> by mviContainer(RoomFormEntryUiState()) {
        init {
            val isEdit = savedStateHandle.get<String>(EXTRA_ROOM_FORM_ROOM_ID) != null
            when {
                isEdit || savedStateHandle[KEY_FORM_OPENED] ?: false -> openForm()
                savedStateHandle[KEY_LOGIN_OPENED] ?: false -> Unit
                else -> checkMember()
            }
        }

        fun processIntent(intent: RoomFormEntryIntent) {
            when (intent) {
                RoomFormEntryIntent.LoginOpened -> savedStateHandle[KEY_LOGIN_OPENED] = true
                is RoomFormEntryIntent.LoggedIn -> {
                    updateState { copy(loginNotice = intent.notice) }
                    openForm()
                }
                RoomFormEntryIntent.LoginCanceled -> finish(RoomFormOutcome.Cancelled)
            }
        }

        private fun checkMember() {
            launchSafely {
                val session = sessionRepository.currentState()
                val isMember = session is SessionState.Active && session.type == SessionType.MEMBER
                when {
                    isMember -> openForm()
                    savedStateHandle[EXTRA_ROOM_FORM_ONBOARDING] ?: false -> finish(RoomFormOutcome.Skipped)
                    else -> postSideEffect(RoomFormEntrySideEffect.OpenLogin)
                }
            }
        }

        private fun openForm() {
            savedStateHandle[KEY_FORM_OPENED] = true
            updateState { copy(isFormVisible = true) }
        }

        private fun finish(outcome: RoomFormOutcome) {
            launchSafely { postSideEffect(RoomFormEntrySideEffect.Finish(outcome)) }
        }

        private companion object {
            const val KEY_LOGIN_OPENED = "login_opened"
            const val KEY_FORM_OPENED = "form_opened"
        }
    }
