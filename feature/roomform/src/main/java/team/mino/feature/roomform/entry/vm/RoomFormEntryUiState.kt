package team.mino.feature.roomform.entry.vm

import androidx.compose.runtime.Immutable
import team.mino.core.common.android.architecture.UiState
import team.mino.feature.roomform.entry.model.LoginNotice

/**
 * @property isFormVisible 폼을 열어도 되는지. 정해지기 전에는 아무것도 그리지 않는다.
 * @property loginNotice 로그인을 거쳐 폼이 열렸을 때의 안내.
 */
@Immutable
internal data class RoomFormEntryUiState(
    val isFormVisible: Boolean = false,
    val loginNotice: LoginNotice? = null,
) : UiState
