package team.mino.feature.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_ROOM_ID
import team.mino.core.navigation.activity.launcher.EXTRA_MAIN_UNAVAILABLE_INVITE_CODE
import team.mino.core.navigation.activity.launcher.EXTRA_ONBOARDING_FROM_INVITE_LINK
import team.mino.core.navigation.activity.launcher.EXTRA_PROFILE_ENTRY_POINT
import team.mino.core.navigation.activity.launcher.EXTRA_PROFILE_RESULT_SIGNED_IN
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ONBOARDING
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_RESULT_OUTCOME
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_RESULT_ROOM_ID
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ROOM_ID
import team.mino.core.navigation.activity.launcher.MainLauncher
import team.mino.core.navigation.activity.launcher.PROFILE_ENTRY_POINT_ONBOARDING
import team.mino.core.navigation.activity.launcher.ProfileLauncher
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_CREATED
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_SKIPPED
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_UPDATED
import team.mino.core.navigation.activity.launcher.RoomFormLauncher
import team.mino.feature.onboarding.flow.vm.DelegateScreen
import team.mino.feature.onboarding.flow.vm.OnboardingFlowIntent
import team.mino.feature.onboarding.flow.vm.OnboardingFlowViewModel
import javax.inject.Inject

/**
 * 온보딩의 진입 Activity. 다른 Activity를 열고 그 결과를 [OnboardingFlowIntent]로 옮긴다.
 *
 * 무엇을 싣고 어떤 인텐트로 옮기는지는 `docs/specs/onboarding-flow/contracts/onboarding-launcher.md`가
 * 소유한다. 단계의 전이는 [OnboardingFlowViewModel]이, 그래프 안의 이동은 [OnboardingShell]이 맡는다.
 *
 * 온보딩은 홈이나 방 상세를 직접 열고 끝나므로 `setResult`를 부르지 않는다.
 */
@AndroidEntryPoint
class OnboardingActivity : ComponentActivity() {
    @Inject
    lateinit var profileLauncher: ProfileLauncher

    @Inject
    lateinit var roomFormLauncher: RoomFormLauncher

    @Inject
    lateinit var mainLauncher: MainLauncher

    /** 결과 수신 콜백이 Intent를 보낼 대상. 셸이 주입받는 것과 같은 Activity 스코프 인스턴스다. */
    private val viewModel: OnboardingFlowViewModel by viewModels()

    private val profileResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.processIntent(result.toProfileIntent())
        }

    private val roomFormResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.processIntent(result.toRoomFormIntent())
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 되살아난 Activity도 처음의 Intent를 그대로 받는다. 그때는 앱을 다시 켠 것으로 다룬다(R-043).
        val fromInviteLink =
            savedInstanceState == null && intent.getBooleanExtra(EXTRA_ONBOARDING_FROM_INVITE_LINK, false)

        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                OnboardingShell(
                    fromInviteLink = fromInviteLink,
                    onLaunchProfile = ::launchProfile,
                    onLaunchRoomForm = ::launchRoomForm,
                    // 홈은 되돌아올 대상이 아니라 withFinish = true다. 종료된 Activity는 결과를 받을
                    // 수 없으므로 resultLauncher와 함께 쓰지 않는다.
                    onNavigateToHome = { mainLauncher.launch(this, withFinish = true) },
                    onNavigateToHomeWithRoom = { roomId ->
                        mainLauncher.launch(this, withFinish = true) {
                            putExtra(EXTRA_MAIN_ROOM_ID, roomId)
                        }
                    },
                    // 지울 초대가 없으면 빈 문자열이 온다. 안내는 떠야 하므로 그대로 싣는다.
                    onNavigateToHomeWithUnavailableInvite = { inviteCode ->
                        mainLauncher.launch(this, withFinish = true) {
                            putExtra(EXTRA_MAIN_UNAVAILABLE_INVITE_CODE, inviteCode)
                        }
                    },
                    onShareInviteLink = ::shareInviteLink,
                    onBackToBackground = { moveTaskToBack(true) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    /** 두 위임 Activity는 결과를 돌려줘야 하므로 `resultLauncher`와 함께 부르고 `withFinish`를 쓰지 않는다. */
    private fun launchProfile() {
        profileLauncher.launch(this, resultLauncher = profileResultLauncher) {
            putExtra(EXTRA_PROFILE_ENTRY_POINT, PROFILE_ENTRY_POINT_ONBOARDING)
        }
        viewModel.processIntent(OnboardingFlowIntent.DelegateOpened(DelegateScreen.PROFILE))
    }

    /** [roomId]가 있으면 그 방을 고치는 폼을, 없으면 빈 폼을 연다. */
    private fun launchRoomForm(roomId: String?) {
        roomFormLauncher.launch(this, resultLauncher = roomFormResultLauncher) {
            putExtra(EXTRA_ROOM_FORM_ONBOARDING, true)
            roomId?.let { putExtra(EXTRA_ROOM_FORM_ROOM_ID, it) } ?: this
        }
        val screen = if (roomId == null) DelegateScreen.ROOM_CREATE else DelegateScreen.ROOM_EDIT
        viewModel.processIntent(OnboardingFlowIntent.DelegateOpened(screen))
    }

    /**
     * 초대 링크를 담아 OS 공유 시트를 연다. OS가 보냈는지 취소했는지를 알려 주지 않으므로 결과를 받지 않고,
     * 시트가 닫혀도 친구 초대에 머문다(FR-011).
     */
    private fun shareInviteLink(link: String) {
        val sendIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = MIME_TYPE_PLAIN_TEXT
                putExtra(Intent.EXTRA_TEXT, link)
            }
        // createChooser로 감싸는 것은 기본 앱이 정해져 있어도 매번 시트를 띄우기 위한 것이다.
        // 제목은 넘기지 않는다 — 현재 지원 버전의 시스템 공유 시트가 쓰지 않는 값이다.
        startActivity(Intent.createChooser(sendIntent, null))
    }

    private fun ActivityResult.toProfileIntent(): OnboardingFlowIntent =
        when {
            resultCode != RESULT_OK -> OnboardingFlowIntent.ProfileCanceled
            data?.getBooleanExtra(EXTRA_PROFILE_RESULT_SIGNED_IN, false) == true -> OnboardingFlowIntent.ProfileSignedIn
            else -> OnboardingFlowIntent.ProfileSaved
        }

    private fun ActivityResult.toRoomFormIntent(): OnboardingFlowIntent {
        if (resultCode != RESULT_OK) return OnboardingFlowIntent.RoomFormCanceled

        return when (data?.getStringExtra(EXTRA_ROOM_FORM_RESULT_OUTCOME)) {
            ROOM_FORM_OUTCOME_CREATED ->
                data
                    ?.getStringExtra(EXTRA_ROOM_FORM_RESULT_ROOM_ID)
                    ?.let(OnboardingFlowIntent::RoomCreated)
                    ?: OnboardingFlowIntent.RoomFormCanceled

            ROOM_FORM_OUTCOME_UPDATED -> OnboardingFlowIntent.RoomUpdated
            ROOM_FORM_OUTCOME_SKIPPED -> OnboardingFlowIntent.RoomFormSkipped
            else -> OnboardingFlowIntent.RoomFormCanceled
        }
    }
}

/** 공유 시트에 실어 보내는 내용의 형식. 링크 한 줄뿐이라 평문이다. */
private const val MIME_TYPE_PLAIN_TEXT = "text/plain"
