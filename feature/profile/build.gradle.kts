plugins {
    alias(libs.plugins.mino.android.feature)
}

android {
    namespace = "team.mino.feature.profile"

    testOptions {
        unitTests {
            // JVM 단위 테스트의 스텁 android.jar는 기본적으로 메서드 호출에 예외를 던진다.
            // 이 설정은 예외 대신 기본값(null·0·false)을 돌려주게 한다.
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    testImplementation(libs.kotlinx.coroutines.test)
}
