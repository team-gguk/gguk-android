---
version: 2.3.0
status: created
based_on:
  blueprint: { version: 2.3.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 작업 목록: 앱 온보딩 플로우 (Onboarding Flow)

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

**목적**: `:feature:onboarding` 모듈을 만들고 앱 그래프에 편입한다. `./gradlew :app:assembleQaDebug`가 빈 모듈과 함께 통과하는 것이 완료 근거다.

- [x] T001 `:feature:onboarding`의 빌드 스크립트를 만들고 빌드에 등록한다(`include(":feature:onboarding")`) — `alias(libs.plugins.mino.android.feature)` + `namespace`만 적용하고 버전 카탈로그에 새 항목을 더하지 않는다([blueprint.md §기술 컨텍스트](blueprint.md)). 형태의 기준은 `feature/splash`의 빌드 스크립트다 `feature/onboarding/build.gradle.kts` `settings.gradle.kts`
- [x] T002 앱에 `implementation(project(":feature:onboarding"))`를 더한다. T001에 의존. 절차는 [modularization.md §새 feature 모듈 추가 절차](../../architecture/modularization.md) `app/build.gradle.kts`

---

## 2단계: 기반

**목적**: 여러 스토리가 함께 쓰는 온보딩 기록, 이어 갈 단계의 판정, 플로우의 타입, 화면 골격을 둔다. 초대 링크(US3)와 튜토리얼(US4)만 쓰는 것은 각 스토리가 갖는다.

### 도메인 — 진행 상태 (US1·US5)

- [x] T003 [P] `OnboardingStep` enum을 만든다(`PROFILE`·`ROOM_FORM`·`INVITE`·`TUTORIAL`) — 정의와 "완료를 값으로 두지 않는" 근거는 [data-model.md §1](data-model.md). T004·T066·T067이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/OnboardingStep.kt`
- [x] T004 `OnboardingProgress`를 만든다(`lastStep`·`createdRoomId`·`isCompleted`). T003에 의존. 필드·기본값은 [data-model.md §1](data-model.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/OnboardingProgress.kt`
- [x] T005 `OnboardingProgressRepository` 인터페이스를 만든다. T003·T004에 의존. 시그니처는 [contracts/onboarding-progress.md §1](contracts/onboarding-progress.md). 스플래시도 읽는 계약이다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/OnboardingProgressRepository.kt`

### 데이터 — 진행 상태 (US1·US5)

- [x] T006 [P] `OnboardingProgressLocalDataSource`와 `Impl`, DI 모듈을 만든다 — 공유 `DataStore<Preferences>`에서 3개 키를 읽고 쓴다. 키 이름·기본값·알 수 없는 `lastStep`의 폴백은 [data-model.md §1](data-model.md). **`preferencesDataStore` delegate를 새로 만들지 않는다**([R-007](research.md#r-007-온보딩-진행-상태는-공유-preferences-datastore에-둔다)) `core/data/src/main/java/team/mino/core/data/datasource/OnboardingProgressLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/OnboardingDataSourceModule.kt`
- [x] T044 [P] [until:T007] `OnboardingProgressRepositoryImplTest`를 쓴다 — 키가 전부 비어 있을 때의 기본값 · 세 쓰기 각각의 왕복 · 알 수 없는 `lastStep` 문자열의 폴백 · `markCompleted` 후 `isCompleted`([data-model.md §1](data-model.md)) `core/data/src/test/java/team/mino/core/data/repository/OnboardingProgressRepositoryImplTest.kt`
- [x] T007 `OnboardingProgressRepositoryImpl`과 그 DI 모듈을 만든다. T005·T006에 의존. DataSource 값을 `OnboardingProgress`로 조립하며 Mapper를 두지 않는다(DTO 없음). 바인딩 배치는 [dependency-injection.md](../../conventions/dependency-injection.md) `core/data/src/main/java/team/mino/core/data/repository/OnboardingProgressRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/OnboardingProgressRepositoryModule.kt`

### 세션이 바뀔 때의 기록과 초대 (US5·US6·US7)

PR 4. `splash-screen`(#342)의 기반 작업이 `develop`에 들어온 뒤에 시작한다.

- [x] T059 [until:T060] `ConfirmLoginProfileUseCaseTest`에 더한다. 프로필이 없으면 기록을 비운 뒤 `PROFILE`을 적고, 확인하지 못하면 아무것도 적지 않는다. 계약은 [onboarding-progress.md](contracts/onboarding-progress.md) §3 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ConfirmLoginProfileUseCaseTest.kt`
- [x] T060 `ConfirmLoginProfileUseCase`가 프로필이 없을 때도 기록하게 한다(#342 T039에 의존). 근거는 [R-031](research.md)(FR-022·FR-028) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ConfirmLoginProfileUseCase.kt`
- [x] T061 [until:T062] `SessionManagerTest`에 초대를 더한다. 로그아웃과 탈퇴는 세션보다 먼저 지우고, 만료와 로그인에 따른 교체는 남긴다(TS-054·TS-068·TS-069·TS-070) `core/data/src/test/java/team/mino/core/data/session/SessionManagerTest.kt` `core/data/src/test/java/team/mino/core/data/session/SessionFakes.kt`
- [x] T062 `SessionManager`가 로그아웃이나 탈퇴로 끝낼 때 기억한 초대를 지우게 한다(#342 T059에 의존). 근거는 [R-039](research.md)(FR-030) `core/data/src/main/java/team/mino/core/data/session/SessionManager.kt`
- [x] T063 `anonymous-auth-session`의 설계에 T062를 반영한다. 고칠 곳은 [blueprint.md](blueprint.md)의 「고쳐야 하는 문서」에 있다. 그 feature의 blueprint 단계로 고치고 등급은 사용자가 승인한다 `docs/specs/anonymous-auth-session/blueprint.md` `docs/specs/anonymous-auth-session/data-model.md` `docs/specs/anonymous-auth-session/research.md` `docs/specs/anonymous-auth-session/quickstart.md`

### 이어 갈 단계와 플로우의 타입 (US1~US9)

PR 5a. #342의 기반 작업과 `group-room-form`(#344)의 T091~T093이 `develop`에 들어온 뒤에 시작한다.

- [x] T065 [P] [until:T066] `ResolveOnboardingStepUseCaseTest`를 다시 쓴다. [onboarding-progress.md](contracts/onboarding-progress.md) §2의 표 전체를 회원과 비회원으로 본다(TS-037·TS-043·TS-044·EC-021·EC-023·EC-034) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCaseTest.kt`
- [x] T066 `ResolveOnboardingStepUseCase`가 세션을 함께 받게 한다. 표는 [onboarding-progress.md](contracts/onboarding-progress.md) §2(FR-001·FR-004·FR-023·FR-025) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCase.kt`
- [x] T067 플로우의 상태, 인텐트, 사이드 이펙트를 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2에 맞춘다. `InvitationStatus`와 `DelegateScreen`을 더한다. 필드는 [data-model.md](data-model.md) §3(UX-006) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/`

### 전환 계약과 화면 골격 (US1~US4의 화면, US5의 스플래시 진입)

첫 구현 때 끝난 작업이다.

- [x] T010 [P] `OnboardingLauncher`를 만든다 — `interface OnboardingLauncher : ActivityLauncher` 한 줄. 계약은 [contracts/onboarding-launcher.md §1](contracts/onboarding-launcher.md) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/OnboardingLauncher.kt`
- [x] T011 Route 3종을 만든다(`OnboardingRelay`·`OnboardingInvite(roomId)`·`OnboardingTutorial`) — `@Serializable` 필수. `roomId`가 `String`이라 `typeMap`이 필요 없다([contracts/onboarding-flow-ui.md §1](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingDestinations.kt`
- [x] T012 `OnboardingShell`·`OnboardingNavHost`를 만든다. T001·T011에 의존. 셸은 `MinoScaffold`를 열되 **`bottomBar`를 넘기지 않는다**(FR-005). `TrackScreenViews(navController)`도 셸이 갖는다. 골격은 [feature-module.md 4장](../../architecture/feature-module.md). **매니페스트는 여기서 만들지 않는다** — Activity 클래스가 T018에서 생기므로 먼저 선언하면 Lint `MissingClass`가 뜬다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt`
- [x] T013 `OnboardingLauncherImpl`과 `OnboardingNavigationModule`을 만든다. T010·T012에 의존. `createIntent`에서 `OnboardingActivity`만 지정한다. 스코프는 [dependency-injection.md](../../conventions/dependency-injection.md) `feature/onboarding/src/main/java/team/mino/feature/onboarding/di/OnboardingLauncherImpl.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/di/OnboardingNavigationModule.kt`

---

## 3단계: US1 - 온보딩을 처음부터 끝까지 밟는다

**목표**: 프로필 저장, 공동방 생성, 친구 초대, 튜토리얼, 홈이 차례로 이어지고, 옮길 때마다 기록이 먼저 남는다.

**독립 검증**: T068이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 1번을 확인한다.

- [x] T016 [US1] `OnboardingRelayScreen`을 만든다 — 배경만 그리는 빈 화면. 상태를 갖지 않는다([R-005](research.md#r-005-위임-스텝-동안-온보딩은-빈-릴레이-route에-머무른다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/relay/screen/OnboardingRelayScreen.kt`
- [x] T018 [US1] `OnboardingActivity`와 매니페스트를 만든다. T012에 의존. 매니페스트는 `OnboardingActivity`를 `android:exported="false"`로 선언하고 **LAUNCHER intent-filter를 두지 않는다**([contracts/onboarding-launcher.md §1](contracts/onboarding-launcher.md)). Activity는 `ActivityResultLauncher` 2개를 등록해 `ProfileLauncher`·`RoomFormLauncher`를 결과 수신 형태로 부르고, 결과를 `OnboardingFlowIntent`로 옮긴다. 넘길 값과 읽을 값은 [contracts/onboarding-launcher.md §2](contracts/onboarding-launcher.md). **`setResult`를 호출하지 않는다** `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` `feature/onboarding/src/main/AndroidManifest.xml`
- [x] T019 [US1] 루트 뒤로가기 처리를 더한다. T018에 의존. 셸의 `BackHandler`가 Activity의 `moveTaskToBack(true)`를 부른다. **온보딩을 끝낸 것으로 보지 않는다** — 완료 표시를 기록하지 않고 스텝도 바꾸지 않는다(FR-007·TS-035·EC-015 · [contracts/onboarding-flow-ui.md §3](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt`
- [x] T021 [US1] 홈 진입 배선을 더한다. T018에 의존. `mainLauncher.launch(this, withFinish = true)`를 완료 표시를 기록한 **뒤에** 부른다(FR-019·FR-021·FR-024 · [R-019](research.md#r-019-홈-진입은-mainlauncher를-withfinish--true로-부른다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`
- [x] T068 [US1] [until:T069] `OnboardingFlowViewModelTest`를 다시 쓴다. 처음 시작, 회원의 전이, 만든 방이 없을 때의 취소, 홈으로 마치기, 기록이 화면보다 먼저인 것, 연달아 온 조작을 본다. 표는 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2(TS-001~TS-005·TS-012~TS-014·TS-063·EC-003). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt` `feature/onboarding/src/test/java/team/mino/feature/onboarding/fake/`
- [x] T069 [US1] ViewModel을 T068의 범위로 다시 쓴다(T066·T067에 의존). 초대 코드를 인자로 받지 않고 `JoinRoomByInviteCodeUseCase`를 쓰지 않는다(FR-001~FR-004·FR-019·FR-024·UX-005). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T070 [US1] Activity와 셸을 새 인텐트와 사이드 이펙트에 잇는다(T069에 의존). 위임 화면을 연 뒤 알리고, 결과를 [onboarding-launcher.md](contracts/onboarding-launcher.md) §2대로 옮기며, 도착지를 §3대로 연다. 초대 링크로 열렸는지는 처음 만들어졌을 때만 읽는다(#342 T047에 의존). 초대 코드 extra는 읽지 않는다(FR-005·FR-007·FR-037). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt`

---

## 4단계: US2 - 공동방 만들기를 건너뛴다

**목표**: 공동방 폼의 [건너뛰기]가 친구 초대를 거르고 튜토리얼로 직행한다.

**독립 검증**: T068이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 3번을 확인한다. 새로 할 작업은 없다.

- [x] T022 [US2] `OnboardingFlowViewModel`에 `RoomFormSkipped`·`RoomFormCanceled` 전이를 더한다. `SKIPPED`는 `TUTORIAL`로 직행하고(FR-003·TS-012), `RESULT_CANCELED`는 같은 스텝을 다시 연다([R-020](research.md#r-020-공동방-스텝이-result_canceled로-돌아오면-같은-스텝을-다시-연다)). 테스트는 T068이 다시 덮는다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 5단계: US3 - 첫 공동방에 친구를 초대한다

**목표**: 방금 만든 공동방의 초대 링크를 공유 시트와 클립보드로 내보내고, 뒤로 가서 그 방을 고칠 수 있다.

**독립 검증**: T023~T025와 T073이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 1번과 4번을 확인한다.

- [x] T023 [P] [US3] [until:T032] `GetInviteLinkUseCaseTest`를 쓴다 — 성공 1건과 실패 전파 1건. **`null`이나 빈 문자열로 뭉개지지 않는 것**이 핵심이다(EC-008 · [contracts/invite-link.md §2](contracts/invite-link.md)) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/GetInviteLinkUseCaseTest.kt`
- [x] T024 [P] [US3] [until:T030] `RoomInvitationRepositoryImplTest`를 쓴다 — 코드 전달 1건, DataSource 예외 전파 1건([contracts/invite-link.md §2](contracts/invite-link.md)) `core/data/src/test/java/team/mino/core/data/repository/RoomInvitationRepositoryImplTest.kt`
- [x] T025 [P] [US3] [until:T031] `InviteLinkBuilderImplTest`를 쓴다 — 주어진 코드로 만들어진 문자열이 기대 형식과 일치하는지 1건([contracts/invite-link.md §2](contracts/invite-link.md)) `core/data/src/test/java/team/mino/core/data/invite/InviteLinkBuilderImplTest.kt`
- [x] T026 [P] [US3] `RoomInvitationRepository`를 만든다 — `suspend fun issueInviteCode(roomId: String): String` 하나. **`RoomRepository`에 얹지 않는다**([R-022](research.md#r-022-invitation-태그의-데이터-계층을-새로-만들고-도메인-계약은-관심사-단위로-둔다) · [ADR](../../adr/2026-08-28-api-service-owned-per-server-tag.md)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomInvitationRepository.kt`
- [x] T027 [P] [US3] `InviteLinkBuilder`를 만든다 — `fun build(inviteCode: String): String`. **도메인은 호스트도 경로도 모른다**([ADR](../../adr/2026-08-24-invite-link-assembly-domain-interface.md)) `core/domain/src/main/kotlin/team/mino/core/domain/invite/InviteLinkBuilder.kt`
- [x] T028 [US3] `InvitationApiService`와 `InvitationResponse`를 만든다 — `POST /api/v1/rooms/{roomId}/invitations`. 경로 문자열과 서버 코드 상수를 **이 파일 안에** 둔다. 봉투 해제는 ApiService가 한다([ADR](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)). 응답 스키마는 [contracts/invite-link.md §1](contracts/invite-link.md) `core/data/src/main/java/team/mino/core/data/network/service/InvitationApiService.kt` `core/data/src/main/java/team/mino/core/data/network/dto/response/InvitationResponse.kt`
- [x] T029 [US3] `InvitationRemoteDataSource`와 `Impl`, 그 `di/` 바인딩을 만든다. T028에 의존 `core/data/src/main/java/team/mino/core/data/datasource/InvitationRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/`
- [x] T030 [US3] `RoomInvitationRepositoryImpl`과 그 DI 모듈을 만든다. T026·T029에 의존. **DTO가 이 클래스 밖으로 나가지 않는다** `core/data/src/main/java/team/mino/core/data/repository/RoomInvitationRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/RoomInvitationRepositoryModule.kt`
- [x] T031 [US3] `InviteLinkBuilderImpl`과 그 `di/`를 만든다. T027에 의존. **전 flavor에서 `https://gguk.org/r/{code}`를 만든다 — flavor별 분기를 두지 않는다**([R-028](research.md#r-028-초대-링크-호스트는-전-flavor에서-프로덕션-값을-쓴다)). 서버 문서의 프로덕션 값을 전체에 적용한 **가정**이며, dev·qa 호스트가 다르면 그 빌드의 초대 링크가 열리지 않는다. 되돌릴 때 고칠 자리는 이 파일 하나다 `core/data/src/main/java/team/mino/core/data/invite/InviteLinkBuilderImpl.kt` `core/data/src/main/java/team/mino/core/data/invite/di/`
- [x] T032 [US3] `GetInviteLinkUseCase`를 만든다. T026·T027에 의존. 코드를 받아 링크로 조립한다. 캐시하지 않는다(EC-012) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/GetInviteLinkUseCase.kt`
- [x] T033 [P] [US3] `MinoTopNavigation`에 **우측 아이콘 액션 축을 더한다** — 기각한 형태는 [R-025](research.md#r-025-minotopnavigation에-우측-아이콘-액션-축을-더한다). **기존 파라미터의 의미·기본값을 유지해 `:feature:profile`·`:feature:roomform` 호출부가 깨지지 않게 한다**. [X] 아이콘이 `MinoIcons`에 없으면 그 모듈에 더한다. T042(US4)도 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/MinoTopNavigation.kt`
- [x] T034 [P] [US3] `MinoScaffold`의 스낵바 호스트가 `MinoSnackbar`를 그리고 스크린 하단에서 **40dp** 띄우게 바꾼다. 소유 근거는 [ADR](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md). 표시한 버튼 위에 띄우는 것은 `group-room-form`이 더하고, 이 위치는 기본값으로 남는다. **이 변경이 앱 전체의 토스트 위치·모양을 바꾼다 — 그것이 의도다** `core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/MinoScaffold.kt`
- [x] T035 [P] [US3] 친구 초대 일러스트(노드 `2314-95551`·`2314-95553`·`2314-95565`)를 배치하고 친구 초대 문구·복사 토스트 문구를 더한다 — 포맷·밀도는 [ADR](../../adr/2026-08-19-raster-image-placement-and-format.md), 문구 원문은 [contracts/onboarding-flow-ui.md §4](contracts/onboarding-flow-ui.md). 바뀐 문구는 T071이 고친다 `feature/onboarding/src/main/res/drawable-mdpi/` `feature/onboarding/src/main/res/drawable-xhdpi/` `feature/onboarding/src/main/res/drawable-xxhdpi/` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T036 [US3] `InviteUiState`·`InviteIntent`·`InviteSideEffect`·`InviteViewModel`을 만든다. T032에 의존. 표는 [contracts/onboarding-flow-ui.md §4](contracts/onboarding-flow-ui.md). **두 액션은 링크가 없어도 언제나 활성이다**(UX-002·TS-009) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/vm/`
- [x] T037 [US3] `InviteScreen`과 `invite/component/`를 만든다. T033·T035·T036에 의존. Figma `2314-95550`. **참여자 목록·[건너뛰기] 텍스트 버튼·진행 표시를 두지 않는다**(FR-009·FR-010·FR-013·UX-006) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/component/`
- [x] T038 [US3] `InviteRoute`를 만든다. T034·T036·T037에 의존. 클립보드 쓰기와 복사 토스트는 Route가, OS 공유 시트는 Activity가 연다(콜백으로 올린다). **두 SideEffect 어디에도 네비게이션이 없다**(FR-012·TS-019·TS-021). 우상단 [X]는 이 화면의 Intent가 아니라 `onClose` 콜백이다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt`
- [x] T058 [US3] `OnboardingActivity`에 공유 시트 처리를 더한다. T018·T038에 의존. `InviteRoute`가 올린 `onShareInviteLink(link)`를 받아 `ACTION_SEND` 인텐트로 OS 공유 시트를 연다. **`resultLauncher`를 쓰지 않는다** — OS가 공유 성공·취소를 구분해 주지 않으므로 시트가 닫혀도 스텝을 넘기지 않는다(FR-011·TS-017·TS-021·EC-010·EC-012 · [contracts/onboarding-flow-ui.md §4](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`
- [x] T071 [US3] 복사 안내와 링크 실패의 문구를 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §4에 맞춘다(FR-012·EC-008). PR 3 `feature/onboarding/src/main/res/values/strings.xml`
- [x] T072 [US3] 안내를 `MinoSnackbarVisuals`로 띄우고 버튼 영역에 `snackbarAnchor()`를 붙인다(T071과 #344 T092에 의존). 새 안내가 앞의 것을 바꾸고, 3초는 셸이 잰다. 쓰는 법은 [shared-ui.md](contracts/shared-ui.md) §1(UX-003·TS-004·TS-018·TS-019·TS-023·EC-009). PR 3 [첫 방 친구 초대 - 링크 복사](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-297942) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteScreen.kt`
- [x] T073 [US3] [until:T074] ViewModel 테스트에 뒤로가기를 더한다. 만든 방의 ID로 폼을 열고 기록은 그대로인 것, 고친 뒤와 취소한 뒤 친구 초대로 돌아오는 것, 건너뛰면 방을 둔 채 튜토리얼로 가는 것을 본다(TS-040·TS-041·TS-065·EC-023). PR 6 `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
- [x] T074 [US3] ViewModel에 `InviteBackClicked`와 `RoomUpdated`를 더하고, 만든 방이 있을 때의 취소를 가른다(T069에 의존). 근거는 [R-035](research.md)(FR-026·UX-001). PR 6 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T075 [US3] 친구 초대에 뒤로가기를 두고 시스템 뒤로가기와 함께 T074에 잇는다. 폼을 열 때 친구 초대를 그래프에 남긴다. 기기 확인은 폼의 뒤로가기와 재편집(#344의 US4·US5)이 있어야 한다(FR-006·FR-026). PR 6 [첫 방 친구 초대](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-297800) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteScreenPreview.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`

---

## 6단계: US4 - 공유 방법 튜토리얼을 본다

**목표**: 다섯 단계를 점과 스와이프로 오가고, 1~4단계에 툴팁이 보이며, 5단계에서만 "꾹 시작하기"가 보인다.

**독립 검증**: ViewModel이 없어 유닛 테스트를 두지 않는다([R-013](research.md#r-013-튜토리얼-화면은-viewmodel을-두지-않는다)). 프리뷰와 [quickstart.md](quickstart.md) §4의 5번으로 확인한다.

- [x] T039 [P] [US4] `MinoPaginationDots`·`Defaults`·`Preview`·`token/`을 신설한다 — 표면은 개수·선택 인덱스·탭 콜백이다. 컴포넌트는 캐러셀을 모른다. M3 패턴은 [design-system README §6.1](../../../core/design-system/README.md) `core/design-system/src/main/java/team/mino/core/designsystem/component/pagination/`
- [x] T040 [P] [US4] 튜토리얼 예시 이미지 **스텝 1~4**를 배치하고 안내 문구 5종을 더한다 — 문구 원문은 spec FR-014. 바뀐 문구는 T076이 고친다 `feature/onboarding/src/main/res/drawable-mdpi/` `feature/onboarding/src/main/res/drawable-xhdpi/` `feature/onboarding/src/main/res/drawable-xxhdpi/` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T041 [US4] `TutorialStep`을 만든다. T040에 의존. 스텝 번호·안내 문구·예시 이미지 리소스를 **한 값에서** 낸다. 셋이 한 값에서 나오면 UX-004가 구조로 보장된다([data-model.md §3](data-model.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/model/TutorialStep.kt`
- [x] T042 [US4] `TutorialScreen`과 `tutorial/component/`를 만든다. T033·T039·T041에 의존. Figma `3798-167079`~`3798-167139`. 상단 [건너뛰기]와 하단 CTA는 **현재 페이지 인덱스 하나에서 갈린다**(FR-015~FR-018·TS-032). 예시 이미지에 클릭 처리를 붙이지 않는다(FR-020·EC-013) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/component/`
- [x] T076 [US4] `TutorialTooltip`을 만들고 `TutorialStep`에 더한다. 3·4단계의 안내 문구를 고치고 툴팁 문구를 더한다. 필드는 [data-model.md](data-model.md) §3, 문구는 spec FR-014·FR-027이다(UX-004). PR 2 `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/model/TutorialTooltip.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/model/TutorialStep.kt` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T077 [US4] 예시 그림 위에 `MinoTooltip`을 놓는다(T076에 의존). 위치는 그림의 비율이고, 그 단계에 있는 동안 계속 보이며, 눌러도 반응하지 않는다. 3·4단계는 지금 그림에 맞춘다. 근거는 [R-037](research.md)(FR-020·FR-027·TS-042). PR 2 [1단계](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-298153) [2단계](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-298256) [3단계](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-298398) [4단계](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-298519) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/component/TutorialExampleImage.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialScreenPreview.kt`
- [x] T078 [US4] 튜토리얼의 `BackHandler`를 지워 모든 단계에서 셸이 앱을 백그라운드로 보내게 한다. 셸에서 옛 동작을 적은 주석도 고친다. 근거는 [R-036](research.md)(FR-007·TS-034·TS-035·EC-014). PR 2 `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialRoute.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt`

---

## 7단계: US5 - 온보딩 도중이나 끝낸 뒤에 앱을 다시 켠다

**목표**: 끝낸 사용자는 온보딩을 다시 보지 않고, 멈춘 사용자는 US5의 표에 적힌 단계에서 이어 간다.

**독립 검증**: T065와 T079가 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 6번을 확인한다.

T049는 `splash-screen`에서 이관받아 끝낸 작업이다. 진입 판정은 이제 그 feature가 만든다.

- [x] T046 [US5] `InviteRoute`의 재개 경로를 확인한다. T038에 의존. 친구 초대 스텝에서 중단한 뒤 다시 켜면 저장된 `createdRoomId`로 초대 링크를 **다시 확보**하고 공동방을 새로 만들지 않는다(TS-043) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt`
- [x] T049 [US5] `SplashActivity`의 온보딩 전환을 `ProfileLauncher` 직접 호출에서 `OnboardingLauncher`로 바꾼다. T010·T013에 의존. 고정할 성질 셋은 splash `contracts/splash-ui.md §5`, 교체 근거는 [R-023](research.md#r-023-스플래시의-온보딩-진입을-profilelauncher-직접-호출에서-onboardinglauncher로-바꾼다). `ProfileLauncher` 주입과 두 extra import가 스플래시에서 빠진다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T079 [US5] [until:T080] ViewModel 테스트에 다시 켠 경우를 더한다. 단계를 이어 가는 것, 위임 화면을 연 채 되살아나면 다시 열지 않는 것, 판정 전에 온 결과, 완료를 적은 뒤 되살아난 것을 본다(TS-037~TS-039·TS-043·TS-044·EC-019·EC-034·EC-036). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
- [x] T080 [US5] ViewModel의 시작에 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2 「시작」의 1·2·4·6번을 더하고, 기다리는 위임 화면을 `SavedStateHandle`에 둔다(T069에 의존). 초대가 남은 경우는 T084와 T087이다. 근거는 [R-030](research.md)(FR-021~FR-023·FR-028). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 8단계: US6 - 로그인하지 않고 둘러보기로 시작한다

**목표**: 비회원은 프로필을 저장하면 바로 튜토리얼로 가고, 홈에 도착할 때 기억한 초대가 지워진다. 프로필 설정에서 로그인하면 그 계정에 맞는 길로 간다.

**독립 검증**: T081과 T059가 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 2번과 7번을 확인한다.

- [x] T081 [US6] [until:T082] ViewModel 테스트에 비회원을 더한다. 저장한 뒤의 단계, 마칠 때 완료를 적은 다음 초대를 지우는 것, 프로필이 있는 계정으로 로그인하면 홈으로 가는 것을 본다(TS-046~TS-049·EC-024). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt` `feature/onboarding/src/test/java/team/mino/feature/onboarding/fake/`
- [x] T082 [US6] ViewModel에 비회원의 전이와 마치기, 초대가 없을 때의 `ProfileSignedIn`을 더한다(T080과 #342 T059에 의존). 표는 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2(FR-001·FR-025·FR-030). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 9단계: US7 - 초대받아 처음 가입한다

**목표**: 프로필을 저장한 직후나 온보딩을 다시 연 직후에 초대받은 방의 멤버가 되고, 튜토리얼을 마치면 그 방에 도착한다.

**독립 검증**: T083이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 8·11·14번을 확인한다.

- [x] T083 [US7] [until:T084] ViewModel 테스트에 참여를 더한다. 단계를 먼저 적고 참여하는 것, 방을 적은 다음 초대를 지우는 것, 1초 뒤의 진행 표시, 다시 켰을 때의 참여, 마칠 때 방이 남아 있거나 없어졌거나 확인하지 못한 것을 본다(TS-050~TS-055·TS-064·TS-071·EC-025·EC-026·EC-032·EC-033). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt` `feature/onboarding/src/test/java/team/mino/feature/onboarding/fake/`
- [x] T084 [US7] ViewModel에 참여와 시작의 5번, 초대받은 방으로 마치기를 더한다(T082와 #342 T062에 의존). 표는 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2, 근거는 [R-029, R-034](research.md)(FR-029~FR-031·FR-036). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T085 [US7] `OnboardingInvitationOverlay`를 만들어 셸이 그래프 위에 겹치게 한다. 참여하는 동안 입력을 막고 진행 표시를 그린다. 프리뷰를 둔다. 근거는 [R-033](research.md)(UX-007). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/component/OnboardingInvitationOverlay.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt`

---

## 10단계: US8 - 프로필이 있는 회원이 초대 링크로 들어온다

**목표**: 프로필 설정에서 로그인했거나 온보딩 도중에 링크를 누른 회원이 튜토리얼 없이 초대받은 방에 도착한다. 온보딩을 마친 회원과 로그인 화면에서 로그인한 회원은 `splash-screen`이 처리한다(FR-032·FR-035).

**독립 검증**: T086이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 12번을 #342 T068이 들어온 뒤에 확인한다.

- [x] T086 [US8] [until:T087] ViewModel 테스트에 바로 그 방으로 가는 경우를 더한다. 로그인한 직후와 초대 링크로 열린 경우, 완료를 적은 뒤 초대가 남은 채 되살아난 경우를 본다(TS-058·EC-028). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
- [x] T087 [US8] ViewModel이 두 경우의 성공을 튜토리얼 없이 방 상세로 보내게 한다(T084에 의존). 근거는 [R-043](research.md)(FR-032·FR-037). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 11단계: US9 - 초대받은 방에 참여하지 못한다

**목표**: 참여할 수 없거나 일시적으로 실패하면 확인창으로 알리고, 튜토리얼을 거쳐 도착지로 보낸다.

**독립 검증**: T088, T095, T097이 JVM에서 본다. 기기에서는 [quickstart.md](quickstart.md) §4의 9·10·11·12번을 확인한다. 로그인한 직후 참여할 수 없을 때 홈 위에 뜨는 안내는 #342 T066이 있어야 보인다.

- [x] T088 [US9] [until:T089] ViewModel 테스트에 실패를 더한다. 참여할 수 없음, 연결 실패와 그 밖, 매핑되지 않은 예외, 세션이 끝난 실패, 다시 시도, 나중에 하기, 이미 참여한 방이 있는 경우를 본다(TS-060~TS-062·TS-066·TS-072~TS-075·EC-030·EC-031·EC-035·EC-037). PR 5a `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
- [x] T089 [US9] ViewModel에 참여 실패와 확인창의 조작을 더한다(T087에 의존). 표는 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2 「참여」, 근거는 [R-042](research.md)(FR-033·FR-034·FR-036·FR-037). PR 5a `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T090 [US9] 겹쳐 그리는 화면에 두 확인창을 더한다(T085·T089와 #344 T091에 의존). `MinoConfirmDialog`를 쓰고 바깥을 눌러 닫지 못하게 한다. 문구는 spec UX-008·UX-009, 뒤로가기는 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2 「겹쳐 그리는 것」이다. PR 5a [참여할 수 없는 초대](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-299152) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/component/OnboardingInvitationOverlay.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T095 [US9] [until:T096] ViewModel 테스트에 결과가 나온 뒤의 기록이나 삭제가 실패한 경우를 더한다. 진행 상태에 남지 않고 정해진 다음 화면으로 가는 것, 실패한 것 뒤의 기록과 삭제를 하지 않는 것, 예외가 전역 핸들러에 닿는 것을 본다. PR 7 `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt` `feature/onboarding/src/test/java/team/mino/feature/onboarding/fake/`
- [x] T096 [US9] 참여나 방 확인이 끝난 뒤 기기에 적지 못해도 다음 화면으로 가게 한다(T084·T087·T089에 의존). 규칙은 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2 「결과가 나온 뒤 기기에 적지 못했을 때」다. PR 7 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T097 [US9] [until:T098] ViewModel 테스트에 진행 상태에서 세션이나 초대를 읽지 못한 경우를 더한다. 확인창으로 돌아가고 [다시 시도]가 다시 되는 것, 초대가 남는 것, 예외가 전역 핸들러에 닿는 것을 본다. PR 5b `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt` `feature/onboarding/src/test/java/team/mino/feature/onboarding/fake/`
- [x] T098 [US9] 진행 상태에서 세션이나 초대를 읽지 못하면 확인창으로 돌아가게 한다(T096에 의존). 규칙은 [onboarding-flow-ui.md](contracts/onboarding-flow-ui.md) §2 「진행 상태에서 세션이나 초대를 읽지 못했을 때」다. PR 5b `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. 첫 구현의 합류와 검증 기록 아래에 새 설계의 마무리를 둔다.

### 그래프 합류 — US1의 릴레이, US3의 친구 초대, US4의 튜토리얼

- [x] T057 `OnboardingNavHost`에 세 화면을 등록하고 `OnboardingShell`·`OnboardingActivity`에 콜백을 잇는다. T016·T018·T038에 의존. `screen<OnboardingRelay>`·`screen<OnboardingInvite>`·`screen<OnboardingTutorial>` 셋을 그래프에 올리고, `InviteRoute`의 `onClose`와 `TutorialRoute`의 `onFinish`를 `OnboardingFlowIntent.InviteClosed`·`TutorialFinished`로 잇는다. `NavigateToInvite`·`NavigateToTutorial` SideEffect는 Activity가 `navController.navigate`로 실행한다([contracts/onboarding-flow-ui.md §1](contracts/onboarding-flow-ui.md)). (FR-003·FR-008·FR-013·FR-019) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`

### 디자인 대조와 회귀

- [x] T050 [P] Figma 대조 — 친구 초대(`2314-95550`·`2370-67386`)·튜토리얼 5종(`3798-167079`~`3798-167139`)·`MinoPaginationDots`·`MinoTopNavigation` 아이콘 액션. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) §2·§6 `feature/onboarding/` `core/design-system/src/main/java/team/mino/core/designsystem/component/`
- [x] T051 [P] `MinoTopNavigation`·`MinoScaffold` 변경의 회귀를 확인한다 — `:feature:profile`·`:feature:roomform`·`:feature:splash`의 화면이 그대로 보이고 `./gradlew :feature:profile:test :feature:roomform:test :feature:splash:test`가 통과한다 `feature/profile/` `feature/roomform/` `feature/splash/`

### 품질 게이트

- [x] T052 `./gradlew :app:assembleQaDebug` 빌드를 확인한다 — 헌법 §품질 게이트가 정한 최소선 `app/`
- [x] T053 `./gradlew :core:domain:test :core:data:test :feature:onboarding:test` 단위 테스트 전량 통과를 확인한다 `core/domain/` `core/data/` `feature/onboarding/`
- [x] T055 `./gradlew ktlintCheck` 통과를 확인한다 `feature/onboarding/`

### 기기 확인과 마감

- [x] T054 [quickstart.md](quickstart.md) 검증을 실행한다. 첫 구현의 시나리오다. 지금의 시나리오는 T094가 확인한다 `docs/specs/onboarding-flow/quickstart.md`
- [x] T056 splash-screen 작업 목록의 T032·T033·T034를 완료로 닫도록 사용자에게 알린다. **이 목록이 그 파일을 직접 고치지 않는다** — 이관 작업의 체크 상태는 사람이 확인해 닫는다([splash breakdown.md](../splash-screen/breakdown.md)) `docs/specs/splash-screen/breakdown.md`

### 새 설계의 마무리

- [x] T092 친구 초대, 튜토리얼, 확인창을 Figma와 대조하고 어긋난 값을 고친다. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)다. PR 7 `feature/onboarding/`
- [x] T091 `EXTRA_ONBOARDING_INVITE_CODE`를 지운다(T070과 #342 T068에 의존). 스플래시가 싣지 않게 된 뒤에만 지울 수 있다. 근거는 [R-029](research.md). PR 5b `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [ ] T093 [quickstart.md](quickstart.md) §2의 자동 검증과 `ktlintCheck`, lint를 돌린다. PR 8 `feature/onboarding/` `core/domain/` `core/data/`
- [ ] T094 [quickstart.md](quickstart.md) §4를 기기에서 확인한다. 남의 작업을 기다리는 것은 #342 T068과 #344의 US4·US5다. PR 8 `docs/specs/onboarding-flow/quickstart.md`
- [ ] T064 `login`의 설계에서 온보딩과 관련된 두 곳을 고친다. login 설계를 spec 1.3.0에 맞출 때 함께 고친다. 고칠 곳은 [blueprint.md](blueprint.md)의 「고쳐야 하는 문서」에 있다. 그 feature의 blueprint 단계로 고치고 등급은 사용자가 승인한다. PR 8 `docs/specs/login/blueprint.md` `docs/specs/login/research.md`

---

## 폐기된 작업

설계가 바뀌어 결과가 뒤집힌 작업이다. 위에 더하기만 하면 되는 작업은 완료로 남겼다.

- [x] T008 [dropped] `ResolveOnboardingStepUseCaseTest`를 쓴다 — contracts/onboarding-progress.md §3의 **다섯 줄 전부**. 특히 `lastStep = INVITE`인데 `createdRoomId == null`이면 `TUTORIAL`로 떨어지는 방어 규칙(FR-004·SC-004) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCaseTest.kt`
  - **폐기 사유**: 판정표와 시그니처가 바뀌었다. 세션 종류와 만든 방을 함께 본다.
  - **조치**: T065가 테스트를 다시 쓴다.
- [x] T009 [dropped] `ResolveOnboardingStepUseCase`를 만든다. T003·T004에 의존. Repository를 주입받지 않는 순수 함수이며 `suspend`가 아니다. `isCompleted`를 보지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCase.kt`
  - **폐기 사유**: T008과 같다.
  - **조치**: T066이 같은 파일을 고친다.
- [x] T014 [dropped] `OnboardingFlowUiState`·`OnboardingFlowIntent`·`OnboardingFlowSideEffect`를 정의한다. T003에 의존. 전체 표는 contracts/onboarding-flow-ui.md §2.1~2.3. **진행률을 든 필드를 두지 않는다**(UX-006) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/`
  - **폐기 사유**: 초대 코드를 인텐트로 받던 `Start`가 없어지고, 참여의 상태와 위임 화면의 표시가 생겼다.
  - **조치**: T067이 같은 디렉터리를 고친다.
- [x] T015 [US1] [dropped] `OnboardingFlowViewModelTest`를 쓴다 — contracts/onboarding-flow-ui.md §2.4 **전이 표 전부**와, 같은 Intent를 두 번 보내도 전이가 한 번만 일어나는 것(UX-005·EC-003). Fake `OnboardingProgressRepository`를 쓴다 `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
  - **폐기 사유**: 덮던 전이 표가 새로 쓰였다.
  - **조치**: T068부터 스토리마다 테스트를 다시 쓴다. 옛 자동 참여의 테스트는 지운다.
- [x] T017 [US1] [dropped] `OnboardingFlowViewModel`에 스텝 전이를 구현한다. T005·T009·T014에 의존. 전이 표가 FR-001·FR-003·FR-004의 단일 출처다. **저장이 전환보다 앞선다**(EC-019·SC-008). 현재 `step` 가드로 중복 전이를 막는다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
  - **폐기 사유**: 전이 표가 새로 쓰였다. 참여 실패를 삼키고 공동방 생성으로 보내던 동작도 없앤다.
  - **조치**: T069부터 스토리마다 같은 파일을 고친다.
- [x] T020 [dropped] T057이 만든 `OnboardingNavHost`의 모든 `navigate` 호출에 `popUpTo(현재) { inclusive = true }`를 적용한다. T057에 의존. 온보딩 백스택에 앞 스텝이 남지 않는 것이 FR-006·TS-007의 구조적 보장이다([R-036](research.md#r-036-뒤로가기가-없는-단계의-시스템-뒤로가기는-셸-하나가-받는다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt`
  - **폐기 사유**: 모든 전환이 앞 화면을 지우던 규칙이 바뀐다. 친구 초대에서 뒤로 가 방을 고치는 동안에는 친구 초대가 그래프에 남는다(FR-026).
  - **조치**: T075가 친구 초대의 전환만 고친다. 나머지 전환은 그대로 앞 화면을 지운다.
- [x] T043 [US4] [dropped] `TutorialRoute`를 만든다. T042에 의존. **ViewModel을 두지 않는다**([R-013](research.md#r-013-튜토리얼-화면은-viewmodel을-두지-않는다)). 스텝 위치는 `rememberPagerState(pageCount = { 5 })` 하나이며 복원하지 않는다(EC-022). `BackHandler(enabled = page > 0)`으로 스텝 2~5에서만 한 스텝 앞으로 간다(FR-007·EC-014·EC-016) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialRoute.kt`
  - **폐기 사유**: 튜토리얼에서 시스템 뒤로가기로 앞 장에 가지 않는다(FR-007).
  - **조치**: T078이 `BackHandler`를 지운다. 페이지를 넘기는 부분은 남긴다.
- [x] T045 [US5] [dropped] `OnboardingFlowViewModel`에 `Start` 전이를 구현한다. T009·T017에 의존. 저장된 진행 상태를 1회 조회해 `ResolveOnboardingStepUseCase`로 재개 지점을 정하고 그 스텝을 연다(FR-023·TS-037). `isLoading`을 상태로 든다([ADR](../../adr/2026-07-25-uistate-isloading-over-sealed-status.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
  - **폐기 사유**: 시작 판정이 여섯 줄로 늘었다. 되살아났을 때와 기억한 초대를 다룬다.
  - **조치**: T069와 T080, T084가 같은 파일을 고친다.
- [x] T047 [US5] [dropped] `ResolveSplashEntryUseCase`에 `OnboardingProgressRepository`를 함께 주입해 두 근거를 조합한다. T005에 의존. 세 갈래는 splash `contracts/splash-entry-decision.md §2`, **`isRegistered()` 선행 호출 제약은 같은 문서 §3**. 순서를 바꾸면 컴파일도 테스트도 통과하면서 프로필 저장이 깨진다([ADR](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)). **같은 커밋에서 `SplashEntry`의 KDoc을 갱신한다** — 두 리프 주석이 "프로필이 없다/있다"로 낡은 의미를 들고 있다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
  - **폐기 사유**: 진입 판정을 `splash-screen`이 다시 만든다.
  - **조치**: 조치 불필요. `splash-screen` 작업 목록이 같은 파일을 고친다.
- [x] T048 [US5] [dropped] `ResolveSplashEntryUseCaseTest`를 **네 조합 전수**로 확장한다 — `등록+미완료 → Onboarding`과 `미등록+완료 → Onboarding`을 더하고, 두 Fake의 호출 기록으로 순서를 검증한다. 로컬 조회 실패가 `Main`으로 오판되지 않는 것도 함께 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
  - **폐기 사유**: T047과 같다.
  - **조치**: 조치 불필요. `splash-screen` 작업 목록이 테스트를 고친다.

---

## 의존성과 실행 순서

체크된 작업은 첫 구현이고, 남은 일은 T059부터다. PR은 모두 `feature/341-onboarding-flow-spec/base`에서 나눠 그리로 올린다([base-branch.md](../../conventions/base-branch.md)). 기다리는 작업은 `develop`에 들어온 뒤 base에 병합하고 시작한다. #342는 `splash-screen`, #344는 `group-room-form`의 작업 목록이다.

| PR | 작업 | 기다리는 것 |
|---|---|---|
| 1 | 이 작업 목록의 개정 | 없음 |
| 2 | T076~T078 튜토리얼 | 없음 |
| 3 | T071, T072 친구 초대의 안내 | #344 T091~T093 |
| 4 | T059~T063 세션과 기록, `anonymous-auth-session`의 문서 | #342 기반 작업(T037~T039, T057~T062) |
| 5a | T065~T070, T079~T090 플로우와 참여 | #342 기반 작업(T047 포함), #344 T091~T093 |
| 5b | T097, T098 읽기 실패, T091 옛 extra 삭제 | PR 7, #342 T068 |
| 6 | T073~T075 친구 초대의 뒤로가기 | PR 5a, #344의 뒤로가기(FR-022)와 재편집(FR-029) |
| 7 | T095, T096 기록 실패, T092 시안 대조 | PR 6 |
| 8 | T093, T094 검증, T064 `login`의 설계 | base가 `develop`에 들어간 뒤. T064는 login 설계를 spec 1.3.0에 맞추는 일 |

- 문서의 순서는 스토리를 따른다. 기다리는 것이 모두 들어왔으면 위에서부터 실행할 수 있고, PR을 먼저 나눌 때는 표를 따른다. PR 2와 PR 3은 다른 새 작업에 의존하지 않는다.
- 남은 순서는 PR 5b, base를 `develop`으로, PR 8이다.
- T066부터 T070까지는 `:feature:onboarding`이 컴파일되지 않는다. 이 구간을 나눠 병합하지 않는다.
- T069, T074, T080, T082, T084, T087, T089, T096, T098은 `OnboardingFlowViewModel.kt`와 그 테스트를 차례로 넓힌다. 나란히 진행하지 않는다.
- PR 5a와 #342 T068이 모두 들어와야 초대로 들어오는 길이 이어진다. 한쪽만 있을 때의 기기 확인은 뜻이 없다.
- 스낵바 위치의 ADR은 #344 T093이 쓴다. 이 목록에는 ADR 작업이 없다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
