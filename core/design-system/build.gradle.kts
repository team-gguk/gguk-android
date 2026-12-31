plugins {
    alias(libs.plugins.mino.android.library)
    alias(libs.plugins.mino.android.compose)
}

android {
    namespace = "team.mino.core.designsystem"
}

dependencies {
    implementation(project(":core:common:kotlin"))

    implementation(libs.coil.compose)
    implementation(libs.kotlinx.collections.immutable)

    testImplementation(libs.junit)
}
