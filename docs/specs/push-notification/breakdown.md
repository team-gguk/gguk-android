---
version: 1.3.0
status: created
based_on:
  blueprint: { version: 2.1.0 }
created: 2026-11-22
updated: 2026-12-30
---
# 작업 목록: 푸시 알림 (Push Notification)

## 형식

```text
- [ ] T010 [P] [US1] [until:T014] 설명 `경로`
```

- **ID**: `T`와 세 자리 번호. 한 번 주면 바꾸지 않고, 지운 번호는 다시 쓰지 않는다.
- **[P]**: 병렬로 할 수 있다(다른 작업과 파일이 겹치지 않고, 끝나지 않은 작업에 의존하지 않는다).
- **[US1]**: 이 작업이 속한 spec의 사용자 스토리. 한 스토리의 작업은 한곳에 모은다.
- **[FIX-001]**: 구현이 끝난 뒤 `/fix`가 더한 수정 단위. 「수정」 섹션에만 있다.
- **[until:T014]**: 테스트 작업에 단다. 이 테스트를 통과시키는 마지막 구현 작업의 ID다.
- **[화면 이름](Figma URL)**: 화면을 만드는 작업이 스토리의 화면 가운데 일부만 그릴 때 설명 끝(경로 앞)에 적는다. spec의 Figma 줄에 있는 링크를 옮긴다.
- **경로**: 이 작업이 만들거나 고치는 파일을 줄 끝에 백틱으로 감싸 적는다. `/`로 끝나면 그 디렉터리 아래 전체다.
- **순서**: 문서에 적힌 순서가 실행 순서다.

## 1단계: 셋업

**목적**: `:core:notification`을 빌드에 등록하고 FCM SDK를 카탈로그에 올린다. 이 feature가 도입하는 유일한 신규 외부 라이브러리다([blueprint.md §기술 컨텍스트](blueprint.md)).

