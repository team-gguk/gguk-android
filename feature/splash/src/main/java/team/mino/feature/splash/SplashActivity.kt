package team.mino.feature.splash

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.navigation.activity.intentOf
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_HAS_INVITE
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_ROOM_ID
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_START_TAB
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_UNAVAILABLE_INVITE_CODE
import team.mino.core.navigation.activity.launcher.EXTRA_ONBOARDING_FROM_INVITE_LINK
import team.mino.core.navigation.activity.launcher.EXTRA_PUSH_DESTINATION_ID
import team.mino.core.navigation.activity.launcher.EXTRA_PUSH_DESTINATION_TYPE
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_START
import team.mino.core.navigation.activity.launcher.LoginLauncher
import team.mino.core.navigation.activity.launcher.MainLauncher
import team.mino.core.navigation.activity.launcher.OnboardingLauncher
import team.mino.core.navigation.deeplink.EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE
import team.mino.core.navigation.entry.MainEntryGate
import team.mino.core.navigation.entry.SessionFreeActivity
import javax.inject.Inject

/**
 * OS 런처가 여는 앱의 진입 Activity.
 *
 * 다른 feature가 이 화면을 열지 않으므로 `:core:navigation`에 전환 계약(`SplashLauncher`)을 두지 않는다
 * (contracts/splash-ui.md §1). 단, 프로세스가 죽은 채 알림을 누르면 `MainActivity`가 푸시 extra를 실어
 * 이 화면으로 우회하므로(push-deeplink-contract.md §3·§4), 그 extra만 받아 Main 전환에 그대로 싣는다.
 * 값을 해석하거나 판단하지 않는다 — 도착지 판정은 Main이 한다.
 *
 * **App Links(SYS-010) 진입 인자.** `gguk.org/r/{code}`로 열렸으면 `{code}`를 화면에 넘긴다. 기억하고
 * 참여하는 것은 [team.mino.feature.splash.main.vm.SplashViewModel]이 맡는다. 온보딩에는 코드를 싣지 않고
 * 링크로 들어왔는지만 [EXTRA_ONBOARDING_FROM_INVITE_LINK]로 알린다 — 코드는 온보딩이 저장소에서 읽는다.
 * 앱이 켜져 있을 때 받은 링크는 태스크를 비우고 다시 연다([restartWithLink]).
 *
 * 메인·온보딩 전환은 `withFinish = true`다 — 스플래시로 되돌아올 수 있으면 판정이 끝난 뒤 다시
 * 대기 화면이 뜬다. 종료된 Activity는 결과를 받을 수 없어 `resultLauncher`와 함께 쓰지 않는다.
 *
 * **로그인만 예외다.** 로그인 화면은 결과 받는 형태로 열고 스플래시는 그 아래 남는다 —
 * 로그인 뒤의 행선지(온보딩·메인)와 게이트·푸시 extra·초대의 처리를 이 한 자리가 그대로
 * 이어 맡기 위해서다. 세션 없이 돌아오면(뒤로가기) 앱을 닫는다.
 */
