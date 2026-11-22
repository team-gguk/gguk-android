---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 마이페이지 & 환경설정

## 요약

바텀 네비게이션의 마이페이지 탭은 **탭 feature 모듈 `:feature:mypage`** 의 화면 하나(`MyPageMain`)다. 이 화면은 프로필 요약, 앱 설정(알림·위치 스위치), 서비스 정보(약관·앱 리뷰) 세 섹션을 그린다(FR-001). 프로필 요약은 `ProfileRepository.observeProfile()`을 구독해 그린다. 연필을 누르면 셸(`MainActivity`)이 `ProfileLauncher`로 `:feature:profile`의 프로필 설정 화면을 마이페이지 진입점으로 연다(FR-002). 그 화면의 프리필, 판정, `지우기`, 저장, 입력 유지(FR-004·FR-013·UX-004)는 `:feature:profile`이 맡는다. 마이페이지는 저장 뒤 캐시가 흘리는 새 값을 받아 다시 그린다(FR-003).

알림 스위치는 "OS 알림 권한 허용 AND 앱 자체 발송 설정"을, 위치 스위치는 OS 위치 권한을 그대로 보여 준다([R-002](./research.md)). 화면이 다시 보일 때(`ON_RESUME`)마다 두 값을 다시 읽고, 권한이 확정되기 전에는 스위치를 미리 바꾸지 않는다(FR-009·UX-003). 영구 거부 판정은 Activity의 rationale과 로컬 "요청 이력"을 함께 본다([R-003](./research.md)). 영구 거부된 권한을 켜려 하거나 허용된 위치 권한을 끄려 하면 `MinoDialog`로 안내한 뒤 OS 앱 설정으로 보낸다([R-007](./research.md)). 알림 권한이 허용되면 발송 설정을 ON으로 저장하고, 푸시 토큰 등록은 push-notification feature가 소유한 `RegisterPushTokenUseCase`에 맡긴다. 외부 이동(노션, Play 스토어, 앱 설정)은 `:core:common:android`의 `Context` 확장 함수로 한다([R-005](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, activity-compose 1.13.0(`rememberLauncherForActivityResult`로 권한 요청), lifecycle 2.10.0, Coroutines 1.10.2. `:feature:mypage`는 `mino.android.feature` 컨벤션 플러그인만 적용하고, 의존(`:core:domain`·`:core:design-system`·`:core:common:android`·`:core:common:ui`·`:core:navigation`·`:core:error-handling` 등)은 플러그인이 붙인다(`build-logic/convention/src/main/kotlin/AndroidFeatureConventionPlugin.kt`). `:core:data`는 의존하지 않는다
- **저장소**: 앱 자체 알림 발송 설정과 권한 요청 이력은 `:core:data`의 공유 `DataStore<Preferences>`(androidx-datastore-preferences 1.2.1, [ADR 2026-07-27](../../adr/2026-07-27-preferences-datastore-local-storage.md))에 Boolean 키 세 개로 둔다. 키는 `notification_delivery_enabled`·`notification_permission_requested`·`location_permission_requested`다. 권한 허용 여부는 캐시하지 않고 호출마다 `ContextCompat.checkSelfPermission`으로 OS에 묻는다. 프로필은 `:feature:profile`이 정한 원격 원천·로컬 캐시 구조를 그대로 읽는다([profile blueprint](../profile/blueprint.md))
- **테스트**: JUnit 4.13.2(feature 컨벤션 플러그인의 `testImplementation`). 지금 `:feature:mypage`와 이 feature의 `:core:data` 구현(`AppSettings*`·`Permission*`)에는 단위 테스트가 없다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:mypage`는 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36. 권한 선언(`POST_NOTIFICATIONS`·`ACCESS_FINE_LOCATION`·`ACCESS_COARSE_LOCATION`)은 `app/src/main/AndroidManifest.xml`에 있다
- **성능 목표와 제약**: SC-001(연필 → 저장 → 반영 10초 이내)과 SC-004(처음 편집하는 사용자의 90%가 안내 없이 저장)는 UX 목표라 계측 장치를 두지 않는다. SC-003(스위치와 실제 상태의 불일치 0건)은 스위치 값을 `UiState`에 낙관적으로 쓰지 않고, 진입·복귀마다 재조회한 결과로만 계산해서 만족한다. 노션 문서와 Play 스토어의 오프라인 처리는 외부 앱이 맡는다(spec §4)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 약관 URL은 `MyPageViewModel`의 상수 하나이고, 스위치 합성 규칙은 `MyPageViewModel.refreshPermissionState()` 한 곳에서 계산한다. 프로필 저장·판정·아바타 대응은 [profile blueprint](../profile/blueprint.md)가 정의하고, 이 문서는 그 정의를 소비할 뿐 다시 적지 않는다. `ProfileAvatar.image` 대응표가 `:feature:profile`·`:feature:room`과 같은 모양으로 이 모듈에도 있는 것은 [ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)가 정한 "양쪽을 아는 feature가 대응을 소유한다"의 결과다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:mypage`는 `:core:domain`의 인터페이스(`ProfileRepository`·`PermissionRepository`·`AppSettingsRepository`·`RegisterPushTokenUseCase`)만 쓰고 `:core:data`를 모른다. `:feature:profile`을 의존하지 않고, 프로필 설정 화면은 셸이 `:core:navigation`의 `ProfileLauncher`로 연다. 탭 셸 `:feature:main` → `:feature:mypage` 의존은 탭 예외다([ADR 2026-08-01](../../adr/2026-08-01-single-module-navigation-contract.md)). 구현 바인딩은 구현을 가진 `:core:data`의 `datasource/di/`·`repository/di/`에 있다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-011에 있고, 뒤집힌 결정(R-001·R-004·R-006)은 취소선과 `재검토됨`으로 남아 있다. 프로필 화면을 `:feature:profile`로 분리한 결정은 [profile research](../profile/research.md) R-001이, 푸시 토큰 등록의 단일 진입점은 [push-notification research](../push-notification/research.md)가 기록한다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 온보딩 플로우, 바텀 네비게이션 셸, 알림 탭, 약관 문구처럼 spec §3이 범위 밖으로 둔 것은 끌어오지 않았다. 프로필 설정 화면과 푸시 토큰 등록은 다른 feature의 표면이라, 이 설계는 그것을 고치지 않고 전제로만 쓴다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(프로필 갱신의 네트워크·HTTP 실패)는 `MinoDomainException`으로 올라온다. `MyPageViewModel`은 이를 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비하고, `DomainErrorEmitter`를 거쳐 `CollectDomainError`의 스낵바로 알린다. 권한 상태 갱신은 프로필 갱신과 블록을 나눠, 원격 실패가 스위치 갱신을 막지 않게 한다. 푸시 토큰 등록 실패는 `PushRegistrationRepository` 계약대로 밖으로 오르지 않는다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
feature/mypage/
├── build.gradle.kts                          # mino.android.feature + namespace
└── src/main/
    ├── java/team/mino/feature/mypage/
    │   ├── MyPageNavigation.kt               # MyPageGraph(public) · MyPageMain(internal) · mypageGraph(onNavigateToProfileEdit)
    │   └── main/
    │       ├── model/ProfileAvatarMapping.kt # ProfileAvatar.image
    │       ├── screen/MyPageRoute.kt
    │       ├── screen/MyPageScreen.kt
    │       └── vm/
    │           ├── MyPageIntent.kt
    │           ├── MyPageSideEffect.kt
    │           ├── MyPageUiState.kt
    │           └── MyPageViewModel.kt
    └── res/values/strings.xml

feature/main/src/main/java/team/mino/feature/main/
├── MainTab.kt                                # MY_PAGE → MyPageGraph
├── MainNavHost.kt                            # mypageGraph(onNavigateToProfileEdit)
└── MainActivity.kt                           # launchProfileEdit() → ProfileLauncher(PROFILE_ENTRY_POINT_EDIT)

core/domain/src/main/kotlin/team/mino/core/domain/
├── model/PermissionType.kt
├── repository/AppSettingsRepository.kt
└── repository/PermissionRepository.kt

core/data/src/main/java/team/mino/core/data/
├── datasource/AppSettingsLocalDataSource.kt(+Impl)
├── datasource/PermissionLocalDataSource.kt(+Impl)
├── datasource/di/AppSettingsDataSourceModule.kt
├── datasource/di/PermissionDataSourceModule.kt
├── repository/AppSettingsRepositoryImpl.kt
├── repository/PermissionRepositoryImpl.kt
├── repository/di/AppSettingsRepositoryModule.kt
└── repository/di/PermissionRepositoryModule.kt

core/design-system/src/main/java/team/mino/core/designsystem/component/
├── dialog/                                   # MinoDialog · MinoDialogDefaults · DialogPreview · token/DialogTokens
└── switch/                                   # MinoSwitch · MinoSwitchColors · MinoSwitchDefaults · SwitchPreview · token/SwitchTokens

core/common/android/src/main/java/team/mino/core/common/android/extension/Context.kt   # openUrl · openPlayStoreListing · openAppSettings

app/src/main/AndroidManifest.xml              # POST_NOTIFICATIONS · ACCESS_FINE_LOCATION · ACCESS_COARSE_LOCATION
settings.gradle.kts                           # :feature:mypage 등록
```

**구조 결정**: 마이페이지는 셸의 탭 안에서 그려지는 **탭 feature**라 `XActivity`·`XShell`·`XNavHost`·`di/`(Launcher)를 두지 않는다. 모듈이 밖으로 여는 표면은 `MyPageGraph`와 `mypageGraph()` 하나다([feature-module.md](../../architecture/feature-module.md)). 프로필 설정 화면은 온보딩과 마이페이지가 함께 쓰므로 이 모듈 안에 두지 않는다. 진입형 `:feature:profile`이 소유하고, 이 모듈은 연필 클릭을 콜백(`onNavigateToProfileEdit`)으로 셸에 올린다. Activity 전환은 셸이 `ProfileLauncher`로 한다([feature-navigation.md](../../architecture/feature-navigation.md), [profile research](../profile/research.md) R-001). 권한 상태 조회는 Android `Context`가 필요한 기기 원천 접근이라 `:core:data`의 Repository 구현이 `@ApplicationContext`로 맡는다. rationale은 Activity 전용 API라 Route가 계산한다([R-003](./research.md)). 확인 다이얼로그와 스위치는 다른 화면도 쓸 범용 시각 컴포넌트라 `:core:design-system`에 둔다([R-007](./research.md), [component-asset-placement.md](../../conventions/component-asset-placement.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `MyPageGraph` · `MyPageMain` · `mypageGraph(onNavigateToProfileEdit: () -> Unit)` | `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` | 탭 그래프의 진입 Route(`MyPageGraph`, public)와 화면 Route(`MyPageMain`, internal)를 정한다. 그래프는 `MyPageMain` 화면 하나다. 프로필 편집 요청은 셸에서 받은 콜백으로만 위임한다 | FR-001, FR-002 |
| `MainTab.MY_PAGE` · `MainNavHost` · `MainActivity.launchProfileEdit()` | `feature/main/src/main/java/team/mino/feature/main/` | 탭 목록에 `MyPageGraph`를 등록하고 `mypageGraph(...)`를 호출한다. 콜백을 받으면 `profileLauncher.launch(this) { putExtra(EXTRA_PROFILE_ENTRY_POINT, PROFILE_ENTRY_POINT_EDIT) }`로 프로필 설정 화면을 연다. 결과는 쓰지 않는다([profile launcher 계약](../profile/contracts/profile-launcher-contract.md)) | FR-002, FR-003 |
| 프로필 설정 화면(`ProfileActivity` · `ProfileViewModel` · `ProfileUiState`, 소비만) | `feature/profile/src/main/java/team/mino/feature/profile/` | `:feature:profile` 소유다. 마이페이지 진입점(`ProfileEntryPoint.MyPage`)에서 기존 값을 프리필하고, `isSaveEnabled`로 `저장`을 막는다. `ClearClicked`로 닉네임과 아바타 선택을 함께 초기화하고, 저장이 실패하면 `isSaving`만 되돌려 입력을 남긴다. 성공하면 `RESULT_OK`로 닫힌다. 이 feature는 표면을 바꾸지 않는다([profile blueprint](../profile/blueprint.md)) | FR-002, FR-003, FR-004, FR-013, UX-004 |
| `ProfileRepository`(소비만) | `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt` | `observeProfile(): Flow<Profile?>`로 요약을 그리고, `suspend refreshProfile()`로 캐시를 서버 값에 맞춘다. 저장이 원격에 성공한 뒤 캐시가 갱신되므로 구독하는 곳이 모두 바뀐다([profile repository 계약](../profile/contracts/profile-repository-contract.md)) | FR-001, FR-003 |
| `MyPageUiState` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageUiState.kt` | 필드는 `nickname: String`·`avatar: ProfileAvatar?`·`isNotificationSwitchOn`·`isLocationSwitchOn`·`permissionSettingsDialogTarget: PermissionType?`이다. 다이얼로그 대상이 `null`이면 다이얼로그를 그리지 않는다 | FR-001, FR-009, FR-010, FR-015, UX-003 |
| `MyPageIntent` · `MyPageSideEffect` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/` | 인텐트는 `OnScreenResumed`·`OnEditProfileClick`·`OnNotificationSwitchClick(canShowSystemDialog)`·`OnLocationSwitchClick(canShowSystemDialog)`·`OnNotificationPermissionResult(granted)`·`OnLocationPermissionResult(granted)`·`OnPermissionSettingsDialogConfirmed`·`OnPermissionSettingsDialogDismissed`·`OnTermsClick`·`OnAppReviewClick`이다. 사이드 이펙트는 `NavigateToProfileSetup`·`RequestNotificationPermission`·`RequestLocationPermission`·`OpenAppSettings`·`OpenUrl(url)`·`OpenPlayStoreListing`이다 | FR-002, FR-007, FR-008, FR-010, FR-011, FR-012, FR-014, FR-015 |
| `MyPageViewModel` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt` | ① init에서 `observeProfile()`을 구독해 `nickname`·`avatar`를 채우고, 진입하면 `refresh()`를 부른다. ② `refresh()`는 권한 상태 갱신과 프로필 갱신(`refreshProfile()`, 실패는 `emitDomainError`)을 블록으로 나눈다. 스위치 값은 이 재조회로만 계산한다: `isNotificationSwitchOn = isNotificationPermissionGranted() && observeNotificationDeliveryEnabled().first()`, `isLocationSwitchOn = isLocationPermissionGranted()`. ③ 알림 스위치: OS 권한이 있으면 발송 설정을 현재 스위치의 반대로 저장하고 재조회한다. 없으면 `canShowSystemDialog`이거나 첫 요청일 때 `markPermissionRequested` 뒤 `RequestNotificationPermission`을 보내고, 아니면 다이얼로그 대상을 `NOTIFICATION`으로 둔다. ④ 위치 스위치: 허용 상태면 다이얼로그 대상을 `LOCATION`으로 둔다. 미허용이면 알림과 같은 규칙으로 요청하거나 다이얼로그를 띄운다. ⑤ 알림 권한 결과가 허용이면 발송 설정을 ON으로 저장하고 `RegisterPushTokenUseCase`를 부른다. 거부면 요청 이력만 기록한다. 두 경우 모두 이어서 재조회한다. 위치 결과는 재조회만 한다. ⑥ 다이얼로그를 확인하면 `OpenAppSettings` 뒤 대상을 비우고, 닫으면 대상만 비운다. ⑦ 약관은 `OpenUrl(TERMS_URL)`, 앱 리뷰는 `OpenPlayStoreListing`이다 | FR-001, FR-003, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-014, FR-015, UX-003 |
| `MyPageRoute` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt` | 상태를 구독하고 인텐트를 넘긴다. `ON_RESUME`마다 `OnScreenResumed`를 보낸다. 권한 요청은 `RequestPermission`(`POST_NOTIFICATIONS`)과 `RequestMultiplePermissions`(`ACCESS_FINE_LOCATION`·`ACCESS_COARSE_LOCATION`, 하나라도 허용이면 허용) 런처로 시스템 다이얼로그를 그대로 띄운다. 별도 사전 안내는 두지 않는다. 스위치 인텐트의 `canShowSystemDialog`는 `Activity.shouldShowRequestPermissionRationale`로 다시 계산해 덮어쓴다([R-003](./research.md)). 외부 이동 사이드 이펙트는 `Context` 확장 함수로 실행한다. 도메인 실패는 `CollectDomainError`로 받아 셸의 `LocalSnackbarHostState`에 띄운다([error_handling.md](../../conventions/error_handling.md)) | FR-002, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-015, UX-002 |
| `MyPageScreen` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageScreen.kt` | 위에서 아래로 프로필 요약(썸네일 크기 아바타, 닉네임, 연필 아이콘), 구분 띠, 앱 설정(알림·위치 `MinoSwitch` 행), 구분선, 서비스 정보(약관·앱 리뷰 행)를 놓는다. 다이얼로그 대상이 있으면 대상별 제목·본문으로 `MinoDialog`를 띄운다. spacing 토큰 foundation이 없어 화면 전용 `MyPageScreenTokens`가 실측값을 든다([figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)) | FR-001, FR-002, FR-010, FR-015 |
| `ProfileAvatar.image` | `feature/mypage/src/main/java/team/mino/feature/mypage/main/model/ProfileAvatarMapping.kt` | 도메인 아바타를 그림 `MinoProfileAvatar?`로 전수 `when` 대응시킨다. `Basic`은 `null`이 되어 기본 아바타로 그려진다([ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)) | FR-001, FR-003 |
| 문자열 리소스 | `feature/mypage/src/main/res/values/strings.xml` | 섹션 제목, 행 라벨, 연필의 접근성 설명, 권한 다이얼로그(알림·위치별 제목과 본문, `설정으로 이동`·`취소`), 도메인 실패 문구 | FR-001, FR-010, FR-015 |
| `PermissionType` | `core/domain/src/main/kotlin/team/mino/core/domain/model/PermissionType.kt` | `NOTIFICATION`·`LOCATION`. 요청 이력과 다이얼로그 대상의 식별자다 | FR-010, FR-015 |
| `PermissionRepository` · `PermissionRepositoryImpl` · `PermissionRepositoryModule` | `core/domain/.../repository/PermissionRepository.kt` · `core/data/src/main/java/team/mino/core/data/repository/` | `isNotificationPermissionGranted()`·`isLocationPermissionGranted()`는 `@ApplicationContext`로 OS에 즉시 묻고 캐시하지 않는다. 위치는 FINE이나 COARSE 중 하나라도 허용이면 참이다. `suspend hasRequestedPermissionBefore(type)`·`suspend markPermissionRequested(type)`는 `PermissionLocalDataSource`에 위임한다. `SingletonComponent`에 `@Binds @Singleton`으로 바인딩한다([dependency-injection.md](../../conventions/dependency-injection.md)) | FR-007, FR-008, FR-009, FR-010, FR-015 |
| `PermissionLocalDataSource`(+`Impl`) · `PermissionDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | 권한별 "요청한 적 있음" Boolean을 공유 DataStore에 읽고 쓴다(`notification_permission_requested`·`location_permission_requested`, 기본 `false`) | FR-010 |
| `AppSettingsRepository` · `AppSettingsRepositoryImpl` · `AppSettingsRepositoryModule` | `core/domain/.../repository/AppSettingsRepository.kt` · `core/data/src/main/java/team/mino/core/data/repository/` | `observeNotificationDeliveryEnabled(): Flow<Boolean>`·`suspend setNotificationDeliveryEnabled(enabled)`. `AppSettingsLocalDataSource`에 위임만 한다 | FR-009, FR-014 |
| `AppSettingsLocalDataSource`(+`Impl`) · `AppSettingsDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | 앱 자체 알림 발송 설정을 공유 DataStore의 `notification_delivery_enabled`(기본 `false`)에 둔다 | FR-009, FR-014 |
| `MinoDialog` | `core/design-system/src/main/java/team/mino/core/designsystem/component/dialog/` | `MinoDialog(title, message, confirmLabel, onConfirmClick, cancelLabel, onCancelClick, onDismissRequest, modifier, properties)`. M3 `AlertDialog`를 토큰으로 감싼다([R-007](./research.md)) | FR-010, FR-015 |
| `MinoSwitch` | `core/design-system/src/main/java/team/mino/core/designsystem/component/switch/` | `MinoSwitch(checked, onCheckedChange, modifier, enabled, colors)`. 상태는 호출자가 넘긴 `checked`만 그린다 | FR-001, UX-003 |
| `Context.openUrl` · `Context.openPlayStoreListing` · `Context.openAppSettings` | `core/common/android/src/main/java/team/mino/core/common/android/extension/Context.kt` | `ACTION_VIEW`로 URL을 연다. Play 스토어는 `market://details`로 열고, `ActivityNotFoundException`이면 웹 URL로 폴백한다. 앱 설정은 `ACTION_APPLICATION_DETAILS_SETTINGS`로 연다([R-005](./research.md)) | FR-010, FR-011, FR-012, FR-015 |

위의 "소비만" 두 행과 `RegisterPushTokenUseCase`는 다른 feature가 만든 표면이다. 이 feature는 그 표면을 고치지 않고 전제로만 쓴다.

- **프로필 설정 화면의 저장 활성 규칙**: `저장`은 닉네임 판정만으로 열리고, 아바타를 고르지 않은 저장은 기본 아바타로 받아들여진다(profile spec FR-015). 이 spec FR-004의 "아바타가 선택되지 않은 경우 저장 비활성"과는 아바타 조건이 어긋난다. 이 설계는 두 spec 사이의 이 차이를 봉합하지 않고, profile spec이 정한 화면을 그대로 쓴다.
- **`RegisterPushTokenUseCase`**(`core/domain/src/main/kotlin/team/mino/core/domain/usecase/RegisterPushTokenUseCase.kt`, push-notification 소유): 무인자이고 실패를 밖으로 내보내지 않는다([push-notification data-model](../push-notification/data-model.md) §4).

### 주요 흐름

**US1. 마이페이지 조회 및 프로필 수정**

1. 바텀 네비게이션에서 마이페이지 탭을 고르면 `MainNavHost`의 `mypageGraph`가 `MyPageMain`을 띄우고 `MyPageRoute` → `MyPageViewModel`이 만들어진다.
2. init이 `observeProfile()` 구독을 걸어 캐시된 닉네임·아바타로 요약을 채우고 `refresh()`를 부른다. 권한 상태가 먼저 갱신되고, 이어 `refreshProfile()`이 서버 값으로 캐시를 맞춘다. 갱신이 성공하면 구독이 새 값을 흘리고, 실패하면 스낵바만 띄우고 캐시 값을 유지한다. `MyPageScreen`은 세 섹션을 그린다.
3. 연필을 누르면 `OnEditProfileClick` → `NavigateToProfileSetup` → `onNavigateToProfileSetup` 순으로 올라가고, 셸의 `launchProfileEdit()`가 `ProfileLauncher`로 프로필 설정 화면을 마이페이지 진입점으로 연다.
4. 프로필 설정 화면에서의 수정, 판정, `지우기`, 저장은 `:feature:profile`이 처리한다. 저장이 성공하면 `ProfileRepository`가 캐시를 갱신하고 화면이 닫힌다.
5. 마이페이지로 돌아오면 `observeProfile()` 구독이 바뀐 값을 흘려 요약이 바로 바뀐다. `ON_RESUME`의 `OnScreenResumed`도 `refresh()`를 다시 부른다.

**US2. 알림/위치 권한 켜기·끄기**

1. `알림 설정` 스위치를 누르면 `MyPageScreen`이 `OnNotificationSwitchClick`을 올린다. `MyPageRoute`는 `canShowSystemDialog`를 rationale로 다시 계산해 넘긴다.
2. `MyPageViewModel`이 OS 권한을 묻는다. 미허용이고 첫 요청(또는 rationale 참)이면 요청 이력을 기록하고 `RequestNotificationPermission`을 보낸다. `MyPageRoute`가 시스템 권한 다이얼로그를 띄우는 동안 스위치는 그대로다.
3. 결과가 허용이면 `OnNotificationPermissionResult(true)`가 발송 설정을 ON으로 저장하고 `RegisterPushTokenUseCase`를 부른 뒤 재조회한다. 스위치는 재조회 결과로 ON이 된다. 거부면 요청 이력만 남기고 재조회하므로 스위치는 OFF로 남는다.
4. ON 상태의 알림 스위치를 다시 누르면, OS 권한이 있으므로 발송 설정만 OFF로 저장하고 재조회한다. OS 권한은 그대로이고 스위치는 OFF가 된다.
5. `위치 설정` 스위치를 누르면 같은 방식으로 `RequestLocationPermission`이 FINE·COARSE를 함께 요청한다. 결과가 오면 재조회해서 스위치를 맞춘다.
6. ON 상태의 위치 스위치를 누르면 `permissionSettingsDialogTarget = LOCATION`이 되어 `MinoDialog`가 앱이 권한을 직접 취소할 수 없다고 안내한다. 확인하면 `OpenAppSettings`로 OS 앱 설정을 열고, 취소하거나 바깥을 누르면 다이얼로그만 닫는다.
7. 미허용 상태에서 rationale이 거짓이고 요청 이력이 있으면 영구 거부로 본다. 알림이든 위치든 대상별 문구로 `MinoDialog`를 띄우고, 확인하면 OS 앱 설정으로 보낸다.
8. 설정 앱에서 돌아오거나 다른 화면에서 돌아오면 `ON_RESUME` → `OnScreenResumed` → `refresh()`가 OS 권한과 발송 설정을 다시 읽어 스위치를 맞춘다. 다른 진입점에서 이미 허용했거나 OS 설정에서 직접 거부한 경우도 같은 경로로 반영된다.

**US3. 서비스 정보 진입**

1. `약관 및 동의`를 누르면 `OnTermsClick` → `OpenUrl(TERMS_URL)` → `Context.openUrl`이 기본 브라우저로 지정 노션 문서를 연다.
2. `앱 리뷰 남기기`를 누르면 `OnAppReviewClick` → `OpenPlayStoreListing` → `Context.openPlayStoreListing`이 Play 스토어 앱의 상세 페이지를 연다. 스토어 앱이 없으면 웹 스토어 페이지로 폴백한다.

## 인터페이스 계약

이 feature는 서버 엔드포인트를 직접 부르지 않는다. 다른 feature가 소유한 도메인 표면을 거쳐 아래 오퍼레이션에 닿는다. 그 계약의 본문은 소유 feature의 `contracts/`가 다룬다.

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T08:41:54.609Z(목록) · 2026-11-22T08:41:57.350Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/users/me` PH_getMe(`ProfileRepository.refreshProfile()`, [profile-api-contract.md](../profile/contracts/profile-api-contract.md)) · `PUT /api/v1/users/me/push-token` PH_updatePushToken(`RegisterPushTokenUseCase`, [push-notification contracts](../push-notification/contracts/)) |

이 feature 자체의 계약은 `contracts/`에 있다. 화면의 상태와 이벤트는 [mypage-main-contract.md](./contracts/mypage-main-contract.md), 프로필 설정 화면은 [profile-setup-contract.md](./contracts/profile-setup-contract.md), 도메인 표면은 [repository-contracts.md](./contracts/repository-contracts.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
