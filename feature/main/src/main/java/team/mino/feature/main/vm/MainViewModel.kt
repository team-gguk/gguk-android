package team.mino.feature.main.vm

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import team.mino.core.common.android.extension.launchSafely
import team.mino.core.domain.repository.LastMainTabRepository
import team.mino.feature.main.MainTab
import javax.inject.Inject

@HiltViewModel
internal class MainViewModel @Inject constructor(
    private val lastMainTabRepository: LastMainTabRepository,
) : ViewModel() {
    /** 다음 실행에서 스플래시가 읽을 마지막 탭을 적는다(→ docs/specs/splash-screen/contracts/main-entry.md 「마지막 탭」). */
    fun saveLastTab(tab: MainTab) {
        launchSafely { lastMainTabRepository.setLastTab(tab.name) }
    }
}
