package team.mino.feature.roomform.form.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.common.ui.scaffold.snackbarAnchor
import team.mino.core.designsystem.component.actionarea.ActionAreaAction
import team.mino.core.designsystem.component.actionarea.MinoActionArea
import team.mino.core.designsystem.component.button.ButtonSize
import team.mino.core.designsystem.component.button.ButtonStyle
import team.mino.core.designsystem.component.button.MinoButton
import team.mino.core.designsystem.component.textinput.MinoTextArea
import team.mino.core.designsystem.component.textinput.MinoTextAreaStatus
import team.mino.core.designsystem.component.textinput.MinoTextField
import team.mino.core.designsystem.component.textinput.MinoTextFieldStatus
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDescriptionValidation
import team.mino.core.domain.model.RoomNameValidation
import team.mino.core.domain.usecase.ValidateRoomDescriptionUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.roomform.R
import team.mino.feature.roomform.form.component.RoomColorPalette
import team.mino.feature.roomform.form.component.RoomPreviewCard
import team.mino.feature.roomform.form.model.RoomFormDialog
import team.mino.feature.roomform.form.model.RoomFormMode
import team.mino.feature.roomform.form.vm.RoomFormIntent
import team.mino.feature.roomform.form.vm.RoomFormUiState

/** @param descriptionState 방 설명의 편집 버퍼. `RoomFormRoute`가 갖는다. */
@Composable
internal fun RoomFormScreen(
    state: RoomFormUiState,
    descriptionState: TextFieldState,
    onIntent: (RoomFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(state.isSubmitting) {
        if (state.isSubmitting) focusManager.clearFocus()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MinoAndroidTheme.colors.backgroundNormalNormal),
        ) {
            RoomFormTopBar(mode = state.mode, onIntent = onIntent)
            when {
                state.isLoading -> LoadingContent(modifier = Modifier.weight(1f))

                state.loadError != null ->
                    LoadErrorContent(
                        error = state.loadError,
                        onRetryClick = { onIntent(RoomFormIntent.RetryLoadClicked) },
                        modifier = Modifier.weight(1f),
                    )

                else ->
                    RoomFormContent(
                        state = state,
                        descriptionState = descriptionState,
                        onIntent = onIntent,
                        modifier = Modifier.weight(1f),
                    )
            }
        }
        if (state.isSubmitting) {
            // 위에 겹친 층이 누르기를 대신 받아 아래의 화면이 반응하지 않는다.
            Box(modifier = Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }

    state.dialog?.let { dialog ->
        RoomFormConfirmDialog(
            dialog = dialog,
            confirmLoading = state.isProgressVisible,
            onIntent = onIntent,
        )
    }
}

@Composable
private fun RoomFormConfirmDialog(
    dialog: RoomFormDialog,
    confirmLoading: Boolean,
    onIntent: (RoomFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoConfirmDialog(
        title = stringResource(dialog.titleRes),
        message = stringResource(dialog.descriptionRes),
        confirmLabel = stringResource(dialog.confirmLabelRes),
        cancelLabel = stringResource(R.string.roomform_dialog_cancel),
        onConfirm = {
            onIntent(
                when (dialog) {
                    RoomFormDialog.Save -> RoomFormIntent.SaveConfirmed

                    RoomFormDialog.ExitCreate,
                    RoomFormDialog.ExitEdit,
                    -> RoomFormIntent.ExitConfirmed
                },
            )
        },
        onDismiss = { onIntent(RoomFormIntent.DialogDismissed) },
        confirmLoading = confirmLoading,
        modifier = modifier,
    )
}

@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MinoAndroidTheme.colors.primaryNormal)
    }
}

