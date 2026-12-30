package team.mino.feature.mypage.main.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.designsystem.component.button.ButtonSize
import team.mino.core.designsystem.component.button.MinoButton
import team.mino.core.designsystem.component.dialog.MinoDialog
import team.mino.core.designsystem.component.profileavatar.MinoProfileAvatarImage
import team.mino.core.designsystem.component.profileavatar.MinoProfileAvatarSize
import team.mino.core.designsystem.component.switch.MinoSwitch
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.ChevronRight
import team.mino.core.designsystem.foundation.icons.icons.PencilFill
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.PermissionType
import team.mino.core.domain.model.ProfileAvatar
import team.mino.feature.mypage.R
import team.mino.feature.mypage.main.model.image
import team.mino.feature.mypage.main.vm.MyPageIntent
import team.mino.feature.mypage.main.vm.MyPageUiState
import team.mino.feature.mypage.nameRes

@Composable
internal fun MyPageScreen(
    state: MyPageUiState,
    onIntent: (MyPageIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // 프로필 요약 섹션
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = MyPageScreenTokens.SectionSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MyPageProfileAvatar(avatar = state.avatar)

            Spacer(modifier = Modifier.height(MyPageScreenTokens.AvatarNicknameSpacing))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.nickname,
                    style = MinoAndroidTheme.typography.heading2Bold,
                    color = MinoAndroidTheme.colors.labelNormal,
                )
                Spacer(modifier = Modifier.width(MyPageScreenTokens.NicknameEditIconSpacing))
                Icon(
                    imageVector = MinoIcons.PencilFill,
                    contentDescription = stringResource(R.string.mypage_main_edit_profile_content_description),
                    tint = MinoAndroidTheme.colors.labelNormal,
                    modifier = Modifier
                        .size(MyPageScreenTokens.EditIconSize)
                        .rippleSingleClickable(
                            onClickLabel = stringResource(R.string.mypage_main_edit_profile_content_description),
                            role = Role.Button,
                            onClick = { onIntent(MyPageIntent.OnEditProfileClick) },
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))

        AccountSection(
            isMember = state.isMember,
            onLoginClick = { onIntent(MyPageIntent.OnLoginClick) },
            onSocialAccountClick = { onIntent(MyPageIntent.OnSocialAccountClick) },
        )

        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))
        SectionDivider()
        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))

        // 앱 설정 섹션
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MyPageScreenTokens.SectionHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.SectionTitleSpacing),
        ) {
            Text(
                text = stringResource(R.string.mypage_main_app_settings_title),
                style = MinoAndroidTheme.typography.headline1Bold,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Column(verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.RowSpacing)) {
                SettingsSwitchRow(
                    label = stringResource(R.string.mypage_main_notification_setting_label),
                    checked = state.isNotificationSwitchOn,
                    // Route가 shouldShowRequestPermissionRationale로 canShowSystemDialog를 다시 계산해
                    // 덮어쓰므로 여기서는 값 자체는 의미가 없다.
                    onCheckedChange = { onIntent(MyPageIntent.OnNotificationSwitchClick(canShowSystemDialog = true)) },
                )
                SettingsSwitchRow(
                    label = stringResource(R.string.mypage_main_location_setting_label),
                    checked = state.isLocationSwitchOn,
                    onCheckedChange = { onIntent(MyPageIntent.OnLocationSwitchClick(canShowSystemDialog = true)) },
                )
            }
        }

        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))
        SectionDivider()
        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))

        // 서비스 정보 섹션
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MyPageScreenTokens.SectionHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.SectionTitleSpacing),
        ) {
            Text(
                text = stringResource(R.string.mypage_main_service_info_title),
                style = MinoAndroidTheme.typography.headline1Bold,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Column(verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.RowSpacing)) {
                ServiceInfoRow(
                    label = stringResource(R.string.mypage_main_terms_label),
                    onClick = { onIntent(MyPageIntent.OnTermsClick) },
                )
                ServiceInfoRow(
                    label = stringResource(R.string.mypage_main_app_review_label),
                    onClick = { onIntent(MyPageIntent.OnAppReviewClick) },
                )
            }
        }
        Spacer(modifier = Modifier.height(MyPageScreenTokens.SectionSpacing))
    }

    val dialogTarget = state.permissionSettingsDialogTarget
    if (dialogTarget != null) {
        PermissionSettingsDialog(
            target = dialogTarget,
            onConfirmClick = { onIntent(MyPageIntent.OnPermissionSettingsDialogConfirmed) },
            onDismiss = { onIntent(MyPageIntent.OnPermissionSettingsDialogDismissed) },
        )
    }
}

@Composable
private fun SectionDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = MyPageScreenTokens.SectionHorizontalPadding),
        thickness = MyPageScreenTokens.DividerLineHeight,
        color = MinoAndroidTheme.colors.lineNormalAlternative,
    )
}

@Composable
private fun AccountSection(
    isMember: Boolean,
    onLoginClick: () -> Unit,
    onSocialAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MyPageScreenTokens.SectionHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.SectionTitleSpacing),
    ) {
        Text(
            text = stringResource(R.string.mypage_main_account_title),
            style = MinoAndroidTheme.typography.headline1Bold,
            color = MinoAndroidTheme.colors.labelNormal,
        )
        if (isMember) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .rippleSingleClickable(role = Role.Button, onClick = onSocialAccountClick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.mypage_main_social_login_label),
                    style = MinoAndroidTheme.typography.body1ReadingRegular,
                    color = MinoAndroidTheme.colors.labelNeutral,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = MinoIcons.ChevronRight,
                    contentDescription = null,
                    tint = MinoAndroidTheme.colors.labelAssistive,
                    modifier = Modifier.size(MyPageScreenTokens.ChevronSize),
                )
            }
        } else {
            LoginGuideCard(onLoginClick = onLoginClick)
        }
    }
}

