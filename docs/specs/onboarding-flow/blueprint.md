---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 앱 온보딩 플로우 (Onboarding Flow)

## 요약

온보딩은 `프로필 설정` → `공동방 생성` → `친구 초대` → `공유 방법 튜토리얼` 순서로 앞으로만 흐르고(FR-001·FR-006·FR-007), 공동방을 만든 사용자에게만 친구 초대를 보여 준다(FR-003·FR-004). 스텝을 옮길 때마다 진행 상태를 이 설치에 기록하고, 홈으로 나갈 때 완료 표시를 남긴다(FR-024). 다시 켜면 마지막 스텝에서 이어 가며(FR-023), 완료 표시가 있는 설치에서는 온보딩을 열지 않는다(FR-021·FR-022).

이 플로우는 **진입형 feature 모듈 `:feature:onboarding`** 이다([R-001](./research.md)). 스플래시가 `:core:navigation`의 `OnboardingLauncher`로 열고, 온보딩은 결과를 돌려주지 않고 끝에서 스스로 `MainLauncher`로 홈을 연다([R-019](./research.md)). 네 스텝 중 프로필 설정과 공동방 생성은 `:feature:profile`·`:feature:roomform`의 화면이다. 온보딩은 그 둘을 `ProfileLauncher`·`RoomFormLauncher`로 결과를 받는 형태로 열고, 직접 그리는 화면은 친구 초대와 튜토리얼 둘뿐이다([R-002](./research.md)). 위임 스텝 동안에는 빈 릴레이 화면에 머무른다([R-005](./research.md)).

