import java.util.Properties

plugins {
    alias(libs.plugins.mino.android.feature)
    alias(libs.plugins.mino.android.flavor)
}

val localProperties =
    Properties().apply {
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localPropertiesFile.inputStream().use { load(it) }
        }
    }

// 로그인 키는 MAPS_API_KEY와 같이 local.properties, 없으면 같은 이름의 환경변수(GitHub Secret)에서 읽는다.
// 둘 다 없어도 빌드는 되고 해당 로그인만 실패로 안내된다(docs/specs/login/research.md R-003).
fun loginKey(name: String): String =
    (localProperties.getProperty(name)?.takeIf { it.isNotBlank() } ?: System.getenv(name)).orEmpty().trim().also {
        if (it.isEmpty()) {
            logger.warn("${name}가 local.properties에도 환경변수에도 없어 빈 키로 빌드한다 — 해당 소셜 로그인이 실패한다.")
        }
    }

val googleWebClientId = loginKey("GOOGLE_WEB_CLIENT_ID")

android {
    namespace = "team.mino.feature.login"

    defaultConfig {
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    // 카카오는 패키지명마다 네이티브 앱 키를 따로 쓴다(qa는 applicationId에 .qa가 붙는다).
    productFlavors {
        mapOf("qa" to "KAKAO_NATIVE_APP_KEY_QA", "prod" to "KAKAO_NATIVE_APP_KEY_PROD").forEach { (flavor, name) ->
            val key = loginKey(name)
            named(flavor) {
                buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$key\"")
                manifestPlaceholders["KAKAO_NATIVE_APP_KEY"] = key
            }
        }
    }
}

dependencies {
    implementation(libs.kakao.user)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.timber)

    testImplementation(libs.kotlinx.coroutines.test)
}
