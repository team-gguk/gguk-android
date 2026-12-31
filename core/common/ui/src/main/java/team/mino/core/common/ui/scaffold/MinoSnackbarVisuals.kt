package team.mino.core.common.ui.scaffold

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals

/**
 * 제목과 설명 두 줄에 아이콘을 고를 수 있는 스낵바. `SnackbarHostState.showSnackbar(visuals)`로 띄운다.
 *
 * [MinoScaffold]가 화면에 뜬 뒤 3초에 거두므로 띄우는 쪽은 시간을 재지 않는다. 액션과 닫기 버튼은 없다.
 *
 * @param description 제목 아래의 설명. `null`이면 제목만 그린다.
 */
class MinoSnackbarVisuals(
    override val message: String,
    val description: String? = null,
    val icon: MinoSnackbarIcon = MinoSnackbarIcon.Check,
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false

    // M3에는 3초가 없어(Short는 4초) 스스로 닫히지 않게 두고 셸이 시간을 잰다.
    override val duration: SnackbarDuration = SnackbarDuration.Indefinite
}

enum class MinoSnackbarIcon {
    None,
    Check,
    Error,
}
