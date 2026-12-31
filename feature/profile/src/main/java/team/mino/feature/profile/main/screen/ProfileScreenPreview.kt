package team.mino.feature.profile.main.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.feature.profile.main.model.ProfileEntryPoint
import team.mino.feature.profile.main.vm.ProfileUiState

/*
 * ProfileScreen의 상태별 렌더 프리뷰.
 *
 * 화면은 stateless라 상태를 직접 만들어 넘긴다. 파생 값(버튼 활성·오류 표시·뒤로가기)은
 * ProfileUiState가, 고르지 않은 아바타의 그림은 MinoProfileAvatarImage가 정하므로 여기서는 그
 * 계산을 흉내 내지 않고 입력 필드만 조합한다.
 *
 * 취소 확인창은 별도 창이라 ProfileLeaveDialog의 프리뷰가 맡는다.
 */

/** 둘러보기로 온보딩에 막 들어온 비회원. 본문 맨 아래에 로그인 버튼이 놓인다. */
@UiModePreviews
@Composable
private fun ProfileScreenOnboardingGuestPreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = ProfileUiState(entryPoint = ProfileEntryPoint.Onboarding, isGuest = true),
            onIntent = {},
        )
    }
}

/** 온보딩에 막 들어온 회원. 로그인 버튼이 없고 구성요소 사이가 비회원보다 넓다. */
@UiModePreviews
@Composable
private fun ProfileScreenOnboardingMemberPreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = ProfileUiState(entryPoint = ProfileEntryPoint.Onboarding),
            onIntent = {},
        )
    }
}

/** 닉네임과 아바타를 모두 채운 비회원. `저장`·`지우기`가 함께 활성이다. */
@UiModePreviews
@Composable
private fun ProfileScreenFilledPreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = filledState(),
            onIntent = {},
        )
    }
}

/** 상한을 한 글자 넘긴 닉네임. 넘친 글자도 잘리지 않고, `저장`만 비활성이 된다. */
@UiModePreviews
@Composable
private fun ProfileScreenNicknameErrorPreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = filledState().copy(nickname = TOO_LONG_NICKNAME, isNicknameValid = false),
            onIntent = {},
        )
    }
}

/** 저장이 길어져 `저장`에 진행 표시가 뜬 상태. 두 버튼 모두 비활성 모양으로 바뀌지 않는다. */
@UiModePreviews
@Composable
private fun ProfileScreenSavingPreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = filledState().copy(isSaving = true, isSaveProgressVisible = true),
            onIntent = {},
        )
    }
}

/** 마이페이지에서 막 들어온 화면. 저장된 값이 채워져 있고, 바꾼 내용이 없어 `저장`은 비활성이다. */
@UiModePreviews
@Composable
private fun ProfileScreenMyPagePreview() {
    ProfileScreenPreviewContainer {
        ProfileScreen(
            state = ProfileUiState(
                entryPoint = ProfileEntryPoint.MyPage,
                nickname = SavedProfile.nickname,
                avatar = SavedProfile.avatar,
                isNicknameValid = true,
                savedProfile = SavedProfile,
            ),
            onIntent = {},
        )
    }
}

private fun filledState() =
    ProfileUiState(
        entryPoint = ProfileEntryPoint.Onboarding,
        nickname = VALID_NICKNAME,
        avatar = ProfileAvatar.Person12,
        isNicknameValid = true,
        isNicknameTouched = true,
        isGuest = true,
    )

@Composable
private fun ProfileScreenPreviewContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    MinoAndroidAppTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MinoAndroidTheme.colors.backgroundNormalNormal),
        ) {
            content()
        }
    }
}

private const val VALID_NICKNAME = "민호"
private const val TOO_LONG_NICKNAME = "민호야민호야민호호로호호호호호호"

private val SavedProfile = Profile(nickname = "홍길동", avatar = ProfileAvatar.Person3)
