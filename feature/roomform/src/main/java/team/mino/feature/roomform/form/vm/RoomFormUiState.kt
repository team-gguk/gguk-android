package team.mino.feature.roomform.form.vm

import androidx.compose.runtime.Immutable
import team.mino.core.common.android.architecture.UiState
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDescriptionValidation
import team.mino.core.domain.model.RoomDraft
import team.mino.core.domain.model.RoomNameValidation
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.roomform.form.model.RoomFormDialog
import team.mino.feature.roomform.form.model.RoomFormMode

/** 폼의 세 입력값. 입력한 그대로 담으며 상한을 넘어도 자르지 않는다. */
@Immutable
internal data class RoomFormValues(
    val name: String = "",
    val description: String = "",
    val color: RoomColor = RoomColor.DEFAULT,
) {
    fun toDraft(): RoomDraft = RoomDraft(name = name.trim(), description = description, color = color)
}

/**
 * @property initial 처음 값. 편집은 불러온 값이다.
 * @property loadError 편집할 방을 불러오지 못한 이유.
 * @property isSubmitting 요청을 처리하는 중. 이동안 모든 조작을 막는다.
 * @property isProgressVisible 처리가 길어져 진행 표시를 보인다.
 */
@Immutable
internal data class RoomFormUiState(
    val mode: RoomFormMode,
    val values: RoomFormValues = RoomFormValues(),
    val initial: RoomFormValues = RoomFormValues(),
    val nameValidation: RoomNameValidation = RoomNameValidation.Blank,
    val descriptionValidation: RoomDescriptionValidation = RoomDescriptionValidation.Valid,
    val isLoading: Boolean = mode is RoomFormMode.Edit,
    val loadError: MinoDomainException? = null,
    val isSubmitting: Boolean = false,
    val isProgressVisible: Boolean = false,
    val dialog: RoomFormDialog? = null,
) : UiState {
    /** 거짓이면 폼을 그리지 않는다. 빈 폼을 저장해 방의 지금 값을 잃지 않게 한다. */
    val isFormReady: Boolean
        get() = !isLoading && loadError == null

    val isValid: Boolean
        get() =
            nameValidation == RoomNameValidation.Valid &&
                descriptionValidation == RoomDescriptionValidation.Valid

    /** 저장될 값으로 견주므로 이름의 앞뒤 공백만 다른 것은 바뀐 것이 아니다. */
    val isChanged: Boolean
        get() = initial.toDraft() != values.toDraft()

    /** 온보딩의 재편집은 고친 것이 없어도 다음 단계로 넘어갈 수 있어야 한다. */
    val isSubmitEnabled: Boolean
        get() = isValid && (isChanged || mode !is RoomFormMode.Edit || mode.isOnboarding)

    val needsExitConfirm: Boolean
        get() = !mode.isOnboarding && isChanged
}
