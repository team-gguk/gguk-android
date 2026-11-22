---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 푸시 알림 (Push Notification)

## 요약

앱은 익명 세션을 확보한 직후 이 설치의 FCM 등록 토큰을 조회해 서버에 등록하고(FR-001·FR-002·FR-005), 전달자가 토큰을 갈아 끼우면 다시 등록한다(FR-003). 등록의 성공도 실패도 화면에 드러나지 않는다(FR-004·UX-002). 서버가 보낸 data-only 메시지는 앱 상태와 무관하게 단일 채널의 시스템 알림으로 표시한다(FR-006~FR-008·FR-011, [R-001](./research.md)). 알림을 누르면 payload의 유형과 대상 식별자 하나로 장소 상세·방 상세·알림 탭 목록 중 한 곳으로 이동한다(FR-009·FR-012·FR-013).

FCM 수신과 알림 표시는 전용 모듈 `:core:notification`이 맡고, 토큰 조회·등록은 `:core:data`가 맡는다([R-004](./research.md)·[R-005](./research.md), [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)). 서버 등록은 OpenAPI `user` 태그의 기존 소유자 `UserApiService`·`UserRemoteDataSource`에 함수를 더해 보낸다([ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)). 알림의 `PendingIntent`는 언제나 `singleTask`인 `MainActivity`를 겨냥한다. 앱이 살아 있으면 `onNewIntent`로 스플래시 없이 이동하고, 프로세스가 죽어 있으면 `MainActivity`가 `setContent` 전에 `SplashActivity`로 우회해 시작 경로를 그대로 지난다(FR-010, [R-013](./research.md)~[R-016](./research.md)). 도착지 진입은 저장 탭의 `PlaceDetailRequestHolder`와 이 feature가 만든 `RoomDetailRequestHolder`를 지난다([R-002](./research.md)·[R-008](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`의 `jdk`)
- **주요 의존성**: Firebase BOM 34.14.0의 `firebase-messaging`(`:core:notification`·`:core:data`), `kotlinx-coroutines-play-services` 1.10.2(`Task.await`), Hilt 2.59.2, Ktor 3.3.0, Jetpack Compose(BOM 2026.04.01, `MainShell`·`MainNavHost`), Navigation Compose. `:core:notification`은 `mino.android.library` + `mino.android.hilt` 컨벤션 플러그인으로 구성하고 `:core:domain`·`:core:navigation`만 의존한다. `google-services` 처리는 `:app`의 `mino.android.firebase`가 한다
- **저장소**: 영속 저장이 없다. 등록 토큰은 저장하지 않고 앱 시작마다 다시 조회한다(spec §4). `PlaceDetailRequestHolder`·`RoomDetailRequestHolder`는 `ActivityRetainedScoped` 메모리 상태이고, `MainEntryGate`는 프로세스 스코프(`@Singleton`) 메모리 값이다
- **테스트**: `:core:domain`의 `ParsePushMessageUseCaseTest`·`ResolvePushDestinationUseCaseTest`(JUnit 4.13.2, 순수 함수)가 payload 해석과 도착지 판정을 덮는다. 토큰 등록 호출은 `SplashViewModelTest`(fake `PushRegistrationRepository`)가, 방 상세 요청 소비는 `RoomListViewModelTest`가 덮는다. 알림 표시·`PendingIntent`·탭 진입은 [quickstart.md](./quickstart.md) §2의 수동 검증으로 남긴다(같은 문서 §3). 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:core:domain`은 `test`, `:core:data`는 `testQaDebugUnitTest`, 그 밖은 `testDebugUnitTest`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36. targetSdk가 33 이상이라 런타임 알림 권한이 없으면 알림이 표시되지 않는다(FR-014가 정한 정상 동작)
- **성능 목표와 제약**: SC-003(앱이 대기·지연을 더하지 않는다)은 `onMessageReceived` 안에서 바로 알림을 만들어 띄우는 것으로 만족한다. 다만 payload에 `imageUrl`이 있으면 확장 이미지를 받는 데 최대 5초를 쓰고, 넘기면 이미지 없이 띄운다([payload 계약](./contracts/push-payload-contract.md) §3). SC-006(실패가 기능을 막지 않는다)은 등록을 진입 판정과 별개 작업으로 띄우고 실패를 Repository가 삼키는 것으로 만족한다. SC-004(종료 상태에서도 추가 조작 없이 도착)는 콜드 우회 뒤 스플래시가 extra를 Main에 다시 싣는 것으로 만족한다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 값마다 정의하는 곳이 하나다. payload `type` 문자열과 `PushMessageType`의 대응, 유형별 식별자 필드(`pinId`/`roomId`)는 `ParsePushMessageUseCase` 하나가 알고, 도착지 판정은 `ResolvePushDestinationUseCase` 하나가 한다. extra 값을 해석하는 곳은 `MainActivity`의 소비 함수 하나다([딥링크 계약](./contracts/push-deeplink-contract.md) §1). `:core:notification`의 모듈 규칙은 [core/notification/README.md](../../../core/notification/README.md)와 [modularization.md](../../architecture/modularization.md)가, FCM Messaging SDK의 예외 매핑 표는 [error_handling.md](../../conventions/error_handling.md) §3이 소유한다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:core:notification`은 `:core:domain`·`:core:navigation`만 의존하고 `:core:data`와 feature를 모른다. 두 Intent 팩토리는 인터페이스를 `:core:navigation`에 두고 구현과 바인딩을 대상 feature(`:feature:main`·`:feature:splash`)의 `di/`에 둔다. 그래서 `:feature:main`이 `:feature:splash`를 의존하지 않고도 스플래시로 우회한다. `:core:domain`의 푸시 모델·UseCase는 Android를 모른다. 런처 아이콘은 `:app`의 `R`을 보지 않고 `applicationInfo.icon`으로 런타임에 얻는다([R-011](./research.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-016에 있고, 뒤집힌 결정(R-006·R-007·R-009)은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘는 결정인 `:core:notification` 신설은 [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)가, 등록 엔드포인트의 소유자는 [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)이 기록한다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. 권한 요청([SCR-008]), 알림함 화면([SCR-007]), 도착지 화면의 내용과 나가기 규칙, 발송 판정처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않았다. 도착지 화면과 알림 탭은 다른 feature가 만든 표면을 전제로만 쓴다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 토큰 조회 실패는 Messaging SDK 전용 매핑 지점(`push/extension/Task.kt`의 `awaitDomain`)에서, 서버 등록 실패는 `HttpClient`의 `convertDomainException`에서 `MinoDomainException`이 된다([R-010](./research.md)). `PushRegistrationRepositoryImpl`은 `runCatchingDomain`·`onDomainFailure`로 그 실패만 소비하고 `CancellationException`과 버그는 통과시킨다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
core/notification/                                   # FCM 수신·알림 표시 전용 모듈(R-004)
├── README.md
├── build.gradle.kts                                 # mino.android.library + mino.android.hilt
└── src/main/
    ├── AndroidManifest.xml                          # <service> MinoFirebaseMessagingService (MESSAGING_EVENT)
    ├── java/team/mino/core/notification/
    │   ├── MinoFirebaseMessagingService.kt
    │   ├── PushNotificationChannel.kt               # 채널 ID "push", 지연 생성(R-003)
    │   └── PushNotificationBuilder.kt
    └── res/values/strings.xml                       # push_notification_channel_name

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
└── repository/
    ├── PushRegistrationRepositoryImpl.kt
    └── di/PushRegistrationRepositoryModule.kt

core/navigation/src/main/java/team/mino/core/navigation/
├── activity/launcher/ExtraTag.kt                    # EXTRA_PUSH_DESTINATION_TYPE·_ID, PUSH_DESTINATION_TYPE_*
├── deeplink/MainDeepLinkIntentFactory.kt
├── deeplink/SplashDeepLinkIntentFactory.kt
├── entry/MainEntryGate.kt
└── entry/RoomDetailRequestHolder.kt                 # PlaceDetailRequestHolder는 기존(place-detail 소유)

feature/main/src/main/
├── AndroidManifest.xml                              # MainActivity launchMode="singleTask"(R-014)
└── java/team/mino/feature/main/
    ├── MainActivity.kt                              # 콜드 우회·extra 소비·onNewIntent
    ├── MainShell.kt · MainNavHost.kt                # startTab·pendingTab
    └── di/MainDeepLinkIntentFactoryImpl.kt · MainDeepLinkModule.kt

feature/splash/src/main/
├── AndroidManifest.xml                              # SplashActivity launchMode="singleTop"(R-016)
└── java/team/mino/feature/splash/
    ├── SplashActivity.kt                            # extra 보관·onNewIntent 갱신·MainEntryGate.markPassed
    ├── main/vm/SplashViewModel.kt                   # 세션 확보 직후 registerPushTokenOnce
    └── di/SplashDeepLinkIntentFactoryImpl.kt · SplashDeepLinkModule.kt

feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt   # RoomDetailRequestHolder 소비

settings.gradle.kts · app/build.gradle.kts           # :core:notification 등록
```

**구조 결정**: FCM SDK는 두 방향으로 쓰인다. 수신 방향(`Service` 컴포넌트, 알림 채널, `PendingIntent` 조립)은 시스템 UI 통합이라 `:core:data`의 책임(Repository·DataSource·DTO) 밖이다. 그래서 `:core:map`·`:core:analytics`처럼 SDK 하나를 감싸는 전용 모듈 `:core:notification`에 둔다([R-004](./research.md), [ADR 2026-09-04](../../adr/2026-09-04-core-notification-module.md)). 등록 방향(토큰 조회 → 서버 등록)은 데이터 계층의 일이라 `:core:data`에 남긴다. 토큰 조회는 Firebase 인증 제공자와 같은 Provider 형태로 감싼다. 서버 등록 엔드포인트가 OpenAPI `user` 태그이므로 `PushApiService`를 따로 두지 않고 `UserApiService`·`UserRemoteDataSource`를 넓힌다([R-005](./research.md), [core/data/README.md](../../../core/data/README.md)). 알림 탭 진입은 feature 사이의 전환이므로 `:core:navigation`의 계약을 거친다([feature-navigation.md](../../architecture/feature-navigation.md)). `ActivityLauncher`는 살아 있는 Activity에서 바로 `startActivity`하는 형태라 Service에서 쓸 수 없으므로, Intent만 돌려주는 팩토리 둘을 둔다([딥링크 계약](./contracts/push-deeplink-contract.md) §2). DI 바인딩 위치는 [dependency-injection.md](../../conventions/dependency-injection.md)를 따른다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `PushMessageType` · `PushMessage` · `PushDestination` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | 알림 유형 7종, 해석된 알림 한 건(`type: PushMessageType?`·`title`·`body`·`imageUrl`·`targetId`), 도착지 셋(`PlaceDetail(pinId)`·`RoomDetail(roomId)`·`NotificationTab`)이다. 모르는 유형은 `type == null`로만 표현하고 `UNKNOWN` 멤버를 두지 않는다([data-model.md](./data-model.md) §1~§3) | FR-007, FR-009, FR-012, FR-013 |
| `ParsePushMessageUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ParsePushMessageUseCase.kt` | `invoke(data: Map<String, String>): PushMessage`. 장소 대상 세 유형은 `pinId`, 공동방 대상 두 유형은 `roomId`를 `targetId`로 흡수하고 `placeId`는 버린다([R-002](./research.md)). 필수 필드가 없으면 빈 문자열이다([payload 계약](./contracts/push-payload-contract.md) §1) | FR-007, FR-013 |
| `ResolvePushDestinationUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCase.kt` | `invoke(message): PushDestination`. 장소 대상은 `PlaceDetail`, 공동방 대상은 `RoomDetail`, 저장 오류와 대표 알림은 `NotificationTab`이다. 식별자가 없거나 비어 있으면 `NotificationTab`으로 낙하한다 | FR-009, FR-012, FR-013 |
| `PushRegistrationRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushRegistrationRepository.kt` | 표면은 `suspend registerCurrentToken()` 하나다. `MinoDomainException`을 밖으로 내보내지 않고 `CancellationException`만 전파한다. 토큰 폐기 멤버는 두지 않는다([data-model.md](./data-model.md) §4) | FR-002, FR-004, FR-015, UX-002 |
| `RegisterPushTokenUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/RegisterPushTokenUseCase.kt` | 무인자 `invoke()`. 앱 시작과 토큰 갱신 콜백이 같은 진입점을 쓰고, 갱신 콜백이 받은 토큰 값은 쓰지 않고 다시 조회한다([R-005](./research.md)) | FR-001, FR-002, FR-003, FR-005 |
| `PushTokenProvider`(+`Impl`) · `FirebaseMessagingModule` · `PushProviderModule` | `core/data/src/main/java/team/mino/core/data/push/` | `suspend currentToken(): String`. `FirebaseMessaging.token`을 `awaitDomain()`으로 받는다. 토큰을 저장하지 않는다 | FR-001, FR-003 |
| `Task.awaitDomain()` | `core/data/src/main/java/team/mino/core/data/push/extension/Task.kt` | Messaging SDK의 모든 호출이 지나는 매핑 지점이다. `FirebaseNetworkException`과 `IOException`(서비스 불가·전달자 서비스 없음)을 `MinoDomainException.Network`로 바꾸고, 그 밖의 예외는 원본 그대로 던진다([R-010](./research.md)) | FR-004 |
| `UserApiService.putPushToken` · `PushTokenRequest` · `UserRemoteDataSource.putPushToken`(+`Impl`) | `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt` · `network/dto/request/PushTokenRequest.kt` · `datasource/` | `PUT /api/v1/users/me/push-token`으로 토큰을 보낸다. 응답 본문은 쓰지 않고, 비2xx는 `convertDomainException`이 던진다. DataSource는 위임만 하고 DI는 기존 `UserDataSourceModule`이 맡는다([토큰 API 계약](./contracts/push-token-api.md)) | FR-002, FR-003 |
| `PushRegistrationRepositoryImpl` · `PushRegistrationRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | 토큰 조회와 서버 등록을 `runCatchingDomain`으로 묶고 실패를 `onDomainFailure`에서 삼킨다. 토큰 조회 실패와 등록 실패를 가르지 않고, 재시도 큐와 로컬 저장을 두지 않는다 | FR-002, FR-004, FR-015, UX-002 |
| `SplashViewModel`(확장) | `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` | `ensureAnonymousSession()`이 성공한 직후 `registerPushTokenOnce()`를 부른다. 등록은 `launchSafely`로 띄우고 기다리지 않아 스플래시 대기 시간에 더해지지 않는다. 한 ViewModel에서 한 번만 띄운다. 알림 권한을 확인하지 않는다 | FR-001, FR-004, FR-005, UX-002 |
| `MinoFirebaseMessagingService` | `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt` | `onNewToken`은 `RegisterPushTokenUseCase`를 `runBlocking`으로 부른다. `onMessageReceived`는 `RemoteMessage.data`만 파싱하고, `type == null`이면 아무것도 띄우지 않는다. 도착지를 두 extra로 인코딩한 `MainDeepLinkIntentFactory`의 Intent를 `PendingIntent`(`FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`, `requestCode` = `targetId`(없으면 유형)의 해시)로 감싼다. 알림 ID는 FCM 메시지 ID의 해시라 건마다 다르다. 앱이 화면에 있는지 보지 않고 똑같이 띄운다. 권한이 없어 `SecurityException`이 나면 삼킨다 | FR-003, FR-006, FR-011, FR-013, FR-014, UX-001, UX-003 |
| `PushNotificationBuilder` | `core/notification/src/main/java/team/mino/core/notification/PushNotificationBuilder.kt` | `suspend build(message, contentIntent): Notification`. 서버 문구를 그대로 제목·본문에 싣고 `setAutoCancel(true)`를 건다. 작은 아이콘은 `applicationInfo.icon`([R-011](./research.md))이다. `imageUrl`이 있으면 5초 안에 받은 그림으로 `BigPictureStyle`을 붙이고, 실패하면 이미지 없이 만든다 | FR-006, FR-007, UX-004 |
| `PushNotificationChannel` | `core/notification/src/main/java/team/mino/core/notification/PushNotificationChannel.kt` | 채널 하나(ID `push`, 이름 `push_notification_channel_name`)를 알림을 띄우기 직전에 멱등 생성한다([R-003](./research.md)). 유형별 채널을 만들지 않는다 | FR-008, UX-006 |
| `:core:notification` 매니페스트 | `core/notification/src/main/AndroidManifest.xml` | 서비스를 `exported="false"`로 등록한다. `POST_NOTIFICATIONS`는 선언하지 않고 SDK의 매니페스트 병합에 맡긴다([R-012](./research.md)) | FR-006, FR-014 |
| `EXTRA_PUSH_DESTINATION_TYPE`·`_ID` · `PUSH_DESTINATION_TYPE_PLACE`/`_ROOM`/`_NOTIFICATION_TAB` | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt` | 도착지를 문자열 유형과 ID 두 extra로 싣는다. `NotificationTab`은 ID를 싣지 않는다([딥링크 계약](./contracts/push-deeplink-contract.md) §1) | FR-009, FR-013 |
| `MainDeepLinkIntentFactory` · `MainDeepLinkIntentFactoryImpl` · `MainDeepLinkModule` | `core/navigation/src/main/java/team/mino/core/navigation/deeplink/` · `feature/main/src/main/java/team/mino/feature/main/di/` | `create(context): Intent`. `MainActivity`를 겨냥하고 `FLAG_ACTIVITY_NEW_TASK`만 건다([R-014](./research.md)). Service가 쓰므로 `SingletonComponent`에 바인딩한다 | FR-009, FR-010 |
| `SplashDeepLinkIntentFactory` · `SplashDeepLinkIntentFactoryImpl` · `SplashDeepLinkModule` | `core/navigation/src/main/java/team/mino/core/navigation/deeplink/` · `feature/splash/src/main/java/team/mino/feature/splash/di/` | `create(context): Intent`. `SplashActivity`를 겨냥하고 `FLAG_ACTIVITY_CLEAR_TOP`만 건다. 진행 중인 스플래시가 있으면 그 위의 우회용 Main을 정리한다([R-016](./research.md)). `SingletonComponent`에 바인딩한다 | FR-010 |
| `MainEntryGate` | `core/navigation/src/main/java/team/mino/core/navigation/entry/MainEntryGate.kt` | `@Singleton`. `isPassed: Boolean`과 `markPassed()`만 갖는다. "이 프로세스에서 스플래시가 Main 진입을 확정했다"는 사실 하나이고, 되돌리는 API가 없다. 온보딩·프로필 판정을 담지 않는다([R-013](./research.md), [딥링크 계약](./contracts/push-deeplink-contract.md) §3) | FR-010 |
| `RoomDetailRequestHolder` | `core/navigation/src/main/java/team/mino/core/navigation/entry/RoomDetailRequestHolder.kt` | `@ActivityRetainedScoped`. `pending: StateFlow<String?>`·`request(roomId)`·`consume()`. `PlaceDetailRequestHolder`와 달리 진입 출처를 싣지 않는다([R-008](./research.md)) | FR-009 |
| `PlaceDetailRequestHolder`(기존, 소비만) | `core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt` | 푸시 진입은 `request(pinId, PlaceDetailEntryOrigin.NOTIFICATION)`으로 남긴다. 표면은 바꾸지 않는다 | FR-009, FR-013 |
| `MainActivity`(확장) · 매니페스트 | `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` · `feature/main/src/main/AndroidManifest.xml` | `singleTask`다. `onCreate`는 `super.onCreate` 직후·`setContent` 전에 `bypassToSplashIfSessionNotReady()`로 "푸시 유형 extra가 있고 게이트가 미통과"면 두 extra만 실어 스플래시로 넘기고 `finish()`한다. 그 밖에는 `resolvePendingPushDestination()`이 extra를 읽고 지운 뒤 홀더에 요청을 남기고 갈 탭(`SAVED` 또는 `NOTIFICATION`)을 돌려준다. 콜드에서는 그 값이 `startTab`, 웜(`onNewIntent`, `setIntent` 후)에서는 `pendingTab`이 된다. 유형만 있고 ID가 없거나 모르는 유형이면 `NOTIFICATION`이다([딥링크 계약](./contracts/push-deeplink-contract.md) §4) | FR-009, FR-010, FR-011, FR-012, FR-013, UX-001, UX-005 |
| `MainShell` · `MainNavHost`(확장) | `feature/main/src/main/java/team/mino/feature/main/` | `MainShell(startTab: MainTab = HOME, pendingTab: MainTab? = null, onPendingTabConsumed: () -> Unit)`. `MainNavHost`의 시작 목적지는 초대 딥링크가 없으면 `startTab`이다([R-009](./research.md)). `MainShell`은 `LaunchedEffect(pendingTab)`에서 `navigateToTab` 후 `onPendingTabConsumed()`를 부른다([R-015](./research.md), 같은 계약 §5) | FR-009, FR-012, UX-005 |
| `SplashActivity`(확장) · 매니페스트 | `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` · `feature/splash/src/main/AndroidManifest.xml` | `singleTop`이다. 받은 푸시 extra(유형·ID)를 해석하지 않고 필드로 보관하고, 진행 중에 우회 Intent가 오면 `onNewIntent`에서 `setIntent` 후 보관 값을 바꾼다. `SplashEntry.Main`으로 전환할 때 `MainEntryGate.markPassed()` 후 보관한 extra를 `MainLauncher`의 Intent에 싣는다. 온보딩 갈래에서는 게이트를 켜지 않는다(같은 계약 §3) | FR-010 |
| `RoomListViewModel`(확장) | `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` | `RoomDetailRequestHolder.pending`을 구독해 값이 오면 `consume()` 후 `selectedRoomId`를 그 방으로 바꾼다(같은 계약 §6). 방 상세의 내용과 나가기 규칙은 바꾸지 않는다 | FR-009, UX-005 |
| 모듈 등록 | `settings.gradle.kts` · `app/build.gradle.kts` | `include(":core:notification")`와 `:app`의 `implementation(project(":core:notification"))`로 서비스와 매니페스트를 앱에 넣는다 | FR-006 |

이 설계는 다른 feature가 만든 표면을 전제로 쓰고, 그 표면을 고치지 않는다.

- 장소 상세와 방 상세는 저장 탭(`:feature:room`) 안의 화면이고, 알림 탭 목록은 `MainTab.NOTIFICATION`(`:feature:notifications`)이다. 도착한 뒤의 내용, 대상이 사라졌을 때의 처리(EC-010), 뒤로 나가는 규칙(UX-005)은 각 화면의 spec이 정한다. 이 feature는 탭을 바꾸고 홀더에 요청을 남기는 데까지만 맡는다.
- `RegisterPushTokenUseCase`는 다른 feature도 부를 수 있는 진입점이다. 지금은 마이페이지(`MyPageViewModel`)가 알림 권한을 허용한 시점에 부른다. 이 feature가 정한 호출 지점은 앱 시작과 토큰 갱신 둘이다.

### 주요 흐름

**US1. 이 설치가 알림을 받을 수 있게 만들기**

1. `SplashViewModel`의 진입 루프가 `ensureAnonymousSession()`을 마치면 곧바로 `registerPushTokenOnce()`를 부른다. 세션 확보가 실패하면 이 줄에 닿지 않으므로 등록하지 않는다(EC-003). 알림 권한은 보지 않는다.
2. 등록은 `launchSafely`로 띄운 별개 작업이고, 루프는 기다리지 않고 진입 판정으로 넘어간다. 작업 안에서 `RegisterPushTokenUseCase` → `PushRegistrationRepositoryImpl.registerCurrentToken()`이 차례로 불린다.
3. Repository가 `PushTokenProvider.currentToken()`으로 `FirebaseMessaging.token`을 받은 뒤 `UserRemoteDataSource.putPushToken()`을 부른다. 이어 `UserApiService.putPushToken()`이 `PUT /api/v1/users/me/push-token`을 보낸다.
4. 어느 단계든 실패하면 매핑 지점(`awaitDomain`·`convertDomainException`)이 `MinoDomainException`으로 바꾸고, Repository가 `onDomainFailure`에서 삼킨다. 화면에는 아무것도 뜨지 않고, 다음 앱 시작이 재시도다(EC-001·EC-002·EC-004).
5. 전달자가 토큰을 새로 발급하면 `MinoFirebaseMessagingService.onNewToken`이 불린다. 받은 값은 버리고 같은 `RegisterPushTokenUseCase`로 2~4단계를 다시 지난다.
6. 앱은 어떤 경로에서도 토큰 폐기를 요청하지 않는다. `PushRegistrationRepository`에 그런 멤버가 없다(FR-015).

**US2. 앱 밖에서 알림을 받아 열기**

1. 서버가 data-only 메시지를 보내면 `MinoFirebaseMessagingService.onMessageReceived`가 앱 상태와 무관하게 불린다. `ParsePushMessageUseCase`가 `PushMessage`를 만들고, `type == null`이면 여기서 끝난다(EC-008).
2. `ResolvePushDestinationUseCase`가 도착지를 정하고, 서비스가 그 값을 두 extra로 인코딩해 `MainDeepLinkIntentFactory`의 Intent에 싣고 `PendingIntent`로 감싼다.
3. `PushNotificationBuilder`가 서버 문구 그대로 알림을 만들고, `PushNotificationChannel.ensureCreated()` 뒤에 메시지마다 다른 ID로 `notify()`한다. 권한이 없으면 `SecurityException`을 삼키고 끝난다(FR-014·EC-006). 사용자가 알림을 밀어서 지우면 `PendingIntent`가 실행되지 않으므로 아무 일도 없다(EC-007).
4. 사용자가 알림을 누르면 `setAutoCancel(true)`로 그 알림이 사라지고(UX-004) `MainActivity`가 Intent를 받는다.
   - **앱이 살아 있고 Main이 있다**: `singleTask` 인스턴스의 `onNewIntent`가 `setIntent` 후 `resolvePendingPushDestination()`을 부른다. 홀더에 요청을 남기고 `pendingTab`을 세우면, `MainShell`의 `LaunchedEffect`가 그 탭으로 옮긴 뒤 비운다. 스플래시는 뜨지 않고, Main 위에 떠 있던 폼 같은 Activity는 정리된다([R-014](./research.md)).
   - **프로세스는 있고 Main이 없다**: `onCreate`에서 게이트가 이미 통과 상태라 우회하지 않는다. 소비 함수가 돌려준 탭이 `startTab`이 된다.
   - **프로세스가 없다**: `onCreate`가 `setContent` 전에 게이트 미통과를 보고 두 extra를 `SplashDeepLinkIntentFactory`의 Intent에 실어 스플래시를 연 뒤 `finish()`한다. 스플래시는 평소대로 세션 확보·진입 판정·최소 노출을 지나고, `markPassed()` 후 extra를 실어 `MainLauncher`로 Main을 연다. 새 Main은 우회하지 않고 콜드 소비로 `startTab`을 정한다(FR-010).
   - **스플래시가 이미 진행 중이다**: 우회 Intent의 `CLEAR_TOP`이 우회용 Main을 정리하고, `singleTop` 스플래시가 `onNewIntent`로 새 extra를 받는다. 세션 확보와 스플래시는 한 번이다([R-016](./research.md)).
5. 저장 탭이 들어오면 `PlaceDetailRequestHolder`(장소 상세, `pinId`) 또는 `RoomDetailRequestHolder`(방 상세, `roomId`) 요청을 소비해 도착지를 연다. 저장 오류와 식별자가 없는 알림은 알림 탭 목록에서 멈춘다(EC-009). 여러 방에 저장된 장소는 알림이 실은 핀의 방으로 열린다(EC-012).

**US3. 앱을 보고 있는 동안 알림이 도착한다**

1. 앱이 화면에 있어도 `onMessageReceived`는 US2의 1~3단계와 똑같이 시스템 알림을 띄운다. 서비스는 Activity나 홀더에 아무것도 쓰지 않으므로, 보고 있던 화면과 입력은 그대로다(UX-001·SC-008). 보고 있는 알림 탭 목록도 이 feature가 갱신하지 않는다(EC-013).
2. 띄운 알림은 앱을 백그라운드로 보내도 다시 띄우지 않는다. 표시는 메시지 수신 한 번에 한 번이다(EC-014).
3. 사용자가 그 알림을 누르면 US2 4단계의 웜 경로를 지난다.

**US4. 위치 기반 대표 알림을 받아 알림 탭으로 들어오기**

1. `NEARBY_PLACE_SUMMARY` 메시지는 US2의 1~3단계로 한 건의 시스템 알림이 된다. 앱은 받은 메시지를 묶거나 쪼개지 않는다(EC-016).
2. `ResolvePushDestinationUseCase`가 식별자와 무관하게 `NotificationTab`을 돌려준다. 서비스는 유형 extra만 싣고 ID는 싣지 않는다.
3. 알림을 누르면 US2 4단계를 지나 `MainActivity`의 소비 함수가 `MainTab.NOTIFICATION`을 돌려주고, 시작 탭 또는 대기 탭으로 알림 탭 목록이 열린다. 목록에 대표 알림 행이 없는 것은 알림함의 규칙이다(EC-015).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T08:41:57.080Z(목록) · 2026-11-22T08:41:57.596Z(펼침) | 꾹(GGUK) API 1.0.0 | `PUT /api/v1/users/me/push-token` PH_updatePushToken |

서버 엔드포인트의 계약은 [push-token-api.md](./contracts/push-token-api.md)에 있다. FCM data 페이로드는 서버 OpenAPI에 실리지 않는다. 그래서 그 계약은 조회가 아니라 사용자가 제공한 서버 설계 캡처를 근거로 하며 [push-payload-contract.md](./contracts/push-payload-contract.md)가 다룬다. 알림 탭 진입의 extra·팩토리·게이트·소비 순서는 [push-deeplink-contract.md](./contracts/push-deeplink-contract.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
