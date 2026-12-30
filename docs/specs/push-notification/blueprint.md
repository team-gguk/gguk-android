---
version: 2.1.0
status: created
based_on:
  spec: { version: 2.0.0 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2026-12-30
---
# 설계: 푸시 알림 (Push Notification)

## 요약

앱은 세션과 프로필이 모두 갖춰진 때에만 이 설치의 FCM 등록 토큰을 앱 버전과 함께 서버에 등록한다(FR-001·FR-002·FR-017). 앱 시작은 스플래시가, 온보딩의 첫 프로필 저장과 로그인은 새로 두는 프로세스 감시자 `PushSessionObserver`가 계기를 잡는다(FR-016·FR-018, [R-017](./research.md)). 등록 조건은 호출자가 아니라 Repository 한 곳이 확인한다([R-018](./research.md)). 등록의 성공도 실패도 화면에 드러나지 않는다(FR-004·UX-002).

세션이 끝나면 같은 감시자가 떠 있는 알림을 모두 지우고 쓰던 토큰을 버린다(FR-019·FR-020). 토큰을 버리지 못했으면 다음 등록이 먼저 버리므로, 이전 계정에 보낸 알림은 다른 계정으로 시작한 뒤에도 닿지 않는다([R-019](./research.md)). 서버가 보낸 data-only 메시지는 세션이 있는 동안 앱 상태와 무관하게 단일 채널의 시스템 알림으로 표시한다(FR-006~FR-008·FR-011, [R-001](./research.md)·[R-020](./research.md)).

알림을 누르면 payload의 유형과 대상 식별자 하나로 장소 상세, 방 상세, 저장 오류 안내 화면, 알림 탭 목록 중 한 곳으로 이동한다(FR-009·FR-012·FR-013). 알림의 `PendingIntent`는 언제나 `singleTask`인 `MainActivity`를 겨냥하고, 프로세스가 죽어 있으면 스플래시로 우회해 시작 경로를 그대로 지난다. 로그인이나 온보딩으로 빠지면 도착지를 버린다(FR-010, [R-013](./research.md)~[R-016](./research.md)·[R-021](./research.md)). 비회원이 누른 예전 공동방의 알림은 저장 탭이 이미 가진 로그인 처리를 넓혀 받는다(FR-022, [R-023](./research.md)).

FCM 수신, 알림 표시, 세션 감시는 `:core:notification`이, 토큰의 조회·등록·폐기는 `:core:data`가 맡는다([R-004](./research.md)·[R-005](./research.md), [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`의 `jdk`)
- **주요 의존성**: Firebase BOM 34.14.0의 `firebase-messaging`(`:core:notification`·`:core:data`), `kotlinx-coroutines-play-services` 1.10.2(`Task.await`), Hilt 2.59.2, Ktor 3.3.0, Jetpack Compose(BOM 2026.04.01, `MainShell`·`MainNavHost`), Navigation Compose. `:core:notification`은 `mino.android.library` + `mino.android.hilt` 컨벤션 플러그인으로 구성하고 `:core:domain`·`:core:navigation`만 의존한다. `google-services` 처리는 `:app`의 `mino.android.firebase`가 한다
- **저장소**: 등록 토큰의 값은 저장하지 않고 등록할 때마다 다시 조회한다(spec 4장). 토큰을 버려야 하는지를 나타내는 상태 하나만 공유 `DataStore<Preferences>`에 적는다([data-model.md](./data-model.md) §5). 로그인하는 동안 기다리는 도착지는 `RoomListViewModel`의 `SavedStateHandle`에 둔다. `PlaceDetailRequestHolder`·`RoomDetailRequestHolder`는 `ActivityRetainedScoped` 메모리 상태이고, `MainEntryGate`는 프로세스 스코프(`@Singleton`) 메모리 값이다
- **테스트**: JUnit 4.13.2와 `kotlinx-coroutines-test`. 유닛 테스트가 덮는 것은 payload 해석과 도착지 판정(`:core:domain`), 등록 조건·폐기·재시도와 요청 본문(`:core:data`의 `PushRegistrationRepositoryImplTest`, 신설), 세션과 프로필의 변화에 따른 정리와 등록(`:core:notification`의 `PushSessionObserverTest`, 신설. 이 모듈의 첫 테스트라 `testImplementation`을 더한다), 예전 공동방 알림의 로그인(`RoomListViewModelTest`), 앱 시작의 등록(`SplashViewModelTest`)이다. 알림 표시와 탭 진입, 스플래시에서 도착지를 버리는 동작은 [quickstart.md](./quickstart.md) §2~§4의 수동 확인으로 남긴다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36. targetSdk가 33 이상이라 런타임 알림 권한이 없으면 알림이 표시되지 않는다(FR-014가 정한 정상 동작)
- **성능 목표와 제약**: SC-003(앱이 대기·지연을 더하지 않는다)은 `onMessageReceived` 안에서 바로 알림을 만들어 띄우는 것으로 만족한다. 다만 payload에 `imageUrl`이 있으면 확장 이미지를 받는 데 최대 5초를 쓰고, 넘기면 이미지 없이 띄운다([payload 계약](./contracts/push-payload-contract.md) §3). SC-006(실패가 기능을 막지 않는다)은 등록을 화면의 일과 별개 작업으로 띄우고 실패를 Repository가 삼키는 것으로 만족한다. SC-009(이전 계정의 알림 0건)는 일괄 삭제, 표시 전후의 세션 확인, 토큰 폐기가 함께 만족한다. SC-004(종료 상태에서도 추가 조작 없이 도착)는 콜드 우회 뒤 스플래시가 extra를 Main에 다시 싣는 것으로 만족한다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 값마다 정의하는 곳이 하나다. payload `type` 문자열과 `PushMessageType`의 대응, 유형별 식별자 필드(`pinId`/`roomId`)는 `ParsePushMessageUseCase` 하나가 알고, 도착지 판정은 `ResolvePushDestinationUseCase` 하나가 한다. 등록할 수 있는지는 `PushRegistrationRepositoryImpl` 하나가 판단한다. extra 값을 해석하는 곳은 `MainActivity`의 소비 함수 하나다([딥링크 계약](./contracts/push-deeplink-contract.md) §1). `:core:notification`의 모듈 규칙은 [core/notification/README.md](../../../core/notification/README.md)와 [modularization.md](../../architecture/modularization.md)가, FCM Messaging SDK의 예외 매핑 표는 [error_handling.md](../../conventions/error_handling.md) §3이 소유한다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:core:notification`은 `:core:domain`·`:core:navigation`만 의존하고 `:core:data`와 feature를 모른다. 세션은 도메인의 `SessionRepository`로만 보고, `:core:data`의 세션 계층은 푸시를 모른다. `:app`은 감시자를 시작할 뿐 바인딩을 두지 않는다. 두 Intent 팩토리는 인터페이스를 `:core:navigation`에 두고 구현과 바인딩을 대상 feature(`:feature:main`·`:feature:splash`)의 `di/`에 둔다. 그래서 `:feature:main`이 `:feature:splash`를 의존하지 않고도 스플래시로 우회한다. `:core:domain`의 푸시 모델·UseCase는 Android를 모른다. 런처 아이콘은 `:app`의 `R`을 보지 않고 `applicationInfo.icon`으로 런타임에 얻는다([R-011](./research.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-025에 있고, 뒤집힌 결정(R-006·R-007·R-009)은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘는 결정인 `:core:notification` 신설은 [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)가, 등록 엔드포인트의 소유자는 [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)이 기록한다. `errorCode`를 화면 계층에서 읽지 않아 [에러 본문 ADR](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)의 경계도 그대로다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. spec이 정하지 않은 상태 하나는 사용자가 정했다(「미정 항목」). 권한 요청([SCR-008]), 알림함 화면([SCR-007]), 도착지 화면의 내용과 나가기 규칙, 발송 판정처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않았다. 도착지 화면과 알림 탭은 다른 feature가 만든 표면을 전제로만 쓴다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 토큰의 조회와 폐기 실패는 Messaging SDK 전용 매핑 지점(`push/extension/Task.kt`의 `awaitDomain`)에서, 서버 등록 실패는 `HttpClient`의 `convertDomainException`에서 `MinoDomainException`이 된다([R-010](./research.md)). `PushRegistrationRepositoryImpl`은 `runCatchingDomain`·`onDomainFailure`로 그 실패만 소비하고 `CancellationException`과 버그는 통과시킨다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
core/notification/                                   # FCM 수신·알림 표시 전용 모듈(R-004)
├── README.md
├── build.gradle.kts                                 # mino.android.library + mino.android.hilt
└── src/main/
    ├── AndroidManifest.xml                          # <service> MinoFirebaseMessagingService (MESSAGING_EVENT)
    ├── java/team/mino/core/notification/
    │   ├── MinoFirebaseMessagingService.kt          # 표시 전후 세션 확인(R-020)
    │   ├── PushSessionObserver.kt                   # [신설] 세션·프로필 감시(R-017)
    │   ├── PostedNotifications.kt                   # [신설] 떠 있는 알림 일괄 삭제
    │   ├── di/PostedNotificationsModule.kt          # [신설]
    │   ├── PushNotificationChannel.kt               # 채널 ID "push", 지연 생성(R-003)
    │   └── PushNotificationBuilder.kt
    └── res/values/strings.xml                       # push_notification_channel_name
    (src/test/…/PushSessionObserverTest.kt)          # [신설]

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/PushMessageType.kt
│   ├── model/PushMessage.kt
│   ├── model/PushDestination.kt
│   ├── repository/PushRegistrationRepository.kt
│   ├── usecase/RegisterPushTokenUseCase.kt
│   ├── usecase/ParsePushMessageUseCase.kt
│   └── usecase/ResolvePushDestinationUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/
    ├── ParsePushMessageUseCaseTest.kt
    └── ResolvePushDestinationUseCaseTest.kt

core/data/src/main/java/team/mino/core/data/
├── push/
│   ├── PushTokenProvider.kt · PushTokenProviderImpl.kt
│   ├── extension/Task.kt                            # Messaging SDK 전용 매핑 지점(R-010)
│   └── di/FirebaseMessagingModule.kt · PushProviderModule.kt
├── network/service/UserApiService.kt                # putPushToken — user 태그 소유자를 넓힌다(R-005)
├── network/dto/request/PushTokenRequest.kt
├── datasource/UserRemoteDataSource.kt · UserRemoteDataSourceImpl.kt   # putPushToken 위임
├── datasource/PushTokenStateLocalDataSource.kt(+Impl)   # [신설] 토큰 상태(R-019)
└── repository/
    ├── PushRegistrationRepositoryImpl.kt
    └── di/PushRegistrationRepositoryModule.kt

core/navigation/src/main/java/team/mino/core/navigation/
├── activity/launcher/LoginLauncher.kt               # 기존. LOGIN_ENTRY_LEGACY_ROOM을 쓴다
├── activity/launcher/ExtraTag.kt                    # EXTRA_PUSH_DESTINATION_TYPE·_ID, PUSH_DESTINATION_TYPE_*
├── deeplink/MainDeepLinkIntentFactory.kt
├── deeplink/SplashDeepLinkIntentFactory.kt
├── entry/MainEntryGate.kt                           # reset() 추가(R-021)
└── entry/RoomDetailRequestHolder.kt                 # PlaceDetailRequestHolder는 기존(place-detail 소유)

feature/main/src/main/
├── AndroidManifest.xml                              # MainActivity launchMode="singleTask"(R-014)
└── java/team/mino/feature/main/
    ├── MainActivity.kt                              # 콜드 우회·extra 소비·onNewIntent
    ├── MainShell.kt · MainNavHost.kt                # startTab·pendingTab·pendingSaveErrorGuide
    └── di/MainDeepLinkIntentFactoryImpl.kt · MainDeepLinkModule.kt

feature/splash/src/main/
├── AndroidManifest.xml                              # SplashActivity launchMode="singleTop"(R-016)
└── java/team/mino/feature/splash/
    ├── SplashActivity.kt                            # extra 보관과 폐기·onNewIntent 갱신·MainEntryGate
    ├── main/vm/SplashViewModel.kt                   # 세션 확인 직후 registerPushTokenOnce(기존)
    └── di/SplashDeepLinkIntentFactoryImpl.kt · SplashDeepLinkModule.kt

feature/room/src/main/java/team/mino/feature/room/
├── RoomNavigation.kt                                # onNavigateToNotifications
├── main/screen/RoomListRoute.kt
└── main/vm/RoomListViewModel.kt · RoomListSideEffect.kt   # 홀더 소비·알림에서 온 로그인(R-023)

feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt   # navigateToSaveErrorGuide 공개(R-022)

app/src/main/java/team/mino/MinoApplication.kt       # PushSessionObserver.start()

settings.gradle.kts · app/build.gradle.kts           # :core:notification 등록
```

**구조 결정**: FCM SDK는 두 방향으로 쓰인다. 수신 방향(`Service` 컴포넌트, 알림 채널, `PendingIntent` 조립)은 시스템 UI 통합이라 `:core:data`의 책임(Repository·DataSource·DTO) 밖이다. 그래서 `:core:map`·`:core:analytics`처럼 SDK 하나를 감싸는 전용 모듈 `:core:notification`에 둔다([R-004](./research.md), [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)). 등록 방향(토큰 조회 → 서버 등록)은 데이터 계층의 일이라 `:core:data`에 남긴다. 토큰 조회는 Firebase 인증 제공자와 같은 Provider 형태로 감싼다. 서버 등록 엔드포인트가 OpenAPI `user` 태그이므로 `PushApiService`를 따로 두지 않고 `UserApiService`·`UserRemoteDataSource`를 넓힌다([R-005](./research.md), [core/data/README.md](../../../core/data/README.md)). 알림 탭 진입은 feature 사이의 전환이므로 `:core:navigation`의 계약을 거친다([feature-navigation.md](../../architecture/feature-navigation.md)). `ActivityLauncher`는 살아 있는 Activity에서 바로 `startActivity`하는 형태라 Service에서 쓸 수 없으므로, Intent만 돌려주는 팩토리 둘을 둔다([딥링크 계약](./contracts/push-deeplink-contract.md) §2). DI 바인딩 위치는 [dependency-injection.md](../../conventions/dependency-injection.md)를 따른다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `PushMessageType` · `PushMessage` · `PushDestination` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | 알림 유형 7종, 해석된 알림 한 건(`type: PushMessageType?`·`title`·`body`·`imageUrl`·`targetId`), 도착지 넷(`PlaceDetail(pinId)`·`RoomDetail(roomId)`·`SaveErrorGuide`·`NotificationTab`)이다. 모르는 유형은 `type == null`로만 표현하고 `UNKNOWN` 멤버를 두지 않는다([data-model.md](./data-model.md) §1~§3) | FR-007, FR-009, FR-012, FR-013 |
| `ParsePushMessageUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ParsePushMessageUseCase.kt` | `invoke(data: Map<String, String>): PushMessage`. 장소 대상 세 유형은 `pinId`, 공동방 대상 두 유형은 `roomId`를 `targetId`로 흡수하고 `placeId`는 버린다([R-002](./research.md)). 필수 필드가 없으면 빈 문자열이다([payload 계약](./contracts/push-payload-contract.md) §1) | FR-007, FR-013 |
| `ResolvePushDestinationUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCase.kt` | `invoke(message): PushDestination`. 장소 대상은 `PlaceDetail`, 공동방 대상은 `RoomDetail`, 저장 오류는 `SaveErrorGuide`, 대표 알림은 `NotificationTab`이다. 장소나 공동방 대상인데 식별자가 없거나 비어 있으면 `NotificationTab`으로 낙하한다 | FR-009, FR-012, FR-013 |
| `PushRegistrationRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushRegistrationRepository.kt` | `suspend registerCurrentToken()`과 `suspend discardToken()`. 둘 다 `MinoDomainException`과 기기 저장소의 `IOException`을 밖으로 내보내지 않고, `CancellationException`은 전파한다. 꾹 서버에 폐기를 요청하는 멤버는 두지 않는다([data-model.md](./data-model.md) §4) | FR-002, FR-004, FR-015, FR-020, UX-002 |
| `RegisterPushTokenUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/RegisterPushTokenUseCase.kt` | 무인자 `invoke()`. 앱 시작, 토큰 갱신, 알림 권한 허용, 세션과 프로필의 변화가 모두 이 진입점을 쓴다. 갱신 콜백이 받은 토큰 값은 쓰지 않고 다시 조회한다([R-005](./research.md)). 고치지 않는다 | FR-002, FR-003, FR-005, FR-016 |
| `PushTokenProvider`(+`Impl`) · `FirebaseMessagingModule` · `PushProviderModule` | `core/data/src/main/java/team/mino/core/data/push/` | `suspend currentToken(): String`과 `suspend deleteToken()`. `FirebaseMessaging`의 `token`과 `deleteToken()`을 `awaitDomain()`으로 받는다. 토큰을 저장하지 않는다 | FR-002, FR-003, FR-020 |
| `Task.awaitDomain()` | `core/data/src/main/java/team/mino/core/data/push/extension/Task.kt` | Messaging SDK의 모든 호출이 지나는 매핑 지점이다. `FirebaseNetworkException`과 `IOException`(서비스 불가·전달자 서비스 없음)을 `MinoDomainException.Network`로 바꾸고, 그 밖의 예외는 원본 그대로 던진다([R-010](./research.md)) | FR-004 |
| `UserApiService.putPushToken` · `PushTokenRequest` · `UserRemoteDataSource.putPushToken`(+`Impl`) | `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt` · `network/dto/request/PushTokenRequest.kt` · `datasource/` | `putPushToken(token, platform, appVersion)`이 `PUT /api/v1/users/me/push-token`을 보낸다. `appVersion: String?`은 기본값이 `null`이라 없으면 본문에서 빠진다. 응답 본문은 쓰지 않고, 비2xx는 `convertDomainException`이 던진다. DataSource는 위임만 하고 DI는 기존 `UserDataSourceModule`이 맡는다([토큰 API 계약](./contracts/push-token-api.md)) | FR-002, FR-003, FR-017 |
| `PushTokenStateLocalDataSource`(+`Impl`) | `core/data/src/main/java/team/mino/core/data/datasource/` | `suspend get(): PushTokenState`와 `suspend set(state)`. 값이 없으면 `IN_USE`다. `PushTokenState`는 `IN_USE`·`DISCARD_PENDING`·`CLEAN`인 `internal enum`이다([data-model.md](./data-model.md) §5) | FR-020 |
| `PushRegistrationRepositoryImpl` · `PushRegistrationRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | `@Singleton`. 등록은 세션(`SessionTokenProvider`)과 프로필(`ProfileLocalDataSource`, 비었으면 `UserRemoteDataSource.isRegistered()`)을 먼저 확인하고, 버릴 토큰이 있으면 버린 뒤 앱 버전과 함께 보낸다. 앱 버전은 `PackageManager`에서 읽는다([R-024](./research.md)). 등록과 폐기는 `Mutex`로 겹치지 않는다. 실패는 `runCatchingDomain`·`onDomainFailure`로 삼키고 재시도 큐를 두지 않는다. 기기 저장소를 읽거나 쓰지 못한 `IOException`도 여기서 삼킨다([R-025](./research.md)). 순서는 [토큰 API 계약](./contracts/push-token-api.md) §2 | FR-001, FR-002, FR-004, FR-015, FR-017, FR-018, FR-020, UX-002 |
| `PushSessionObserver` | `core/notification/src/main/java/team/mino/core/notification/PushSessionObserver.kt` | `@Singleton`, 공개 멤버는 `start()` 하나다. `SessionRepository.observeState()`와 `ProfileRepository.observeProfile()`을 구독한다. `None`이면 `PostedNotifications.cancelAll()`을 먼저 부르고 이어서 `discardToken()`을 부른다. 세션 id와 프로필 유무의 짝이 바뀌어 둘 다 있게 되면 `RegisterPushTokenUseCase`를 부르고, 등록의 첫 값은 건너뛴다. 등록과 폐기가 구독을 막지 않게 별개 작업으로 띄운다. 저장소를 읽지 못하면(`IOException`) `SessionGuard`처럼 다시 구독한다([R-017](./research.md)) | FR-016, FR-018, FR-019, FR-020 |
| `PostedNotifications` · `PostedNotificationsModule` | `core/notification/src/main/java/team/mino/core/notification/` | `internal fun interface`. `cancelAll()`이 `NotificationManagerCompat.cancelAll()`을 부른다. 감시자를 Android 없이 테스트하려고 나눈다 | FR-019 |
| `MinoApplication`(확장) | `app/src/main/java/team/mino/MinoApplication.kt` | `onCreate`에서 `PushSessionObserver.start()`를 부른다. 알림을 받아 프로세스만 깨어난 때에도 돈다 | FR-019, FR-020 |
| `SplashViewModel`(기존) | `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` | 세션을 확인한 직후 `registerPushTokenOnce()`를 부른다. 기다리지 않아 스플래시 대기 시간에 더해지지 않는다. 알림 권한을 확인하지 않는다. 등록할 수 있는지는 Repository가 가르므로 고치지 않는다 | FR-004, FR-005, FR-016, UX-002 |
| `MinoFirebaseMessagingService` | `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt` | `onNewToken`은 `RegisterPushTokenUseCase`를 `runBlocking`으로 부른다. `onMessageReceived`는 `RemoteMessage.data`만 파싱하고, `type == null`이면 아무것도 띄우지 않는다. 세션이 `None`이면 띄우지 않고, 띄운 직후에도 `None`이 되었는지 확인해 그 알림을 지운다([R-020](./research.md)). 업데이트했지만 앱을 아직 열지 않아 예전 세션을 이어받지 않은 상태(`LegacyPending`)에서는 띄운다. 도착지를 두 extra로 인코딩한 `MainDeepLinkIntentFactory`의 Intent를 `PendingIntent`(`FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`, `requestCode` = `targetId`(없으면 유형)의 해시)로 감싼다. 알림 ID는 FCM 메시지 ID의 해시라 건마다 다르다. 앱이 화면에 있는지 보지 않고 똑같이 띄운다. 권한이 없어 `SecurityException`이 나면 삼킨다 | FR-003, FR-006, FR-011, FR-013, FR-014, FR-020, UX-001, UX-003 |
| `PushNotificationBuilder` | `core/notification/src/main/java/team/mino/core/notification/PushNotificationBuilder.kt` | `suspend build(message, contentIntent): Notification`. 서버 문구를 그대로 제목·본문에 싣고 `setAutoCancel(true)`를 건다. 작은 아이콘은 `applicationInfo.icon`([R-011](./research.md))이다. `imageUrl`이 있으면 5초 안에 받은 그림으로 `BigPictureStyle`을 붙이고, 실패하면 이미지 없이 만든다 | FR-006, FR-007, UX-004 |
| `PushNotificationChannel` | `core/notification/src/main/java/team/mino/core/notification/PushNotificationChannel.kt` | 채널 하나(ID `push`, 이름 `push_notification_channel_name`)를 알림을 띄우기 직전에 멱등 생성한다([R-003](./research.md)). 유형별 채널을 만들지 않는다 | FR-008, UX-006 |
| `:core:notification` 매니페스트 | `core/notification/src/main/AndroidManifest.xml` | 서비스를 `exported="false"`로 등록한다. `POST_NOTIFICATIONS`는 선언하지 않고 SDK의 매니페스트 병합에 맡긴다([R-012](./research.md)) | FR-006, FR-014 |
| `EXTRA_PUSH_DESTINATION_TYPE`·`_ID` · `PUSH_DESTINATION_TYPE_PLACE`/`_ROOM`/`_SAVE_ERROR_GUIDE`/`_NOTIFICATION_TAB` | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt` | 도착지를 문자열 유형과 ID 두 extra로 싣는다. `SaveErrorGuide`와 `NotificationTab`은 ID를 싣지 않는다([딥링크 계약](./contracts/push-deeplink-contract.md) §1) | FR-009, FR-013 |
| `MainDeepLinkIntentFactory` · `MainDeepLinkIntentFactoryImpl` · `MainDeepLinkModule` | `core/navigation/src/main/java/team/mino/core/navigation/deeplink/` · `feature/main/src/main/java/team/mino/feature/main/di/` | `create(context): Intent`. `MainActivity`를 겨냥하고 `FLAG_ACTIVITY_NEW_TASK`만 건다([R-014](./research.md)). Service가 쓰므로 `SingletonComponent`에 바인딩한다 | FR-009, FR-010 |
| `SplashDeepLinkIntentFactory` · `SplashDeepLinkIntentFactoryImpl` · `SplashDeepLinkModule` | `core/navigation/src/main/java/team/mino/core/navigation/deeplink/` · `feature/splash/src/main/java/team/mino/feature/splash/di/` | `create(context): Intent`. `SplashActivity`를 겨냥하고 `FLAG_ACTIVITY_CLEAR_TOP`만 건다. 진행 중인 스플래시가 있으면 그 위의 우회용 Main을 정리한다([R-016](./research.md)). `SingletonComponent`에 바인딩한다 | FR-010 |
| `MainEntryGate`(확장) | `core/navigation/src/main/java/team/mino/core/navigation/entry/MainEntryGate.kt` | `@Singleton`. `isPassed`·`markPassed()`에 `reset()`을 더한다. "스플래시가 지금 세션의 Main 진입을 확정했다"는 사실 하나이고, 스플래시만 켜고 끈다. 온보딩·프로필 판정을 담지 않는다([R-013](./research.md)·[R-021](./research.md), [딥링크 계약](./contracts/push-deeplink-contract.md) §3) | FR-010 |
| `RoomDetailRequestHolder` | `core/navigation/src/main/java/team/mino/core/navigation/entry/RoomDetailRequestHolder.kt` | `@ActivityRetainedScoped`. `pending: StateFlow<String?>`·`request(roomId)`·`consume()`. `PlaceDetailRequestHolder`와 달리 진입 출처를 싣지 않는다([R-008](./research.md)) | FR-009 |
| `PlaceDetailRequestHolder`(기존, 소비만) | `core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt` | 푸시 진입은 `request(pinId, PlaceDetailEntryOrigin.NOTIFICATION)`으로 남긴다. 표면은 바꾸지 않는다 | FR-009, FR-013 |
| `MainActivity`(확장) · 매니페스트 | `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` · `feature/main/src/main/AndroidManifest.xml` | `singleTask`다. `onCreate`는 `super.onCreate` 직후·`setContent` 전에 `bypassToSplashIfSessionNotReady()`로 "푸시 유형 extra가 있고 게이트가 미통과"면 두 extra만 실어 스플래시로 넘기고 `finish()`한다. 그 밖에는 `resolvePendingPushDestination()`이 extra를 읽고 지운 뒤 홀더에 요청을 남기고 갈 탭(`SAVED` 또는 `NOTIFICATION`)을 돌려준다. 콜드에서는 그 값이 `startTab`, 웜(`onNewIntent`, `setIntent` 후)에서는 `pendingTab`이 된다. 유형만 있고 ID가 없거나 모르는 유형이면 `NOTIFICATION`이다. 저장 오류 안내면 `NOTIFICATION`을 돌려주면서 `pendingSaveErrorGuide`를 세운다([딥링크 계약](./contracts/push-deeplink-contract.md) §4) | FR-009, FR-010, FR-011, FR-012, FR-013, UX-001, UX-005 |
| `MainShell` · `MainNavHost`(확장) | `feature/main/src/main/java/team/mino/feature/main/` | `MainShell(startTab: MainTab = HOME, pendingTab: MainTab? = null, onPendingTabConsumed: () -> Unit, pendingSaveErrorGuide: Boolean = false, onPendingSaveErrorGuideConsumed: () -> Unit)`. `MainNavHost`의 시작 목적지는 초대 딥링크가 없으면 `startTab`이다([R-009](./research.md)). `MainShell`은 `LaunchedEffect(pendingTab)`에서 탭을 옮기고, 안내 화면을 열 차례면 `navigateToSaveErrorGuide()`를 부른 뒤 소비를 알린다([R-015](./research.md)·[R-022](./research.md), 같은 계약 §5). `roomGraph`의 `onNavigateToNotifications`를 받아 알림 탭으로 옮긴다 | FR-009, FR-012, FR-022, UX-005 |
| `NavHostController.navigateToSaveErrorGuide()` | `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt` | 지금의 비공개 `openSaveErrorGuide()`를 셸이 부를 수 있게 연다. 이미 안내 화면이면 아무것도 하지 않는다. 화면의 내용은 고치지 않는다 | FR-009 |
| `SplashActivity`(확장) · 매니페스트 | `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` · `feature/splash/src/main/AndroidManifest.xml` | `singleTop`이다. 받은 푸시 extra(유형·ID)를 해석하지 않고 필드로 보관하고, 진행 중에 우회 Intent가 오면 `onNewIntent`에서 `setIntent` 후 보관 값을 바꾼다. `SplashEntry.Main`으로 전환할 때 `MainEntryGate.markPassed()` 후 보관한 extra를 `MainLauncher`의 Intent에 싣는다. 로그인 화면이나 온보딩을 열 때는 보관한 extra를 버리고 `reset()`을 부르며, 로그인 화면을 연 적이 있으면 다시 만들어질 때 시작 Intent의 extra를 읽지 않는다. 푸시로 열렸다가 온보딩으로 가면 태스크를 비운다([R-021](./research.md), 같은 계약 §3) | FR-010 |
| `RoomListViewModel`(확장) · `RoomListSideEffect` · `RoomListRoute` · `roomGraph` | `feature/room/src/main/java/team/mino/feature/room/` | 두 홀더를 구독해 방 상세와 장소 상세를 연다(기존). 비회원의 장소 요청이 `Http(403)`이면 방 요청과 같이 로그인 화면을 열고, 로그인하면 같은 핀을 다시 연다. 알림에서 온 요청을 로그인하지 않고 닫으면 `NavigateToNotifications`를 낸다. 기다리는 대상과 출처를 `SavedStateHandle`에 남긴다([R-023](./research.md), 같은 계약 §6). 방 상세의 내용과 나가기 규칙은 바꾸지 않는다 | FR-009, FR-022, UX-005 |
| 모듈 등록 | `settings.gradle.kts` · `app/build.gradle.kts` | `include(":core:notification")`와 `:app`의 `implementation(project(":core:notification"))`로 서비스와 매니페스트를 앱에 넣는다 | FR-006 |

업데이트 안내(FR-021)는 서버가 보내고 배포된 구버전이 받는다. 새 버전에 더할 코드는 없고, 보내는 모양은 [payload 계약](./contracts/push-payload-contract.md) §5가 정한다. 새 버전이 할 일은 앱 버전을 알리는 것(FR-017)뿐이다.

이 설계는 다른 feature의 규칙을 다시 정하지 않는다.

- 장소 상세와 방 상세는 저장 탭(`:feature:room`) 안의 화면이고, 알림 탭 목록은 `MainTab.NOTIFICATION`(`:feature:notifications`)이다. 도착한 뒤의 내용과 뒤로 나가는 규칙(UX-005)은 각 화면의 spec이 정한다.
- 대상이 사라졌을 때의 확인창(EC-010)은 `notifications` spec FR-023이 정하고 그 feature의 설계가 만든다. 알림 행과 푸시가 같은 홀더를 지나므로, 확인을 홀더를 소비하는 `RoomListViewModel`에 두면 두 곳이 같아진다. 알림 목록에만 두면 푸시에는 적용되지 않는다.
- 로그인 화면의 모양, 기록 이전, 로그인하는 사이 방이 없어졌을 때의 안내(EC-015)는 `login` spec이 정한다.
- `RegisterPushTokenUseCase`는 다른 feature도 부를 수 있는 진입점이다. 마이페이지(`MyPageViewModel`)가 알림 권한을 허용한 직후 부른다(FR-016). 이 호출은 이미 있다.

### 주요 흐름

**US1. 이 설치가 알림을 받을 수 있게 만들기**

1. 앱을 켜면 스플래시가 세션을 확인한 직후 등록을 별개 작업으로 띄우고 진입 판정을 계속한다. 세션이 없으면 여기에 닿지 않는다.
2. 온보딩에서 프로필을 처음 저장하면 프로필 캐시가 채워진다. `PushSessionObserver`가 "세션과 프로필이 모두 있음"으로 바뀐 것을 보고 등록한다. 방 참여는 기다리지 않는다(EC-017).
3. 어느 계기든 `RegisterPushTokenUseCase` → `PushRegistrationRepositoryImpl.registerCurrentToken()`을 지난다. 세션이나 프로필이 없으면 요청 없이 끝난다(EC-003·TS-020). 버릴 토큰이 있으면 먼저 버린다.
4. `PushTokenProvider.currentToken()`으로 토큰을 받아 앱 버전, 플랫폼과 함께 `PUT /api/v1/users/me/push-token`으로 보낸다.
5. 어느 단계든 실패하면 매핑 지점이 `MinoDomainException`으로 바꾸고 Repository가 삼킨다. 다음 계기가 재시도다(EC-001·EC-002·EC-004).
6. 전달자가 토큰을 새로 발급하면 `onNewToken`이 받은 값을 버리고 같은 진입점으로 3~5단계를 지난다.
7. 꾹 서버에 토큰 폐기를 요청하는 경로는 없다(FR-015).

**US2. 앱 밖에서 알림을 받아 열기**

1. 서버가 data-only 메시지를 보내면 `MinoFirebaseMessagingService.onMessageReceived`가 앱 상태와 무관하게 불린다. `ParsePushMessageUseCase`가 `PushMessage`를 만들고, `type == null`이면 여기서 끝난다(EC-008). 세션이 없어도 끝난다(FR-020).
2. `ResolvePushDestinationUseCase`가 도착지를 정하고, 서비스가 그 값을 두 extra로 인코딩해 `MainDeepLinkIntentFactory`의 Intent에 싣고 `PendingIntent`로 감싼다.
3. `PushNotificationBuilder`가 서버 문구 그대로 알림을 만들고, `PushNotificationChannel.ensureCreated()` 뒤에 메시지마다 다른 ID로 `notify()`한다. 그사이 세션이 끝났으면 방금 띄운 것을 지운다. 권한이 없으면 `SecurityException`을 삼키고 끝난다(FR-014·EC-006). 사용자가 알림을 밀어서 지우면 `PendingIntent`가 실행되지 않으므로 아무 일도 없다(EC-007).
4. 사용자가 알림을 누르면 `setAutoCancel(true)`로 그 알림이 사라지고(UX-004) `MainActivity`가 Intent를 받는다.
   - **앱이 살아 있고 Main이 있다**: `singleTask` 인스턴스의 `onNewIntent`가 `setIntent` 후 `resolvePendingPushDestination()`을 부른다. 홀더에 요청을 남기고 `pendingTab`을 세우면, `MainShell`의 `LaunchedEffect`가 그 탭으로 옮긴 뒤 비운다. 스플래시는 뜨지 않고, Main 위에 떠 있던 폼 같은 Activity는 정리된다([R-014](./research.md)).
   - **프로세스는 있고 Main이 없다**: `onCreate`에서 게이트가 이미 통과 상태라 우회하지 않는다. 소비 함수가 돌려준 탭이 `startTab`이 된다.
   - **프로세스가 없다**: `onCreate`가 `setContent` 전에 게이트 미통과를 보고 두 extra를 `SplashDeepLinkIntentFactory`의 Intent에 실어 스플래시를 연 뒤 `finish()`한다. 스플래시는 평소대로 세션 확인·진입 판정·최소 노출을 지나고, `markPassed()` 후 extra를 실어 `MainLauncher`로 Main을 연다. 새 Main은 우회하지 않고 콜드 소비로 `startTab`을 정한다(FR-010).
   - **스플래시가 이미 진행 중이다**: 우회 Intent의 `CLEAR_TOP`이 우회용 Main을 정리하고, `singleTop` 스플래시가 `onNewIntent`로 새 extra를 받는다. 진입 판정과 스플래시는 한 번이다([R-016](./research.md)).
   - **세션이 없거나 온보딩이 남았다**: 스플래시가 extra를 버리고 게이트를 닫은 뒤 로그인 화면이나 멈춘 온보딩 단계를 연다. 로그인한 뒤에도 그 도착지로 가지 않는다(EC-018·TS-022). 앱이 살아 있어도 게이트가 닫혀 있으므로 같다.
5. 저장 탭이 들어오면 `PlaceDetailRequestHolder`(장소 상세, `pinId`) 또는 `RoomDetailRequestHolder`(방 상세, `roomId`) 요청을 소비해 도착지를 연다. 저장 오류는 알림 탭으로 옮긴 뒤 안내 화면을 그 위에 연다. 뒤로 가면 목록이 보인다. 장소나 공동방 대상인데 식별자가 없는 알림은 알림 탭 목록에서 멈춘다(EC-009). 여러 방에 저장된 장소는 알림이 실은 핀의 방으로 열린다(EC-012).
6. 비회원이 누른 것이 예전 공동방이나 그 방의 장소면 저장 탭이 방을 열지 않고 로그인 화면을 연다. 로그인하면 같은 대상을 다시 열고, X나 시스템 뒤로가기로 닫으면 알림 탭 목록으로 옮긴다(FR-022).

**US3. 앱을 보고 있는 동안 알림이 도착한다**

1. 앱이 화면에 있어도 `onMessageReceived`는 US2의 1~3단계와 똑같이 시스템 알림을 띄운다. 서비스는 Activity나 홀더에 아무것도 쓰지 않으므로, 보고 있던 화면과 입력은 그대로다(UX-001·SC-008). 보고 있는 알림 탭 목록도 이 feature가 갱신하지 않는다(EC-013).
2. 띄운 알림은 앱을 백그라운드로 보내도 다시 띄우지 않는다. 표시는 메시지 수신 한 번에 한 번이다(EC-014).
3. 사용자가 그 알림을 누르면 US2 4단계의 웜 경로를 지난다.

**US4. 위치 기반 대표 알림을 받아 알림 탭으로 들어오기**

1. `NEARBY_PLACE_SUMMARY` 메시지는 US2의 1~3단계로 한 건의 시스템 알림이 된다. 앱은 받은 메시지를 묶거나 쪼개지 않는다(EC-016).
2. `ResolvePushDestinationUseCase`가 식별자와 무관하게 `NotificationTab`을 돌려준다. 서비스는 유형 extra만 싣고 ID는 싣지 않는다.
3. 알림을 누르면 US2 4단계를 지나 `MainActivity`의 소비 함수가 `MainTab.NOTIFICATION`을 돌려주고, 시작 탭 또는 대기 탭으로 알림 탭 목록이 열린다. 목록에 대표 알림 행이 없는 것은 알림함의 규칙이다(EC-015).

**US5. 계정이 바뀌거나 끝난 기기에 이전 계정의 알림을 남기지 않기**

1. **비회원의 로그인**: 세션이 `None`을 지나지 않고 새 `Active`로 바뀐다. 떠 있던 알림과 토큰은 그대로 둔다. 로그인을 마친 곳이 프로필을 다시 받으면(세션 계약 S-8) 감시자가 같은 토큰을 새 계정으로 등록하고, 서버가 옮긴다. 등록에 실패하면 다음 앱 시작이 재시도다(EC-022).
2. **로그아웃, 탈퇴, 갱신의 최종 실패**: 서버가 요청을 받아들인 뒤에만 세션이 `None`이 된다. 감시자가 떠 있는 알림을 모두 지우고 토큰을 버린다. 로그아웃에 실패하면 세션이 그대로라 아무것도 바뀌지 않는다(TS-033).
3. **세션이 없는 동안 온 알림**: 서비스가 띄우지 않는다(EC-020).
4. **다른 사용자로 다시 시작**: 토큰을 이미 버렸거나 등록 직전에 버리므로 새 토큰으로 등록한다. 이전 토큰으로 온 알림은 닿지 않는다(EC-021).
5. **정리하기 전에 앱이 죽었거나 다른 기기에서 탈퇴한 경우**: 다음에 프로세스가 뜨면 감시자의 첫 값이 `None`이거나, 앱이 세션의 끝을 안 순간 `None`이 되어 같은 정리를 한다(EC-024).
6. **세션이 끝나는 순간 등록이 진행 중**: 요청은 끝난 세션의 신원으로 나가므로 서버가 거절하거나 로그아웃이 함께 해제한다. 실패는 삼키고, 폐기는 `Mutex`를 기다렸다가 이어진다(EC-023).

**US6. 업데이트하지 않은 기존 사용자에게 업데이트 안내하기**

1. 서버가 대표 알림의 유형으로 안내를 보내면 구버전이 자기 코드로 표시하고, 누르면 알림 탭을 연다.
2. 업데이트한 앱을 처음 켜면 스플래시가 예전 세션을 이어받은 뒤 US1의 1단계로 앱 버전을 알린다. 등록에 실패했으면 다음 계기에 알린다(EC-027).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-30T07:05:34.935Z(목록) · 2026-12-30T07:05:36.013Z~07:09:28.486Z(펼침) | 꾹(GGUK) API 1.0.0 | `PUT /api/v1/users/me/push-token` J4_updatePushToken · `GET /api/v1/pins/{pinId}` D$_getPinDetail · 전제로만 보는 것: `POST /api/v1/auth/logout` OG_logout, `DELETE /api/v1/users/me` EG_withdraw |

서버 엔드포인트의 계약은 [push-token-api.md](./contracts/push-token-api.md)에 있다. FCM data 페이로드는 서버 OpenAPI에 실리지 않아, 사용자가 제공한 서버 설계 캡처를 근거로 [push-payload-contract.md](./contracts/push-payload-contract.md)가 다룬다. 알림을 눌렀을 때의 extra, 팩토리, 게이트, 소비 순서는 [push-deeplink-contract.md](./contracts/push-deeplink-contract.md)가 다룬다.

**대응하는 API가 없거나 spec과 어긋나는 것**

- FR-021: 업데이트 안내를 보내는 기능과 대상 선정이 서버에 없다(spec 4장, 2026-12-29 확인).
- FR-007: 대표 알림을 뺀 6종의 제목과 본문 순서가 서버와 spec에서 반대다. 서버가 고친다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- **Q**: 업데이트했지만 한 번도 열지 않아 예전 세션을 이어받지 않은 앱에 온 알림을 띄우는가? → **A**: 띄운다(2026-12-30). 같은 질문이 위키에도 올라가 있다([#359](https://github.com/team-gguk/gguk-android/pull/359) 리뷰). 위키의 답이 다르면 `MinoFirebaseMessagingService`의 조건 하나를 바꾼다.
