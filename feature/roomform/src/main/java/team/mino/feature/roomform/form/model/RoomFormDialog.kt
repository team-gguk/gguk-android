package team.mino.feature.roomform.form.model

import androidx.annotation.StringRes
import team.mino.feature.roomform.R

/** 폼이 띄우는 확인창. 한 번에 하나만 뜬다. */
internal enum class RoomFormDialog(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:StringRes val confirmLabelRes: Int,
) {
    Save(
        titleRes = R.string.roomform_dialog_save_title,
        descriptionRes = R.string.roomform_dialog_save_description,
        confirmLabelRes = R.string.roomform_dialog_save_confirm,
    ),
    ExitCreate(
        titleRes = R.string.roomform_dialog_exit_create_title,
        descriptionRes = R.string.roomform_dialog_exit_description,
        confirmLabelRes = R.string.roomform_dialog_exit_confirm,
    ),
    ExitEdit(
        titleRes = R.string.roomform_dialog_exit_edit_title,
        descriptionRes = R.string.roomform_dialog_exit_description,
        confirmLabelRes = R.string.roomform_dialog_exit_confirm,
    ),
}
