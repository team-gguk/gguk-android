package team.mino.core.data.repository

import kotlinx.coroutines.flow.first
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.UserRemoteDataSource
import team.mino.core.data.push.AppVersionProvider
import team.mino.core.data.push.PushTokenProvider
import team.mino.core.data.session.SessionTokenProvider
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.onDomainFailure
import team.mino.core.errorhandling.runCatchingDomain
import java.io.IOException
import javax.inject.Inject

/** `PUT /api/v1/users/me/push-token`의 `platform` 값 — `docs/specs/push-notification/contracts/push-token-api.md` §1. */
private const val PLATFORM_ANDROID = "android"

/** 서버가 받는 `appVersion`의 최대 길이 — 같은 계약 §1. */
private const val APP_VERSION_MAX_LENGTH = 32

/**
 * [PushRegistrationRepository]의 구현 — 계약 문구는 `docs/specs/push-notification/data-model.md` §4가 소유한다.
 *
 * 토큰 조회([PushTokenProvider])와 서버 등록([UserRemoteDataSource])을 여기서 묶는다. 등록 엔드포인트가
 * OpenAPI `user` 태그라 전용 DataSource를 두지 않고 기존 것을 넓혔다
 * (`docs/specs/push-notification/research.md` D5). 매퍼·재시도 큐는 두지 않는다. 등록할 수 있는지는
 * 호출자가 아니라 이 클래스가 확인한다(같은 문서 R-018).
 */
internal class PushRegistrationRepositoryImpl @Inject constructor(
    private val pushTokenProvider: PushTokenProvider,
    private val userRemoteDataSource: UserRemoteDataSource,
    private val sessionTokenProvider: SessionTokenProvider,
    private val profileLocalDataSource: ProfileLocalDataSource,
    private val appVersionProvider: AppVersionProvider,
) : PushRegistrationRepository {
    /**
     * **실패를 삼키는 함수다.** 등록 실패는 사용자에게 보이지 않고 앱의 다른 기능을 막지 않는다는 것이
     * 계약이므로(FR-004·UX-002), [PlaceRepositoryImpl.recordAccess]와 같은 형태로 여기서 끝낸다.
     *
     * [runCatchingDomain]은 [MinoDomainException]만 잡고 `CancellationException`과 버그는 통과시킨다 —
     * 취소를 삼키면 코루틴 취소가 깨지고, 버그를 삼키면 CEH에 닿지 못한다(`docs/conventions/error_handling.md`
     * §3·§4). 실패 분기는 [onDomainFailure]로 반드시 소비한다(같은 문서 §7-4).
     *
     * 프로필 확인 실패, 토큰 조회 실패(EC-001), 서버 등록 실패(EC-002)를 여기서 따로 가르지 않는다 — 모두 원천의 매핑 지점
     * (`push/extension/Task.kt`·`HttpClient`의 `convertDomainException`)에서 [MinoDomainException]으로 바뀌어
     * 같은 분기로 들어온다. 원천의 예외를 여기서 매핑하지 않는 것은 원천당 매핑 지점 하나라는 규칙(같은 문서 §3)이다.
     *
     * [IOException]만 따로 잡는다. 프로필 캐시(DataStore)의 디스크 실패는 도메인 예외로 바뀌지 않고 그대로 올라온다
     * (`docs/specs/push-notification/research.md` R-025).
     */
    override suspend fun registerCurrentToken() {
        try {
            runCatchingDomain {
                if (!canRegister()) return
                userRemoteDataSource.putPushToken(
                    token = pushTokenProvider.currentToken(),
                    platform = PLATFORM_ANDROID,
                    appVersion = appVersionProvider.versionName()?.take(APP_VERSION_MAX_LENGTH),
                )
            }.onDomainFailure {
                // 알릴 곳도 되돌릴 상태도 없다 — 다음 등록 계기에 다시 시도한다(EC-001·EC-002·EC-004).
            }
        } catch (_: IOException) {
            // 기기 저장소를 읽지 못했다. 위와 같이 다음 등록 계기에 다시 시도한다.
        }
    }

    /**
     * 세션과 프로필이 모두 있는지 본다(FR-001). 캐시가 비어 있어도 기존 회원일 수 있어 원격에 묻는다.
     *
     * `ProfileRegistrationRepository.isRegistered()`로 바꾸지 않는다. 미등록이면 캐시를 비우므로, 확인하는 사이
     * 온보딩이 저장한 프로필을 지울 수 있다(`docs/specs/push-notification/research.md` R-018).
     */
    private suspend fun canRegister(): Boolean =
        sessionTokenProvider.current() != null &&
            (profileLocalDataSource.observeProfile().first() != null || userRemoteDataSource.isRegistered())
}
