plugins {
    alias(libs.plugins.mino.android.feature)
}

android {
    namespace = "team.mino.feature.roomform"
}

dependencies {
    testImplementation(libs.kotlinx.coroutines.test)
}
