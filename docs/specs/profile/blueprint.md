---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 프로필 설정 및 수정 (Profile Setup & Edit)

## 요약

온보딩과 마이페이지가 같은 프로필 설정 화면을 쓴다(FR-001). 화면은 닉네임을 실시간으로 판정하고(FR-002·UX-002), 15자를 넘는 입력은 받지 않으며(FR-014), 아바타 12종 중 하나를 고르게 하고 고르지 않으면 목록 밖의 기본 아바타를 쓴다(FR-003·FR-015). 저장한 프로필은 앱 전체가 함께 쓰는 단일 프로필이 된다(FR-007).

이 화면은 **진입형 feature 모듈 `:feature:profile`** 이다([R-001](./research.md)). 다른 feature는 `:core:navigation`의 `ProfileLauncher`로 화면을 연다. 진입점은 Intent extra로 넘기고, 저장 완료는 `RESULT_OK`로 돌려준다. 다음에 어디로 갈지는 호출한 쪽이 정한다([R-002](./research.md)). 프로필의 원천은 꾹 서버이고, 공유 DataStore는 서버 응답을 담는 캐시다([R-036](./research.md)). 저장할 때는 캐시가 비어 있으면 `POST /api/v1/users`로 등록하고 있으면 `PATCH /api/v1/users/me`로 수정한다([R-038](./research.md)). 개인방은 등록 요청을 받은 서버가 만든다([R-017](./research.md)). 앱 안에서 프로필을 표기하는 곳은 모두 `ProfileRepository.observeProfile()`을 구독한다([R-009](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Ktor 3.3.0(client·ContentNegotiation·kotlinx-serialization 1.9.0), Coroutines 1.10.2. feature 모듈은 `team.mino.android.feature` 컨벤션 플러그인으로 구성한다. `:core:data`는 의존하지 않는다
- **저장소**: 원천은 꾹 서버(`https://api.gguk.org`)다. 캐시는 `:core:data`의 공유 `DataStore<Preferences>`(androidx-datastore-preferences 1.2.1)이고, 키 두 개(`profile_nickname`·`profile_avatar`)를 한 트랜잭션에서 읽고 쓴다([data-model.md](./data-model.md) §3)
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌리고, `:core:data`의 원격 경로는 `ktor-client-mock`의 `MockEngine`으로 검증한다([R-043](./research.md)). Compose UI 테스트는 두지 않는다([R-012](./research.md)). `:feature:profile`은 `testOptions.unitTests.isReturnDefaultValues = true`로 ViewModel을 생성한다([R-031](./research.md)). 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:profile`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(진입 뒤 60초 안에 저장)과 SC-005(아바타를 누르면 추가 조작 없이 썸네일 반영)는 UX 목표이므로 계측 장치를 두지 않는다. SC-003(앱을 다시 켜지 않고 모든 표기 지점에 반영)은 `observeProfile()` 구독으로 만족한다. SC-004(유효하지 않은 닉네임의 저장 시도 0건)는 클라이언트 판정과 입력 차단이 서버 스키마와 같은 규칙이라는 사실로 만족한다([contracts/profile-api-contract.md](./contracts/profile-api-contract.md) §2). SC-006(입력값 그대로 재시도)은 "원격 성공 → 캐시 갱신" 순서와 실패해도 입력 상태를 두는 처리로 만족한다. 오프라인 저장은 다루지 않으므로 네트워크가 없으면 저장은 실패한다(spec §4)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리키고 이 문서에 옮겨 적지 않는다. 값마다 정의하는 곳이 하나다. 아바타 색 대응은 [API 계약](./contracts/profile-api-contract.md) §2의 표가 정하고 코드에서는 `ProfileMapper`만 그 표를 든다. 기본 아바타는 `ProfileAvatar.Default` 하나로 가리킨다. 15자 상한은 `ProfileViewModel`의 상수 하나이고, `GET /api/v1/users/me`의 미등록 판정은 `UserApiService`의 헬퍼 하나다([R-049](./research.md)·[R-053](./research.md)) |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:profile`은 `:core:domain`·`:core:design-system`·`:core:navigation`만 쓰고 `:core:data`를 모른다. 온보딩(`:feature:onboarding`)과 마이페이지(`:feature:main`)는 `ProfileLauncher` 계약으로만 이 화면을 열고 이 모듈을 의존하지 않는다. `:core:domain`은 Kotlin JVM 모듈이고 `ProfileAvatar`는 그림도 서버 문자열도 갖지 않는다. `:core:design-system`은 도메인을 모르며, 두 열거의 대응은 양쪽을 다 아는 feature가 맡는다([ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)). 바인딩은 구현을 가진 모듈의 `di/`에 둔다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-055에 있고, 뒤집힌 결정은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘어 영향을 주는 결정은 ADR이 기록한다. 아바타 에셋 소유([ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)), 응답 봉투 해제([ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)), 에러 본문 타입([ADR 2026-08-28](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)), 글자 수 단위([ADR 2026-08-25](../../adr/2026-08-25-grapheme-count-for-text-input.md))다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 개인방의 구성, 온보딩의 나머지 스텝, 마이페이지의 다른 항목처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않았다. `ProfileRepository.currentUserId()`와 `ProfileRegistrationRepository`는 다른 feature(방, 스플래시)가 만든 표면이다. 이 설계는 이 둘을 범위에 넣지 않고, 기대는 전제로만 적는다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(네트워크, HTTP, 인증)는 `MinoDomainException`으로 올라온다. ViewModel은 이를 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비하고 `DomainErrorEmitter`로 화면에 보낸다. 닉네임 판정 실패는 정상 흐름에서 생기지 않는 경로라 `require`로 버그로 전파한다. 미등록 `401`의 지역 catch는 [ADR 2026-08-28](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)이 정한 대로 `UserApiService`에 둔다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
├── ProfileLauncher.kt                 # 전환 계약 + 진입점 값(PROFILE_ENTRY_POINT_ONBOARDING·_EDIT)
└── ExtraTag.kt                        # EXTRA_PROFILE_ENTRY_POINT 키

feature/profile/
├── build.gradle.kts                   # mino.android.feature + isReturnDefaultValues
└── src/
    ├── main/
    │   ├── AndroidManifest.xml        # ProfileActivity(exported=false)
    │   ├── java/team/mino/feature/profile/
    │   │   ├── ProfileActivity.kt
    │   │   ├── ProfileShell.kt
    │   │   ├── ProfileNavHost.kt
    │   │   ├── ProfileDestinations.kt # ProfileMain(entryPoint: String)
    │   │   ├── di/
    │   │   │   ├── ProfileLauncherImpl.kt
    │   │   │   └── ProfileNavigationModule.kt
    │   │   └── main/
    │   │       ├── component/ProfileAvatarGrid.kt
    │   │       ├── model/ProfileAvatarMapping.kt
    │   │       ├── model/ProfileEntryPoint.kt
    │   │       ├── screen/ProfileRoute.kt
    │   │       ├── screen/ProfileScreen.kt
    │   │       ├── screen/ProfileScreenPreview.kt
    │   │       └── vm/
    │   │           ├── ProfileIntent.kt
    │   │           ├── ProfileSideEffect.kt
    │   │           ├── ProfileUiState.kt
    │   │           └── ProfileViewModel.kt
    │   └── res/values/strings.xml
    └── test/java/team/mino/feature/profile/
        ├── fake/FakeProfileRepository.kt
        └── main/vm/ProfileViewModelTest.kt

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/Profile.kt
│   ├── model/ProfileAvatar.kt         # 선택 12종 + Basic, Default = Basic
│   ├── repository/ProfileRepository.kt
│   ├── usecase/ValidateNicknameUseCase.kt
│   └── usecase/SaveProfileUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/
    ├── ValidateNicknameUseCaseTest.kt
    └── SaveProfileUseCaseTest.kt      # 파일 안의 private fake를 쓴다

core/data/src/
├── main/java/team/mino/core/data/
│   ├── network/service/UserApiService.kt        # user 태그 엔드포인트의 단일 소유자
│   ├── network/dto/request/ProfileRequest.kt    # + AvatarRequest
│   ├── network/dto/response/ProfileResponse.kt  # + AvatarResponse
│   ├── network/dto/response/ErrorResponse.kt
│   ├── datasource/UserRemoteDataSource.kt(+Impl)
│   ├── datasource/ProfileLocalDataSource.kt(+Impl)
│   ├── datasource/ProfileEntry.kt
│   ├── datasource/di/UserDataSourceModule.kt
│   ├── datasource/di/ProfileDataSourceModule.kt
│   ├── repository/ProfileRepositoryImpl.kt
│   ├── repository/di/ProfileRepositoryModule.kt
│   └── repository/mapper/ProfileMapper.kt       # 아바타 색 13행 표
└── test/java/team/mino/core/data/
    ├── network/UserApiServiceTest.kt
    ├── network/UserApiFixtures.kt
    ├── datasource/UserRemoteDataSourceImplTest.kt
    ├── datasource/ProfileLocalDataSourceImplTest.kt
    ├── repository/ProfileRepositoryImplTest.kt
    └── repository/mapper/ProfileMapperTest.kt

core/design-system/src/main/
├── java/team/mino/core/designsystem/component/
│   ├── profileavatar/                 # MinoProfileAvatar(12종)·MinoProfileAvatarImage·Size·Defaults·
│   │                                  # ProfileAvatarPainting·ProfileAvatarPreview·token/ProfileAvatarTokens
│   └── topnavigation/                 # MinoTopNavigation
└── res/drawable-{m,x,xx}hdpi/
    ├── profile_avatar_person_01~12.webp
    └── profile_avatar_default.webp    # 기본 아바타

settings.gradle.kts · app/build.gradle.kts   # :feature:profile 등록
```

**구조 결정**: 이 화면은 탭 셸에 들어가는 화면이 아니다. 온보딩과 마이페이지가 Activity로 여는 독립 플로우이고 바텀 네비게이션을 노출하지 않으므로(UX-006) **진입형 feature**로 둔다. 그래서 `ProfileActivity`·`ProfileShell`·`ProfileNavHost`·`di/`(Launcher) 골격을 모두 갖는다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). 화면이 하나뿐이어도 NavHost를 둔다. 라우트 인자 복원과 화면 조회 로깅이 NavHost에 딸려 오기 때문이다([R-011](./research.md)). feature 사이의 전환은 [feature-navigation.md](../../architecture/feature-navigation.md)를 따른다. 진입점 값 상수는 `ExtraTag.kt`가 아니라 전환 계약 파일이 갖는다([R-033](./research.md)). 데이터 계층은 엔드포인트의 OpenAPI 태그(`user`)를 단위로 묶는다. 그래서 `ProfileApiService`를 따로 두지 않고 기존 `UserApiService`·`UserRemoteDataSource`가 프로필 엔드포인트를 함께 맡는다([R-049](./research.md), [core/data/README.md](../../../core/data/README.md)). 아바타 그림 13장(12종과 기본 1장)은 `:core:design-system`이 소유한다. 배치 판정은 [component-asset-placement.md](../../conventions/component-asset-placement.md)와 [ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)가 정한다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `ProfileLauncher` · `PROFILE_ENTRY_POINT_ONBOARDING`/`_EDIT` · `EXTRA_PROFILE_ENTRY_POINT` | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ProfileLauncher.kt` · `ExtraTag.kt` | 다른 feature가 이 화면을 여는 유일한 계약이다. 진입점은 extra 키 하나와 문자열 값 두 개로 넘긴다. 결과는 `RESULT_OK`(저장됨)와 `RESULT_CANCELED`(저장 없이 닫힘)다([launcher 계약](./contracts/profile-launcher-contract.md)) | FR-001, FR-008, FR-009, FR-010 |
| `ProfileLauncherImpl` · `ProfileNavigationModule` | `feature/profile/src/main/java/team/mino/feature/profile/di/` | `ProfileActivity`를 여는 Intent를 만든다. `ActivityRetainedComponent`에 `@Binds`로 바인딩한다([dependency-injection.md](../../conventions/dependency-injection.md)) | FR-001 |
| `ProfileActivity` | `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt` | extra를 해석하지 않은 문자열 그대로 시작 라우트 `ProfileMain(entryPoint)`에 싣는다. 저장 완료 신호를 받으면 `setResult(RESULT_OK)` 후 `finish()`하고, 뒤로가기 콜백을 받으면 `finish()`한다. 결과 Intent에 프로필 값을 싣지 않는다 | FR-008, FR-009, FR-013, UX-006 |
| `ProfileShell` · `ProfileNavHost` · `ProfileMain` | `feature/profile/src/main/java/team/mino/feature/profile/` | `MinoScaffold`를 열어 스낵바 호스트와 인셋을 맡고, `TrackScreenViews`로 화면 조회를 기록한다. 그래프는 `ProfileMain` 화면 하나다. `ProfileMain`의 인자는 `entryPoint: String` 하나다 | FR-001, UX-006 |
| `ProfileEntryPoint` | `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileEntryPoint.kt` | `Onboarding` / `MyPage` 두 진입점이다. `from(extraValue)`는 값이 없거나 모르는 값이면 `MyPage`로 읽는다. 진입 시 서버 갱신이 필요한지는 `needsRefresh`(`MyPage`만 참)가 정한다([R-050](./research.md)) | FR-006, FR-010 |
| `ProfileUiState` | `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` | 필드는 `entryPoint`·`nickname`·`selectedAvatar: MinoProfileAvatar?`·`isNicknameValid`·`isNicknameTouched`·`isSaving`이다. 화면이 쓰는 판정은 파생 값으로 둔다. `isSaveEnabled = valid && !saving`, `isClearEnabled = valid && selectedAvatar != null && !saving`, `isNicknameErrorVisible = touched && !valid`, `isBackEnabled = entryPoint == MyPage`다([data-model.md](./data-model.md) §5) | FR-004, FR-005, FR-010, FR-011, UX-002, UX-003 |
| `ProfileIntent` · `ProfileSideEffect` | `feature/profile/src/main/java/team/mino/feature/profile/main/vm/` | 인텐트는 `NicknameChanged(value)`·`AvatarSelected(MinoProfileAvatar)`·`ClearClicked`·`SaveClicked` 네 가지다. 사이드 이펙트는 `SaveCompleted` 하나다. 저장 실패는 사이드 이펙트로 보내지 않는다([screen 계약](./contracts/profile-screen-contract.md)) | FR-003, FR-005, FR-008, FR-009 |
| `ProfileViewModel` | `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt` | ① 진입하면 캐시로 먼저 프리필하고, `needsRefresh`일 때만 `refreshProfile()`을 부른다. 갱신이 성공하면 사용자가 손대지 않은 경우(`!touched && !saving`)에만 한 번 더 프리필한다([R-045](./research.md)). ② 닉네임은 `take(NICKNAME_MAX_LENGTH = 15)`로 자른 뒤 그 값으로 판정한다([R-051](./research.md)). ③ 아바타 선택은 이전 선택을 교체한다. ④ `지우기`는 입력을 진입 직후 상태로 되돌린다. ⑤ 저장은 `isSaving` 가드를 코루틴 밖에 두고, 아바타를 고르지 않았으면 `ProfileAvatar.Default`를 넘긴다. 실패하면 `isSaving`만 되돌린다([R-008](./research.md)) | FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-012, FR-014, FR-015, UX-002, UX-003, UX-005 |
| `ProfileRoute` | `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` | 상태를 구독하고 인텐트를 넘긴다. 온보딩 진입에서는 `BackHandler(enabled = !isBackEnabled)`로 시스템 뒤로가기를 삼킨다. `SaveCompleted`를 받으면 `onSaveCompleted`를 부른다. 도메인 실패는 `CollectDomainError`로 받아 리프별 문구(`messageResOf`)로 셸의 스낵바에 띄운다([error_handling.md](../../conventions/error_handling.md)) | FR-010, FR-012, FR-013 |
| `ProfileScreen` | `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` | 위에서 아래로 상단 바, 안내 문구, 썸네일, 닉네임 필드, 아바타 섹션, 하단 액션을 놓는다. 상단 바와 하단 액션은 고정하고 본문만 스크롤한다([R-032](./research.md)). 온보딩 진입에서는 `onBackClick = null`로 넘겨 뒤로가기를 그리지 않는다([R-029](./research.md)). 썸네일에는 `selectedAvatar`를 그대로 넘긴다. 안내 문구 자리 하나를 오류 여부에 따라 helper/error 문구로 바꾸고 `status = Negative`를 함께 준다([R-054](./research.md)). 닉네임 필드는 `required = true`이고 카운터를 두지 않는다. 비활성 버튼에는 `enabled = false`를 넘긴다 | FR-001, FR-010, FR-011, FR-015, UX-001, UX-004, UX-005, UX-006, UX-007 |
| `ProfileAvatarGrid` | `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileAvatarGrid.kt` | `MinoProfileAvatar.entries` 12종을 `Column`+`Row`로 4열 × 3행에 놓는다([R-026](./research.md)). 선택된 칸은 시각적으로 구별하지 않고 선택 시맨틱으로만 알린다([R-028](./research.md)) | FR-003, UX-005 |
| `ProfileAvatar.image` · `MinoProfileAvatar.profileAvatar` | `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt` | 도메인 아바타와 그림을 전수 `when`으로 대응시킨다. `Basic`은 그림 쪽에서 `null`(고르지 않음)이 된다. 반대 방향은 12종에서만 출발한다([R-053](./research.md)) | FR-003, FR-015 |
| 문자열 리소스 | `feature/profile/src/main/res/values/strings.xml` | 제목, 안내 문구, 라벨, 플레이스홀더, 평상시 문구 `최대 15자까지 입력할 수 있어요.`, 오류 문구 `한글·영문 2글자 이상을 입력해주세요.`, 버튼, 저장 실패 문구(리프별 3종) | FR-001, FR-011, FR-012 |
| `Profile` · `ProfileAvatar` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `Profile(nickname, avatar)`이며 `nickname`은 앞뒤 공백을 뗀 값이다. `ProfileAvatar`는 `Person1`~`Person12`와 `Basic` 13항목이다. 고르지 않았을 때와 모르는 값일 때 채우는 값은 `Default = Basic`이다([R-037](./research.md)·[R-053](./research.md)) | FR-007, FR-015 |
| `ValidateNicknameUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt` | `invoke(rawNickname): Boolean`. 앞뒤 공백을 뗀 값이 `[가-힣a-zA-Z]{2,}`에 맞는지 본다. 길이 상한은 판정하지 않는다. 화면의 실시간 판정과 저장 경로가 같은 판정을 쓴다([R-007](./research.md)) | FR-002, UX-002 |
| `SaveProfileUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt` | `invoke(rawNickname, avatar: ProfileAvatar)`. 판정을 통과했는지 `require`로 확인하고, 앞뒤 공백을 뗀 값으로 `saveProfile`을 부른다. 저장 실패는 잡지 않는다 | FR-002, FR-007 |
| `ProfileRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt` | 이 feature가 쓰는 표면은 `observeProfile(): Flow<Profile?>`·`suspend refreshProfile()`·`suspend saveProfile(profile)` 셋이다([R-039](./research.md), [repository 계약](./contracts/profile-repository-contract.md)). 미등록은 실패가 아니다. 갱신에서 미등록이면 캐시를 비운다 | FR-006, FR-007, FR-009, FR-012 |
| `UserApiService` | `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt` | `getMe(): ProfileResponse?`·`register(ProfileRequest)`·`updateMe(ProfileRequest)`를 맡는다. `MinoResponse<T>` 봉투를 여기서 벗긴다. `401`이면서 `USER_NOT_REGISTERED`일 때만 `null`로 처리하는 판정은 `unregisteredAsNull` 하나이고 `hasProfile()`도 같은 판정을 쓴다([R-049](./research.md)) | FR-006, FR-007, FR-008, FR-009 |
| `ProfileRequest`/`AvatarRequest` · `ProfileResponse`/`AvatarResponse` · `ErrorResponse` | `core/data/src/main/java/team/mino/core/data/network/dto/` | 서버 표현을 그대로 담는다. 요청은 언제나 닉네임과 아바타를 함께 싣는다. 응답의 `avatar`는 nullable이고 `color`는 문자열로 받는다([API 계약](./contracts/profile-api-contract.md) §1) | FR-007, FR-015 |
| `UserRemoteDataSource`(+`Impl`) · `UserDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | `UserApiService`에 위임만 하고 DTO를 그대로 돌려준다([core/data/README.md](../../../core/data/README.md)) | FR-006, FR-007, FR-008 |
| `ProfileLocalDataSource`(+`Impl`) · `ProfileEntry` · `ProfileDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | `observeProfile(): Flow<ProfileEntry?>`·`saveProfile(entry)`·`clearProfile()`. 두 키를 같은 `edit` 블록에서 쓰고 지운다. 아바타는 서버 문자열이 아니라 `ProfileAvatar`의 이름으로 담는다([R-042](./research.md)) | FR-006, FR-007, FR-012 |
| `ProfileMapper` | `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt` | 아바타 색 13행 표(`Basic ↔ gray` 포함)를 소유한다. 표는 선언 순서에서 파생하지 않고 행마다 적는다([R-044](./research.md)). `null`이거나 모르는 색, 모르는 캐시 이름은 `Default`로 읽는다. `Response → Profile`, `Profile → Request`, `Entry ↔ Profile`을 변환한다 | FR-007, FR-015 |
| `ProfileRepositoryImpl` · `ProfileRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | 원격이 원천이고 로컬은 캐시다. 저장은 캐시가 비었으면 `register`, 있으면 `updateMe`로 보낸다. 원격이 성공한 뒤에만 캐시를 갱신하고, `409`도 실패로 올린다([repository 계약](./contracts/profile-repository-contract.md) §저장의 불변식). 갱신 중 미등록이면 캐시를 비우고, 다른 실패에서는 캐시를 그대로 둔다. DTO는 이 클래스 밖으로 나가지 않는다 | FR-006, FR-007, FR-008, FR-009, FR-012 |
| `MinoProfileAvatar` · `MinoProfileAvatarImage` · `MinoProfileAvatarSize` · `MinoProfileAvatarDefaults` · 아바타 에셋 | `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/` · `core/design-system/src/main/res/drawable-{m,x,xx}hdpi/` | 그림 12종을 열거한다. 열거는 "미선택"과 저장 식별자를 갖지 않는다. `MinoProfileAvatarImage(avatar: MinoProfileAvatar?, size, selected, onClick, contentDescription)`는 `null`이면 기본 아바타(`profile_avatar_default`)를 그린다. `selected`는 시맨틱으로만 싣는다. 자리(`Grid`·`Thumbnail`)마다 지름과 테두리 두께가 한 쌍이다([design-system 계약](./contracts/design-system-contract.md) §1) | FR-003, FR-015 |
| `MinoTopNavigation` | `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/` | `MinoTopNavigation(title, modifier, onBackClick: (() -> Unit)?)`. `onBackClick == null`이면 버튼을 그리지 않고 자리만 남긴다([design-system 계약](./contracts/design-system-contract.md) §2, [R-034](./research.md)) | FR-001, FR-010 |
| `MinoTextField` · `MinoActionArea`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/` · `actionarea/` | 닉네임 입력(라벨의 필수 표시, helper 문구 자리, `Negative` 상태)과 `지우기`/`저장` 두 버튼(`Neutral` variant, `enabled`)을 맡는다. 표면은 바꾸지 않는다 | FR-001, FR-004, FR-005, FR-011, UX-001, UX-004 |

이 설계는 다른 feature가 만든 표면 두 가지를 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다.

- `ProfileRegistrationRepository.isRegistered()`(스플래시 소유, `core/domain/.../repository/ProfileRegistrationRepository.kt`): 미등록으로 판정하면 프로필 캐시를 비운다. 온보딩 진입이 갱신을 걸지 않아도 캐시가 비어 있다고 보장되는 근거가 이것이다. 저장할 때 캐시 유무로 등록과 수정을 가르는 처리가 이 보장에 기댄다([R-050](./research.md)).
- 프로필을 표기하는 다른 화면(마이페이지, 방 상세 등)은 각자 `observeProfile()`을 구독한다. 이 feature는 그 구독이 받을 값을 저장 경로에서 갱신하는 데까지만 맡는다(FR-007·FR-009, SC-003).

### 주요 흐름

**US1. 온보딩에서 프로필을 처음 만든다**

1. 스플래시가 `ProfileRegistrationRepository.isRegistered()`로 미등록을 확정하면 캐시가 비워진다. 이어 `:feature:onboarding`의 `OnboardingActivity`가 `profileLauncher.launch(this, resultLauncher = …) { putExtra(EXTRA_PROFILE_ENTRY_POINT, PROFILE_ENTRY_POINT_ONBOARDING) }`로 화면을 연다.
2. `ProfileActivity`가 시작 라우트 `ProfileMain("onboarding")`로 `ProfileShell` → `ProfileNavHost` → `ProfileRoute`를 띄운다. `ProfileViewModel`은 `SavedStateHandle`에서 `ProfileEntryPoint.Onboarding`을 복원한다.
3. `ProfileViewModel` init이 `observeProfile().first()`로 프리필을 시도하고, 캐시가 비어 있으므로 아무것도 채우지 않는다. `needsRefresh`가 거짓이라 서버 갱신도 걸지 않는다. 화면에는 빈 닉네임, 기본 아바타 썸네일(`selectedAvatar = null`), 비활성 버튼 둘이 보이고 뒤로가기 버튼은 그리지 않는다. 시스템 뒤로가기는 `BackHandler`가 삼킨다.
4. 닉네임을 입력하면 `NicknameChanged`가 들어온다. `ProfileViewModel`이 15자로 자르고 `ValidateNicknameUseCase`로 판정하면, `ProfileUiState`의 파생 값이 `저장` 활성 여부와 오류 표시를 갱신한다. 아바타를 누르면 `AvatarSelected`가 `selectedAvatar`를 교체하고, 썸네일이 그 자리에서 바뀐다.
5. `SaveClicked`가 오면 `ProfileViewModel`이 `isSaving = true`로 바꾼다. 이어 `SaveProfileUseCase(nickname, selectedAvatar?.profileAvatar ?: ProfileAvatar.Default)`를 부른다. UseCase는 판정과 공백 제거를 거쳐 `ProfileRepository.saveProfile()`을 호출한다.
6. `ProfileRepositoryImpl`은 캐시가 비어 있으므로 `UserRemoteDataSource.register()` → `UserApiService.register()`(`POST /api/v1/users`)로 보낸다. `ProfileMapper`가 아바타를 색으로 바꾸며, 고르지 않았으면 `gray`가 나간다. 서버는 같은 흐름에서 개인방을 만든다. 성공 응답은 `ProfileEntry`로 바뀌어 캐시에 저장된다.
7. `ProfileViewModel`이 `SaveCompleted`를 보낸다. `ProfileRoute`를 거쳐 `ProfileActivity`가 `RESULT_OK`로 닫히고, `OnboardingActivity`가 공동방 생성 스텝으로 넘어간다. 화면은 스스로 닫혀 스택에 남지 않으므로 되돌아오는 경로가 없다.
8. 저장이 실패하면 `MinoDomainException`이 `runCatchingDomain`에 잡힌다. `emitDomainError` → `ProfileRoute`의 `CollectDomainError` 순으로 스낵바가 뜨고, `isSaving`만 거짓으로 돌아가 입력값은 그대로 남는다. 캐시도 바뀌지 않는다.

**US2. 마이페이지에서 프로필을 수정한다**

1. `:feature:main`의 `MainActivity`가 마이페이지 그래프의 `onNavigateToProfileEdit`를 받아 `profileLauncher.launch(this) { putExtra(EXTRA_PROFILE_ENTRY_POINT, PROFILE_ENTRY_POINT_EDIT) }`로 화면을 연다.
2. `ProfileViewModel`이 `ProfileEntryPoint.MyPage`를 복원한다. `ProfileScreen`은 뒤로가기 버튼을 그리고 `BackHandler`는 꺼 둔다.
3. init은 먼저 캐시로 닉네임과 아바타를 채운다. `ProfileAvatar.image`가 그림을 고르고, `Basic`이면 `null`이 된다. 이어 `refreshProfile()`을 부르고, `ProfileRepositoryImpl`이 `UserApiService.getMe()`(`GET /api/v1/users/me`) 응답으로 캐시를 갱신한다. 갱신이 성공했고 사용자가 아직 손대지 않았으면 한 번 더 프리필한다. 갱신이 실패하면 스낵바만 띄우고 캐시 값으로 화면을 유지한다.
4. 수정과 저장은 US1의 4~5단계와 같다. `ProfileRepositoryImpl`은 캐시가 있으므로 `updateMe()`(`PATCH /api/v1/users/me`)로 보내고, 성공한 뒤 캐시를 갱신한다.
5. 캐시가 바뀌면 `observeProfile()`이 새 값을 흘리고, 이를 구독하는 마이페이지와 앱 안의 다른 표기 지점이 바뀐 값을 그린다. `ProfileActivity`는 `RESULT_OK`로 닫히고, 마이페이지는 결과를 쓰지 않는다.
6. 저장 없이 뒤로가기를 누르면 상단 버튼은 `onBackClick` → `finish()`로, 시스템 뒤로가기는 기본 동작으로 화면을 닫는다. 확인 모달은 없고 캐시와 서버는 바뀌지 않는다.

**US3. 닉네임 입력 오류를 고치고 입력을 초기화한다**

1. `NicknameChanged(value)`가 오면 `ProfileViewModel`이 `value.take(15)`로 자르고, 자른 값을 `ValidateNicknameUseCase`로 판정한다. `isNicknameTouched`는 참이 된다. 상한을 넘은 입력은 앞 15자만 남고 오류가 되지 않는다.
2. 판정이 거짓이면 `ProfileUiState.isNicknameErrorVisible`이 참이 된다. `ProfileScreen`은 같은 helper 자리에 오류 문구를 띄우고 `MinoTextField`를 `Negative` 상태로 바꾸며, `저장`과 `지우기`를 비활성으로 둔다. 진입 직후에는 `touched`가 거짓이라 오류가 보이지 않는다.
3. 값이 유효해지면 파생 값이 다시 계산되어 평상시 문구가 돌아오고 `저장`이 활성이 된다. `지우기`는 아바타도 골라져 있을 때만 활성이다.
4. 활성 상태의 `지우기`를 누르면 `ClearClicked`가 들어온다. `ProfileViewModel`이 닉네임, `selectedAvatar`, 판정 결과, `touched`를 진입 직후 값으로 되돌린다. 썸네일은 기본 아바타로 돌아가고 두 버튼은 비활성이 된다. 비활성 버튼은 `MinoActionArea`에 `enabled = false`로 넘어가므로 눌러도 인텐트가 생기지 않는다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T07:20:05.674Z(목록) · 2026-11-22T07:20:09.397Z(펼침) | 꾹(GGUK) API 1.0.0 | `POST /api/v1/users` PH_register · `GET /api/v1/users/me` PH_getMe · `PATCH /api/v1/users/me` PH_updateMe |

계약의 본문은 `contracts/`에 있다. 서버 엔드포인트는 [profile-api-contract.md](./contracts/profile-api-contract.md), 도메인 표면은 [profile-repository-contract.md](./contracts/profile-repository-contract.md), 화면 전환은 [profile-launcher-contract.md](./contracts/profile-launcher-contract.md), 화면의 상태와 이벤트는 [profile-screen-contract.md](./contracts/profile-screen-contract.md), 디자인 시스템 표면은 [design-system-contract.md](./contracts/design-system-contract.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
