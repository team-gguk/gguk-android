package team.mino.feature.splash

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_HAS_INVITE
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_ROOM_ID
import team.mino.core.navigation.activity.launcher.EXTRA_ONBOARDING_INVITE_CODE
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
 * **App Links(SYS-010) 진입 인자.** `gguk.org/r/{code}`로 열렸으면 `intent.data`가 그 URI이고
 * [inviteCode]는 마지막 경로 세그먼트다 — 일반 런처 진입은 `intent.data`가 애초에 없어 자연히 `null`이다.
 * 이 값의 해석(미리보기·참여)은 여기서 하지 않는다: 온보딩을 마친 회원은 [SplashShell]의 시작 Intent에 실어
 * `SplashViewModel`이 자동 참여하고, 신규 유저는 온보딩의 프로필 저장 시점까지 그대로 들고 가야 하므로
 * [onNavigateToOnboarding]에서만 [EXTRA_ONBOARDING_INVITE_CODE]로 넘긴다.
 *
 * 메인·초대방·온보딩 전환은 `withFinish = true`다 — 스플래시로 되돌아올 수 있으면 판정이 끝난 뒤 다시
 * 대기 화면이 뜬다. 종료된 Activity는 결과를 받을 수 없어 `resultLauncher`와 함께 쓰지 않는다.
 *
 * **로그인만 예외다.** 세션이 없거나 초대로 온 비회원이면 로그인 화면을 결과 받는 형태로 열고 스플래시는 그 아래 남는다 —
 * 로그인 뒤의 행선지(온보딩·메인·초대방)와 게이트·초대 코드 전달을 이 한 자리가 그대로
 * 이어 맡기 위해서다. 푸시 도착지는 이어 가지 않고 버린다(push-notification research.md R-021).
 * 세션 없이 돌아오면(뒤로가기) 앱을 닫는다.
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
     * 나갈 때 태스크를 비울지. 로그인 화면을 열었거나, 푸시로 열렸다가 온보딩으로 갈 때 켠다.
     *
     * 로그인 화면이 떠 있는 채 초대 링크로 다시 들어오면 새 스플래시·로그인이 그 위에 쌓인다. 비우지 않으면
     * 아래 남은 예전 로그인 화면이 세션이 생긴 뒤에도 뒤로가기로 다시 보이고, 거기서 누르면 전환이 한 번 더
     * 나간다. 로그인을 거치지 않고 Main으로 가는 진입(푸시 우회·회원의 초대 링크)은 지금 태스크를 그대로 둔다.
     * 로그인 화면 아래에서 프로세스가 죽어도 남도록 상태로 저장한다.
     */
    private var clearTaskOnExit = false

    /**
     * 연 로그인 화면이 아직 세션을 돌려주지 않았는지. [clearTaskOnExit]와 달리 로그인을 마치면 꺼진다 —
     * 로그인한 뒤의 진입 판정 중에 누른 알림은 그 도착지로 가야 한다.
     */
    private var isAwaitingLogin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clearTaskOnExit = savedInstanceState?.getBoolean(KEY_CLEAR_TASK_ON_EXIT) ?: false
        isAwaitingLogin = savedInstanceState?.getBoolean(KEY_AWAITING_LOGIN) ?: false
        // 로그인 화면을 연 뒤 다시 만들어지면 시스템이 처음의 Intent를 다시 준다. 이미 버린 도착지를 되살리지 않는다(R-021).
        if (!clearTaskOnExit) readPushDestination(intent)

        val inviteCode = intent.data?.lastPathSegment
        val skipsMinimumExposure = intent.getBooleanExtra(EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE, false)

        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                SplashShell(
                    inviteCode = inviteCode,
                    skipsMinimumExposure = skipsMinimumExposure,
                    onNavigateToMain = { navigateToMain() },
                    onNavigateToInvitedRoom = { roomId -> navigateToMain(invitedRoomId = roomId) },
                    onNavigateToOnboarding = {
                        // 푸시로 열렸으면 멈춘 온보딩 위에 하나 더 쌓이지 않도록 태스크를 비운다(R-021)
                        if (pushDestinationType != null) clearTaskOnExit = true
                        discardPushEntry()
                        onboardingLauncher.launch(this, withFinish = true) {
                            apply {
                                inviteCode?.let { putExtra(EXTRA_ONBOARDING_INVITE_CODE, it) }
                                clearTaskIfNeeded()
                            }
                        }
                    },
                    onNavigateToLogin = {
                        discardPushEntry()
                        clearTaskOnExit = true
                        isAwaitingLogin = true
                        loginLauncher.launch(this, resultLauncher = it) {
                            putExtra(EXTRA_LOGIN_ENTRY, LOGIN_ENTRY_START)
                            putExtra(EXTRA_LOGIN_HAS_INVITE, inviteCode != null)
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
        outState.putBoolean(KEY_AWAITING_LOGIN, isAwaitingLogin)
    }

    // 결과의 처리는 SplashRoute가 등록한 런처가 맡는다. 여기서는 로그인을 마쳤다는 사실만 남긴다.
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        if (resultCode == RESULT_OK) isAwaitingLogin = false
        super.onActivityResult(requestCode, resultCode, data)
    }

    /**
     * 스플래시가 진행 중에 콜드 우회(push-deeplink-contract.md §4)가 도착한 경우. `singleTop`이라
     * 재생성 대신 여기로 온다. 진행 중인 세션 확보·최소 노출은 그대로 두고 전환 시점에 실을 도착지만
     * 바꾼다 — `SplashViewModel`은 건드리지 않는다(D16).
     *
     * 로그인 화면이 떠 있었다면 우회의 `CLEAR_TOP`이 그 화면을 이미 정리했으므로 도착지를 버리고 다시 연다.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // 우회 Intent에는 초대 링크가 없다. 처음 들어온 초대 코드를 잃지 않도록 옮겨 싣는다.
        if (intent.data == null) intent.data = this.intent.data
        if (isAwaitingLogin) {
            restartForLogin(inviteLink = intent.data)
            return
        }
        setIntent(intent)
        readPushDestination(intent)
    }

    /**
     * 태스크를 비우고 새 스플래시로 로그인 화면을 다시 연다(EC-018, R-021).
     *
     * 정리된 로그인 화면은 취소 결과를 남겨 이 스플래시를 닫는다. 그 결과가 [onNewIntent]보다 먼저 오든
     * 나중에 오든 새 스플래시는 닫히지 않는다.
     */
    private fun restartForLogin(inviteLink: Uri?) {
        startActivity(
            Intent(this, SplashActivity::class.java)
                .setData(inviteLink)
                .putExtra(EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }

    /**
     * Main으로 넘긴다. 스플래시를 거친 Main 진입은 모두 이 한 자리를 지나야 게이트가 빠짐없이 켜진다
     * (push-deeplink-contract.md §3).
     *
     * @param invitedRoomId 초대 딥링크(SYS-010)로 자동 참여를 끝낸 방. 있으면 Main이 그 방 상세부터 연다.
     */
    private fun navigateToMain(invitedRoomId: String? = null) {
        mainEntryGate.markPassed()
        mainLauncher.launch(this, withFinish = true) {
            apply {
                invitedRoomId?.let { putExtra(EXTRA_MAIN_ROOM_ID, it) }
                pushDestinationType?.let { putExtra(EXTRA_PUSH_DESTINATION_TYPE, it) }
                pushDestinationId?.let { putExtra(EXTRA_PUSH_DESTINATION_ID, it) }
                clearTaskIfNeeded()
            }
        }
    }

    /**
     * 로그인 화면이나 온보딩으로 빠질 때 도착지를 버리고 게이트를 닫는다. 로그인이나 온보딩을 마친 뒤에도
     * 눌렀던 알림의 도착지로 보내지 않는다(push-deeplink-contract.md §3, R-021).
     */
    private fun discardPushEntry() {
        pushDestinationType = null
        pushDestinationId = null
        mainEntryGate.reset()
    }

    private fun Intent.clearTaskIfNeeded() {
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
        const val KEY_AWAITING_LOGIN = "awaiting_login"
    }
}
