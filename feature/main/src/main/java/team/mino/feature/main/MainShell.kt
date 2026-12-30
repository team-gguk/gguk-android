package team.mino.feature.main

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.scaffold.LocalBottomNavVisibility
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.navigation.entry.PlaceDetailEntryOrigin
import team.mino.feature.main.component.MainBottomBar
import team.mino.feature.main.placeholder.RoomFormEntryPoint
import team.mino.feature.notifications.navigateToSaveErrorGuide

@Composable
internal fun MainShell(
    onRequestPlaceDetail: (pinId: String, origin: PlaceDetailEntryOrigin) -> Unit,
    onRequestRoomDetail: (roomId: String) -> Unit,
    onOpenExternalMap: (mapUrl: String?, query: String) -> Unit,
    onOpenSourceLink: (url: String) -> Unit,
    onNavigateToRoomForm: () -> Unit,
    onNavigateToProfileEdit: () -> Unit,
    roomFormEntryPoint: RoomFormEntryPoint,
    modifier: Modifier = Modifier,
    initialRoomId: String? = null,
    // 콜드 진입은 시작 목적지로, 웜 진입(onNewIntent)은 이미 떠 있는 NavHost에 명령형으로 탭을 옮긴다
    // (→ docs/specs/push-notification/contracts/push-deeplink-contract.md §5).
    startTab: MainTab = MainTab.HOME,
    pendingTab: MainTab? = null,
    onPendingTabConsumed: () -> Unit = {},
    // 콜드와 웜이 함께 쓴다. 안내 화면은 알림 탭으로 옮긴 뒤 그 위에 쌓는다(research.md R-022).
    pendingSaveErrorGuide: Boolean = false,
    onPendingSaveErrorGuideConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    TrackScreenViews(navController)
    LaunchedEffect(pendingTab, pendingSaveErrorGuide) {
        if (pendingTab == null && !pendingSaveErrorGuide) return@LaunchedEffect
        // NavHost는 Scaffold 본문이라 콜드에서는 이 효과보다 늦게 그래프를 세울 수 있다.
        navController.currentBackStackEntryFlow.first()
        pendingTab?.let { navController.navigateToTab(it) }
        if (pendingSaveErrorGuide) navController.navigateToSaveErrorGuide()
        // 소비 표시는 이동을 모두 마친 뒤에 한다. 키가 바뀌면 이 효과가 취소되기 때문이다.
        onPendingTabConsumed()
        onPendingSaveErrorGuideConsumed()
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
                onNavigateToProfileEdit = onNavigateToProfileEdit,
                roomFormEntryPoint = roomFormEntryPoint,
                initialRoomId = initialRoomId,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
