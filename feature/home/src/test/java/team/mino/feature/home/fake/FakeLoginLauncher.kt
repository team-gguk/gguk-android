package team.mino.feature.home.fake

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import team.mino.core.navigation.activity.launcher.LoginLauncher

/** 생성자를 채우는 자리채움. 로그인 화면을 여는 것은 `HomeRoute`라 ViewModel 테스트는 이것을 부르지 않는다. */
internal class FakeLoginLauncher : LoginLauncher {
    override fun launch(
        activity: Activity,
        resultLauncher: ActivityResultLauncher<Intent>?,
        withFinish: Boolean,
        intentBuilder: (Intent.() -> Intent)?,
    ) = Unit
}
