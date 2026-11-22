---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 스플래시 화면

## 요약

앱을 실행하면 `gguk` 워드마크, 태그라인, 마스코트가 있는 스플래시를 최소 3초 보여 준다(FR-001·UX-002). 그동안 「비회원 익명 세션」을 확보하고 앱 진입 판정을 마친 뒤 온보딩이나 메인 탭으로 자동 전환한다(FR-002~FR-004). 진입 지점(세션 확보와 진입 판정)이 확보되기 전에는 어느 화면으로도 보내지 않는다. 3초가 지나면 스피너를 띄우고, 13초가 지나거나 실패하면 원인에 맞는 토스트를 띄운다. 재시도는 버튼 없이 자동으로 이어진다(FR-006~FR-010).

스플래시는 앱의 LAUNCHER인 **진입형 feature 모듈 `:feature:splash`** 다([R-001](./research.md)). 세션 확보는 만들지 않고 `anonymous-auth-session`의 `EnsureAnonymousSessionUseCase`를 호출한다([R-010](./research.md)). 이 feature가 소유하는 도메인 표면은 두 가지다. 하나는 프로필 등록 여부 조회 `ProfileRegistrationRepository.isRegistered()`이고([R-014](./research.md)), 다른 하나는 목적지 결정 `ResolveSplashEntryUseCase`다. `ResolveSplashEntryUseCase`는 등록 여부와 `onboarding-flow`가 소유한 온보딩 완료 표시를 정해진 순서로 조합한다([R-012](./research.md)·[R-017](./research.md)). 판정 기준 자체는 `onboarding-flow`가 정하고 이 feature는 소비한다([ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)). 오프라인 재실행은 판정에서 막혀 진입하지 못하며, 이 설계는 우회 경로를 두지 않는다([R-020](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(Adoptium)(`gradle/libs.versions.toml`, `build-logic/.../BuildJvm.kt`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Coroutines 1.10.2, kotlinx-serialization 1.9.0(라우트), Ktor 3.3.0(`:core:data`의 `GET /api/v1/users/me`). `:feature:splash`는 `team.mino.android.feature` 컨벤션 플러그인으로 구성한다. 이 플러그인이 `:core:navigation`·`:core:analytics`·`:core:common:*`·`:core:design-system`·`:core:domain`·`:core:error-handling`을 붙이며, `:core:data`는 의존하지 않는다
- **저장소**: 이 feature는 값을 저장하지 않는다. 익명 세션은 인증 제공자 SDK가 영속화하고(`anonymous-auth-session` 소유), 온보딩 완료 표시는 `onboarding-flow`가 소유한 로컬 값이다. 등록 여부는 매 실행 서버에 묻는다([R-003](./research.md)·[R-015](./research.md), [data-model.md](./data-model.md) §3)
- **테스트**: JUnit 4.13.2와 kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. 판정 규칙은 `:core:domain`의 `ResolveSplashEntryUseCaseTest`가, 시간 임계·재시도·안내 간격은 `:feature:splash`의 `SplashViewModelTest`가 맡는다. 등록 여부의 `401` 갈래는 `:core:data`의 `UserApiServiceTest`·`ProfileRegistrationRepositoryImplTest`가 맡는다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다. 화면 배치와 실기기 동작은 [quickstart.md](./quickstart.md)의 수동 시나리오로 확인한다
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(정상 경로에서 3초 ±0.5초 뒤 전환)은 최소 노출과 진입 지점 확보를 병렬로 띄우는 구조로 만족한다. 순서대로 이으면 두 대기 시간이 합쳐진다([R-004](./research.md)). SC-003·SC-006은 진입 지점이 확보되기 전에는 `SplashEntry`가 만들어지지 않고, 재시도 루프가 도메인 예외 수신에만 종속되지 않는다는 사실로 만족한다([R-013](./research.md)). FR-011의 "네트워크 없이 복원"은 세션 복원까지만 보장한다. 오프라인 재실행은 판정에서 막힌다([R-020](./research.md))

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 세션 계약은 `anonymous-auth-session`이, 판정 기준은 `onboarding-flow`가, 호출 순서 제약은 [ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)가 소유하고, 이 설계는 그것을 다시 정의하지 않는다. `401`의 미등록 판정은 `UserApiService.unregisteredAsNull` 한 곳에만 있고, 프로필 화면의 `getMe()`와 같은 판정을 쓴다. 프로필 값 모델은 새로 만들지 않는다([R-014](./research.md)) |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:splash`는 `:core:*`만 의존하고 `:feature:onboarding`·`:feature:main`을 모른다. 전환은 `MainLauncher`·`OnboardingLauncher` 계약으로 한다. 온보딩 완료 표시는 `:core:domain`의 `OnboardingProgressRepository` 인터페이스로만 읽는다([R-017](./research.md)). `SplashEntry`·`ProfileRegistrationRepository`·`ResolveSplashEntryUseCase`는 Kotlin JVM 모듈에 있다. `ProfileRegistrationRepositoryImpl`의 바인딩은 `:core:data`의 `repository/di/`가 갖는다. `:app`은 `:feature:splash`를 의존해 그래프에 넣을 뿐 화면도 바인딩도 갖지 않는다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-020에 있다. 뒤집힌 결정(R-002·R-005·R-009·R-011)은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘는 결정은 ADR이 기록한다. 진입 판정 소유권([ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md))과 원천별 예외 매핑([ADR 2026-08-22](../../adr/2026-08-22-domain-exception-mapping-per-source.md))이다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. 온보딩의 재개 스텝, 완료 표시의 기록, 메인 탭 상태 복원, 초대 링크 진입처럼 spec이 다른 문서에 넘긴 범위는 이 설계의 요구사항으로 끌어오지 않는다. 같은 모듈에 다른 feature가 얹은 표면은 아래 「다른 feature가 이 모듈에 얹은 표면」에 소유자와 함께 적고, 이 설계의 구성 요소로 세지 않는다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 세션 확보와 판정의 예상 가능한 실패(`Network`·`Http`·`Auth`)는 `runCatchingDomain`으로 소비하고 `DomainErrorEmitter`로 화면에 보낸다. 리프별 문구는 Route가 고른다([R-016](./research.md), [error_handling.md](../../conventions/error_handling.md)). 매핑되지 않은 실패는 CEH로 가되 재시도 루프는 끊기지 않는다([R-013](./research.md)). 시간 임계를 `withTimeout`으로 걸지 않는다([R-004](./research.md)). 온보딩 완료 표시의 로컬 조회 실패는 버그로 보고 잡지 않는다 |

## 구조

```text
feature/splash/
├── build.gradle.kts                      # mino.android.feature + kotlinx-coroutines-test
└── src/
    ├── main/
    │   ├── AndroidManifest.xml           # SplashActivity(exported, singleTop) · MAIN/LAUNCHER
    │   ├── java/team/mino/feature/splash/
    │   │   ├── SplashActivity.kt         # 유일한 public 표면
    │   │   ├── SplashShell.kt
    │   │   ├── SplashNavHost.kt
    │   │   ├── SplashDestinations.kt     # SplashMain
    │   │   └── main/
    │   │       ├── screen/
    │   │       │   ├── SplashRoute.kt
    │   │       │   ├── SplashScreen.kt
    │   │       │   └── SplashScreenPreview.kt
    │   │       └── vm/
    │   │           ├── SplashIntent.kt
    │   │           ├── SplashSideEffect.kt
    │   │           ├── SplashUiState.kt
    │   │           └── SplashViewModel.kt
    │   └── res/
    │       ├── values/strings.xml
    │       └── drawable-{mdpi,xhdpi,xxhdpi}/
    │           ├── splash_wordmark.webp
    │           └── splash_mascot.webp
    └── test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt   # 파일 안의 private fake를 쓴다

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/SplashEntry.kt
│   ├── repository/ProfileRegistrationRepository.kt
│   └── usecase/ResolveSplashEntryUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── repository/ProfileRegistrationRepositoryImpl.kt
│   ├── repository/di/ProfileRegistrationRepositoryModule.kt
│   ├── datasource/UserRemoteDataSource.kt(+Impl)    # isRegistered() — profile과 공유
│   └── network/service/UserApiService.kt            # hasProfile() — user 태그의 단일 소유자(profile)
└── test/java/team/mino/core/data/
    ├── repository/ProfileRegistrationRepositoryImplTest.kt
    ├── datasource/UserRemoteDataSourceImplTest.kt
    └── network/UserApiServiceTest.kt

settings.gradle.kts · app/build.gradle.kts           # :feature:splash 등록
```

**구조 결정**: 스플래시는 OS 런처가 Activity로 여는 독립 진입점이고 탭 셸에 들어가지 않는다. 그래서 **진입형 feature**로 둔다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). `:feature:main`의 `MainActivity`는 LAUNCHER를 갖지 않는다. 다른 feature가 스플래시를 열지 않으므로 `:core:navigation`에 `SplashLauncher`를 두지 않는다([contracts/splash-ui.md](./contracts/splash-ui.md) §1). 화면이 하나이고 진입 인자가 없어도 `SplashNavHost`를 둔다. 화면 조회 로깅이 NavHost의 백스택에 딸려 오기 때문이다([core/analytics/README.md](../../../core/analytics/README.md)). 브랜드 에셋은 이 화면에서만 쓰므로 feature가 갖는다([component-asset-placement.md](../../conventions/component-asset-placement.md), [R-007](./research.md)). 데이터 계층은 OpenAPI 태그(`user`) 단위로 묶는다. 그래서 등록 여부 조회는 별도 서비스를 두지 않고, profile이 소유한 `UserApiService`·`UserRemoteDataSource`의 멤버 하나로 둔다([core/data/README.md](../../../core/data/README.md)). 응답 본문을 도메인으로 옮기지 않으므로 이 feature 몫의 DTO와 Mapper는 없다([data-model.md](./data-model.md) §3.1).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| 매니페스트 | `feature/splash/src/main/AndroidManifest.xml` | `SplashActivity`를 `exported = true`로 두고 MAIN/LAUNCHER `intent-filter`를 단다. 앱의 LAUNCHER는 이것 하나다 | FR-001 |
| `SplashActivity` | `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` | `enableEdgeToEdge()` 후 테마와 `SplashShell`을 연다. 전환 콜백을 받아 `SplashEntry.Main`이면 `MainLauncher.launch(this, withFinish = true)`, `SplashEntry.Onboarding`이면 `OnboardingLauncher.launch(this, withFinish = true)`를 부른다. 결과를 받지 않으며 어느 스텝부터 열지 지정하지 않는다([R-008](./research.md), [contracts/splash-ui.md](./contracts/splash-ui.md) §5). 직전 탭 복원은 `:feature:main`이 맡는다 | FR-002, FR-003, FR-004, FR-010 |
| `SplashShell` · `SplashNavHost` · `SplashMain` | `feature/splash/src/main/java/team/mino/feature/splash/` | `MinoScaffold`를 열고 `TrackScreenViews`로 화면 조회를 기록한다. 그래프는 인자 없는 `SplashMain` 하나다. 셸은 인셋 패딩을 화면에 걸지 않고, 하단 인셋만 `SplashScreen`이 소비한다 | FR-001 |
| `SplashIntent` · `SplashUiState` · `SplashSideEffect` | `feature/splash/src/main/java/team/mino/feature/splash/main/vm/` | 인텐트는 화면 진입 1회의 `Start` 하나이고, 사용자 입력에서 오는 인텐트는 없다. 상태는 `isSpinnerVisible: Boolean` 하나다. 브랜드 레이어는 항상 보이므로 상태로 두지 않는다. 사이드 이펙트는 `NavigateTo(entry: SplashEntry)`와 `EntryTimedOut`(시간 임계로 대기를 접음) 둘이다. 도메인 예외의 안내는 사이드 이펙트가 아니라 `DomainErrorEmitter`로 간다([data-model.md](./data-model.md) §2) | FR-005, FR-006, FR-007, UX-001 |
| `SplashViewModel` | `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` | ① `Start`에서 작업을 한 번만 띄운다(`startJob` 가드). 최소 노출 `delay(3초)`, 진행 표시, 진입 지점 확보를 독립 코루틴으로 띄운다. 확보 값이 나오고 최소 노출이 끝난 뒤에만 `NavigateTo`를 보낸다([R-004](./research.md)). ② 진행 표시는 3초 뒤 `isSpinnerVisible = true`, 다시 10초 뒤 `false`로 바꾸고 `EntryTimedOut`을 보낸다. 확보되면 취소된다. ③ 확보는 `ensureAnonymousSession()` → `resolveSplashEntry()`를 한 시도로 묶는다. 시도는 `launchSafely { runCatchingDomain { … } }.join()`이고, 값이 나올 때까지 3초 간격으로 상한 없이 되풀이한다([R-012](./research.md)·[R-013](./research.md)·[R-020](./research.md)). ④ 실패 리프는 `emitDomainError`로 그대로 보낸다. 안내는 두 통로를 함께 세어 직전 안내로부터 10초가 지나야 다시 낸다(`claimNoticeSlot`) | FR-001, FR-002, FR-006, FR-007, FR-008, FR-009, FR-010, UX-002, UX-005, UX-006 |
| `SplashRoute` | `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt` | `LaunchedEffect`로 `Start`를 한 번 넘긴다. `NavigateTo`는 리프별 콜백으로 올린다. Launcher는 부르지 않는다([feature-navigation.md](../../architecture/feature-navigation.md)). `CollectDomainError`의 리프는 `messageResOf`로, `EntryTimedOut`은 `splash_error_temporary`로 바꾼다. `messageResOf`는 `Network`를 `splash_error_network`로, `Http`·`Auth`를 `splash_error_temporary`로 바꾼다([R-016](./research.md)). 바꾼 문구는 지금 띄울 토스트 하나로 들고, 4초(접근성 권장 시간 반영) 뒤 내린다. `SnackbarHostState`는 쓰지 않는다 | FR-007, FR-008, FR-009, UX-006, UX-007 |
| `SplashScreen` | `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt` | `SplashScreen(isSpinnerVisible, modifier, toastMessage: String?)`. 브랜드 레이어(워드마크, 태그라인, 화면 폭을 채우는 마스코트)는 상태와 무관하게 늘 그린다. 그 위에 스피너(M3 `CircularProgressIndicator`, 28dp, 중앙)와 토스트(`MinoSnackbar`, 좌우 20dp, 하단 40dp, 액션·닫기 없음)를 얹는다([R-006](./research.md)). 클릭이나 제스처를 받는 요소가 없다. 값은 Figma 대조로 정한다([figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)) | FR-001, FR-005, FR-006, UX-001, UX-003, UX-004, UX-005 |
| 문자열 · 브랜드 에셋 | `feature/splash/src/main/res/values/strings.xml` · `res/drawable-{mdpi,xhdpi,xxhdpi}/` | 태그라인 `가고 싶던 곳이 다시 떠오르게, 꾹`, 워드마크 설명, 오류 문구 `네트워크 연결을 확인해주세요`·`일시적인 오류가 발생했어요`. 워드마크와 마스코트는 WebP 두 장이다([R-007](./research.md)) | FR-001, FR-007, FR-008, FR-009, UX-007 |
| `SplashEntry` | `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt` | 이 feature가 결정하는 리프는 `Onboarding`(프로필 미등록 또는 완료 표시 없음)과 `Main`(둘 다 있음) 둘이다. 실패는 이 타입으로 표현하지 않는다. 온보딩의 재개 스텝을 가르지 않는다([R-018](./research.md)) | FR-003, FR-004 |
| `ResolveSplashEntryUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` | `suspend operator fun invoke(): SplashEntry`. `ProfileRegistrationRepository.isRegistered()`를 **먼저**, `OnboardingProgressRepository.getProgress().isCompleted`를 나중에 각각 지역 변수로 받는다. 단축 평가는 쓰지 않는다. 둘 다 참이면 `Main`, 아니면 `Onboarding`이다. 세션은 확보하지 않고, 어느 조회의 실패도 잡지 않는다([contracts/splash-entry-decision.md](./contracts/splash-entry-decision.md), [R-017](./research.md)) | FR-002, FR-003, FR-004 |
| `ProfileRegistrationRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRegistrationRepository.kt` | `suspend fun isRegistered(): Boolean`. 미등록은 `false`이고 실패가 아니다. 실패는 `MinoDomainException`으로 던진다. 미등록이면 프로필 캐시를 비운다. 세션이 확보된 뒤에만 불린다([contracts/profile-registration.md](./contracts/profile-registration.md), [R-014](./research.md)) | FR-002, FR-003, FR-004 |
| `ProfileRegistrationRepositoryImpl` · `ProfileRegistrationRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | `UserRemoteDataSource.isRegistered()`에 묻는다. `false`면 `ProfileLocalDataSource.clearProfile()`을 부르고, 등록된 경우 캐시를 건드리지 않는다. `SingletonComponent`에 `@Binds`로 바인딩한다([dependency-injection.md](../../conventions/dependency-injection.md)) | FR-003, FR-004 |
| `UserRemoteDataSource.isRegistered()` · `UserApiService.hasProfile()` | `core/data/src/main/java/team/mino/core/data/datasource/` · `network/service/UserApiService.kt` | `GET /api/v1/users/me`를 부르되 성공 본문을 역직렬화하지 않는다. `401`이면서 `USER_NOT_REGISTERED`일 때만 `false`이고, 그 판정은 `unregisteredAsNull` 하나다. 다른 `401`과 읽을 수 없는 본문은 `Http(401)` 그대로, 연결 실패는 `Network`로 올린다([R-003](./research.md), [contracts/profile-registration.md](./contracts/profile-registration.md)) | FR-003, FR-004, FR-008, FR-009 |
| `EnsureAnonymousSessionUseCase`(기존, 소비만) | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/` | 첫 서버 요청보다 먼저 세션을 확보한다. 재실행에서는 저장된 세션을 네트워크 없이 복원한다. 발급과 영속화와 Bearer 첨부는 `anonymous-auth-session`이 소유하고 이 feature는 성공과 실패만 소비한다([R-010](./research.md)) | FR-002, FR-011 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 어느 것도 이 feature가 고치지 않는다.

- `OnboardingProgressRepository.getProgress()`(`onboarding-flow` 소유): 이 설치의 로컬 값이라 지연과 실패 경로를 만들지 않는다. 실패는 버그로 보고 CEH로 간다.
- `MainLauncher`·`OnboardingLauncher`(`:core:navigation`): `OnboardingLauncher`가 어느 스텝을 열지는 온보딩이 정한다.
- `MinoSnackbar`(`:core:design-system`)·`MinoScaffold`(`:core:common:ui`): 표면을 바꾸지 않는다.

#### 다른 feature가 이 모듈에 얹은 표면

아래는 `:feature:splash`와 `SplashEntry`에 있지만 이 spec의 요구사항이 아니다(spec §3 다루지 않는 것). 이 설계는 소유하지 않고, 위 구성 요소가 이것들과 충돌하지 않는다는 것만 전제로 둔다.

- **초대 링크 진입**(`onboarding-flow`, SYS-010): App Links `intent-filter`(`https://gguk.org/r/…`), `SplashIntent.Start(inviteCode)`, `SplashEntry.InvitedRoom(roomId)`, `JoinRoomByInviteCodeUseCase`로 하는 기존 유저 자동 참여, 온보딩으로 넘기는 `EXTRA_ONBOARDING_INVITE_CODE`. App Links 계약은 [invite-link.md](../onboarding-flow/contracts/invite-link.md)가 갖는다. 스플래시 쪽 처리(`InvitedRoom`, 자동 참여)를 정의한 계약 문서는 아직 없다.
- **푸시 진입과 토큰 등록**(`push-notification`): 매니페스트의 `singleTop`, `onNewIntent`로 받는 푸시 extra, Main 전환 직전의 `MainEntryGate.markPassed()`, `SplashDeepLinkIntentFactory`의 구현과 바인딩(`feature/splash/.../di/`), 세션 확보 직후 1회 띄우는 `RegisterPushTokenUseCase`가 여기에 든다. 이 표면은 `docs/specs/push-notification`이 소유한다.

### 주요 흐름

**US1. 브랜드 노출 및 자동 전환**

1. OS 런처가 `SplashActivity`를 연다. `SplashShell` → `SplashNavHost` → `SplashRoute`가 뜨고, `SplashScreen`이 브랜드 레이어를 그린다. `SplashRoute`의 `LaunchedEffect`가 `SplashIntent.Start`를 넘긴다.
2. `SplashViewModel`이 최소 노출 3초, 진행 표시, 진입 지점 확보를 동시에 띄운다.
3. 확보 시도는 `EnsureAnonymousSessionUseCase()`로 시작한다. 최초 실행이면 세션을 발급받고, 재실행이면 네트워크 없이 복원한다. 정상 반환한 뒤에만 `ResolveSplashEntryUseCase()`로 넘어간다.
4. `ResolveSplashEntryUseCase`가 `ProfileRegistrationRepository.isRegistered()`를 먼저 부른다. `ProfileRegistrationRepositoryImpl` → `UserRemoteDataSource` → `UserApiService.hasProfile()`이 `GET /api/v1/users/me`를 보낸다. `200`이면 `true`이고, `401 USER_NOT_REGISTERED`면 `false`다. `false`면 프로필 캐시가 비워진다. 이어 `OnboardingProgressRepository.getProgress().isCompleted`를 읽고, 둘 다 참이면 `SplashEntry.Main`, 아니면 `SplashEntry.Onboarding`을 돌려준다.
5. 확보가 3초 안에 끝나면 진행 표시가 취소되어 스피너는 한 번도 뜨지 않는다. `SplashViewModel`은 최소 노출이 끝나기를 기다린 뒤 `NavigateTo(entry)`를 보낸다.
6. `SplashRoute`가 리프에 맞는 콜백을 부른다. `SplashActivity`가 `Onboarding`이면 `OnboardingLauncher`, `Main`이면 `MainLauncher`를 `withFinish = true`로 연다. 스플래시는 종료되어 뒤로가기로 돌아올 수 없다. 메인 탭은 직전 탭을 스스로 복원한다.
7. 이 과정 어디에도 사용자 입력을 받는 요소가 없어, 터치와 스와이프는 전환에 영향을 주지 않는다.

**US2. 진입 지점 확보 지연 및 실패 안내**

1. 3초가 지나도 확보되지 않으면 진행 표시가 `isSpinnerVisible = true`로 바꾼다. `SplashScreen`은 브랜드 레이어 위에 스피너를 얹고 전환하지 않는다.
2. 스피너가 뜬 뒤 10초가 더 지나도(앱 실행 기준 13초) 확보되지 않으면, 진행 표시가 스피너를 내린다. 안내 간격이 비어 있으면 `EntryTimedOut`을 보내고, `SplashRoute`가 `일시적인 오류가 발생했어요`를 띄운다.
3. 시도가 `MinoDomainException`으로 실패하면 `runCatchingDomain`이 받는다. 안내 간격이 비어 있으면 리프를 `emitDomainError`로 보낸다. `SplashRoute`의 `messageResOf`는 `Network`를 `네트워크 연결을 확인해주세요`로, `Http`·`Auth`를 `일시적인 오류가 발생했어요`로 바꾼다. 세션 확보 실패든 등록 여부 조회 실패든 같은 규칙이다(EC-004). 토스트는 하단 40dp에 4초 동안 뜬다.
4. 실패한 판정으로 임의 분기하지 않는다. `SplashEntry`가 만들어지지 않았으므로 `SplashViewModel`은 3초 뒤 세션 확보부터 다시 시도한다. 매핑되지 않은 실패는 CEH가 받지만, 시도 작업은 완료되므로 루프는 이어진다. 재시도 버튼은 없다.
5. 실패가 이어지는 동안 안내는 두 통로를 합쳐 10초에 한 번만 나간다.
6. 오프라인 재실행이면 세션은 복원되지만 등록 여부 조회가 `Network`로 실패해 같은 루프에 머문다. 네트워크가 돌아와 시도가 성공하면, 떠 있는 토스트와 무관하게 US1의 5~6단계로 바로 전환한다.

### 호출자 계약 대조

`anonymous-auth-session`이 세션을 소비하는 진입 화면에 요구하는 호출자 계약 C-1~C-8과 이 설계의 대응이다. 계약의 본문은 그 feature가 소유한다.

| # | 호출자 계약 | 이 설계의 대응 | 판정 |
|---|---|---|---|
| C-1 | 첫 Mino 서버 요청보다 먼저 호출 | 한 시도 안에서 `ensureAnonymousSession()`이 `resolveSplashEntry()`보다 먼저 끝난다(FR-002) | 충족 |
| C-2 | 정상 반환 전 전환 금지 | `NavigateTo`는 `SplashEntry`가 나온 뒤에만 나간다(FR-010, SC-006) | 충족 |
| C-3 | 실패하면 화면에 머물고 조작 없이 재호출 | 3초 간격 자동 재시도, 사용자 인텐트 없음(FR-010, UX-001) | 충족 |
| C-4 | 재시도 횟수 상한 없음 | `while (true)` 루프 | 충족 |
| C-5 | 재시도 루프를 도메인 예외 수신에만 종속시키지 않음 | 시도를 `launchSafely`로 띄우고 완료만 기다린다([R-013](./research.md)) | 충족 |
| C-6 | `Network`와 `Auth`를 서로 다른 안내로 | `messageResOf`의 두 갈래(FR-008 / FR-009) | 충족 |
| C-7 | 지연은 진행 표시, 임계 초과는 `Auth` 안내로 합류 | 3초 스피너 / 13초 `EntryTimedOut` → 일시적 오류(FR-006, FR-007) | 충족 |
| C-8 | 정상 속도에선 세션 확보 표현 미노출 | 확보 즉시 진행 표시 취소(UX-005) | 충족 |

이 화면이 기다리는 것은 세션만이 아니라 진입 지점(세션과 판정)이다. 판정의 대기와 재시도도 위 계약의 형태를 그대로 따른다([R-020](./research.md)).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T08:16:36.932Z(목록) · 2026-11-22T08:16:40.750Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/users/me` PH_getMe |

계약의 본문은 `contracts/`에 있다. 등록 여부 조회와 서버 응답 대응은 [profile-registration.md](./contracts/profile-registration.md)가, 진입 판정 규칙과 호출 순서는 [splash-entry-decision.md](./contracts/splash-entry-decision.md)가, 화면, 매니페스트, MVI, 전환, 재시도는 [splash-ui.md](./contracts/splash-ui.md)가 다룬다. 세션 발급은 이 서버 문서에 없는 것이 정상이다. 발급 주체가 인증 제공자다([R-010](./research.md)).

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