스텝 전이 규칙은 Activity 스코프의 `OnboardingFlowViewModel` 하나가 소유하고, `OnboardingActivity`는 결과 수신 등록과 Launcher 호출만 한다([R-003](./research.md)). 진행 상태는 `:core:data`의 공유 Preferences DataStore에 두고 `OnboardingProgressRepository`로 연다([R-007](./research.md)). 스플래시는 같은 저장소의 완료 표시를 `ResolveSplashEntryUseCase`에서 함께 읽는다([R-024](./research.md)). 초대 링크는 진입 시 `POST /api/v1/rooms/{roomId}/invitations`로 코드를 받아 `InviteLinkBuilder`가 조립한다([R-021](./research.md)·[R-011](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01, `HorizontalPager` 포함), Navigation Compose 2.9.5(type-safe Route), Hilt 2.59.2, Ktor 3.3.0(kotlinx-serialization 1.9.0), Coroutines 1.10.2. `:feature:onboarding`은 `mino.android.feature` 컨벤션 플러그인으로 구성하고, 모듈 자체가 더하는 의존은 `testImplementation(libs.kotlinx.coroutines.test)` 하나다. `:core:data`는 의존하지 않는다
- **저장소**: 온보딩 진행 상태는 `:core:data`의 공유 `DataStore<Preferences>`(androidx-datastore-preferences 1.2.1)에 둔다. 새 DataStore 파일을 만들지 않는다([R-007](./research.md), [data-model.md](./data-model.md) §4.1). 초대 코드는 서버가 멱등으로 돌려주므로 저장하지 않는다([R-021](./research.md))
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. Compose UI 테스트는 두지 않는다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:onboarding`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36. 세로 방향만 다룬다(spec §4)
- **성능 목표와 제약**: SC-001(스텝 전환 조작 3회 이내)과 SC-005(튜토리얼 어디서든 2회 이내 홈 도달)는 조작 횟수 목표이므로, 화면 구성이 그 횟수를 넘기지 않는 것으로 만족하고 계측 장치를 두지 않는다. SC-003·SC-004·SC-008·SC-009는 전이 표와 진행 상태 기록으로 만족한다. SC-002(프로필·개인방 없이 홈 도달 0건)는 프로필 저장 성공만 다음 스텝을 여는 것과 서버의 개인방 생성으로 만족한다([R-027](./research.md)). SC-006(튜토리얼 중 저장·외부 앱 0건)은 튜토리얼에 도메인 호출이 없는 것으로 만족한다. SC-007(완주율)은 분석 이벤트가 필요하고 spec §3이 범위 밖으로 두었다. 초대 링크 확보에는 네트워크가 필요하다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 스텝 전이 규칙의 출처는 [onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md) §2.4의 전이 표 하나이고, `OnboardingFlowViewModel`은 그 표를 옮길 뿐이다. 스텝을 여는 지시는 `entryEffect` 한 곳에서 나와 진입 경로와 재개 경로가 같은 사본을 본다. 재개 판정은 `ResolveOnboardingStepUseCase`, 진입 화면 판정은 `ResolveSplashEntryUseCase`, 링크 호스트는 `InviteLinkBuilderImpl`, DataStore 키는 `OnboardingProgressLocalDataSourceImpl`이 각각 하나만 갖는다. 두 위임 화면의 내부 규칙은 이 문서에 옮기지 않는다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:onboarding`은 다른 `:feature:*`를 의존하지 않는다. 프로필·공동방 폼·메인과는 `ProfileLauncher`·`RoomFormLauncher`·`MainLauncher` 세 계약으로만 만나고, 스플래시는 `OnboardingLauncher`로 이 모듈을 연다. `:core:domain`의 모델·Repository·UseCase·`InviteLinkBuilder`는 순수 Kotlin이고 링크 호스트를 모른다([ADR 2026-08-24](../../adr/2026-08-24-invite-link-assembly-domain-interface.md)). 바인딩은 구현을 가진 모듈의 `di/`에 둔다(`:core:data`의 Repository 2·DataSource 2·`InviteLinkBuilder`, `:feature:onboarding`의 Launcher) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-028에 있고, 뒤집힌 R-009·R-010은 취소선과 함께 남아 있다. 다른 feature를 구속하는 결정 셋은 ADR로 기록되어 있다. 초대 링크 조립([ADR 2026-08-24](../../adr/2026-08-24-invite-link-assembly-domain-interface.md)), 토스트 소유자([ADR 2026-08-24](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md)), 앱 진입 화면 판정([ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md))이다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 프로필·공동방 폼의 입력 규칙, 초대 링크의 형식과 수신, 홈 구성처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않았다. 이 모듈에 이미 들어와 있는 초대 딥링크 자동 참여 경로는 이 spec이 근거를 주지 않으므로 설계에 넣지 않고, 아래 「이 spec 밖의 표면」에 전제로만 적는다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 초대 링크 확보의 실패(`Network`·`Http`·`Auth`)는 `MinoDomainException`으로 올라오고, `InviteViewModel`이 `runCatchingDomain`·`onDomainFailure`로 받아 `DomainErrorEmitter`로 보낸다. 리프는 새로 만들지 않는다([ADR 2026-08-28](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)). 진행 상태 저장의 실패는 버그이므로 잡지 않고 `launchSafely`의 CEH로 보낸다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
└── OnboardingLauncher.kt              # 진입 계약. 진입 인자·결과가 없다

feature/onboarding/
├── build.gradle.kts                   # mino.android.feature
└── src/
    ├── main/
    │   ├── AndroidManifest.xml        # OnboardingActivity(exported=false)
    │   ├── java/team/mino/feature/onboarding/
    │   │   ├── OnboardingActivity.kt
    │   │   ├── OnboardingShell.kt
    │   │   ├── OnboardingNavHost.kt
    │   │   ├── OnboardingDestinations.kt          # OnboardingRelay · OnboardingInvite(roomId) · OnboardingTutorial
    │   │   ├── di/
    │   │   │   ├── OnboardingLauncherImpl.kt
    │   │   │   └── OnboardingNavigationModule.kt
    │   │   ├── flow/vm/
    │   │   │   ├── OnboardingFlowIntent.kt
    │   │   │   ├── OnboardingFlowSideEffect.kt
    │   │   │   ├── OnboardingFlowUiState.kt
    │   │   │   └── OnboardingFlowViewModel.kt
    │   │   ├── relay/screen/OnboardingRelayScreen.kt
    │   │   ├── invite/
    │   │   │   ├── component/InviteIllustration.kt
    │   │   │   ├── screen/InviteRoute.kt · InviteScreen.kt · InviteScreenPreview.kt
    │   │   │   └── vm/InviteIntent.kt · InviteSideEffect.kt · InviteUiState.kt · InviteViewModel.kt
    │   │   └── tutorial/
    │   │       ├── component/TutorialExampleImage.kt · TutorialMascot.kt · TutorialStepBadge.kt
    │   │       ├── model/TutorialStep.kt
    │   │       └── screen/TutorialRoute.kt · TutorialScreen.kt · TutorialScreenPreview.kt
    │   └── res/
    │       ├── drawable-{m,x,xx}hdpi/
    │       │   ├── invite_illustration.webp
    │       │   ├── tutorial_example_step_1~5.webp
    │       │   └── tutorial_mascot_step_1~5.webp
    │       └── values/strings.xml
    └── test/java/team/mino/feature/onboarding/
        ├── fake/FakeOnboardingProgressRepository.kt
        └── flow/vm/OnboardingFlowViewModelTest.kt

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/OnboardingStep.kt
│   ├── model/OnboardingProgress.kt
│   ├── repository/OnboardingProgressRepository.kt
│   ├── repository/RoomInvitationRepository.kt     # 이 feature는 issueInviteCode만 쓴다
│   ├── invite/InviteLinkBuilder.kt
│   ├── usecase/ResolveOnboardingStepUseCase.kt
│   ├── usecase/GetInviteLinkUseCase.kt
│   └── usecase/ResolveSplashEntryUseCase.kt       # 스플래시 소유. 완료 표시를 함께 읽는다
└── test/kotlin/team/mino/core/domain/usecase/
    ├── ResolveOnboardingStepUseCaseTest.kt
    ├── GetInviteLinkUseCaseTest.kt
    └── ResolveSplashEntryUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── datasource/OnboardingProgressLocalDataSource.kt(+Impl)
│   ├── datasource/OnboardingProgressEntry.kt
│   ├── datasource/InvitationRemoteDataSource.kt(+Impl)
│   ├── datasource/di/OnboardingDataSourceModule.kt
│   ├── datasource/di/InvitationDataSourceModule.kt
│   ├── network/service/InvitationApiService.kt    # invitation 태그의 단일 소유자
│   ├── network/dto/response/InvitationResponse.kt
│   ├── repository/OnboardingProgressRepositoryImpl.kt
│   ├── repository/RoomInvitationRepositoryImpl.kt
│   ├── repository/di/OnboardingProgressRepositoryModule.kt
│   ├── repository/di/RoomInvitationRepositoryModule.kt
│   └── invite/InviteLinkBuilderImpl.kt · invite/di/InviteLinkModule.kt
└── test/java/team/mino/core/data/
    ├── repository/OnboardingProgressRepositoryImplTest.kt
    ├── repository/RoomInvitationRepositoryImplTest.kt
    └── invite/InviteLinkBuilderImplTest.kt

core/design-system/src/main/java/team/mino/core/designsystem/component/
├── pagination/                        # MinoPaginationDots · MinoPaginationDotsDefaults · PaginationDotsPreview · token/PaginationDotsTokens
└── topnavigation/                     # MinoTopNavigation(텍스트 액션 / 아이콘 액션 두 오버로드) · MinoTopNavigationDefaults

core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/
└── MinoScaffold.kt                    # 스낵바 호스트가 MinoSnackbar를 하단 여백 위에 그린다

feature/splash/src/main/java/team/mino/feature/splash/
└── SplashActivity.kt                  # 온보딩 진입을 OnboardingLauncher로 연다

settings.gradle.kts · app/build.gradle.kts   # :feature:onboarding 등록
```

**구조 결정**: 온보딩은 탭 셸의 그래프에 들어가는 화면이 아니다. Activity로 따로 열리고 바텀 네비게이션을 노출하지 않으므로(FR-005) **진입형 feature**로 두고, `OnboardingActivity`·`OnboardingShell`·`OnboardingNavHost`·`di/`(Launcher) 골격을 모두 갖는다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). feature 사이의 전환은 [feature-navigation.md](../../architecture/feature-navigation.md)를 따른다. 플로우의 상태(`flow/vm/`)는 화면 패키지와 따로 둔다. 스텝 머신은 화면 하나가 아니라 Activity 전체의 상태이기 때문이다([R-003](./research.md)). 튜토리얼은 ViewModel을 두지 않는다([R-013](./research.md)). 초대 코드 발급은 `invitation` 태그의 엔드포인트라 `InvitationApiService`가 맡고, 도메인 계약은 관심사 단위인 `RoomInvitationRepository`로 두어 `RoomRepository`를 넓히지 않는다([R-022](./research.md), [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md), [core/data/README.md](../../../core/data/README.md)). `Pagination/Dots`와 `Top Navigation`은 Figma 디자인 시스템 컴포넌트라 `:core:design-system`이 소유하고, 튜토리얼과 친구 초대의 그림은 이 feature만 쓰므로 `:feature:onboarding`이 갖는다([R-015](./research.md)·[R-025](./research.md)·[R-016](./research.md), [component-asset-placement.md](../../conventions/component-asset-placement.md)). 토스트의 모양과 위치는 `MinoScaffold`가 소유한다([R-017](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `OnboardingLauncher` | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/OnboardingLauncher.kt` | 다른 feature가 온보딩을 여는 유일한 계약이다. 어느 스텝부터 열지는 호출자가 아니라 저장된 진행 상태가 정하므로 이 spec의 진입 인자는 없고, 결과도 돌려주지 않는다([launcher 계약](./contracts/onboarding-launcher.md) §2·§3) | FR-001, FR-023 |
| `OnboardingLauncherImpl` · `OnboardingNavigationModule` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/di/` | `OnboardingActivity`를 여는 Intent를 만든다. `ActivityRetainedComponent`에 `@Binds`로 바인딩한다([dependency-injection.md](../../conventions/dependency-injection.md)) | FR-001 |
| `SplashActivity`(스플래시 소유, 진입 배선만) | `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` | 진입 판정이 `Onboarding`이면 `onboardingLauncher.launch(this, withFinish = true)`로 온보딩을 연다. 프로필 화면을 직접 열지 않는다([R-023](./research.md)) | FR-001, FR-021, FR-022 |
| `OnboardingActivity` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` | 프로필·공동방 폼을 `resultLauncher`로 연다. 프로필은 `EXTRA_PROFILE_ENTRY_POINT = PROFILE_ENTRY_POINT_ONBOARDING`, 공동방 폼은 `EXTRA_ROOM_FORM_ONBOARDING = true`를 싣는다. 프로필 결과는 `RESULT_OK`만 `ProfileSaved`로 옮긴다. 공동방 폼 결과는 `created`(+`roomId`) → `RoomCreated`, `skipped` → `RoomFormSkipped`, 그 밖은 `RoomFormCanceled`로 옮긴다. 홈은 `mainLauncher.launch(this, withFinish = true)`로 연다. 공유 시트는 `ACTION_SEND` + `createChooser`로 열고 결과를 읽지 않는다. 셸의 뒤로가기 신호를 받으면 `moveTaskToBack(true)`를 부른다. `setResult`는 부르지 않는다 | FR-002, FR-003, FR-004, FR-005, FR-007, FR-011, FR-019, FR-021, UX-002 |
| `OnboardingShell` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` | `MinoScaffold`를 `bottomBar` 없이 열고 `TrackScreenViews`로 화면 조회를 기록한다. `OnboardingFlowSideEffect`의 수집기는 여기 하나다. 그래프 이동은 `navController`로 직접 하고, Activity만 할 수 있는 일은 콜백으로 올린다. 그래프 이동은 언제나 `popUpTo(현재) { inclusive = true }`를 동반해 앞 스텝이 백스택에 남지 않는다([R-006](./research.md)). 첫 컴포지션에서 `Start`를 보낸다. 루트 `BackHandler`는 앱을 백그라운드로 보내는 콜백을 부른다 | FR-005, FR-006, FR-007, FR-023, UX-005 |
| `OnboardingNavHost` · `OnboardingRelay` · `OnboardingInvite(roomId: String)` · `OnboardingTutorial` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt` · `OnboardingDestinations.kt` | 그래프는 세 Route이고 시작 목적지는 `OnboardingRelay`다. 그래프 안에는 `navigate` 호출이 없고, 화면은 조작만 올린다. `OnboardingInvite`의 인자는 `roomId` 하나이며 화면으로 드릴링하지 않는다 | FR-001, FR-004 |
| `OnboardingRelayScreen` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/relay/screen/OnboardingRelayScreen.kt` | 위임 스텝 동안 배경만 그린다. 상태가 없다([R-005](./research.md)) | FR-001, FR-005 |
| `OnboardingFlowUiState` · `OnboardingFlowIntent` · `OnboardingFlowSideEffect` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/` | 상태는 `isLoading`·`step: OnboardingStep`·`createdRoomId`를 든다. 진행률 필드는 없다. 인텐트는 `Start`·`ProfileSaved`·`RoomCreated(roomId)`·`RoomFormSkipped`·`RoomFormCanceled`·`InviteClosed`·`TutorialFinished`이고, 시간 경과로 발화하는 값과 프로필 건너뛰기에 해당하는 값이 없다. 사이드 이펙트는 `LaunchProfile`·`LaunchRoomForm`·`NavigateToInvite(roomId)`·`NavigateToTutorial`·`NavigateToHome`이다([화면 계약](./contracts/onboarding-flow-ui.md) §2) | FR-002, FR-003, FR-004, FR-019, UX-005, UX-006 |
| `OnboardingFlowViewModel` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt` | 전이 표([화면 계약](./contracts/onboarding-flow-ui.md) §2.4)를 옮긴다. ① `Start`는 한 번만 진행 상태를 읽고 `ResolveOnboardingStepUseCase`로 재개 스텝을 정해 연다. ② 모든 전이는 저장이 끝난 뒤에 스텝과 사이드 이펙트를 움직인다. ③ 현재 스텝이 표의 왼쪽 칸과 같고 앞선 전이가 끝났을 때만 처리해 연타를 버린다. ④ `RoomCreated`는 방 id를 먼저 기록한다. ⑤ `RoomFormCanceled`는 저장 없이 폼을 다시 연다([R-020](./research.md)). ⑥ `TutorialFinished`는 한 번만 받아 `markCompleted()`를 기록한 뒤 `NavigateToHome`을 보낸다. 저장 실패는 잡지 않는다 | FR-001, FR-002, FR-003, FR-004, FR-019, FR-021, FR-023, FR-024, UX-001, UX-002, UX-005 |
| `InviteUiState` · `InviteIntent` · `InviteSideEffect` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/vm/` | 상태는 `isLoading`·`inviteLink: String?`이고 버튼 활성 여부를 들지 않는다. 인텐트는 `Load`·`ShareLink`·`CopyLink`다. [X]는 스텝을 넘기는 조작이라 여기 없다. 사이드 이펙트는 링크를 실은 `ShareInviteLink(link)`·`CopyInviteLink(link)`이고 네비게이션이 없다([화면 계약](./contracts/onboarding-flow-ui.md) §3) | FR-011, FR-012, UX-002 |
| `InviteViewModel` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/vm/InviteViewModel.kt` | `SavedStateHandle`에서 `roomId`를 복원하고, `Load`에서 `GetInviteLinkUseCase`를 한 번 부른다. 이미 확보했거나 요청 중이면 다시 부르지 않는다. 확보 실패는 알리지 않고 `inviteLink = null`로 둔다. 링크 없이 액션이 눌리면 마지막 실패를 `emitDomainError`로 보낸 뒤 다시 확보한다. 스스로 재시도 루프를 돌지 않는다([R-012](./research.md)) | FR-008, FR-011, FR-012, UX-002 |
| `InviteRoute` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt` | `Load`를 보내고 사이드 이펙트를 받는다. 공유는 콜백으로 올리고, 복사는 클립보드에 쓴 뒤 같은 코루틴에서 복사 완료 토스트를 띄운다. 토스트와 실패 안내는 `LocalSnackbarHostState`로 띄우되, 앞선 표시를 취소하고 바꿔 띄운다. 도메인 실패는 `CollectDomainError`로 받아 문구 하나로 알린다([invite 계약](./contracts/invite-link.md) §5) | FR-011, FR-012, UX-003 |
| `InviteScreen` · `InviteIllustration` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/` | 위에서 아래로 상단 바(제목 없음, 우측 [X] 아이콘 액션), 제목, 일러스트, 본문, `MinoActionArea`([친구 초대하기]·[초대 링크 복사])를 놓는다. 상태를 받지 않아 두 액션은 언제나 활성이다. 뒤로가기 버튼·참여자 목록·건너뛰기·진행 표시를 그리지 않는다 | FR-006, FR-009, FR-010, FR-011, FR-012, FR-013, UX-002, UX-006 |
| `TutorialStep` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/model/TutorialStep.kt` | 다섯 스텝의 enum이다. 값마다 안내 문구·예시 이미지·캐릭터를 함께 들고, 번호는 선언 순서에서 나온다. 한 값이 네 요소를 함께 들어 서로 다른 스텝을 가리키는 조합이 생기지 않는다 | FR-014, UX-004 |
| `TutorialRoute` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialRoute.kt` | `rememberPagerState(pageCount = 5)`를 들고 ViewModel을 두지 않는다. dot 탭은 `animateScrollToPage`로 옮긴다([R-014](./research.md)). `BackHandler(enabled = currentPage > 0)`가 한 장 앞으로 옮기고, 첫 장에서는 꺼져 셸의 핸들러로 넘어간다. 페이지 위치는 저장하지 않는다 | FR-007, FR-016, FR-019 |
| `TutorialScreen` · `TutorialStepBadge` · `TutorialExampleImage` · `TutorialMascot` | `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/` | 상단 바(제목 `튜토리얼`, 1~4장에서만 [건너뛰기]), `HorizontalPager`의 장(번호 배지·안내 문구·예시 이미지·캐릭터), `MinoPaginationDots`, 마지막 장에서만 `MinoActionArea`의 `꾹 시작하기`를 놓는다. 상단 액션과 하단 CTA는 현재 페이지 하나에서 갈린다. [건너뛰기]와 CTA는 같은 `onFinish`를 부른다. 이미지와 캐릭터에는 클릭 처리를 붙이지 않는다 | FR-014, FR-015, FR-016, FR-017, FR-018, FR-019, FR-020, UX-004, UX-006 |
| 문자열 리소스 · 이미지 에셋 | `feature/onboarding/src/main/res/` | 친구 초대 제목·본문·버튼·복사 완료 토스트(`클립 보드에 초대링크가 복사되었어요`)·링크 확보 실패 문구, 튜토리얼 제목·[건너뛰기]·`꾹 시작하기`·스텝 안내 5종을 둔다. 이미지는 WebP 3밀도로 둔다([ADR 2026-08-19](../../adr/2026-08-19-raster-image-placement-and-format.md)) | FR-009, FR-012, FR-014, FR-018 |
| `OnboardingStep` · `OnboardingProgress` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `OnboardingStep`은 `PROFILE`·`ROOM_FORM`·`INVITE`·`TUTORIAL`이다. 완료는 스텝이 아니라 `OnboardingProgress.isCompleted`가 든다. 이 spec이 쓰는 필드는 `lastStep`·`createdRoomId`·`isCompleted`다([data-model.md](./data-model.md) §2) | FR-022, FR-023, FR-024 |
| `OnboardingProgressRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/OnboardingProgressRepository.kt` | 이 spec이 쓰는 표면은 `getProgress()`·`setCurrentStep(step)`·`setCreatedRoomId(roomId)`·`markCompleted()`다. 실패는 버그로 전파한다([progress 계약](./contracts/onboarding-progress.md) §1) | FR-021, FR-022, FR-023, FR-024 |
| `ResolveOnboardingStepUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCase.kt` | `invoke(progress): OnboardingStep`. 저장된 마지막 스텝을 돌려주되, `INVITE`인데 `createdRoomId`가 없으면 `TUTORIAL`로 낮춘다([R-004](./research.md), [progress 계약](./contracts/onboarding-progress.md) §3) | FR-004, FR-023 |
| `ResolveSplashEntryUseCase`(스플래시 소유, 판정 기준은 이 spec) | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` | `isRegistered()`를 먼저 부르고 이어 완료 표시를 읽는다. 둘 다 참일 때만 `SplashEntry.Main`, 아니면 `SplashEntry.Onboarding`이다. 호출 순서 제약은 [ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)가 정한다([R-024](./research.md)) | FR-021, FR-022 |
| `RoomInvitationRepository.issueInviteCode` · `InviteLinkBuilder` · `GetInviteLinkUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/` (`repository/`·`invite/`·`usecase/`) | `issueInviteCode(roomId): String`은 6자 코드를 돌려준다. `InviteLinkBuilder.build(inviteCode): String`은 호스트를 모르는 인터페이스다. `GetInviteLinkUseCase.invoke(roomId): String`은 둘을 이어 완성된 링크를 낸다. 실패는 `MinoDomainException`으로 올린다([invite 계약](./contracts/invite-link.md) §2~§4) | FR-008 |
| `OnboardingProgressLocalDataSource`(+`Impl`) · `OnboardingProgressEntry` · `OnboardingDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | 공유 DataStore의 `onboarding_last_step`·`onboarding_created_room_id`·`onboarding_completed` 키를 읽고 쓴다. 읽기는 한 스냅샷에서 한다. 스텝은 enum 이름 문자열로 담는다([data-model.md](./data-model.md) §4.1) | FR-022, FR-023, FR-024 |
| `OnboardingProgressRepositoryImpl` · `OnboardingProgressRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | 엔트리를 도메인 모델로 바꾼다. 모르는 스텝 이름이나 빈 값은 `PROFILE`로 읽는다 | FR-022, FR-023, FR-024 |
| `InvitationApiService.issueInvitation` · `InvitationResponse` | `core/data/src/main/java/team/mino/core/data/network/` | `POST /api/v1/rooms/{roomId}/invitations`를 부르고 `MinoResponse<T>` 봉투를 벗겨 `InvitationResponse(code)`를 돌려준다([invite 계약](./contracts/invite-link.md) §1) | FR-008 |
| `InvitationRemoteDataSource`(+`Impl`) · `InvitationDataSourceModule` · `RoomInvitationRepositoryImpl` · `RoomInvitationRepositoryModule` | `core/data/src/main/java/team/mino/core/data/datasource/` · `repository/` | DataSource는 `InvitationApiService`에 위임만 하고 DTO를 돌려준다. Repository는 응답에서 `code`만 꺼내고 캐시하지 않는다([core/data/README.md](../../../core/data/README.md)) | FR-008 |
| `InviteLinkBuilderImpl` · `InviteLinkModule` | `core/data/src/main/java/team/mino/core/data/invite/` | 모든 flavor에서 `https://gguk.org/r/{code}`를 만든다. 호스트를 바꿀 자리는 이 파일 하나다([R-028](./research.md)) | FR-008 |
| `MinoPaginationDots` · `MinoPaginationDotsDefaults` · `PaginationDotsTokens` | `core/design-system/src/main/java/team/mino/core/designsystem/component/pagination/` | `MinoPaginationDots(count, selectedIndex, modifier, onDotClick: ((Int) -> Unit)?, colors)`. 현재 인덱스 하나만 선택으로 그리고, `onDotClick`이 있으면 선택 그룹 시맨틱을 붙인다([design-system 계약](./contracts/design-system-additions.md) §2) | FR-015, FR-016 |
| `MinoTopNavigation` | `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/MinoTopNavigation.kt` | 두 오버로드다. 텍스트 액션은 `MinoTopNavigation(title, modifier, onBackClick, actionLabel: String?, onActionClick)`이고, 아이콘 액션은 `MinoTopNavigation(title, actionIcon: ImageVector, actionIconContentDescription, onActionClick, modifier, onBackClick)`이다. 텍스트와 아이콘이 함께 그려지지 않는다. 온보딩 화면은 `onBackClick`을 넘기지 않아 뒤로가기를 그리지 않는다([R-025](./research.md)) | FR-006, FR-013, FR-017, FR-018 |
| `MinoScaffold` | `core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/MinoScaffold.kt` | `LocalSnackbarHostState`를 내리고, 스낵바 호스트가 `MinoSnackbar`를 하단 여백 위에 그린다. 내비게이션 바가 없는 기기는 40dp, 있는 기기는 인셋 + 35.5dp다([ADR 2026-08-24](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md)) | UX-003 |
| `MinoActionArea`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/actionarea/` | 친구 초대의 두 액션과 튜토리얼 마지막 장의 CTA를 그린다. 표면은 바꾸지 않는다 | FR-011, FR-012, FR-018 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다.

- `ProfileLauncher`(`:feature:profile`): 온보딩 진입에서 건너뛰기가 없고, 저장이 성공하면 `RESULT_OK`로 닫힌다(FR-002). 저장 요청을 받은 서버가 개인방을 함께 만든다([R-027](./research.md)).
- `RoomFormLauncher`(`:feature:roomform`): 온보딩 진입에서 [건너뛰기]를 노출하고, 결과를 `created`(+`roomId`)·`skipped`로 돌려준다(FR-003·FR-004).
- 두 위임 화면의 온보딩 진입에서 시스템 뒤로가기는 지금 아무 반응도 하지 않는다. FR-007은 이 두 지점에서도 `앱을 백그라운드로`를 요구한다. 두 화면의 뒤로가기는 각자의 spec이 소유하므로 이 설계는 바꾸지 않는다([R-026](./research.md), [research.md 열린 항목](./research.md#열린-항목) A).
- `MainLauncher`(`:feature:main`): 홈 탭을 열고 바텀 네비게이션을 노출한다(FR-005·FR-019).

**이 spec 밖의 표면**: 이 모듈에는 초대 딥링크로 들어온 신규 사용자를 프로필 저장 직후 자동 참여시키는 경로가 이미 들어와 있다. `EXTRA_ONBOARDING_INVITE_CODE`, `OnboardingFlowIntent.Start(pendingInviteCode)`, `OnboardingFlowUiState.invitedRoomId`, `OnboardingFlowSideEffect.NavigateToHomeWithRoom`, `OnboardingProgress.invitedRoomId`(`onboarding_invited_room_id` 키), `JoinRoomByInviteCodeUseCase`, `RoomInvitationRepository.previewInvitation`·`joinRoom`이 그것이다. spec §3은 초대 링크의 수신과 참여 절차를 [SYS-010]의 몫으로 넘겼으므로 이 설계는 그 경로를 정하지 않는다. 이 문서의 구성 요소를 고칠 때 그 경로를 지우거나 바꾸지 않는다.

### 주요 흐름

**US1. 온보딩을 처음부터 끝까지 밟는다**

1. 스플래시의 `ResolveSplashEntryUseCase`가 `Onboarding`을 돌려주면 `SplashActivity`가 `onboardingLauncher.launch(this, withFinish = true)`로 `OnboardingActivity`를 연다.
2. `OnboardingShell`이 `MinoScaffold`(바텀 바 없음)와 시작 목적지 `OnboardingRelay`를 그리고 `Start`를 보낸다. `OnboardingFlowViewModel`은 `getProgress()`를 읽고, `ResolveOnboardingStepUseCase`가 처음 설치에서 `PROFILE`을 돌려준다. ViewModel이 `LaunchProfile`을 보내면 셸이 콜백으로 올리고, `OnboardingActivity`가 `profileLauncher`를 `resultLauncher`와 함께 부른다.
3. 프로필 화면이 저장에 성공해 `RESULT_OK`로 닫히면(서버가 개인방을 함께 만든다) `ProfileSaved`가 들어온다. ViewModel은 `setCurrentStep(ROOM_FORM)`을 기록한 뒤 `LaunchRoomForm`을 보내고, Activity가 `EXTRA_ROOM_FORM_ONBOARDING = true`로 공동방 폼을 연다.
4. 폼이 방을 만들고 `created`(+`roomId`)로 닫히면 `RoomCreated(roomId)`가 들어온다. ViewModel은 `setCreatedRoomId` → `setCurrentStep(INVITE)` 순으로 기록하고 `NavigateToInvite(roomId)`를 보낸다. 셸은 `OnboardingInvite(roomId)`로 옮기면서 릴레이를 백스택에서 지운다.
5. `InviteRoute`가 `Load`를 보내면 `InviteViewModel`이 `GetInviteLinkUseCase(roomId)`를 부른다. `RoomInvitationRepositoryImpl` → `InvitationRemoteDataSource` → `InvitationApiService.issueInvitation`(`POST /api/v1/rooms/{roomId}/invitations`) 순으로 코드를 받고, `InviteLinkBuilderImpl`이 링크로 조립한다.
6. [초대 링크 복사]는 `CopyLink` → `CopyInviteLink(link)`로 이어지고, `InviteRoute`가 클립보드에 쓴 뒤 `MinoScaffold`의 호스트에 복사 완료 토스트를 띄운다. 스텝은 그대로다.
7. 우상단 [X]는 `onClose` → 셸 → `InviteClosed`로 올라간다. ViewModel이 `setCurrentStep(TUTORIAL)`을 기록하고 `NavigateToTutorial`을 보내면, 셸이 초대 화면을 지우고 `OnboardingTutorial`로 옮긴다.
8. 튜토리얼을 다섯 장까지 넘기면 `TutorialScreen`이 마지막 장에서 [건너뛰기]를 감추고 `꾹 시작하기`를 그린다. CTA는 `onFinish` → 셸 → `TutorialFinished`로 올라간다. ViewModel이 `markCompleted()`를 기록한 뒤 `NavigateToHome`을 보내고, Activity가 `mainLauncher.launch(this, withFinish = true)`로 홈을 연다. 온보딩 Activity는 닫혀 되돌아올 곳이 남지 않는다.

**US2. 공동방 만들기를 건너뛴다**

1. 공동방 폼에서 [건너뛰기]를 누르면 폼이 `skipped`로 닫히고 `RoomFormSkipped`가 들어온다.
2. ViewModel은 방 id를 기록하지 않고 `setCurrentStep(TUTORIAL)`만 기록한 뒤 `NavigateToTutorial`을 보낸다. 친구 초대 Route는 열리지 않는다.
3. 폼이 `created`·`skipped`가 아닌 결과로 닫히면 `RoomFormCanceled`가 들어온다. ViewModel은 저장도 스텝 변경도 없이 `LaunchRoomForm`을 다시 보낸다. 방을 만들지 않았으므로 중복 생성은 없다([R-020](./research.md)).
4. 튜토리얼의 [건너뛰기]는 CTA와 같은 `TutorialFinished`이므로 이후는 US1의 8단계와 같다.

**US3. 첫 공동방에 친구를 초대한다**

1. [친구 초대하기]는 `ShareLink` → `ShareInviteLink(link)`로 이어진다. `InviteRoute`가 콜백으로 올리고, `OnboardingActivity`가 링크를 실은 `ACTION_SEND`를 `createChooser`로 연다. 시트가 닫혀도 결과를 읽지 않으므로 스텝은 그대로다.
2. 진입 시 확보가 실패하면 `InviteViewModel`은 실패를 들고만 있고 화면은 그대로다. 이 상태에서 두 액션 중 하나가 눌리면 `emitDomainError`로 실패를 보내고 다시 확보한다. `InviteRoute`의 `CollectDomainError`가 실패 문구를 토스트로 띄운다. 잘못된 링크는 내보내지 않는다.
3. 복사를 연달아 누르면 `InviteRoute`가 앞선 토스트를 취소하고 새 토스트로 바꾼다. 서로에게 조건이 없어 복사 뒤 공유도 이어서 쓸 수 있다.
4. [X]는 링크 확보 여부와 관계없이 언제나 동작한다(US1의 7단계). 시스템 뒤로가기는 셸의 `BackHandler`가 받아 앱을 백그라운드로 보내고, 스텝도 완료 표시도 바꾸지 않는다.

**US4. 공유 방법 튜토리얼을 본다**

1. `TutorialRoute`가 다섯 장의 `PagerState`를 만든다. `TutorialScreen`은 페이지 인덱스로 `TutorialStep` 하나를 골라 번호 배지·안내 문구·예시 이미지·캐릭터를 함께 그리고, `MinoPaginationDots`의 선택 위치도 같은 인덱스로 그린다.
2. 좌우 스와이프는 `HorizontalPager`가 처리하고 양 끝에서는 더 넘어가지 않는다. dot을 누르면 `onDotClick(index)` → `animateScrollToPage(index)`로 옮기고, 앞 장으로도 갈 수 있다.
3. 2~5장에서 시스템 뒤로가기를 누르면 `TutorialRoute`의 `BackHandler`가 한 장 앞으로 옮긴다. 1장에서는 이 핸들러가 꺼져 있어 셸의 핸들러가 앱을 백그라운드로 보낸다.
4. 1~4장에서는 상단 [건너뛰기]가, 5장에서는 하단 `꾹 시작하기`가 보인다. 어느 쪽이든 `onFinish`로 온보딩을 끝낸다(US1의 8단계). 튜토리얼에는 도메인 호출이 없어 장소를 저장하거나 외부 앱을 여는 경로가 없다.

**US5. 온보딩을 끝낸 뒤 앱을 다시 켠다**

1. 스플래시의 `ResolveSplashEntryUseCase`가 `isRegistered()`와 `getProgress().isCompleted`를 차례로 읽는다. 둘 다 참이면 `SplashEntry.Main`이 되어 스플래시가 메인 탭을 열고, 온보딩은 열리지 않는다.
2. 완료 표시가 없으면 프로필이 있어도 `SplashEntry.Onboarding`이다. `OnboardingFlowViewModel`의 `Start`가 저장된 마지막 스텝을 읽어 그 스텝을 연다. `INVITE`이면 저장된 `createdRoomId`로 초대 화면을 열고, `InviteViewModel`이 같은 방의 링크를 다시 확보한다. 서버가 같은 코드를 돌려준다. 방 id가 없는 `INVITE`는 `TUTORIAL`로 낮춘다.
3. 이미 끝낸 앞 스텝은 저장된 스텝 뒤에 있으므로 다시 열리지 않는다. 튜토리얼은 언제나 1장부터 다시 시작한다(spec §4).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T08:19:05.030Z(목록) · 2026-11-22T08:19:05.650Z(펼침) | 꾹(GGUK) API 1.0.0 | `POST /api/v1/rooms/{roomId}/invitations` OB_createInvitation |

이 spec의 요구사항이 부르는 엔드포인트는 위 하나다. 프로필 저장(`POST /api/v1/users`)과 공동방 생성(`POST /api/v1/rooms`)은 위임한 두 feature가 부르고, 온보딩은 그 결과만 받는다. 같은 `invitation` 태그의 `GET /api/v1/invitations/{code}`·`POST /api/v1/rooms/{roomId}/members`는 「이 spec 밖의 표면」이 쓰는 것이라 이 설계의 계약에 넣지 않는다.

계약의 본문은 `contracts/`에 있다. 서버 엔드포인트와 초대 링크 경로는 [invite-link.md](./contracts/invite-link.md), 진입과 소비하는 다른 Launcher는 [onboarding-launcher.md](./contracts/onboarding-launcher.md), 진행 상태와 진입 판정은 [onboarding-progress.md](./contracts/onboarding-progress.md), 화면의 상태·이벤트·전이 표는 [onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md), 디자인 시스템과 공용 UI 표면은 [design-system-additions.md](./contracts/design-system-additions.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