@Composable
private fun LoadErrorContent(
    error: MinoDomainException,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(ContentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.roomform_error_load_failed),
            style = MinoAndroidTheme.typography.body1NormalBold,
            color = MinoAndroidTheme.colors.labelNormal,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(error.loadGuideRes),
            modifier = Modifier.padding(top = LoadErrorTextSpacing, bottom = LoadErrorButtonSpacing),
            style = MinoAndroidTheme.typography.label1NormalRegular,
            color = MinoAndroidTheme.colors.labelNeutral,
            textAlign = TextAlign.Center,
        )
        MinoButton(
            text = stringResource(R.string.roomform_error_retry),
            onClick = onRetryClick,
            size = ButtonSize.Medium,
            style = ButtonStyle.OutlinedAssistive,
        )
    }
}

@Composable
private fun RoomFormTopBar(
    mode: RoomFormMode,
    onIntent: (RoomFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        MinoTopNavigation(
            title = stringResource(mode.titleRes),
            onBackClick = if (mode.isOnboarding) null else ({ onIntent(RoomFormIntent.BackClicked) }),
            actionLabel = if (mode.isOnboarding) stringResource(R.string.roomform_action_skip) else null,
            onActionClick = { onIntent(RoomFormIntent.SkipClicked) },
        )
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            thickness = TopBarDividerThickness,
            color = MinoAndroidTheme.colors.lineNormalNeutral,
        )
    }
}

/**
 * 입력 영역만 스크롤한다. 버튼 영역은 그 위에 겹치므로, 겹친 높이만큼 스크롤 끝에 여백을 더한다.
 * 키보드가 올라오면 입력 영역만 줄어들고 버튼은 키보드 뒤에 남는다.
 */
@Composable
private fun RoomFormContent(
    state: RoomFormUiState,
    descriptionState: TextFieldState,
    onIntent: (RoomFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var actionsHeight by remember { mutableIntStateOf(0) }
    var viewportHeight by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .onSizeChanged { viewportHeight = it.height }
                .verticalScroll(rememberScrollState())
                .padding(ContentPadding)
                .padding(bottom = with(density) { actionsHeight.toDp() }),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing),
        ) {
            RoomPreviewCard(
                name = state.values.name,
                description = state.values.description,
                color = state.values.color,
            )
            KeepFocusedFieldVisible(viewportHeight = viewportHeight) {
                NameField(
                    name = state.values.name,
                    validation = state.nameValidation,
                    onNameChange = { onIntent(RoomFormIntent.NameChanged(it)) },
                )
            }
            KeepFocusedFieldVisible(viewportHeight = viewportHeight) {
                DescriptionField(
                    descriptionState = descriptionState,
                    validation = state.descriptionValidation,
                )
            }
            ColorSection(
                selectedColor = state.values.color,
                onColorSelect = { onIntent(RoomFormIntent.ColorSelected(it)) },
            )
        }
        RoomFormActions(
            mode = state.mode,
            enabled = state.isSubmitEnabled,
            // 만들기에서 누른 버튼은 확인창에 있어 진행 표시도 거기에 둔다.
            loading = state.isProgressVisible && state.mode is RoomFormMode.Edit,
            onSubmitClick = { onIntent(RoomFormIntent.SubmitClicked) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { actionsHeight = it.height },
        )
    }
}

/**
 * 입력 중인 칸을 라벨부터 아래 문구까지 보이게 스크롤한다. 입력칸은 커서가 있는 줄만 따라가 문구가 가려진다.
 *
 * @param viewportHeight 스크롤 영역의 높이. 키보드가 올라오면 줄어들어 다시 맞추는 계기가 된다.
 */