@Composable
private fun LoginGuideCard(
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MyPageScreenTokens.CardCornerRadius))
            .background(MinoAndroidTheme.colors.backgroundNormalAlternative)
            .padding(MyPageScreenTokens.CardPadding),
        horizontalArrangement = Arrangement.spacedBy(MyPageScreenTokens.RowSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MyPageScreenTokens.CardTextSpacing),
        ) {
            Text(
                text = stringResource(R.string.mypage_main_login_guide_title),
                style = MinoAndroidTheme.typography.label1NormalBold,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Text(
                text = stringResource(R.string.mypage_main_login_guide_description),
                style = MinoAndroidTheme.typography.caption1Medium,
                color = MinoAndroidTheme.colors.labelNeutral,
            )
        }
        MinoButton(
            text = stringResource(R.string.mypage_main_login_button),
            onClick = onLoginClick,
            size = ButtonSize.Small,
        )
    }
}

@Composable
private fun MyPageProfileAvatar(
    avatar: ProfileAvatar?,
    modifier: Modifier = Modifier,
) {
    MinoProfileAvatarImage(
        avatar = avatar?.image,
        modifier = modifier,
        size = MinoProfileAvatarSize.Thumbnail,
    )
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MyPageScreenTokens.SwitchRowHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MinoAndroidTheme.typography.body1ReadingRegular,
            color = MinoAndroidTheme.colors.labelNeutral,
        )
        MinoSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ServiceInfoRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        style = MinoAndroidTheme.typography.body1ReadingRegular,
        color = MinoAndroidTheme.colors.labelNeutral,
        modifier = modifier
            .fillMaxWidth()
            .rippleSingleClickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun PermissionSettingsDialog(
    target: PermissionType,
    onConfirmClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleRes = when (target) {
        PermissionType.NOTIFICATION -> R.string.mypage_main_notification_permission_dialog_title
        PermissionType.LOCATION -> R.string.mypage_main_location_permission_dialog_title
    }
    val messageRes = when (target) {
        PermissionType.NOTIFICATION -> R.string.mypage_main_notification_permission_dialog_message
        PermissionType.LOCATION -> R.string.mypage_main_location_permission_dialog_message
    }

    MinoDialog(
        title = stringResource(titleRes),
        message = stringResource(messageRes),
        confirmLabel = stringResource(R.string.mypage_main_permission_dialog_confirm),
        onConfirmClick = onConfirmClick,
        cancelLabel = stringResource(R.string.mypage_main_permission_dialog_cancel),
        onCancelClick = onDismiss,
        onDismissRequest = onDismiss,
        modifier = modifier,
    )
}

/**
 * 화면 전용 spacing·치수 값. `:core:design-system`에 spacing 토큰 foundation이 아직 없어
 * 실측값을 직접 든다.
 */
private object MyPageScreenTokens {
    // Figma 변수(`xxs`·`md`·`base`·`base lg`·`xxl`)에 대응.
    val SectionSpacing = 32.dp
    val SectionTitleSpacing = 16.dp
    val SectionHorizontalPadding = 20.dp
    val RowSpacing = 12.dp
    val AvatarNicknameSpacing = 12.dp
    val NicknameEditIconSpacing = 2.dp

    // 실측값(변수 미바인딩).
    val EditIconSize = 20.dp
    val DividerLineHeight = 2.dp
    val SwitchRowHeight = 32.dp
    val ChevronSize = 20.dp
    val CardCornerRadius = 12.dp
    val CardPadding = 16.dp
    val CardTextSpacing = 2.dp
}

@Suppress("ComposeModifierMissing")
@UiModePreviews
@Composable
private fun MyPageScreenGuestPreview() {
    MinoAndroidAppTheme {
        MyPageScreen(state = MyPageUiState(nickname = "홍길동"), onIntent = {})
    }
}

@Suppress("ComposeModifierMissing")
@UiModePreviews
@Composable
private fun MyPageScreenMemberPreview() {
    MinoAndroidAppTheme {
        MyPageScreen(state = MyPageUiState(nickname = "홍길동", isMember = true), onIntent = {})
    }
}

// 스낵바는 셸이 그리므로 실제와 같이 MinoScaffold에 얹는다.
@Composable
private fun MyPageScreenSignedInPreviewFrame(
    accountKind: LoginAccountKind,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        MinoScaffold(modifier = modifier) { innerPadding ->
            val snackbarHostState = LocalSnackbarHostState.current
            val message = stringResource(
                accountKind.signedInMessageRes,
                stringResource(SocialProvider.Kakao.nameRes),
            )
            LaunchedEffect(message) {
                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Indefinite)
            }
            MyPageScreen(
                state = MyPageUiState(nickname = "홍길동", isMember = true),
                onIntent = {},
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun MyPageScreenSignedInNewAccountPreview() {
    MyPageScreenSignedInPreviewFrame(accountKind = LoginAccountKind.NEW)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun MyPageScreenSignedInExistingAccountPreview() {
    MyPageScreenSignedInPreviewFrame(accountKind = LoginAccountKind.EXISTING)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun MyPageScreenSignedInUnknownAccountPreview() {
    MyPageScreenSignedInPreviewFrame(accountKind = LoginAccountKind.UNKNOWN)
}
