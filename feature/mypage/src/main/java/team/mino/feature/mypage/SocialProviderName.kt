package team.mino.feature.mypage

import androidx.annotation.StringRes
import team.mino.core.common.ui.component.login.SocialProvider

/** 계정 정보 목록과 로그인 완료 안내가 함께 쓰는 로그인 수단 이름. */
@get:StringRes
internal val SocialProvider.nameRes: Int
    get() =
        when (this) {
            SocialProvider.Kakao -> R.string.mypage_account_kakao
            SocialProvider.Google -> R.string.mypage_account_google
        }
