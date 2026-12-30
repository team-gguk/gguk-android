package team.mino.core.data.network.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.ANDROID
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpHeaders
import io.ktor.http.encodedPath
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import team.mino.core.data.BuildConfig
import team.mino.core.data.network.extension.convertDomainException
import team.mino.core.data.network.plugin.minoIdentityProofPlugin
import team.mino.core.data.session.SessionTokenProvider
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * 신원 증명을 자동으로 붙이지 않는 `HttpClient`. 세션을 발급하고 바꾸고 끝내는 요청만 쓴다.
 *
 * 기본 클라이언트로 부르면 첨부 플러그인의 갱신이 다시 갱신을 부르거나 세션 잠금과 교착한다
 * (`docs/specs/anonymous-auth-session/research.md` R-021).
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class SessionlessClient

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    @Provides
    @Singleton
    fun provideHttpClient(tokenProvider: SessionTokenProvider): HttpClient =
        HttpClient(OkHttp) {
            installDefaults(qaLogLevel = LogLevel.BODY)
            // installDefaults의 convertDomainException() 뒤에 설치해야 재전송한 결과가 검증된다 (A-9).
            install(minoIdentityProofPlugin(tokenProvider))
        }

    @Provides
    @Singleton
    @SessionlessClient
    fun provideSessionlessHttpClient(): HttpClient =
        HttpClient(OkHttp) {
            // 본문과 Authorization 헤더에 토큰이 실리므로 QA에서도 메서드·URL·상태 코드만 남긴다.
            installDefaults(qaLogLevel = LogLevel.INFO)
            // 기본값을 두지 않는다. 오래 기다려야 하는 요청이 스스로 대기 시간을 정한다.
            install(HttpTimeout)
        }

    private fun HttpClientConfig<*>.installDefaults(qaLogLevel: LogLevel) {
        expectSuccess = true
        convertDomainException()
        defaultRequest {
            url(BuildConfig.API_BASE_URL)
        }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(Logging) {
            // SLF4J 프로바이더가 없는 Android에서 기본 Logger.DEFAULT는 NOPLogger로 떨어져 아무것도 남지 않는다.
            logger = Logger.ANDROID
            level = if (BuildConfig.FLAVOR == "qa") qaLogLevel else LogLevel.NONE
            sanitizeHeader { header -> header == HttpHeaders.Authorization }
            // 로그인 수단 추가의 본문에는 소셜 ID 토큰이 실린다.
            filter { request -> !request.url.encodedPath.endsWith("/identities") }
        }
    }
}
