plugins {
    alias(libs.plugins.mino.android.feature)
}

android {
    namespace = "team.mino.feature.login"
}

dependencies {
    testImplementation(libs.kotlinx.coroutines.test)
}