- [x] T001 `:core:notification`을 빌드에 등록한다(`include(":core:notification")`) `settings.gradle.kts`
- [x] T002 [P] `[libraries]`에 `firebase-messaging = { module = "com.google.firebase:firebase-messaging" }`를 더한다. 버전은 기존 `firebase-bom`이 정하므로 `version.ref`를 두지 않는다(`firebase-auth`·`firebase-analytics` 항목과 같은 형태) `gradle/libs.versions.toml`
- [x] T003 `:core:notification`의 빌드 스크립트를 만든다 — `alias(libs.plugins.mino.android.library)` + `alias(libs.plugins.mino.android.hilt)`, `namespace = "team.mino.core.notification"`. 의존은 `project(":core:domain")`·`project(":core:navigation")`·`platform(libs.firebase.bom)`·`libs.firebase.messaging`·`libs.androidx.core.ktx`(`NotificationCompat`)·`libs.kotlinx.coroutines.android`. **`:core:data`·feature 모듈을 의존하지 않는다**([R-004](research.md#r-004-fcm-sdk-통합은-새-모듈-corenotification에-둔다), 헌법 [P-002]). Compose 플러그인은 붙이지 않는다(non-Compose 모듈). T002에 의존 `core/notification/build.gradle.kts`
- [x] T004 `:app`의 core 의존 목록에 `implementation(project(":core:notification"))`를 더한다. `<service>`가 앱 매니페스트로 병합되려면 `:app`이 이 모듈을 직접 의존해야 한다 `app/build.gradle.kts`

---

## 2단계: 기반

**목적**: 알림 한 건을 도메인 모델로 읽고 도착지로 바꾸는 순수 함수와, 그것을 호출할 `FirebaseMessagingService`의 빈 골격. 스토리별 동작은 얹지 않는다. 두 묶음은 서로를 기다리지 않는다.

### 도메인 모델·파싱·라우팅 (`:core:domain`) — US2·US3·US4가 쓴다

- [x] T005 [P] `PushMessageType` 열거를 만든다. 7종 멤버는 [data-model.md §1](data-model.md#1-pushmessagetype). **`UNKNOWN` 멤버를 두지 않는다** — 모르는 유형은 `PushMessage.type == null`로만 표현한다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PushMessageType.kt`
- [x] T006 [P] `PushMessage` 모델을 만든다. 필드 5개는 [data-model.md §2](data-model.md#2-pushmessage). `placeId` 필드를 두지 않는다([R-002](research.md#r-002-장소-대상-알림의-도착지-방은-payload의-pinid로-정한다)) `core/domain/src/main/kotlin/team/mino/core/domain/model/PushMessage.kt`
- [x] T007 [P] `PushDestination` sealed interface를 만든다. `PlaceDetail(pinId)`·`RoomDetail(roomId)`·`NotificationTab` 세 갈래([data-model.md §3](data-model.md#3-pushdestination)) `core/domain/src/main/kotlin/team/mino/core/domain/model/PushDestination.kt`
- [x] T008 [until:T009] `ParsePushMessageUseCaseTest`를 쓰고 실패를 확인한다. 케이스는 [contracts/push-payload-contract.md §1](contracts/push-payload-contract.md#1-타입별-data-필드)의 표를 그대로 옮긴다 — 장소 대상 3종은 `targetId = data["pinId"]`이고 `placeId`는 버려진다 · 공동방 2종은 `data["roomId"]` · `SAVE_FAILED`·`NEARBY_PLACE_SUMMARY`는 `null` · 모르는 `type` 문자열은 `type == null`(EC-008) · `title`/`body` 누락은 빈 문자열 · `imageUrl` 누락은 `null`. 입력은 `Map<String, String>`이다(Android 타입 없음) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ParsePushMessageUseCaseTest.kt`
- [x] T009 `ParsePushMessageUseCase`를 구현한다(T008을 통과시킨다). 시그니처는 `operator fun invoke(data: Map<String, String>): PushMessage`, 규칙은 [data-model.md §2 파싱 책임](data-model.md#2-pushmessage). T005·T006에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ParsePushMessageUseCase.kt`
- [x] T010 [until:T011] `ResolvePushDestinationUseCaseTest`를 쓰고 실패를 확인한다. 케이스는 [data-model.md §3](data-model.md#3-pushdestination) 라우팅 표의 행 전부 — 장소 3종 `targetId` 있음 → `PlaceDetail` · 공동방 2종 → `RoomDetail` · 위 5종에서 `targetId`가 `null`이거나 빈 문자열 → `NotificationTab`(EC-009) · `SAVE_FAILED` → `NotificationTab`(FR-009) · `NEARBY_PLACE_SUMMARY` → `NotificationTab`(FR-012, US4의 근거). `type == null` 입력은 호출자가 거르므로 케이스로 두지 않는다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCaseTest.kt`
- [x] T011 `ResolvePushDestinationUseCase`를 구현한다(T010을 통과시킨다). 시그니처는 `operator fun invoke(message: PushMessage): PushDestination`. `when(message.type)`이 `null` 분기를 강제하므로 그 분기는 `NotificationTab`으로 둔다(방어적 — 계약상 호출되지 않는다). T005~T007에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCase.kt`

### `:core:notification` 골격 — US1·US2가 쓴다

- [x] T012 [P] `<service android:name=".MinoFirebaseMessagingService" android:exported="false">`에 `com.google.firebase.MESSAGING_EVENT` intent-filter를 단 매니페스트를 쓴다. **`POST_NOTIFICATIONS`를 선언하지 않는다** — SDK 매니페스트 병합이 맡는다([R-012](research.md#r-012-post_notifications-선언은-fcm-sdk의-매니페스트-병합에-맡긴다)) `core/notification/src/main/AndroidManifest.xml`
- [x] T013 `MinoFirebaseMessagingService` 골격을 쓴다. `@AndroidEntryPoint class ... : FirebaseMessagingService()`까지만 두고 `onNewToken`은 T027이, `onMessageReceived`는 T036이 얹는다. 주입 필드도 그 작업들이 더한다 `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt`

---

## 3단계: US1 - 이 설치가 알림을 받을 수 있게 만들기

**목표**: 세션과 프로필이 모두 있을 때에만 FCM 등록 토큰을 앱 버전과 함께 서버에 등록한다. 앱 시작, 토큰 갱신, 첫 프로필 저장이 계기다. 성공도 실패도 화면에 남기지 않는다(UX-002).

**독립 검증**: [quickstart.md §1](quickstart.md#1-토큰-등록-확인-fr-001fr-005fr-017-ts-001ts-005ts-020ts-021)의 절차 1~4로 `PUT /api/v1/users/me/push-token` 200을 Logcat에서 확인하고, 비행기 모드 실패 주입에서 오류 UI가 없음을 확인한다(TS-001~TS-005·TS-020·TS-021). 알림 수신(US2)이 없어도 서버 로그로 검증된다. `UserApiService`·`UserRemoteDataSource`를 넓히므로 splash·profile이 회귀 대상이다.

### 도메인 계약

- [x] T014 [P] [US1] `PushRegistrationRepository` 인터페이스를 만든다. `suspend fun registerCurrentToken()` 하나이고, 실패를 삼키고 `CancellationException`만 전파한다는 계약은 [data-model.md §4](data-model.md#4-pushregistrationrepository-계약만--구현은-coredata) `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushRegistrationRepository.kt`
- [x] T015 [US1] `RegisterPushTokenUseCase`를 만든다. 무인자 `suspend operator fun invoke()`가 `registerCurrentToken()`에 위임한다. 호출 지점 둘(Splash·`onNewToken`)이 이 하나를 공유하는 이유는 [R-005](research.md#r-005-토큰-조회등록은-coredata에-기존-인증-제공자-패턴을-그대로-재사용한다). T014에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/RegisterPushTokenUseCase.kt`

### 데이터 레이어 (`:core:data`)

- [x] T016 [P] [US1] FCM SDK 전용 예외 매핑 지점 `internal suspend fun <T> Task<T>.awaitDomain(): T`를 쓴다 — `FirebaseNetworkException` → `MinoDomainException.Network`, 그 외는 원본 그대로 rethrow. 인증 제공자용(`core/data/.../auth/extension/Task.kt`)을 **재사용하지 않고** 같은 형태로 새로 두는 이유는 [R-010](research.md#r-010-firebase-messaging-sdk-예외의-도메인-매핑-지점을-새로-연다), 규약은 [error_handling.md §3](../../conventions/error_handling.md) `core/data/src/main/java/team/mino/core/data/push/extension/Task.kt`
- [x] T017 [US1] `PushTokenProvider` 인터페이스와 `PushTokenProviderImpl`을 쓴다. `suspend fun currentToken(): String`이 주입받은 `FirebaseMessaging.token`을 T016의 `awaitDomain()`으로 기다린다. `IdTokenProviderImpl`(`core/data/.../auth/IdTokenProviderImpl.kt`)과 같은 형태. T016에 의존 `core/data/src/main/java/team/mino/core/data/push/PushTokenProvider.kt` `core/data/src/main/java/team/mino/core/data/push/PushTokenProviderImpl.kt`
- [x] T018 [US1] `FirebaseMessagingModule`(`@Provides FirebaseMessaging.getInstance()`, `FirebaseAuthModule`과 같은 형태)·`PushProviderModule`(`@Binds PushTokenProvider`)을 쓴다. 둘 다 `SingletonComponent`·`internal`. T017에 의존 `core/data/src/main/java/team/mino/core/data/push/di/FirebaseMessagingModule.kt` `core/data/src/main/java/team/mino/core/data/push/di/PushProviderModule.kt`
- [x] T019 [P] [US1] `@Serializable data class PushTokenRequest(val token: String)` DTO를 쓴다([contracts/push-token-api.md §1](contracts/push-token-api.md#1-엔드포인트)) `core/data/src/main/java/team/mino/core/data/network/dto/request/PushTokenRequest.kt`
- [x] T048 [US1] `UserApiService`에 `suspend fun updatePushToken(request: PushTokenRequest)`를 더한다. `client.put("$USERS_ME_PATH/push-token")`을 호출하고 **응답 본문을 역직렬화하지 않는다**(2xx 여부만, [contracts/push-token-api.md §1](contracts/push-token-api.md#1-엔드포인트)). 지역 catch 없음(비2xx는 `convertDomainException`이 던진다). **새 서비스를 만들지 않는다** — 이 오퍼레이션은 `user` 태그라 그 소유자가 갖는다([ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md), [R-005](research.md#r-005-토큰-조회등록은-coredata에-기존-인증-제공자-패턴을-그대로-재사용한다)). 기존 `UserApiServiceTest`가 그대로 통과하는지 확인한다. T019에 의존 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T049 [US1] `UserRemoteDataSource`·`UserRemoteDataSourceImpl`에 `suspend fun registerPushToken(token: String)`을 더한다. T048을 `PushTokenRequest(token)`으로 감싼다. 자기가 안 쓰는 기존 함수(`isRegistered`·`getMe`·`register`·`updateMe`)의 계약은 건드리지 않는다(ADR §결과). DI는 기존 `UserDataSourceModule`이 그대로 맡으므로 새 모듈을 두지 않는다. 기존 `UserRemoteDataSourceImplTest`가 그대로 통과하는지 확인한다. T048에 의존 `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt`
- [x] T023 [US1] `PushRegistrationRepositoryImpl`을 구현한다. `UserRemoteDataSource`·`PushTokenProvider`를 주입받아 `registerCurrentToken()` = `runCatchingDomain { userRemote.registerPushToken(provider.currentToken()) }.onDomainFailure { /* 알릴 곳 없음 */ }` — `PlaceRepositoryImpl.recordAccess`와 같은 형태([contracts/push-token-api.md §2](contracts/push-token-api.md#2-데이터-흐름), FR-004). 매퍼·로컬 저장·재시도 큐를 두지 않는다. T014·T017·T049에 의존 `core/data/src/main/java/team/mino/core/data/repository/PushRegistrationRepositoryImpl.kt`
- [x] T024 [US1] `PushRegistrationRepositoryModule`(`@Binds`)을 쓴다. T023에 의존 `core/data/src/main/java/team/mino/core/data/repository/di/PushRegistrationRepositoryModule.kt`

### 호출 지점 둘

- [x] T025 [US1] `SplashViewModel`에 세션 확보 직후 토큰 등록 호출을 배선한다. `RegisterPushTokenUseCase`를 주입받아 `awaitEntry()` 안에서 `ensureAnonymousSession()`이 성공한 직후 `launchSafely { registerPushToken() }`로 fire-and-forget 한다(진입 판정을 기다리게 하지 않는다 — 스플래시 지연을 만들지 않기 위해). **앱 시작마다 한 번**이므로 재시도 루프가 돌아도 두 번 부르지 않도록 가드한다([R-005](research.md#r-005-토큰-조회등록은-coredata에-기존-인증-제공자-패턴을-그대로-재사용한다), spec §4 가정). 세션이 없으면 호출되지 않는다(EC-003). 실패는 Repository가 삼키므로 이 자리에서 `runCatchingDomain`을 다시 두지 않는다(UX-002). T015에 의존 `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T026 [US1] `SplashViewModelTest`의 생성자를 갱신한다. 테스트 파일 안에 `private class FakePushRegistrationRepository : PushRegistrationRepository`(호출 횟수만 기록)를 두고 `RegisterPushTokenUseCase(fake)`를 넘긴다. 기존 케이스가 그대로 통과하는지 확인한다. 새 케이스는 blueprint의 테스트 범위 밖이라 더하지 않는다. T025에 의존 `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T027 [US1] `MinoFirebaseMessagingService.onNewToken`을 구현한다. `RegisterPushTokenUseCase`를 주입받아 호출한다. **인자로 온 토큰 값은 쓰지 않고 다시 조회한다**([R-005](research.md#r-005-토큰-조회등록은-coredata에-기존-인증-제공자-패턴을-그대로-재사용한다)). 콜백이 non-suspend이므로 코루틴으로 띄운다 — 실패는 Repository가 삼켜 CEH 경로가 없다. T013·T015에 의존 `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt`

### 검증

- [x] T028 [US1] [quickstart.md §1](quickstart.md#1-토큰-등록-확인-fr-001fr-005fr-017-ts-001ts-005ts-020ts-021)의 실기기 검증 — 절차 1~4(TS-001·TS-003), 실패 주입(TS-004·EC-004), 토큰 폐기 요청이 나가지 않음(TS-005 — Logcat에 `DELETE`/폐기 요청이 없음). TS-002(갱신)는 `onNewToken`을 임의로 일으킬 수 없으므로 코드 리뷰로 T027을 확인하는 것으로 갈음한다. 순정 에뮬레이터에서는 토큰이 발급되지 않는다([quickstart.md §0](quickstart.md#0-선행-조건)) `docs/specs/push-notification/quickstart.md`

### 앱 버전과 등록 조건

- [x] T056 [US1] [until:T057] 푸시 토큰 요청의 테스트를 더하고 실패를 확인한다. 본문에 `token`·`platform`·`appVersion`이 실리고, 앱 버전이 `null`이면 `appVersion` 필드가 빠진다([토큰 API 계약 §1](contracts/push-token-api.md#1-엔드포인트)) `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt`
- [x] T057 [US1] `putPushToken`에 `appVersion: String?`을 더한다(T056을 통과시킨다). DTO의 `appVersion`은 기본값이 `null`이고 `platform`에는 기본값을 두지 않는다([R-024](research.md#r-024-앱-버전은-설치된-패키지의-versionname을-보낸다)). `UserRemoteDataSource`의 Fake가 있는 두 테스트의 시그니처도 맞춘다. Repository는 T059까지 `null`을 넘긴다 `core/data/src/main/java/team/mino/core/data/network/dto/request/PushTokenRequest.kt` `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/PushRegistrationRepositoryImpl.kt` `core/data/src/test/java/team/mino/core/data/repository/ProfileRegistrationRepositoryImplTest.kt` `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T058 [US1] [until:T059] `PushRegistrationRepositoryImplTest`를 새로 쓰고 실패를 확인한다. 세션이 없으면 토큰 조회도 요청도 없음(EC-003) · 프로필 캐시가 있으면 원격 확인 없이 등록 · 캐시가 없고 원격이 미등록이면 요청 없음(TS-020) · 캐시가 없고 원격이 등록이면 등록 · 앱 버전은 32자까지 · 토큰 조회, 프로필 확인, 등록의 `MinoDomainException`은 삼킴 · `CancellationException`은 전파. 근거는 [R-018](research.md#r-018-등록-조건은-repository-한-곳이-확인한다) `core/data/src/test/java/team/mino/core/data/repository/PushRegistrationRepositoryImplTest.kt`
- [x] T059 [US1] `registerCurrentToken()`에 등록 조건과 앱 버전을 넣는다(T058을 통과시킨다). 순서는 [토큰 API 계약 §2](contracts/push-token-api.md#2-데이터-흐름)의 1·2·5단계다. 토큰의 상태(3·4단계)는 T076이 넣는다. **`ProfileRegistrationRepository`를 쓰지 않는다**(R-018). `PackageManager`를 읽는 곳은 테스트가 값을 바꿔 넣을 수 있게 `AppVersionProvider`로 나눠 주입한다(R-024) `core/data/src/main/java/team/mino/core/data/repository/PushRegistrationRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/push/AppVersionProvider.kt` `core/data/src/main/java/team/mino/core/data/push/di/PushProviderModule.kt`

### 첫 프로필 저장 뒤의 등록

- [x] T060 [US1] `:core:notification`에 유닛 테스트 의존 `libs.junit`과 `libs.kotlinx.coroutines.test`를 `testImplementation`으로 더한다 `core/notification/build.gradle.kts`
- [x] T061 [US1] [until:T062] `PushSessionObserverTest`를 새로 쓰고 실패를 확인한다. 첫 값에서는 등록하지 않음 · 세션이 있는 채 프로필이 생기면 한 번 등록(TS-001) · 프로필이 그대로 있으면서 닉네임만 바뀌면 등록하지 않음 · 세션 id가 바뀌고 프로필이 다시 생기면 등록 · 등록이 끝나지 않아도 다음 변화를 받음 · `IOException`이면 다시 구독. 근거는 [R-017](research.md#r-017-세션과-프로필의-변화는-프로세스에-하나인-감시자가-푸시에-옮긴다) `core/notification/src/test/java/team/mino/core/notification/PushSessionObserverTest.kt`
- [x] T062 [US1] `PushSessionObserver`를 만들고 등록을 배선한다(T061을 통과시킨다). `@Singleton`이고 공개 멤버는 `start()` 하나다. 다시 구독하는 형태는 `SessionGuard`를 따른다. 세션이 끝났을 때의 정리는 T078이 더한다([blueprint.md §구성 요소](blueprint.md#구성-요소)) `core/notification/src/main/java/team/mino/core/notification/PushSessionObserver.kt`
- [x] T063 [US1] `MinoApplication.onCreate`에서 `PushSessionObserver.start()`를 부른다. 자리는 `sessionGuard.start(this)` 옆이다. T062에 의존 `app/src/main/java/team/mino/MinoApplication.kt`
- [x] T084 [US1] [until:T085] `PushRegistrationRepositoryImplTest`에 프로필 캐시를 읽다가 `IOException`이 나는 경우를 더하고 실패를 확인한다. 예외가 밖으로 나오지 않고, 토큰 조회와 요청이 없다([R-025](research.md#r-025-기기-저장소의-읽기쓰기-실패도-repository가-삼킨다)) `core/data/src/test/java/team/mino/core/data/repository/PushRegistrationRepositoryImplTest.kt`
- [x] T085 [US1] `registerCurrentToken()`이 `IOException`도 삼키게 한다(T084를 통과시킨다). `PushSessionObserver`가 따로 잡던 것은 필요 없어지므로 걷어낸다. `PushRegistrationRepository`와 `RegisterPushTokenUseCase`의 KDoc을 [data-model.md §4](data-model.md#4-pushregistrationrepository-계약만--구현은-coredata)와 지금의 호출 지점에 맞춘다 `core/data/src/main/java/team/mino/core/data/repository/PushRegistrationRepositoryImpl.kt` `core/notification/src/main/java/team/mino/core/notification/PushSessionObserver.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushRegistrationRepository.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/RegisterPushTokenUseCase.kt`

---

## 4단계: US2 - 앱 밖에서 알림을 받아 열기

**목표**: data-only FCM 메시지를 단일 채널 시스템 알림으로 띄우고, 탭하면 `MainActivity`(`singleTask`)가 받아 유형별 도착지(장소 상세·방 상세·저장 오류 안내·알림 탭)에 도달한다 — 앱이 살아 있으면 `onNewIntent`로 스플래시 없이, 프로세스가 죽어 있으면 `SplashActivity`로 우회해 시작 경로를 거친 뒤([R-013](research.md#r-013-알림-탭은-mainactivity를-겨냥하고-게이트-통과-여부는-탭-시점에-수신자가-판정한다)~[R-015](research.md#r-015-웜-경로의-탭-전환은-명령형이고-대기-중인-도착지-탭을-mainactivity가-상태로-든다)).

**독립 검증**: [quickstart.md §2](quickstart.md#2-알림-표시탭-진입-확인-fr-006fr-014-유저-플로우-24)의 표에서 "백그라운드 수신"·"종료 상태 수신"·"장소 알림 탭"·"공동방 알림 탭"·"저장 오류 알림 탭"·"종료 상태에서 탭"·"탭한 알림 소거"·"권한 없음"·"채널 단일 확인"·"모르는 유형"·"실행 중 탭"·"스플래시 진행 중 탭"·"폼을 열어 둔 채 탭"·"온보딩 중 탭"·"예전 공동방 알림"·"세션이 끝난 뒤의 시작" 행과 "백스택 확인"(TS-006~TS-014·TS-022~TS-025, EC-008·EC-018). 서버 또는 테스트 발송 수단으로 실제 data 메시지를 보내야 한다. 파싱·라우팅 표는 T008·T010이 단위 테스트로 덮는다.

### 전환 계약 (`:core:navigation`) — 이 단계의 나머지 묶음 전부가 쓴다

- [x] T029 [P] [US2] `ExtraTag.kt`에 딥링크 extra 키 2개와 값 상수 3개를 더한다. 이름과 문자열은 [contracts/push-deeplink-contract.md §1](contracts/push-deeplink-contract.md#1-intent-extra-키-corenavigation--activitylauncherextratagkt에-추가). 대상 feature 접두어를 붙이지 않는 이유가 그 절에 있으므로 파일 주석에 다시 풀어쓰지 않고 계약을 지목한다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T030 [P] [US2] `SplashDeepLinkIntentFactory` 인터페이스를 만든다. `fun create(context: Context): Intent` 하나([계약 §2](contracts/push-deeplink-contract.md#2-intent-팩토리-둘-corenavigation--deeplink)). 소비자는 `:core:notification`이 아니라 `:feature:main`의 콜드 우회(T038)다 `core/navigation/src/main/java/team/mino/core/navigation/deeplink/SplashDeepLinkIntentFactory.kt`
- [x] T051 [P] [US2] `MainDeepLinkIntentFactory` 인터페이스를 만든다. `fun create(context: Context): Intent` 하나, `SplashDeepLinkIntentFactory`와 같은 형태([계약 §2](contracts/push-deeplink-contract.md#2-intent-팩토리-둘-corenavigation--deeplink), [R-013](research.md#r-013-알림-탭은-mainactivity를-겨냥하고-게이트-통과-여부는-탭-시점에-수신자가-판정한다)). `:core:notification`이 `PendingIntent`를 만들 때 쓴다 `core/navigation/src/main/java/team/mino/core/navigation/deeplink/MainDeepLinkIntentFactory.kt`
- [x] T052 [P] [US2] `MainEntryGate`를 만든다. `@Singleton`, `isPassed`·`markPassed()`만 갖는다. "스플래시가 Main 진입을 확정했다"는 사실 하나만 담고 온보딩·프로필 판정을 넣지 않는다([계약 §3](contracts/push-deeplink-contract.md#3-mainentrygate-corenavigation--entry), R-013, [ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)) `core/navigation/src/main/java/team/mino/core/navigation/entry/MainEntryGate.kt`
- [x] T031 [P] [US2] `RoomDetailRequestHolder`를 만든다. `@ActivityRetainedScoped`, `pending: StateFlow<String?>`, `request(roomId)`·`consume()`. 같은 디렉터리의 `PlaceDetailRequestHolder`를 본뜨되 **`origin`을 싣지 않는다**([R-008](research.md#r-008-방-상세의-탭-간-진입은-placedetailrequestholder를-그대로-본떠-새로-만든다)). 배치 기준은 [core/navigation README §2.3](../../../core/navigation/README.md) `core/navigation/src/main/java/team/mino/core/navigation/entry/RoomDetailRequestHolder.kt`

### 딥링크 Intent 공급·전달·이어받기 (`:feature:splash`)

- [x] T032 [US2] `SplashDeepLinkIntentFactoryImpl`과 `SplashDeepLinkModule`을 쓴다(`di/` 디렉터리 신설). `Intent(context, SplashActivity::class.java)`에 **`FLAG_ACTIVITY_CLEAR_TOP`**을 건다 — 진행 중인 스플래시가 있으면 위의 우회용 `MainActivity`를 정리하고 그 스플래시가 `onNewIntent`로 받는다([계약 §2 표](contracts/push-deeplink-contract.md#2-intent-팩토리-둘-corenavigation--deeplink), [R-016](research.md#r-016-스플래시가-진행-중일-때의-알림-탭은-그-스플래시가-이어받는다)). `NEW_TASK`는 걸지 않는다. 모듈은 **`SingletonComponent`**다. T030에 의존 `feature/splash/src/main/java/team/mino/feature/splash/di/SplashDeepLinkIntentFactoryImpl.kt` `feature/splash/src/main/java/team/mino/feature/splash/di/SplashDeepLinkModule.kt`
- [x] T055 [P] [US2] `SplashActivity`에 `android:launchMode="singleTop"`을 선언한다. 우회 Intent의 `CLEAR_TOP`과 짝을 이뤄 진행 중인 스플래시가 재생성 대신 `onNewIntent`를 받게 한다([R-016](research.md#r-016-스플래시가-진행-중일-때의-알림-탭은-그-스플래시가-이어받는다)). 런처 재탭 경로에는 영향이 없다(R-016 영향 범위) `feature/splash/src/main/AndroidManifest.xml`
- [x] T033 [US2] `SplashActivity`에 딥링크 extra 전달·게이트 통과 표시·`onNewIntent` 갱신을 배선한다. (1) `EXTRA_PUSH_DESTINATION_TYPE`·`EXTRA_PUSH_DESTINATION_ID`를 **필드로** 보관하고 `onCreate`에서 읽는다. (2) `onNavigateToMain`에서 `mainEntryGate.markPassed()` 직후 `mainLauncher.launch(this, withFinish = true) { putExtra(...) }`로 그대로 싣는다. **판단하지 않는다.** (3) `onNewIntent`에서 `setIntent` 후 같은 두 extra를 다시 읽어 필드를 갱신한다 — `SplashViewModel`은 건드리지 않는다(진행 중인 세션 확보·최소 노출 유지, [R-016](research.md#r-016-스플래시가-진행-중일-때의-알림-탭은-그-스플래시가-이어받는다)). 온보딩 갈래(`onNavigateToOnboarding`)는 extra를 버리고 게이트도 켜지 않는다([계약 §3](contracts/push-deeplink-contract.md#3-mainentrygate-corenavigation--entry)). T029·T052에 의존 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`

### 알림 표시 (`:core:notification`)

- [x] T034 [P] [US2] `PushNotificationChannel`을 쓴다. 채널 ID 상수 하나와 `ensureCreated(context)` — `NotificationManagerCompat.createNotificationChannel`로 **알림을 만들기 직전 멱등 생성**한다([R-003](research.md#r-003-알림-채널은-지연-생성한다)). 채널은 하나뿐이다(FR-008·UX-006). 채널 표시 이름은 문자열 리소스로 둔다 `core/notification/src/main/java/team/mino/core/notification/PushNotificationChannel.kt` `core/notification/src/main/res/values/strings.xml`
- [x] T035 [US2] `PushNotificationBuilder`를 쓴다. `PushMessage` + `PendingIntent` → `Notification`. `title`·`body`를 그대로 싣고(FR-007), `imageUrl`이 있으면 `BigPictureStyle`([contracts/push-payload-contract.md §3](contracts/push-payload-contract.md#3-알림-표시-규칙과의-연결)), `setAutoCancel(true)`(UX-004), `setSmallIcon`은 런처 아이콘 임시 재사용 — 이 모듈은 `:app`의 `R`을 볼 수 없으므로 `context.applicationInfo.icon`으로 런타임에 얻는다([R-011](research.md#r-011-알림-아이콘은-기존-런처-아이콘을-임시로-재사용한다)). T034에 의존(채널 ID) `core/notification/src/main/java/team/mino/core/notification/PushNotificationBuilder.kt`
- [x] T036 [US2] `MinoFirebaseMessagingService.onMessageReceived`를 구현한다. 순서: `remoteMessage.data`만 읽는다([R-001](research.md#r-001-fcm-메시지는-data-only-페이로드를-전제한다)) → `ParsePushMessageUseCase` → `type == null`이면 조용히 반환(EC-008, [payload 계약 §4](contracts/push-payload-contract.md#4-type이-이-표에-없을-때ec-008)) → `ResolvePushDestinationUseCase` → `MainDeepLinkIntentFactory.create(this)`에 extra 인코딩([딥링크 계약 §1·§2 호출](contracts/push-deeplink-contract.md#2-intent-팩토리-둘-corenavigation--deeplink), `NotificationTab`은 ID 생략) → `PendingIntent.getActivity(FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)`, `requestCode`는 `targetId ?: type`의 해시 → T034 채널 보장 → T035로 빌드 → `notify(id, ...)`. **알림 ID도 건마다 달라야 한다**(EC-011·UX-003 — 덮어쓰지 않는다). **앱 상태(foreground/background)를 판정하는 코드를 두지 않는다**(FR-011, US3의 근거) — 상태 판정은 탭 시점에 `MainActivity`가 한다(R-013). 대기·지연을 넣지 않는다(SC-003). T009·T011·T013·T029·T051·T034·T035에 의존 `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt`

### 도착지 소비 — 탭 셸 (`:feature:main`)

- [x] T053 [P] [US2] `MainDeepLinkIntentFactoryImpl`과 `MainDeepLinkModule`을 쓴다. `Intent(context, MainActivity::class.java)`에 `FLAG_ACTIVITY_NEW_TASK`만 건다(`CLEAR_TOP` 없음 — [R-014](research.md#r-014-mainactivity는-singletask이고-딥링크-intent는-new_task만-건다)). `SingletonComponent`, 기존 `MainLauncherImpl`·`MainNavigationModule`과 같은 디렉터리([계약 §2 표](contracts/push-deeplink-contract.md#2-intent-팩토리-둘-corenavigation--deeplink)). T051에 의존 `feature/main/src/main/java/team/mino/feature/main/di/MainDeepLinkIntentFactoryImpl.kt` `feature/main/src/main/java/team/mino/feature/main/di/MainDeepLinkModule.kt`
- [x] T054 [P] [US2] `MainActivity`에 `android:launchMode="singleTask"`를 선언한다. `onNewIntent`가 오려면 필수다(R-014). 영향 범위 셋(런처 경로·`RoomForm` 결과 요청·위에 뜬 Activity 정리)은 R-014가 검토했다 `feature/main/src/main/AndroidManifest.xml`
- [x] T037 [P] [US2] `MainShell`·`MainNavHost`에 `startTab`·`pendingTab` 파라미터를 더한다. `startTab: MainTab = MainTab.HOME`은 `startDestination = startTab.route`(콜드, [R-009](research.md#r-009-알림-탭-목록-도착지는-maintabnotification을-그대로-쓴다-부분-재검토됨2026-09-04)). `pendingTab: MainTab?`·`onPendingTabConsumed`는 `MainShell`의 `LaunchedEffect(pendingTab)`에서 `navController.navigateToTab(it)` 후 비운다(웜, [R-015](research.md#r-015-웜-경로의-탭-전환은-명령형이고-대기-중인-도착지-탭을-mainactivity가-상태로-든다), [계약 §5](contracts/push-deeplink-contract.md#5-mainshellmainnavhost--시작-탭-파라미터와-대기-탭-소비)). 기존 호출부는 기본값으로 그대로 컴파일된다 `feature/main/src/main/java/team/mino/feature/main/MainShell.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`
- [x] T038 [US2] `MainActivity`에 콜드 우회·웜 소비를 배선한다. (1) `RoomDetailRequestHolder`·`MainEntryGate`·`SplashDeepLinkIntentFactory`를 추가 주입. (2) `onCreate`에서 `super.onCreate` 직후·**`setContent` 전에** `intent.getStringExtra(EXTRA_PUSH_DESTINATION_TYPE) != null && !mainEntryGate.isPassed`면 TYPE·ID 두 extra만 실어 `SplashActivity`를 열고 `finish()`·`return`(콜드 우회, R-013 — 범위는 푸시 extra가 있을 때만. 플래그는 팩토리가 건다, T032). (3) 아니면 `resolvePendingPushDestination()`으로 `startTab`을 정해 `MainShell`에 넘긴다. (4) `onNewIntent`에서 `setIntent` 후 같은 함수를 불러 `pendingTab` 상태를 세운다(웜, R-015). 소비 함수는 `PLACE` → `placeDetailRequestHolder.request(id, NOTIFICATION)` + `SAVED`, `ROOM` → `roomDetailRequestHolder.request(id)` + `SAVED`, 그 외·`id == null` → `NOTIFICATION`, extra 없음 → `null`. 읽은 뒤 `intent.removeExtra`로 소비 표시([계약 §4](contracts/push-deeplink-contract.md#4-mainactivity--extra를-소비해-요청-홀더도착지-탭을-정한다)). T029·T030·T031·T052·T037에 의존 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`

### 도착지 소비 — 방 상세 (`:feature:room`)

- [x] T039 [US2] `RoomListViewModel`에 `observeRoomDetailRequests()`를 더한다. `RoomDetailRequestHolder`를 주입받아 `init`에서 `observePlaceDetailRequests()` 옆에 한 번만 연다. `pending.filterNotNull().collect { consume(); updateState { copy(selectedRoomId = it) } }` — **방 조회를 다시 하지 않는다**([계약 §6](contracts/push-deeplink-contract.md#6-저장-탭의-소비-featureroom--roomlistviewmodel)). 방이 목록에 없거나 접근 불가인 경우는 이 feature 범위 밖(EC-010). T031에 의존 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T040 [US2] `RoomListViewModelTest`의 생성자를 갱신한다. `RoomDetailRequestHolder()`를 생성해 넘긴다(무인자 생성자). 기존 케이스가 그대로 통과하는지 확인한다. 새 케이스는 blueprint의 테스트 범위 밖이라 더하지 않는다. T039에 의존 `feature/room/src/test/java/team/mino/feature/room/main/vm/RoomListViewModelTest.kt`

### 검증

- [x] T041 [US2] [quickstart.md §2](quickstart.md#2-알림-표시탭-진입-확인-fr-006fr-014-유저-플로우-24)의 실기기 검증 — 먼저 [§0](quickstart.md#0-선행-조건)대로 알림 권한을 수동 허용한다. 발송은 [§2.0](quickstart.md#20-발송-수단)의 실사용 시나리오(인스타그램 공유·초대 링크)를 1차 수단으로 쓰고, 합성 발송이 필요한 행(대표 알림·모르는 유형)은 서비스 계정 키가 없으면 미검증으로 기록한다. §2.1 표의 TS-006~TS-014·EC-008 행, **"실행 중 탭"(스플래시 없이 상태 보존, R-013·R-015)·"스플래시 진행 중 탭"(스플래시 한 번·세션 확보 한 번, R-016)·"폼을 열어 둔 채 탭"(R-014) 행**, 그리고 "백스택 확인"(콜드 우회의 첫 `MainActivity`가 스택에 남지 않음). 특히 TS-008로 [contracts/push-payload-contract.md](contracts/push-payload-contract.md)가 전제한 `pinId` 필드가 실제 서버 payload에 실려 오는지 재확인한다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`

### 저장 오류 알림의 도착지

- [x] T065 [US2] [until:T066] `ResolvePushDestinationUseCaseTest`의 `SAVE_FAILED` 케이스를 `SaveErrorGuide`로 고치고 실패를 확인한다. T010이 정한 `NotificationTab`을 대신한다([data-model.md §3](data-model.md#3-pushdestination)) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCaseTest.kt`
- [x] T066 [US2] 도착지 `SaveErrorGuide`를 더하고 `SAVE_FAILED`를 그리로 보낸다(T065를 통과시킨다). `PUSH_DESTINATION_TYPE_SAVE_ERROR_GUIDE` 상수와 서비스의 인코딩도 함께 넣는다. sealed 타입이라 서비스의 `when`이 같이 바뀌어야 컴파일된다. ID는 싣지 않는다([딥링크 계약 §1](contracts/push-deeplink-contract.md#1-intent-extra-키-corenavigation--activitylauncherextratagkt에-추가)) `core/domain/src/main/kotlin/team/mino/core/domain/model/PushDestination.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolvePushDestinationUseCase.kt` `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt` `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt`
- [x] T067 [P] [US2] 비공개 `openSaveErrorGuide()`를 공개 `NavHostController.navigateToSaveErrorGuide()`로 연다. 이미 안내 화면이면 아무것도 하지 않는다. `SaveErrorGuideDismisser`를 이동한 뒤에 붙이는 순서는 그대로 둔다([R-022](research.md#r-022-저장-오류-알림은-알림-탭을-거쳐-안내-화면을-연다)) `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt`
- [x] T068 [US2] `MainActivity`가 `pendingSaveErrorGuide`를 세우고 `MainShell`이 소비한다. 콜드와 웜이 같은 상태를 쓴다. 소비 표시는 이동을 모두 마친 뒤에 한다([딥링크 계약 §4](contracts/push-deeplink-contract.md#4-mainactivity--extra를-소비해-요청-홀더도착지-탭을-정한다)·[§5](contracts/push-deeplink-contract.md#5-mainshellmainnavhost--시작-탭-파라미터와-대기-탭-소비)). T066·T067에 의존 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/MainShell.kt`

### 로그인이나 온보딩으로 빠질 때

- [x] T069 [US2] `MainEntryGate.reset()`을 더하고, `SplashActivity`가 로그인 화면이나 온보딩을 열 때 도착지를 버리고 게이트를 닫는다. 로그인 화면을 연 적이 있는 채 다시 만들어지면 시작 Intent의 extra를 읽지 않고, 푸시로 열렸다가 온보딩으로 가면 태스크를 비운다([딥링크 계약 §3](contracts/push-deeplink-contract.md#3-mainentrygate-corenavigation--entry), [R-021](research.md#r-021-로그인이나-온보딩으로-빠지면-도착지를-버리고-게이트를-닫는다)) `core/navigation/src/main/java/team/mino/core/navigation/entry/MainEntryGate.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`

### 비회원이 누른 예전 공동방 알림

- [x] T070 [US2] [until:T071] `RoomListViewModelTest`에 [딥링크 계약 §6](contracts/push-deeplink-contract.md#6-저장-탭의-소비-featureroom--roomlistviewmodel) 표의 경우를 더하고 실패를 확인한다. 비회원의 `NOTIFICATION` 장소 요청이 `Http(403)`이면 로그인 요청 · 회원의 `403`과 다른 실패는 로그인을 요청하지 않음 · 로그인하면 같은 `pinId`를 다시 엶 · 알림에서 온 방과 장소는 닫으면 `NavigateToNotifications` · 방 카드에서 연 로그인은 닫아도 저장 탭에 남음 · `SavedStateHandle`로 되살려도 같은 결과(TS-023~TS-025) `feature/room/src/test/java/team/mino/feature/room/main/vm/RoomListViewModelTest.kt`
- [x] T071 [US2] 저장 탭의 로그인 처리를 장소 요청까지 넓히고, 알림에서 온 요청을 닫으면 알림 탭으로 보낸다(T070을 통과시킨다). `roomGraph`에 `onNavigateToNotifications`를 더하고 셸이 `navigateToTab(MainTab.NOTIFICATION)`에 잇는다. `errorCode`를 읽지 않는다([R-023](research.md#r-023-예전-공동방-알림의-로그인은-저장-탭이-맡고-닫으면-알림-탭으로-보낸다)). 대상이 없어졌을 때의 확인창(EC-010)은 `notifications`가 맡으므로 만들지 않는다 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListSideEffect.kt` `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt` `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`

---

## 5단계: US3 - 앱을 보고 있는 동안 알림이 도착한다

**목표**: 앱을 쓰는 중에도 앱 밖과 똑같이 시스템 알림이 뜨고, 보고 있던 화면은 그대로다.

**독립 검증**: [quickstart.md §2](quickstart.md#2-알림-표시탭-진입-확인-fr-006fr-014-유저-플로우-24) "사용 중 수신" 행(TS-015·TS-016)과 EC-013·EC-014.

코드 작업이 없다. [R-001](research.md#r-001-fcm-메시지는-data-only-페이로드를-전제한다)(data-only라 `onMessageReceived`가 상태와 무관하게 항상 불린다)과 T036의 "앱 상태를 판정하지 않는다"가 이 스토리를 성립시킨다. 별도 foreground 분기를 만드는 것이 오히려 FR-011 위반이다.

- [x] T042 [US3] 사용 중 수신 실기기 검증 — 임의 화면(장소 상세·지도·폼 입력 중)을 보는 중에 data 메시지를 보내 알림이 뜨고 화면 전환·입력 중단이 없음을 확인한다(TS-015·TS-016·SC-008). 알림 탭을 보고 있을 때 목록이 자동 갱신되지 않아도 정상이다(EC-013 — [SCR-007] 소관). TS-017(알림함에 남는다)은 알림 탭 화면(#160)이 없어 검증 불가이므로 그 사실을 기록한다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`
  - **결과(2026-09-04, 실기기)**: TS-015·TS-016·SC-008 통과 — 앱을 보고 있는 중에 알림이 떴고 보고 있던 화면은 전환·입력 중단 없이 그대로였다(FR-011·UX-001). 발송 수단은 [quickstart.md §2.0](quickstart.md#20-발송-수단)의 실사용 경로(인스타그램 재공유)로 실제 서버가 보낸 `PIN_DUPLICATED`다
  - **함께 확정된 것**: 서버가 `data`에 `type`을 싣고 그 문자열이 `PushMessageType`의 멤버와 일치한다([contracts/push-payload-contract.md §1](contracts/push-payload-contract.md#1-타입별-data-필드))
  - **미검증**: `notification` 블록 동반 여부와 `pinId` 유무는 T041이 판정한다([R-001](research.md#r-001-fcm-메시지는-data-only-페이로드를-전제한다)). TS-017·EC-013은 알림 탭 화면(#160)이 없어 볼 대상이 없다

---

## 6단계: US4 - 위치 기반 대표 알림을 받아 알림 탭으로 들어오기

**목표**: `NEARBY_PLACE_SUMMARY` 한 건이 알림 영역에 뜨고, 탭하면 알림 탭 목록으로 간다.

**독립 검증**: [quickstart.md §2](quickstart.md#2-알림-표시탭-진입-확인-fr-006fr-014-유저-플로우-24) "대표 알림" 행(TS-018·TS-019). 라우팅은 T010이 단위 테스트로 덮는다.

코드 작업이 없다. 유형 멤버(T005)와 `NotificationTab` 라우팅(T010·T011)이 기반에 있고, 알림 탭 진입은 T037·T038이 한다. 몇 건을 묶을지는 서버가 정한다(EC-016, spec §3).

- [x] T043 [US4] 대표 알림 실기기 검증 — [quickstart.md §2.0](quickstart.md#20-발송-수단)의 합성 발송으로 `NEARBY_PLACE_SUMMARY` 예시를 보내(키가 없으면 미검증으로 기록) 알림 1건이 뜨고(TS-018·SC-007) 탭하면 알림 탭 placeholder가 보이는지(TS-019) 확인한다. 개별 리마인드가 함께 오면 각각 표시되는지(EC-016)도 본다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`

---

## 7단계: US5 - 계정이 바뀌거나 끝난 기기에 이전 계정의 알림을 남기지 않기

**목표**: 세션이 끝나면 떠 있는 알림을 지우고 토큰을 버린다. 비회원이 로그인하면 같은 토큰을 새 계정으로 다시 등록한다.

**독립 검증**: [quickstart.md §3](quickstart.md#3-계정-변경-확인-us5)의 표 전부(TS-027~TS-033, EC-021·EC-024). 토큰의 상태 전이와 감시자의 판단은 T075·T077이 유닛 테스트로 덮는다.

비회원의 로그인 뒤 재등록(FR-018)은 US1의 T062가 이미 한다. 이 단계는 그것이 토큰을 버리지 않고 이루어지는지를 테스트와 검증으로 확인한다.

### 토큰 버리기 (`:core:data`)

- [x] T073 [P] [US5] `PushTokenState`와 `PushTokenStateLocalDataSource`(+`Impl`), 바인딩 모듈을 만든다. 공유 DataStore의 `push_token_state` 키를 쓰고, 값이 없으면 `IN_USE`다([data-model.md §5](data-model.md#5-등록-토큰의-상태-coredata-내부)). 형태는 `OnboardingProgressLocalDataSource`를 따른다 `core/data/src/main/java/team/mino/core/data/datasource/PushTokenStateLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PushTokenStateLocalDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/PushTokenStateDataSourceModule.kt`
- [x] T074 [P] [US5] `PushTokenProvider`에 `suspend fun deleteToken()`을 더한다. `FirebaseMessaging.deleteToken()`을 기존 `awaitDomain()`으로 기다린다. T058이 만든 Fake도 맞춘다 `core/data/src/main/java/team/mino/core/data/push/PushTokenProvider.kt` `core/data/src/main/java/team/mino/core/data/push/PushTokenProviderImpl.kt` `core/data/src/test/java/team/mino/core/data/repository/PushRegistrationRepositoryImplTest.kt`
- [x] T075 [US5] [until:T076] `PushRegistrationRepositoryImplTest`에 [data-model.md §5](data-model.md#5-등록-토큰의-상태-coredata-내부) 전이 표의 행 전부를 더하고 실패를 확인한다. `CLEAN`이면 버리지 않음 · 버리기에 실패하면 `DISCARD_PENDING`이 남음 · `DISCARD_PENDING`에서 등록하면 버린 뒤 등록하고, 버리지 못하면 등록하지 않음(EC-021) · `IN_USE`면 버리지 않고 같은 토큰으로 등록(FR-018) · 등록 중에 부른 버리기는 등록이 끝난 뒤에 돎(EC-023) · 토큰의 상태를 읽거나 쓰다가 난 `IOException`은 삼킴(R-025) `core/data/src/test/java/team/mino/core/data/repository/PushRegistrationRepositoryImplTest.kt`
- [x] T076 [US5] `PushRegistrationRepository.discardToken()`을 더하고 토큰의 상태와 `Mutex`를 구현에 넣는다(T075를 통과시킨다). 순서는 [토큰 API 계약 §2](contracts/push-token-api.md#2-데이터-흐름), 이유는 [R-019](research.md#r-019-세션이-끝나면-토큰을-버리고-버리지-못했으면-다음-등록-전에-버린다). 꾹 서버에는 요청하지 않는다(FR-015). 인터페이스의 Fake가 있는 테스트 셋도 맞춘다. T073·T074에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushRegistrationRepository.kt` `core/data/src/main/java/team/mino/core/data/repository/PushRegistrationRepositoryImpl.kt` `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt` `feature/mypage/src/test/java/team/mino/feature/mypage/main/vm/MyPageViewModelTest.kt` `core/notification/src/test/java/team/mino/core/notification/PushSessionObserverTest.kt`

### 알림 지우기와 막기 (`:core:notification`)

- [x] T077 [US5] [until:T078] `PushSessionObserverTest`에 정리의 경우를 더하고 실패를 확인한다. `None`이 되면 알림을 먼저 지우고 토큰을 버림(TS-029·TS-030) · 첫 값이 `None`이어도 함(EC-024) · `Active`에서 `Active`로 바뀌면 지우지도 버리지도 않음(TS-027·TS-028) · `LegacyPending`이면 아무것도 하지 않음 · 버리기가 끝나지 않아도 다음 변화를 받음 `core/notification/src/test/java/team/mino/core/notification/PushSessionObserverTest.kt`
- [x] T078 [US5] `PostedNotifications`와 바인딩 모듈을 만들고 `PushSessionObserver`에 세션이 끝났을 때의 정리를 넣는다(T077을 통과시킨다). T062·T076에 의존([R-017](research.md#r-017-세션과-프로필의-변화는-프로세스에-하나인-감시자가-푸시에-옮긴다)) `core/notification/src/main/java/team/mino/core/notification/PostedNotifications.kt` `core/notification/src/main/java/team/mino/core/notification/di/PostedNotificationsModule.kt` `core/notification/src/main/java/team/mino/core/notification/PushSessionObserver.kt`
- [x] T079 [US5] `onMessageReceived`가 `notify()` 직전과 직후에 세션을 확인한다. `None`이면 띄우지 않고, 직후에 `None`이 되었으면 방금 띄운 알림을 지운다. `LegacyPending`에서는 띄운다([R-020](research.md#r-020-받은-알림은-띄우기-전과-띄운-뒤에-세션을-확인한다)) `core/notification/src/main/java/team/mino/core/notification/MinoFirebaseMessagingService.kt`

---

## 8단계: US6 - 업데이트하지 않은 기존 사용자에게 업데이트 안내하기

**목표**: 배포된 구버전이 서버가 보낸 업데이트 안내를 띄우고, 누르면 알림 탭 목록을 연다.

**독립 검증**: [quickstart.md §4](quickstart.md#4-구버전의-업데이트-안내-확인-us6)(TS-034·TS-035). 안내 대상에서 빠지는지(TS-036)는 서버에 발송 기능이 생긴 뒤에만 확인할 수 있다.

코드 작업이 없다. 안내는 서버가 보내고 이미 배포된 앱이 받는다([payload 계약 §5](contracts/push-payload-contract.md)). 새 버전이 할 일인 앱 버전 전송은 US1의 T057·T059가 한다.

---

## 마무리

**목적**: 범위 가드 때문에 미뤄 둔 SSOT 문서 갱신과 결정 기록, 신규 모듈 README, 품질 게이트.

- [x] T044 [P] `modularization.md`에 `:core:notification` 항목을 더한다 — 「모듈 구성」의 `:core:analytics` 다음에 같은 형식으로("FCM — `FirebaseMessagingService`·알림 채널·딥링크 `PendingIntent` 조립. → Android Library"), 「의존성 흐름 › 그래프」에 `:core:domain`·`:core:navigation`으로 향하는 간선을 더한다([blueprint.md §헌법 준수 확인](blueprint.md), [R-004 주의](research.md#r-004-fcm-sdk-통합은-새-모듈-corenotification에-둔다)) `docs/architecture/modularization.md`
- [x] T050 [P] `core/notification/README.md`를 쓰고 `CLAUDE.md` 표에 "`core:notification` 모듈 사용·확장" 행을 더한다(헌법 [P-001]). README는 기존 core 모듈 README(예: `core/analytics/README.md`)와 같은 6절 구조를 따르되 짧게 둔다. 핵심은 §확장 규칙이다: 새 알림 유형은 `PushMessageType`(`:core:domain`)·[data-model.md §3](data-model.md#3-pushdestination) 라우팅 표·[payload 계약](contracts/push-payload-contract.md)을 고치고 이 모듈은 건드리지 않는다 / 아이콘 교체는 `PushNotificationBuilder` 한 곳 / 채널은 하나를 유지한다(FR-008). 규칙 본문을 다시 풀어쓰지 않고 spec·계약을 지목한다 `core/notification/README.md` `CLAUDE.md`
- [x] T045 [P] `error_handling.md` §3 매핑 정책 표에 "FCM Messaging SDK" 원천 행을 더한다 — 매핑 지점은 `core:data`의 `push/extension/Task.kt`(`awaitDomain`), 예외 표에는 `FirebaseNetworkException` → `Network` 한 줄([R-010 후속 문서화](research.md#r-010-firebase-messaging-sdk-예외의-도메인-매핑-지점을-새로-연다)) `docs/conventions/error_handling.md`
- [x] T046 [P] `:core:notification` 신설 ADR을 쓴다(파일명 날짜는 작성 시점). "SDK 하나를 감싸는 전용 core 모듈" 선례를 따르되 토큰 등록은 `:core:data`에 두는 경계 판단([R-004](research.md#r-004-fcm-sdk-통합은-새-모듈-corenotification에-둔다)·[R-005](research.md#r-005-토큰-조회등록은-coredata에-기존-인증-제공자-패턴을-그대로-재사용한다), [blueprint.md](blueprint.md))을 기록한다. 형식은 [docs/adr/README.md](../../adr/README.md), 작성은 `adr-writer` 스킬을 쓴다(헌법 [P-003]) `docs/adr/2026-09-04-core-notification-module.md`
- [x] T047 품질 게이트를 실행한다 — `./gradlew :core:domain:test :core:data:test :feature:splash:test :feature:profile:test :feature:room:test :app:assembleQaDebug lintDebug`. `:feature:profile`·`:feature:splash`는 T048·T049가 넓힌 `UserApiService`·`UserRemoteDataSource`의 회귀 대상이라 포함한다([ADR 2026-08-28 §결과](../../adr/2026-08-28-api-service-owned-per-server-tag.md)). `lintDebug`가 JBR 크래시로 멈추면 `-Dorg.gradle.jvmargs=-XX:-TieredCompilation`으로 재실행한다. Compose Lint 위반은 [compose-lint.md](../../conventions/compose-lint.md)대로 처리한다. 앞의 모든 작업에 의존 `core/domain/` `core/data/` `feature/splash/` `feature/profile/` `feature/room/` `app/`

- [x] T082 [P] `:core:notification`의 문서를 지금의 책임에 맞춘다. README의 구성 요소와 디렉토리 구조, 수신 흐름에 세션 감시와 일괄 삭제를 더하고, "알림 표시 전용"이라는 서술과 `research.md`의 옛 번호(`D3` 등)를 고친다. `modularization.md`의 이 모듈 항목에도 세션 감시를 한 줄 더한다 `core/notification/README.md` `docs/architecture/modularization.md`
- [ ] T083 바뀐 모듈의 빌드, Lint, 유닛 테스트를 `.sdd-android/config.yaml`의 `impl.checks`로 모두 돌린다. 대상은 `:core:domain`·`:core:data`·`:core:navigation`·`:core:notification`·`:feature:main`·`:feature:splash`·`:feature:notifications`·`:feature:room`·`:feature:mypage`(Fake만 바뀜)·`:app`이다. 고칠 것이 나오면 그 모듈 안에서 고친다. 앞의 모든 작업에 의존 `core/domain/` `core/data/` `core/navigation/` `core/notification/` `feature/main/` `feature/splash/` `feature/notifications/` `feature/room/` `feature/mypage/` `app/`

### 실기기 확인

꾹 서버와 FCM에 연결되는 네트워크와 기기가 필요하다. 환경이 갖춰지면 한 번에 하도록 여기에 모은다. 순서대로 US1, US2, US5, US6의 독립 검증이다.

- [ ] T064 [quickstart.md §1](quickstart.md#1-토큰-등록-확인-fr-001fr-005fr-017-ts-001ts-005ts-020ts-021)의 절차 1~3과 실패 주입을 다시 확인한다. 로그인 화면과 프로필 저장 전에는 요청이 없고(TS-020), 저장한 직후 `appVersion`이 실린 요청이 나간다(TS-021). 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`
- [ ] T072 [quickstart.md §2.1](quickstart.md#21-시나리오)의 "저장 오류 알림 탭"·"온보딩 중 탭"·"예전 공동방 알림"·"세션이 끝난 뒤의 시작" 행을 실기기에서 확인한다(TS-010·TS-022~TS-025·EC-018). 콜드 우회가 그대로인지 "종료 상태에서 탭" 행과 "백스택 확인"도 다시 본다. 합성 발송에 쓸 서비스 계정 키가 없으면 그 행은 미검증으로 기록한다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`
- [ ] T080 [quickstart.md §3](quickstart.md#3-계정-변경-확인-us5)의 표를 실기기에서 확인한다(TS-027~TS-033·EC-021·EC-024). 합성 발송에 쓸 서비스 계정 키가 없으면 그 행은 미검증으로 기록한다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`
- [ ] T081 [quickstart.md §4](quickstart.md#4-구버전의-업데이트-안내-확인-us6)대로 태그 `1.0.0`과 `1.0.1`의 앱에서 안내의 표시, 본문의 잘림, 탭했을 때의 도착지를 확인한다(TS-034·TS-035). 합성 발송에 쓸 서비스 계정 키가 없으면 미검증으로 기록한다. TS-036은 서버에 발송 기능이 없어 미검증으로 남긴다. 결과를 이 줄 아래에 기록한다 `docs/specs/push-notification/quickstart.md`

---

## 의존성과 실행 순서

- **셋업 → 기반 → US1 → US2 → US3 → US4 → US5 → US6 → 마무리**의 순서다. 셋업 안에서는 T003만 T002 뒤이고 나머지는 서로 독립이다.
- 기반의 두 묶음은 서로를 기다리지 않는다. 도메인 묶음(T005~T011)은 `:core:domain`이 신규 모듈을 모르므로 셋업과도 무관하게 시작할 수 있고, `:core:notification` 골격(T012·T013)은 T003·T004 뒤다.
- **US1**은 다른 스토리에 의존하지 않는다. 기반에서 필요한 것은 T013(T027이 얹을 골격)뿐이고, 도메인·데이터 작업은 기반과 무관하게 시작할 수 있다. 데이터 안에서는 매핑 지점(T016) → Provider(T017·T018)와 DTO·API·DataSource(T019 → T048 → T049)가 나란히 가고, 둘이 Repository(T023·T024)에서 만난다.
- **US2**는 기반 전체에 의존하고 US1에는 의존하지 않는다(서버 발송 수단이 있으면 독립 검증된다). 전환 계약 묶음(T029·T030·T051·T052·T031)이 나머지 네 묶음의 전제이고, 그 뒤 네 묶음은 서로 병렬이다. T036은 T034·T035·T051 뒤, T038은 T037·T052 뒤다.
- `MinoFirebaseMessagingService.kt`를 T013·T027·T036이 함께 고치므로 이 셋은 순차다.
- **US3·US4**는 코드 작업이 없고 US2의 코드 경로를 검증하므로 US2 뒤다.
- 마무리의 문서 작업(T044·T050·T045·T046)은 셋업이 끝나면 언제든 할 수 있다.

T056부터의 순서는 다음과 같다.

- **US1**: T056 → T057 → T058 → T059가 순차다. 감시자(T060 → T061 → T062 → T063)는 이 넷과 파일이 겹치지 않는다. T084 → T085는 둘이 모두 끝난 뒤다.
- **US2**: US1을 기다리지 않는다. 저장 오류(T065 → T066 → T068, T067은 T068 앞), 도착지 버리기(T069), 예전 공동방(T070 → T071)은 서로 독립이다.
- **US5**: US1에 의존한다. T076은 T059의 구현을, T078은 T062의 감시자를 넓힌다. T073·T074 → T075 → T076 → T077 → T078의 순서이고, T079는 T066과 같은 파일을 고치므로 그 뒤다.
- **US6**: 코드 작업이 없고 다른 스토리를 기다리지 않는다.
- T082는 T079 뒤, T083은 모든 코드 작업 뒤다. 실기기 확인(T064·T072·T080·T081)은 T083 뒤에 한 번에 한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
