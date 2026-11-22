---
version: 1.1.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 마이페이지 & 환경설정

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

**목적**: `:feature:mypage`를 빌드에 등록하고, 이후 단계가 쓸 의존성과 권한 선언을 준비한다.

- [x] T001 `:feature:mypage`를 빌드에 등록하고(`include(":feature:mypage")`) 빌드 스크립트를 만든다 — `alias(mino.android.feature)` + `namespace`만 둔다([feature-module.md](../../architecture/feature-module.md) 골격) `settings.gradle.kts` `feature/mypage/build.gradle.kts`
- [x] T002 [P] 버전 카탈로그에 `firebase-messaging` 의존성을 더한다([R-010](research.md#r-010-알림-발송-억제--서버-구독-해제-api가-없어-클라이언트-표시-단계에서-억제)) `gradle/libs.versions.toml`
- [x] T003 [P] `POST_NOTIFICATIONS`·`ACCESS_FINE_LOCATION`·`ACCESS_COARSE_LOCATION` 권한 선언을 더한다 `app/src/main/AndroidManifest.xml`

---

## 2단계: 기반

**목적**: 세 스토리가 함께 쓰는 화면(`MyPageMain`)의 워킹 스켈레톤. 섹션은 비어 있어도 탭 진입과 프로필 화면 왕복 네비게이션은 동작해야 한다. `MyPageMain` 계열(T004~T006)은 세 스토리 전부가, `MyPageProfile` 계열(T007~T009)은 US1이 쓴다. T010~T014는 탭 배선이다.

- [x] T004 [P] `MyPageUiState`·`MyPageIntent`·`MyPageSideEffect`에 [mypage-main 계약](contracts/mypage-main-contract.md)의 전체 계약을 선언한다(필드·sealed 분기 전부, 처리 로직은 아직 없음) `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageUiState.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageIntent.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageSideEffect.kt`
- [x] T005 `MyPageViewModel`에 `MviContainer` 위임 골격을 만든다. T004에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T006 `MyPageRoute`·`MyPageScreen`에 프로필 요약·앱 설정·서비스 정보 3섹션 레이아웃 골격을 만든다(내용은 각 스토리가 채운다). T005에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageScreen.kt`
- [x] T010 `MyPageGraph`(public)·`MyPageMain`·`MyPageProfile` Route와 `mypageGraph()` 등록 함수를 정의한다 — `MyPageMain`은 `onNavigateToProfileSetup = { navController.navigate(MyPageProfile) }`, `MyPageProfile`은 `onBack = { navController.popBackStackIfResumed(entry) }`. `navigate` 호출은 그래프 등록 람다가 갖는다([feature-navigation.md §2](../../architecture/feature-navigation.md)). T006·T009에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt`
- [x] T011 [P] `MainDestinations.kt`에서 `MyPage` data object를 제거한다(모듈 소유로 이동) `feature/main/src/main/java/team/mino/feature/main/MainDestinations.kt`
- [x] T012 [P] `:feature:main`에 `implementation(project(":feature:mypage"))`를 더한다 `feature/main/build.gradle.kts`
- [x] T013 `MainTab`의 `MY_PAGE` route를 `MyPageGraph`로 바꾼다. T011·T012에 의존 `feature/main/src/main/java/team/mino/feature/main/MainTab.kt`
- [x] T014 `MainNavHost`의 `MyPage` placeholder `screen<>` 등록을 `mypageGraph(...)` 호출로 바꾼다. T010·T013에 의존 `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`

---

## 3단계: US1 - 마이페이지 조회 및 프로필 수정

**목표**: 마이페이지에 들어오면 프로필이 표시되고, 편집 화면에서 닉네임·아바타를 바꿔 저장하면 즉시 반영된다.

**독립 검증**: spec TS-001(프로필 섹션만 실제 데이터)·TS-002·TS-003, EC-001·EC-006. [quickstart](quickstart.md)의 「최초 진입」「프로필 수정」「지우기」 행. 다른 두 섹션은 아직 골격이어도 된다.

- [x] T015 [P] [US1] `Profile(nickname, avatarId: Int)` 모델을 만든다([data-model.md §1](data-model.md)) `core/domain/src/main/kotlin/team/mino/core/domain/model/Profile.kt`
- [x] T016 [P] [US1] `ProfileRepository` 인터페이스를 만든다(`getProfile(): Profile`, `saveProfile(): Profile`) `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt`
- [x] T018 [US1] `UserApiService`에 `getMe()`·`patchMe()`를 구현한다. T017에 의존 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T019 [US1] `UserRemoteDataSource`(+`Impl`)에 `getMe()`·`patchMe()`를 더한다. T018에 의존 `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt`
- [x] T021 [US1] `ProfileRepositoryImpl`과 `ProfileRepositoryModule`을 만든다. T016·T019·T020에 의존 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/ProfileRepositoryModule.kt`
- [x] T022 [US1] `MyPageViewModel`의 재조회 로직에 `ProfileRepository.getProfile()` 반영을 더한다. T005·T021에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T023 [US1] 프로필 요약 섹션에 닉네임·아바타·[연필] 아이콘 실제 UI를 구현한다. T006·T022에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageScreen.kt`
- [x] T024 [US1] `OnEditProfileClick` → `NavigateToProfileSetup` 사이드 이펙트를 `MyPageRoute`가 수집해 T010에서 받은 `onNavigateToProfileSetup` 콜백을 부르도록 배선한다(`MyPageRoute`는 `navController`를 직접 참조하지 않는다). T010·T022에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt`

---

## 4단계: US2 - 알림/위치 권한 켜기·끄기

**목표**: 알림·위치 스위치가 OS 권한을 요청·반영하고, 이미 허용된 상태에서 끄는 동작이 spec §5 확정 사항대로 동작한다.

**독립 검증**: spec TS-005~008·011·012, EC-003·EC-007. [quickstart](quickstart.md)의 「알림 최초 허용」「알림 발송만 끄기」「위치 끄기 시도」「권한 영구 거부」 행.

- [x] T029 [P] [US2] `enum class PermissionType { NOTIFICATION, LOCATION }`를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PermissionType.kt`
- [x] T030 [P] [US2] `PermissionRepository` 인터페이스를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/PermissionRepository.kt`
- [x] T031 [P] [US2] `AppSettingsRepository` 인터페이스를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/AppSettingsRepository.kt`
- [x] T032 [P] [US2] `PushNotificationRepository` 인터페이스를 만든다(`syncPushToken()`) `core/domain/src/main/kotlin/team/mino/core/domain/repository/PushNotificationRepository.kt`
- [x] T033 [P] [US2] `AppSettingsLocalDataSource`(+`Impl`)를 만든다 — 공유 DataStore의 `notification_delivery_enabled` 키 `core/data/src/main/java/team/mino/core/data/datasource/AppSettingsLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/AppSettingsLocalDataSourceImpl.kt`
- [x] T034 [P] [US2] `PermissionLocalDataSource`(+`Impl`)를 만든다 — `notification_permission_requested`·`location_permission_requested` 키 `core/data/src/main/java/team/mino/core/data/datasource/PermissionLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PermissionLocalDataSourceImpl.kt`
- [x] T035 [US2] `PermissionRepositoryImpl`과 `PermissionRepositoryModule`을 만든다 — `ContextCompat.checkSelfPermission` 래퍼. T030·T034에 의존 `core/data/src/main/java/team/mino/core/data/device/PermissionRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/di/PermissionRepositoryModule.kt`
- [x] T036 [US2] `AppSettingsRepositoryImpl`과 `AppSettingsRepositoryModule`을 만든다. T031·T033에 의존 `core/data/src/main/java/team/mino/core/data/repository/AppSettingsRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/AppSettingsRepositoryModule.kt`
- [x] T037 [P] [US2] FCM SDK 래퍼 `PushTokenProvider`(+`Impl`)와 `PushTokenProviderModule`을 만든다. T002에 의존 `core/data/src/main/java/team/mino/core/data/device/PushTokenProvider.kt` `core/data/src/main/java/team/mino/core/data/device/PushTokenProviderImpl.kt` `core/data/src/main/java/team/mino/core/data/di/PushTokenProviderModule.kt`
- [x] T038 [US2] `UserApiService`에 `putPushToken(token, platform)`을 더한다. US1의 T018에 의존 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T039 [US2] `UserRemoteDataSource`(+`Impl`)에 `putPushToken`을 더한다. T019·T038에 의존 `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt`
- [x] T040 [US2] `PushNotificationRepositoryImpl`과 `PushNotificationRepositoryModule`을 만든다. T032·T037·T039에 의존 `core/data/src/main/java/team/mino/core/data/repository/PushNotificationRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/di/PushNotificationRepositoryModule.kt`
- [x] T041 [P] [US2] `MinoSwitch`·`MinoSwitchDefaults`·`MinoSwitchColors`·`token/SwitchTokens`를 M3 패턴으로 만든다 `core/design-system/src/main/java/team/mino/core/designsystem/component/switch/`
- [x] T042 [P] [US2] `MinoDialog`·`MinoDialogDefaults`·`token/DialogTokens`를 M3 패턴으로 만든다([R-007](research.md#r-007-권한-재요청-불가-안내--coredesign-system에-minodialog-신설)) `core/design-system/src/main/java/team/mino/core/designsystem/component/dialog/`
- [x] T043 [US2] `MyPageViewModel`의 재조회 로직에 `PermissionRepository`·`AppSettingsRepository` 결과(`isNotificationSwitchOn`·`isLocationSwitchOn` 계산)를 반영한다. T022·T029·T030·T031·T035·T036에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T044 [US2] `OnNotificationSwitchClick` 분기 로직을 [mypage-main 계약](contracts/mypage-main-contract.md)의 분기표 그대로 구현한다. T043에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T045 [US2] `OnLocationSwitchClick` 분기 로직을 구현한다. T043에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T046 [US2] `OnNotificationPermissionResult`·`OnLocationPermissionResult` 콜백을 처리한다 — 알림 허용 시 `PushNotificationRepository.syncPushToken()`을 부른다. T040·T044·T045에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T047 [US2] 권한 런처를 배선한다 — `rememberLauncherForActivityResult`(단일·`RequestMultiplePermissions`), `shouldShowRequestPermissionRationale`을 계산해 인텐트에 실어 넘긴다([R-003](research.md#r-003-영구-거부-판정--shouldshowrequestpermissionrationale--로컬-요청-이력-플래그-조합)). T006·T044·T045에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt`
- [x] T048 [US2] `OpenAppSettings` 사이드 이펙트를 처리한다 — `Context.openAppSettings()` 확장을 더하고 `MyPageRoute`에서 부른다. 이 작업이 `Context.kt`를 처음 만들고 US3의 T050이 이어 더한다([R-005](research.md#r-005-외부-url앱-설정-이동--corecommonandroid의-context-확장-함수)) `core/common/android/src/main/java/team/mino/core/common/android/extension/Context.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt`
- [x] T049 [US2] 알림·위치 스위치 행(`MinoSwitch`)과 권한 재요청 불가 안내(`MinoDialog`, EC-003·EC-007) 실제 UI를 구현한다. T023 이후, T041·T042·T046에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageScreen.kt`

---

## 5단계: US3 - 서비스 정보 진입

**목표**: 약관 및 동의·앱 리뷰 진입점이 각각 노션 문서·Play 스토어로 연결된다.

**독립 검증**: spec TS-009·TS-010, EC-004. [quickstart](quickstart.md)의 「약관 열람」「앱 리뷰」 행.

- [x] T050 [US3] `Context.openUrl(url)`·`Context.openPlayStoreListing()` 확장을 더한다([R-005](research.md#r-005-외부-url앱-설정-이동--corecommonandroid의-context-확장-함수)). US2의 T048이 만든 파일에 이어 더한다 `core/common/android/src/main/java/team/mino/core/common/android/extension/Context.kt`
- [x] T051 [US3] `MyPageViewModel`에 `OnTermsClick`(`OpenUrl`)·`OnAppReviewClick`(`OpenPlayStoreListing`) 처리를 더한다. T005에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt`
- [x] T052 [US3] `OpenUrl`·`OpenPlayStoreListing` 사이드 이펙트를 수집·실행하고, Play 스토어 미설치 시 웹 폴백(EC-004)을 처리한다. T050·T051에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt`
- [x] T053 [US3] 서비스 정보 섹션(약관 및 동의·앱 리뷰 남기기) 실제 UI를 구현한다. T006에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageScreen.kt`

---

## 마무리

**목적**: 세 스토리 전체에 걸친 검증

- [x] T054 [P] [quickstart](quickstart.md)의 실행 시나리오 표 전체를 에뮬레이터·실기기에서 수동 검증한다 `docs/specs/mypage-settings/quickstart.md`
- [x] T055 `./gradlew :app:assembleQaDebug` 빌드를 확인한다(헌법 §품질 게이트 최소선) `app/`

---

## 폐기된 작업

- [x] T007 [P] [dropped] `ProfileUiState`·`ProfileIntent`·`ProfileSideEffect`에 [profile-setup 계약](contracts/profile-setup-contract.md)의 전체 계약을 선언한다 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/vm/ProfileUiState.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/profile/vm/ProfileIntent.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/profile/vm/ProfileSideEffect.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T008 [dropped] `ProfileViewModel` 골격을 만든다. T007에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/vm/ProfileViewModel.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T009 [dropped] `ProfileRoute`·`ProfileScreen` 골격을 만든다. T008에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/screen/ProfileRoute.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/profile/screen/ProfileScreen.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T017 [P] [US1] [dropped] `UserResponse`·`AvatarDto` DTO를 만든다(swagger `User`·`Avatar` 스키마) `core/data/src/main/java/team/mino/core/data/network/dto/response/UserResponse.kt`
  - **폐기 사유**: 이 feature가 만들던 프로필 응답 DTO·Mapper다. 프로필의 서버 계약과 변환은 profile feature의 `ProfileResponse`·`ProfileMapper`가 소유한다.
  - **조치**: 해당 파일은 저장소에 없다. 조치 불필요
- [x] T020 [US1] [dropped] `UserResponse.toDomain(): Profile`을 쓴다. T015·T017에 의존 `core/data/src/main/java/team/mino/core/data/repository/mapper/UserMapper.kt`
  - **폐기 사유**: 이 feature가 만들던 프로필 응답 DTO·Mapper다. 프로필의 서버 계약과 변환은 profile feature의 `ProfileResponse`·`ProfileMapper`가 소유한다.
  - **조치**: 해당 파일은 저장소에 없다. 조치 불필요
- [x] T025 [US1] [dropped] `ProfileViewModel`에 초기 프로필 로드(`getProfile()`), 닉네임 2~15자 검증, 아바타 선택 여부로 `isSaveEnabled` 계산을 구현한다(EC-001, UX-004). T008·T021에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/vm/ProfileViewModel.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T026 [P] [US1] [dropped] 아바타 12종 그리드 컴포저블을 쓴다 — `avatarId` 정수 매핑은 `[TBD]`라 확정 전까지 0~11 임시 값을 쓴다([profile-setup 계약](contracts/profile-setup-contract.md)) `feature/mypage/src/main/java/team/mino/feature/mypage/profile/component/AvatarGrid.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T027 [US1] [dropped] `ProfileScreen`에 닉네임 입력·아바타 그리드·[지우기](`OnClearClick`, EC-006)·[저장] 버튼 실제 UI를 구현한다. T009·T025·T026에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/screen/ProfileScreen.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요
- [x] T028 [US1] [dropped] 저장 성공 시 `NavigateBack` → `popBackStackIfResumed`를 배선하고, `MyPageMain` 복귀 시 재조회로 최신 프로필이 반영되는지 확인한다. T022·T027에 의존 `feature/mypage/src/main/java/team/mino/feature/mypage/profile/screen/ProfileRoute.kt`
  - **폐기 사유**: 프로필 설정 화면을 `:feature:mypage` 안 Route로 두던 설계다. 프로필 편집은 `:feature:profile`의 화면을 `ProfileLauncher`로 여는 구조로 바뀌었다([blueprint](blueprint.md)).
  - **조치**: 커밋 `0060adbe`(마이페이지 프로필 편집을 :feature:profile로 통합)가 `feature/mypage/.../profile/`을 지웠다. 조치 불필요

---

## 의존성과 실행 순서

- **셋업 → 기반**: 기반은 T001이 등록한 모듈 위에 선다. T037은 T002의 FCM 의존성을 쓴다.
- **기반 → 스토리**: 각 스토리는 자기가 쓰는 기반 작업만 기다린다. US1은 T005·T008·T010, US2·US3는 T005·T006이 끝나면 시작할 수 있다. 빈 3섹션 워킹 스켈레톤은 T014까지 끝나야 탭에서 보인다.
- **스토리 사이**: US2의 T038·T039는 US1의 T018·T019가 만든 파일을 확장한다. US2의 T048이 만든 `Context.kt`에 US3의 T050이 이어 더한다. `MyPageViewModel`·`MyPageRoute`·`MyPageScreen`은 세 스토리가 차례로 채우므로 문서 순서대로 진행한다.
- **마무리**: 세 스토리가 모두 끝난 뒤 수동 검증(T054)과 빌드 확인(T055)을 한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
