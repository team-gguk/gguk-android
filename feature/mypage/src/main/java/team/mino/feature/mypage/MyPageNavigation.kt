package team.mino.feature.mypage

import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import kotlinx.serialization.Serializable
import team.mino.core.navigation.screen.ImmersiveRoute
import team.mino.core.navigation.screen.Route
import team.mino.core.navigation.screen.graph
import team.mino.core.navigation.screen.popBackStackIfResumed
import team.mino.core.navigation.screen.screen
import team.mino.feature.mypage.account.screen.AccountRoute
import team.mino.feature.mypage.main.screen.MyPageRoute
import team.mino.feature.mypage.withdraw.screen.WithdrawRoute

/** 마이페이지 탭 그래프의 진입 Route. 셸의 탭 목록이 참조하므로 이 모듈이 밖으로 여는 유일한 Route다. */
@Serializable
data object MyPageGraph : Route

@Serializable
internal data object MyPageMain : Route

/**
 * 계정 정보.
 *
 * @param providerName 지금 로그인한 수단(`SocialProvider`)의 이름.
 *
 * 기본값은 JVM 단위 테스트의 `SavedStateHandle` 디코딩 때문에 둔다 — 호출부는 항상 값을 넘긴다.
 */
@Serializable
internal data class MyPageAccount(
    val providerName: String = "Kakao",
) : Route, ImmersiveRoute

@Serializable
internal data object MyPageWithdraw : Route, ImmersiveRoute

/** 계정 화면들이 마이페이지로 돌려주는 결과. */
internal enum class AccountResult {
    SignedOut,
    Withdrawn,
}

private const val KEY_ACCOUNT_RESULT = "mypage_account_result"

/**
 * 마이페이지 탭 그래프를 셸의 [NavGraphBuilder]에 등록한다. 이 모듈의 화면 표면은 이 함수 하나다.
 *
 * 프로필 편집은 이 모듈 안에서 끝나지 않는다 — `:feature:profile`이 소유한 별도 Activity라
 * `ProfileLauncher`로 여는 것이 셸(Activity)의 책임이다(`docs/specs/profile/contracts/profile-launcher-contract.md`
 * §호출 방법 — 마이페이지 진입). 이 함수는 그 실행을 셸에서 받은 콜백으로만 위임받는다.
 * 계정 정보·회원 탈퇴 안내는 이 모듈 안의 화면이라 [navController]로 직접 옮긴다.
 */
fun NavGraphBuilder.mypageGraph(
    navController: NavHostController,
    onNavigateToProfileEdit: () -> Unit,
) {
    graph<MyPageGraph>(startDestination = MyPageMain) {
        screen<MyPageMain> { entry ->
            val accountResultFlow = remember(entry) {
                entry.savedStateHandle.getStateFlow<AccountResult?>(KEY_ACCOUNT_RESULT, null)
            }
            val accountResult by accountResultFlow.collectAsStateWithLifecycle()
            MyPageRoute(
                onNavigateToProfileSetup = onNavigateToProfileEdit,
                onNavigateToAccount = { provider ->
                    navController.navigate(MyPageAccount(provider.name)) { launchSingleTop = true }
                },
                accountResult = accountResult,
                onAccountResultConsume = { entry.savedStateHandle[KEY_ACCOUNT_RESULT] = null },
            )
        }
        screen<MyPageAccount> { entry ->
            AccountRoute(
                onBack = { navController.popBackStackIfResumed(entry) },
                onSignOut = { navController.returnToMyPage(entry, AccountResult.SignedOut) },
                onNavigateToWithdraw = { navController.navigate(MyPageWithdraw) { launchSingleTop = true } },
            )
        }
        screen<MyPageWithdraw> { entry ->
            WithdrawRoute(
                onBack = { navController.popBackStackIfResumed(entry) },
                onWithdraw = { navController.returnToMyPage(entry, AccountResult.Withdrawn) },
            )
        }
    }
}

private fun NavHostController.returnToMyPage(
    from: NavBackStackEntry,
    result: AccountResult,
) {
    if (from.lifecycle.currentState != Lifecycle.State.RESUMED) return
    getBackStackEntry(MyPageMain).savedStateHandle[KEY_ACCOUNT_RESULT] = result
    popBackStack(MyPageMain, inclusive = false)
}