@AndroidEntryPoint
class SplashActivity :
    ComponentActivity(),
    SessionFreeActivity {
    @Inject
    lateinit var mainLauncher: MainLauncher

    @Inject
    lateinit var onboardingLauncher: OnboardingLauncher

    @Inject
    lateinit var loginLauncher: LoginLauncher

    @Inject
    lateinit var mainEntryGate: MainEntryGate

    // 필드로 보관한다 — 진행 중에 우회 Intent가 오면 onNewIntent가 갱신할 수 있어야 한다(research.md D16)
    private var pushDestinationType: String? = null
    private var pushDestinationId: String? = null

    /**
     * 이 스플래시가 로그인 화면을 열었는지. 열었다면 나갈 때 태스크를 비운다.
     *
     * 비우지 않으면 아래 남은 예전 화면이 세션이 생긴 뒤에도 뒤로가기로 다시 보이고, 거기서 누르면 전환이 한 번
     * 더 나간다. 로그인을 거치지 않은 진입(푸시 우회)은 지금 태스크를 그대로 둔다.
     * 로그인 화면 아래에서 프로세스가 죽어도 남도록 상태로 저장한다.
     */
    private var clearTaskOnExit = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val inviteCode = newInviteCode(intent)
        if (savedInstanceState == null && inviteCode != null && !isTaskRoot) {
            restartWithLink(intent)
            return
        }

        readPushDestination(intent)
        clearTaskOnExit = savedInstanceState?.getBoolean(KEY_CLEAR_TASK_ON_EXIT) ?: false

        val skipsMinimumExposure = intent.getBooleanExtra(EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE, false)

        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                SplashShell(
                    inviteCode = inviteCode,
                    skipsMinimumExposure = skipsMinimumExposure,
                    onNavigateToMain = { startTab ->
                        navigateToMain { startTab?.let { putExtra(EXTRA_MAIN_START_TAB, it) } }
                    },
                    onNavigateToInvitedRoom = { roomId ->
                        navigateToMain { putExtra(EXTRA_MAIN_ROOM_ID, roomId) }
                    },
                    onNavigateToHomeWithUnavailableInvite = { unavailableInviteCode ->
                        navigateToMain { putExtra(EXTRA_MAIN_UNAVAILABLE_INVITE_CODE, unavailableInviteCode) }
                    },
                    // 온보딩 갈래는 푸시 extra를 버리고 게이트도 켜지 않는다 — 온보딩을 마친 뒤 Main으로 갈 때
                    // 스플래시를 다시 지나며 그 시점에 켜진다(push-deeplink-contract.md §3)
                    onNavigateToOnboarding = { fromInviteLink ->
                        unlessFinishing {
                            onboardingLauncher.launch(this, withFinish = true) {
                                apply {
                                    putExtra(EXTRA_ONBOARDING_FROM_INVITE_LINK, fromInviteLink)
                                    clearTaskIfLoggedIn()
                                }
                            }
                        }
                    },
                    onNavigateToLogin = { resultLauncher, hasInvite ->
                        unlessFinishing {
                            clearTaskOnExit = true
                            loginLauncher.launch(this, resultLauncher = resultLauncher) {
                                putExtra(EXTRA_LOGIN_ENTRY, LOGIN_ENTRY_START)
                                putExtra(EXTRA_LOGIN_HAS_INVITE, hasInvite)
                            }
                        }
                    },
                    onLoginCanceled = ::finish,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_CLEAR_TASK_ON_EXIT, clearTaskOnExit)
    }

    /**
     * 스플래시가 떠 있을 때 새 인텐트가 도착한 경우. `singleTop`이라 재생성 대신 여기로 온다.
     *
     * 초대 링크면 처음부터 다시 연다. 콜드 우회(push-deeplink-contract.md §4)면 진행 중인 판정과 최소 노출은
     * 그대로 두고 전환 시점에 실을 도착지만 바꾼다 — `SplashViewModel`은 건드리지 않는다(D16).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (newInviteCode(intent) != null) {
            restartWithLink(intent)
            return
        }

        setIntent(intent)
        readPushDestination(intent)
    }

    /**
     * 새로 받은 초대 링크의 코드. 최근 앱에서 되살아난 링크와 알림이 실어 온 링크는 새로 받은 것이 아니라 `null`이다
     * (docs/specs/splash-screen/contracts/splash-ui.md §1).
     */
    private fun newInviteCode(intent: Intent): String? {
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (isFromHistory || intent.hasExtra(EXTRA_PUSH_DESTINATION_TYPE)) return null

        // 경로가 `/r/`뿐이면 코드가 없는 것이다. 마지막 세그먼트로 읽으면 `r`을 코드로 오인한다.
        return intent.data?.pathSegments?.getOrNull(1)
    }

    /**
     * 떠 있던 화면을 모두 비우고 같은 링크로 다시 연다. 꺼진 상태에서 들어온 것과 경로가 같아진다
     * (docs/specs/splash-screen/research.md R-029).
     *
     * 링크를 연 앱의 태스크에 떴으면 `CLEAR_TASK`가 이 화면을 비우지 않으므로 직접 끝낸다.
     */
    private fun restartWithLink(link: Intent) {
        startActivity(
            intentOf<SplashActivity> {
                setAction(link.action)
                setData(link.data)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            },
        )
        finish()
    }

    /** 가려진 동안 쌓인 전환은 [restartWithLink] 뒤에 도착할 수 있다. 그대로 열면 다시 연 스플래시를 덮는다. */
    private inline fun unlessFinishing(navigate: () -> Unit) {
        if (!isFinishing) navigate()
    }

    /**
     * Main으로 넘긴다. 스플래시를 거친 Main 진입은 모두 이 한 자리를 지나야 게이트가 빠짐없이 켜진다
     * (push-deeplink-contract.md §3).
     *
     * @param putDestination Main이 열 곳을 싣는다. 싣지 않으면 홈에서 시작한다
     *  (docs/specs/splash-screen/contracts/main-entry.md).
     */
    private fun navigateToMain(putDestination: Intent.() -> Unit) =
        unlessFinishing {
            mainEntryGate.markPassed()
            mainLauncher.launch(this, withFinish = true) {
                apply {
                    putDestination()
                    pushDestinationType?.let { putExtra(EXTRA_PUSH_DESTINATION_TYPE, it) }
                    pushDestinationId?.let { putExtra(EXTRA_PUSH_DESTINATION_ID, it) }
                    clearTaskIfLoggedIn()
                }
            }
        }

    private fun Intent.clearTaskIfLoggedIn() {
        if (clearTaskOnExit) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }

    // type이 있을 때만 갱신한다 — 알림 없는 Intent가 이미 받아 둔 도착지를 지우지 않도록
    private fun readPushDestination(intent: Intent) {
        intent.getStringExtra(EXTRA_PUSH_DESTINATION_TYPE)?.let {
            pushDestinationType = it
            pushDestinationId = intent.getStringExtra(EXTRA_PUSH_DESTINATION_ID)
        }
    }

    private companion object {
        const val KEY_CLEAR_TASK_ON_EXIT = "clear_task_on_exit"
    }
}
