package team.mino.feature.login.main.model

import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_GOOGLE
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_KAKAO

/** 로그인을 연 쪽과 주고받는 수단의 이름(`LOGIN_PROVIDER_*`). */
internal val SocialProvider.key: String
    get() =
        when (this) {
            SocialProvider.Kakao -> LOGIN_PROVIDER_KAKAO
            SocialProvider.Google -> LOGIN_PROVIDER_GOOGLE
        }

/** 모르는 이름은 뺀다. */
internal fun socialProvidersOf(keys: List<String>): List<SocialProvider> =
    SocialProvider.entries.filter { it.key in keys }