@Composable
private fun KeepFocusedFieldVisible(
    viewportHeight: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val requester = remember { BringIntoViewRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    var fieldHeight by remember { mutableIntStateOf(0) }

    LaunchedEffect(hasFocus, fieldHeight, viewportHeight) {
        if (hasFocus) requester.bringIntoView()
    }

    Box(
        modifier = modifier
            .bringIntoViewRequester(requester)
            .onFocusChanged { hasFocus = it.hasFocus }
            .onSizeChanged { fieldHeight = it.height },
    ) {
        content()
    }
}

@Composable
private fun NameField(
    name: String,
    validation: RoomNameValidation,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isError = validation == RoomNameValidation.Invalid
    MinoTextField(
        value = name,
        onValueChange = onNameChange,
        modifier = modifier,
        label = stringResource(R.string.roomform_label_name),
        required = true,
        placeholder = stringResource(R.string.roomform_name_placeholder),
        helperText = stringResource(if (isError) R.string.roomform_name_error else R.string.roomform_name_helper),
        status = if (isError) MinoTextFieldStatus.Negative else MinoTextFieldStatus.Normal,
        showClearButton = false,
    )
}

@Composable
private fun DescriptionField(
    descriptionState: TextFieldState,
    validation: RoomDescriptionValidation,
    modifier: Modifier = Modifier,
) {
    val isError = validation == RoomDescriptionValidation.TooLong
    MinoTextArea(
        state = descriptionState,
        modifier = modifier,
        label = stringResource(R.string.roomform_label_description),
        placeholder = stringResource(R.string.roomform_description_placeholder),
        helperText = if (isError) stringResource(R.string.roomform_description_error) else null,
        status = if (isError) MinoTextAreaStatus.Negative else MinoTextAreaStatus.Normal,
        maxLength = ValidateRoomDescriptionUseCase.MAX_LENGTH,
        enforceMaxLength = false,
    )
}

@Composable
private fun ColorSection(
    selectedColor: RoomColor,
    onColorSelect: (RoomColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ColorLabelSpacing),
    ) {
        Text(
            text = stringResource(R.string.roomform_label_color),
            style = MinoAndroidTheme.typography.label1NormalBold,
            color = MinoAndroidTheme.colors.labelNeutral,
        )
        RoomColorPalette(
            selectedColor = selectedColor,
            onColorSelect = onColorSelect,
        )
    }
}

@Composable
private fun RoomFormActions(
    mode: RoomFormMode,
    enabled: Boolean,
    loading: Boolean,
    onSubmitClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // 스낵바의 간격은 버튼의 위 끝에서 잰다. 액션 영역에 바로 붙이면 버튼 위의 여백만큼 더 떨어진다.
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .padding(top = ButtonTopInset)
                .snackbarAnchor(),
        )
        MinoActionArea(
            mainAction = ActionAreaAction(
                text = stringResource(mode.submitLabelRes),
                onClick = onSubmitClick,
                enabled = enabled,
                loading = loading,
            ),
            sticky = true,
        )
    }
}

@get:StringRes
private val RoomFormMode.titleRes: Int
    get() =
        when (this) {
            is RoomFormMode.Create -> R.string.roomform_title_create
            is RoomFormMode.Edit -> R.string.roomform_title_edit
        }

@get:StringRes
private val RoomFormMode.submitLabelRes: Int
    get() =
        when (this) {
            is RoomFormMode.Create -> R.string.roomform_cta_create
            is RoomFormMode.Edit -> R.string.roomform_cta_edit
        }

@get:StringRes
private val MinoDomainException.loadGuideRes: Int
    get() =
        when (this) {
            is MinoDomainException.Network -> R.string.roomform_error_network

            is MinoDomainException.Http,
            is MinoDomainException.Auth,
            -> R.string.roomform_error_try_later
        }

private val TopBarDividerThickness = 0.5.dp

// Figma base lg 변수 대응 — 토큰 미존재
private val ContentPadding = 20.dp

// Figma xl 변수 대응 — 토큰 미존재
private val SectionSpacing = 28.dp

// Figma base lg 변수 대응 — 토큰 미존재
private val ColorLabelSpacing = 20.dp

// MinoActionArea의 sticky 페이드와 위쪽 여백을 더한 값. 그 토큰이 디자인 시스템 안에 닫혀 있어 여기에 따로 둔다.
private val ButtonTopInset = 40.dp

private val LoadErrorTextSpacing = 4.dp
private val LoadErrorButtonSpacing = 16.dp
