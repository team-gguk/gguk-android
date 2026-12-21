package team.mino.feature.login.di

import android.content.Context
import android.content.Intent
import team.mino.core.navigation.activity.BaseActivityLauncher
import team.mino.core.navigation.activity.intentOf
import team.mino.core.navigation.activity.launcher.LoginLauncher
import team.mino.feature.login.LoginActivity
import javax.inject.Inject

internal class LoginLauncherImpl @Inject constructor() : BaseActivityLauncher(), LoginLauncher {
    override fun createIntent(context: Context): Intent = context.intentOf<LoginActivity>()
}
