package team.mino.feature.main

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.common.ui.scaffold.LocalBottomNavVisibility
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.navigation.entry.PlaceDetailEntryOrigin
import team.mino.feature.main.component.MainBottomBar
import team.mino.feature.main.placeholder.RoomFormEntryPoint

@Composable
internal fun MainShell(
    onRequestPlaceDetail: (pinId: String, origin: PlaceDetailEntryOrigin) -> Unit,
    onRequestRoomDetail: (roomId: String) -> Unit,
    onOpenExternalMap: (mapUrl: String?, query: String) -> Unit,
    onOpenSourceLink: (url: String) -> Unit,
    onNavigateToRoomForm: () -> Unit,
    onCurrentTabChanged: (tab: MainTab) -> Unit,
    roomFormEntryPoint: RoomFormEntryPoint,
    modifier: Modifier = Modifier,
    initialRoomId: String? = null,
    // 콜드 진입은 시작 목적지로, 웜 진입(onNewIntent)은 이미 떠 있는 NavHost에 명령형으로 탭을 옮긴다
    // (→ docs/specs/push-notification/contracts/push-deeplink-contract.md §5).
    startTab: MainTab = MainTab.HOME,
    pendingTab: MainTab? = null,
    onPendingTabConsumed: () -> Unit = {},
    unavailableInviteCode: String? = null,
    onUnavailableInviteShown: (inviteCode: String) -> Unit = {},
    onUnavailableInviteDismiss: () -> Unit = {},
) {
    val navController = rememberNavController()
    TrackScreenViews(navController)
    CurrentTabEffect(navController, onCurrentTabChanged)
    // 소비를 컴포지션 생명주기에 묶어 두면 시간 지연 가정 없이 NavHost가 준비된 뒤에만 전환된다.
    LaunchedEffect(pendingTab) {
        pendingTab?.let {
            navController.navigateToTab(it)
            onPendingTabConsumed()
        }
    }
    val bottomNavVisibility = remember { mutableStateOf(true) }

    CompositionLocalProvider(LocalBottomNavVisibility provides bottomNavVisibility) {
        MinoScaffold(
            modifier = modifier,
            // 현재 탭·몰입 여부는 bottomBar 슬롯 안에서 읽는다. 바깥에서 읽으면 탭 전환마다 셸과 그래프까지 리컴포지션된다.
            bottomBar = {
                if (!navController.isCurrentDestinationImmersive() && bottomNavVisibility.value) {
                    MainBottomBar(
                        currentTab = navController.currentTab(),
                        onTabSelected = navController::navigateToTab,
                    )
                }
            },
        ) { innerPadding ->
            MainNavHost(
                navController = navController,
                startTab = startTab,
                onRequestPlaceDetail = onRequestPlaceDetail,
                onRequestRoomDetail = onRequestRoomDetail,
                onOpenExternalMap = onOpenExternalMap,
                onOpenSourceLink = onOpenSourceLink,
                onNavigateToRoomForm = onNavigateToRoomForm,
                roomFormEntryPoint = roomFormEntryPoint,
                initialRoomId = initialRoomId,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }

    if (unavailableInviteCode != null) {
        val currentOnShown by rememberUpdatedState(onUnavailableInviteShown)
        LaunchedEffect(unavailableInviteCode) { currentOnShown(unavailableInviteCode) }
        UnavailableInviteDialog(onDismiss = onUnavailableInviteDismiss)
    }
}

/** 참여할 수 없는 초대라는 안내. [확인]이나 뒤로가기로만 닫는다. */
@Composable
private fun UnavailableInviteDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoConfirmDialog(
        title = stringResource(R.string.main_unavailable_invite_title),
        message = stringResource(R.string.main_unavailable_invite_message),
        confirmLabel = stringResource(R.string.main_unavailable_invite_confirm),
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        modifier = modifier,
        dismissOnClickOutside = false,
    )
}

/**
 * 지금 탭이 정해지거나 바뀔 때마다 [onCurrentTabChanged]를 부른다. 탭 안에서 상세 화면으로 옮긴 것은 바뀐 것이 아니다.
 *
 * 탭을 읽는 자리를 따로 떼어, 화면이 바뀔 때 셸과 그래프가 함께 리컴포지션되지 않게 한다.
 */
@Composable
private fun CurrentTabEffect(
    navController: NavHostController,
    onCurrentTabChanged: (tab: MainTab) -> Unit,
) {
    val currentTab = navController.currentTab()
    val currentOnTabChanged by rememberUpdatedState(onCurrentTabChanged)
    LaunchedEffect(currentTab) {
        currentTab?.let { currentOnTabChanged(it) }
    }
}

@UiModePreviews
@Composable
private fun UnavailableInviteDialogPreview() {
    MinoAndroidAppTheme {
        UnavailableInviteDialog(onDismiss = {})
    }
}
