package team.mino.feature.main.vm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.repository.LastMainTabRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_UNAVAILABLE_INVITE_CODE
import team.mino.feature.main.MainTab
import javax.inject.Inject

@HiltViewModel
internal class MainViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val lastMainTabRepository: LastMainTabRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
) : ViewModel() {
    /**
     * 참여할 수 없다고 안내할 초대의 코드. `null`이면 안내할 것이 없고, 빈 문자열이면 안내만 한다.
     *
     * 처음 값은 Activity의 extra다. 프로세스가 죽었다 살아나면 시스템이 원래 extra를 돌려주므로, 닫은 사실이
     * 남도록 저장 상태에서 읽는다(→ docs/specs/splash-screen/contracts/main-entry.md).
     */
    val unavailableInviteCode: StateFlow<String?> =
        savedStateHandle.getStateFlow(EXTRA_MAIN_UNAVAILABLE_INVITE_CODE, null)

    /** 다음 실행에서 스플래시가 읽을 마지막 탭을 적는다(→ docs/specs/splash-screen/contracts/main-entry.md 「마지막 탭」). */
    fun saveLastTab(tab: MainTab) {
        launchSafely { lastMainTabRepository.setLastTab(tab.name) }
    }

    /** 안내를 띄운 초대를 지운다. 안내하기 전에 지우면 앱이 꺼졌을 때 안내 없이 초대만 사라진다. */
    fun forgetUnavailableInvite(inviteCode: String) {
        if (inviteCode.isEmpty()) return
        launchSafely { pendingInvitationRepository.forget(inviteCode) }
    }

    fun dismissUnavailableInvite() {
        savedStateHandle[EXTRA_MAIN_UNAVAILABLE_INVITE_CODE] = null
    }
}
