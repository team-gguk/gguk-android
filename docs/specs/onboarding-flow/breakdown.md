---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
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

**목적**: 다섯 스토리가 함께 쓰는 **온보딩 진행 상태**(US1의 전이 기록, US5의 재개, US5의 스플래시 진입 판정)와 **화면 골격·전환 계약**(US1~US4의 화면이 올라설 셸). 초대 링크(US3)·튜토리얼(US4) 전용 자산은 각 스토리가 갖는다.

### 도메인 — 진행 상태 (US1·US5)

- [x] T003 [P] `OnboardingStep` enum을 만든다(`PROFILE`·`ROOM_FORM`·`INVITE`·`TUTORIAL`) — 정의와 "완료를 값으로 두지 않는" 근거는 [data-model.md §2](data-model.md). T004·T009·T014가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/OnboardingStep.kt`
- [x] T004 `OnboardingProgress`를 만든다(`lastStep`·`createdRoomId`·`isCompleted`). T003에 의존. 필드·기본값은 [data-model.md §2](data-model.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/OnboardingProgress.kt`
- [x] T005 `OnboardingProgressRepository` 4함수 인터페이스를 만든다. T003·T004에 의존. 시그니처와 "쓰기를 한 함수로 합치지 않는" 근거는 [contracts/onboarding-progress.md §1](contracts/onboarding-progress.md). **`:core:domain` 밖에서도 읽히는 계약이다**(T047) `core/domain/src/main/kotlin/team/mino/core/domain/repository/OnboardingProgressRepository.kt`

### 데이터 — 진행 상태 (US1·US5)

- [x] T006 [P] `OnboardingProgressLocalDataSource`와 `Impl`, DI 모듈을 만든다 — 공유 `DataStore<Preferences>`에서 3개 키를 읽고 쓴다. 키 이름·기본값·알 수 없는 `lastStep`의 폴백은 [data-model.md §4.1](data-model.md). **`preferencesDataStore` delegate를 새로 만들지 않는다**([R-007](research.md#r-007-온보딩-진행-상태는-공유-preferences-datastore에-둔다)) `core/data/src/main/java/team/mino/core/data/datasource/OnboardingProgressLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/OnboardingDataSourceModule.kt`
- [x] T044 [P] [until:T007] `OnboardingProgressRepositoryImplTest`를 쓴다 — 키가 전부 비어 있을 때의 기본값 · 세 쓰기 각각의 왕복 · 알 수 없는 `lastStep` 문자열의 폴백 · `markCompleted` 후 `isCompleted`([contracts/onboarding-progress.md §2](contracts/onboarding-progress.md)) `core/data/src/test/java/team/mino/core/data/repository/OnboardingProgressRepositoryImplTest.kt`
- [x] T007 `OnboardingProgressRepositoryImpl`과 그 DI 모듈을 만든다. T005·T006에 의존. DataSource 값을 `OnboardingProgress`로 조립하며 Mapper를 두지 않는다(DTO 없음). 바인딩 배치는 [dependency-injection.md](../../conventions/dependency-injection.md) `core/data/src/main/java/team/mino/core/data/repository/OnboardingProgressRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/OnboardingProgressRepositoryModule.kt`

### 도메인 — 재개 지점 판정 (US1·US5)

- [x] T008 [P] [until:T009] `ResolveOnboardingStepUseCaseTest`를 쓴다 — [contracts/onboarding-progress.md §3](contracts/onboarding-progress.md)의 **다섯 줄 전부**. 특히 `lastStep = INVITE`인데 `createdRoomId == null`이면 `TUTORIAL`로 떨어지는 방어 규칙(FR-004·SC-004) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCaseTest.kt`
- [x] T009 `ResolveOnboardingStepUseCase`를 만든다. T003·T004에 의존. Repository를 주입받지 않는 순수 함수이며 `suspend`가 아니다. `isCompleted`를 보지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveOnboardingStepUseCase.kt`

### 전환 계약과 화면 골격 (US1~US4의 화면, US5의 스플래시 진입)

- [x] T010 [P] `OnboardingLauncher`를 만든다 — `interface OnboardingLauncher : ActivityLauncher` 한 줄. **`ExtraTag.kt`를 건드리지 않는다** — 진입 인자가 없다([contracts/onboarding-launcher.md §2](contracts/onboarding-launcher.md)) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/OnboardingLauncher.kt`
- [x] T011 Route 3종을 만든다(`OnboardingRelay`·`OnboardingInvite(roomId)`·`OnboardingTutorial`) — `@Serializable` 필수. `roomId`가 `String`이라 `typeMap`이 필요 없다([contracts/onboarding-flow-ui.md §1](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingDestinations.kt`
- [x] T012 `OnboardingShell`·`OnboardingNavHost`를 만든다. T001·T011에 의존. 셸은 `MinoScaffold`를 열되 **`bottomBar`를 넘기지 않는다**(FR-005). `TrackScreenViews(navController)`도 셸이 갖는다. 골격은 [feature-module.md 4장](../../architecture/feature-module.md). **매니페스트는 여기서 만들지 않는다** — Activity 클래스가 T018에서 생기므로 먼저 선언하면 Lint `MissingClass`가 뜬다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt`
- [x] T013 `OnboardingLauncherImpl`과 `OnboardingNavigationModule`을 만든다. T010·T012에 의존. `createIntent`에서 `OnboardingActivity`만 지정한다. 스코프는 [contracts/onboarding-launcher.md §5](contracts/onboarding-launcher.md) `feature/onboarding/src/main/java/team/mino/feature/onboarding/di/OnboardingLauncherImpl.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/di/OnboardingNavigationModule.kt`
- [x] T014 `OnboardingFlowUiState`·`OnboardingFlowIntent`·`OnboardingFlowSideEffect`를 정의한다. T003에 의존. 전체 표는 [contracts/onboarding-flow-ui.md §2.1~2.3](contracts/onboarding-flow-ui.md). **진행률을 든 필드를 두지 않는다**(UX-006) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/`

---

## 3단계: US1 - 온보딩을 처음부터 끝까지 밟는다

**목표**: 프로필 저장 → 공동방 생성 → 친구 초대 → 튜토리얼 → 홈으로 이어지는 스텝 머신이 돌고, 각 전환이 진행 상태로 기록된다. 어느 스텝에서도 바텀 네비게이션과 뒤로가기 컨트롤이 없다.

**독립 검증**: 스텝 머신은 `OnboardingFlowViewModelTest`(T015)가 JVM에서 검증한다. 기기에서는 [quickstart.md §4.1](quickstart.md)의 1~3번(프로필 저장 → 공동방 폼 → 친구 초대 도달)과 §4.3의 6번(뒤로가기 컨트롤 없음)을 확인한다. 그래프에 화면이 올라가는 것은 마무리의 T057이므로 기기 확인은 그 뒤에 가능하다.

- [x] T015 [P] [US1] [until:T045] `OnboardingFlowViewModelTest`를 쓴다 — [contracts/onboarding-flow-ui.md §2.4](contracts/onboarding-flow-ui.md) **전이 표 전부**와, 같은 Intent를 두 번 보내도 전이가 한 번만 일어나는 것(UX-005·EC-003). Fake `OnboardingProgressRepository`를 쓴다 `feature/onboarding/src/test/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModelTest.kt`
- [x] T016 [US1] `OnboardingRelayScreen`을 만든다 — 배경만 그리는 빈 화면. 상태를 갖지 않는다([R-005](research.md#r-005-위임-스텝-동안-온보딩은-빈-릴레이-route에-머무른다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/relay/screen/OnboardingRelayScreen.kt`
- [x] T017 [US1] `OnboardingFlowViewModel`에 스텝 전이를 구현한다. T005·T009·T014에 의존. 전이 표가 FR-001·FR-003·FR-004의 단일 출처다. **저장이 전환보다 앞선다**(EC-019·SC-008). 현재 `step` 가드로 중복 전이를 막는다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T018 [US1] `OnboardingActivity`와 매니페스트를 만든다. T012·T017에 의존. 매니페스트는 `OnboardingActivity`를 `android:exported="false"`로 선언하고 **LAUNCHER intent-filter를 두지 않는다**([contracts/onboarding-launcher.md §6](contracts/onboarding-launcher.md)). Activity는 `ActivityResultLauncher` 2개를 등록해 `ProfileLauncher`·`RoomFormLauncher`를 결과 수신 형태로 부르고, 결과를 `OnboardingFlowIntent`로 옮긴다. 넘길 값과 읽을 값은 [contracts/onboarding-launcher.md §4](contracts/onboarding-launcher.md). **`setResult`를 호출하지 않는다**(§3) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` `feature/onboarding/src/main/AndroidManifest.xml`
- [x] T019 [US1] 루트 뒤로가기 처리를 더한다. T018에 의존. 셸의 `BackHandler`가 Activity의 `moveTaskToBack(true)`를 부른다. **온보딩을 끝낸 것으로 보지 않는다** — 완료 표시를 기록하지 않고 스텝도 바꾸지 않는다(FR-007·TS-035·EC-015 · [contracts/onboarding-flow-ui.md §2.5](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt`
- [x] T021 [US1] 홈 진입 배선을 더한다. T017에 의존. `mainLauncher.launch(this, withFinish = true)`를 완료 표시를 기록한 **뒤에** 부른다(FR-019·FR-021·FR-024 · [R-019](research.md#r-019-홈-진입은-mainlauncher를-withfinish--true로-부른다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`

---

## 4단계: US2 - 공동방 만들기를 건너뛴다

**목표**: 공동방 폼의 [건너뛰기]가 친구 초대를 거르고 튜토리얼로 직행한다.

**독립 검증**: 두 갈래는 T015의 전이 표 테스트가 JVM에서 덮는다. 기기에서는 [quickstart.md §4.2](quickstart.md)의 1~4번(확인 모달 없이 튜토리얼 스텝 1, 공동방 0개)을 마무리의 T057 뒤에 확인한다.

- [x] T022 [US2] `OnboardingFlowViewModel`에 `RoomFormSkipped`·`RoomFormCanceled` 전이를 더한다. T017에 의존. `SKIPPED`는 `TUTORIAL`로 직행하고(FR-003·TS-012), `RESULT_CANCELED`는 같은 스텝을 다시 연다([R-020](research.md#r-020-공동방-스텝이-result_canceled로-돌아오면-같은-스텝을-다시-연다)). 두 갈래 모두 T015의 전이 표 테스트가 덮는다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`

---

## 5단계: US3 - 첫 공동방에 친구를 초대한다

**목표**: 방금 만든 공동방의 초대 링크를 확보해 OS 공유 시트와 클립보드로 내보낸다. 두 액션 어느 쪽도 스텝을 넘기지 않는다.

**독립 검증**: 초대 링크 확보는 T023~T025가 JVM에서 검증한다. 기기에서는 [quickstart.md §4.1](quickstart.md)의 4~8번(복사 토스트가 하단 40dp에 뜨고 화면이 머무른다, 5초 뒤에도 그대로, 클립보드 링크가 방금 만든 방을 가리킨다, 공유 시트 취소 후 유지)과 §4.5의 1~3번(확보 실패·연달아 복사)을 마무리의 T057 뒤에 확인한다.

- [x] T023 [P] [US3] [until:T032] `GetInviteLinkUseCaseTest`를 쓴다 — 성공 1건과 실패 전파 1건. **`null`이나 빈 문자열로 뭉개지지 않는 것**이 핵심이다(EC-008 · [contracts/invite-link.md §3](contracts/invite-link.md)) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/GetInviteLinkUseCaseTest.kt`
- [x] T024 [P] [US3] [until:T030] `RoomInvitationRepositoryImplTest`를 쓴다 — 코드 전달 1건, DataSource 예외 전파 1건([contracts/invite-link.md §2](contracts/invite-link.md)) `core/data/src/test/java/team/mino/core/data/repository/RoomInvitationRepositoryImplTest.kt`
- [x] T025 [P] [US3] [until:T031] `InviteLinkBuilderImplTest`를 쓴다 — 주어진 코드로 만들어진 문자열이 기대 형식과 일치하는지 1건([contracts/invite-link.md §4](contracts/invite-link.md)) `core/data/src/test/java/team/mino/core/data/invite/InviteLinkBuilderImplTest.kt`
- [x] T026 [P] [US3] `RoomInvitationRepository`를 만든다 — `suspend fun issueInviteCode(roomId: String): String` 하나. **`RoomRepository`에 얹지 않는다**([R-022](research.md#r-022-invitation-태그의-데이터-계층을-새로-만들고-도메인-계약은-관심사-단위로-둔다) · [ADR](../../adr/2026-08-28-api-service-owned-per-server-tag.md)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomInvitationRepository.kt`
- [x] T027 [P] [US3] `InviteLinkBuilder`를 만든다 — `fun build(inviteCode: String): String`. **도메인은 호스트도 경로도 모른다**([ADR](../../adr/2026-08-24-invite-link-assembly-domain-interface.md)) `core/domain/src/main/kotlin/team/mino/core/domain/invite/InviteLinkBuilder.kt`
- [x] T028 [US3] `InvitationApiService`와 `InvitationResponse`를 만든다 — `POST /api/v1/rooms/{roomId}/invitations`. 경로 문자열과 서버 코드 상수를 **이 파일 안에** 둔다. 봉투 해제는 ApiService가 한다([ADR](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)). 응답 스키마는 [contracts/invite-link.md §1.1](contracts/invite-link.md) `core/data/src/main/java/team/mino/core/data/network/service/InvitationApiService.kt` `core/data/src/main/java/team/mino/core/data/network/dto/response/InvitationResponse.kt`
- [x] T029 [US3] `InvitationRemoteDataSource`와 `Impl`, 그 `di/` 바인딩을 만든다. T028에 의존 `core/data/src/main/java/team/mino/core/data/datasource/InvitationRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/`
- [x] T030 [US3] `RoomInvitationRepositoryImpl`과 그 DI 모듈을 만든다. T026·T029에 의존. **DTO가 이 클래스 밖으로 나가지 않는다** `core/data/src/main/java/team/mino/core/data/repository/RoomInvitationRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/RoomInvitationRepositoryModule.kt`
- [x] T031 [US3] `InviteLinkBuilderImpl`과 그 `di/`를 만든다. T027에 의존. **전 flavor에서 `https://gguk.org/r/{code}`를 만든다 — flavor별 분기를 두지 않는다**([R-028](research.md#r-028-초대-링크-호스트는-전-flavor에서-프로덕션-값을-쓴다)). 서버 문서의 프로덕션 값을 전체에 적용한 **가정**이며, dev·qa 호스트가 다르면 그 빌드의 초대 링크가 열리지 않는다. 되돌릴 때 고칠 자리는 이 파일 하나다 `core/data/src/main/java/team/mino/core/data/invite/InviteLinkBuilderImpl.kt` `core/data/src/main/java/team/mino/core/data/invite/di/`
- [x] T032 [US3] `GetInviteLinkUseCase`를 만든다. T026·T027에 의존. 코드를 받아 링크로 조립한다. 캐시하지 않는다(EC-012) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/GetInviteLinkUseCase.kt`
- [x] T033 [P] [US3] `MinoTopNavigation`에 **우측 아이콘 액션 축을 더한다** — 요구하는 성질 넷과 기각한 형태는 [contracts/design-system-additions.md §4.2](contracts/design-system-additions.md). **기존 파라미터의 의미·기본값을 유지해 `:feature:profile`·`:feature:roomform` 호출부가 깨지지 않게 한다**(§4.3). [X] 아이콘이 `MinoIcons`에 없으면 그 모듈에 더한다. T042(US4)도 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/MinoTopNavigation.kt`
- [x] T034 [P] [US3] `MinoScaffold`의 스낵바 호스트가 `MinoSnackbar`를 그리고 스크린 하단에서 **40dp** 띄우게 바꾼다(UX-003). 소유 근거는 [ADR](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md), 변경 범위는 [contracts/design-system-additions.md §3](contracts/design-system-additions.md). **이 변경이 앱 전체의 토스트 위치·모양을 바꾼다 — 그것이 의도다** `core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/MinoScaffold.kt`
- [x] T035 [P] [US3] 친구 초대 일러스트(노드 `2314-95551`·`2314-95553`·`2314-95565`)를 배치하고 친구 초대 문구·복사 토스트 문구를 더한다 — 포맷·밀도는 [ADR](../../adr/2026-08-19-raster-image-placement-and-format.md), 문구 원문은 [contracts/onboarding-flow-ui.md §3.1·§3.5](contracts/onboarding-flow-ui.md) `feature/onboarding/src/main/res/drawable-mdpi/` `feature/onboarding/src/main/res/drawable-xhdpi/` `feature/onboarding/src/main/res/drawable-xxhdpi/` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T036 [US3] `InviteUiState`·`InviteIntent`·`InviteSideEffect`·`InviteViewModel`을 만든다. T032에 의존. 표는 [contracts/onboarding-flow-ui.md §3.2·§3.3](contracts/onboarding-flow-ui.md). **두 액션은 링크가 없어도 언제나 활성이다**(UX-002·TS-009). 실패 통로는 §3.4 `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/vm/`
- [x] T037 [US3] `InviteScreen`과 `invite/component/`를 만든다. T033·T035·T036에 의존. Figma `2314-95550`. **참여자 목록·[건너뛰기] 텍스트 버튼·진행 표시를 두지 않는다**(FR-010·FR-013·UX-006) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/component/`
- [x] T038 [US3] `InviteRoute`를 만든다. T034·T036·T037에 의존. 클립보드 쓰기와 복사 토스트는 Route가, OS 공유 시트는 Activity가 연다(콜백으로 올린다). **두 SideEffect 어디에도 네비게이션이 없다**(FR-012·TS-019·TS-021). 우상단 [X]는 이 화면의 Intent가 아니라 `onClose` 콜백이다 `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt`
- [x] T058 [US3] `OnboardingActivity`에 공유 시트 처리를 더한다. T018·T038에 의존. `InviteRoute`가 올린 `onShareInviteLink(link)`를 받아 `ACTION_SEND` 인텐트로 OS 공유 시트를 연다. **`resultLauncher`를 쓰지 않는다** — OS가 공유 성공·취소를 구분해 주지 않으므로 시트가 닫혀도 스텝을 넘기지 않는다(FR-011·TS-017·TS-021·EC-010·EC-012 · [contracts/onboarding-flow-ui.md §3.3](contracts/onboarding-flow-ui.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`

---

## 6단계: US4 - 공유 방법 튜토리얼을 본다

**목표**: 5스텝 캐러셀이 dot·스와이프로 오가고, 스텝 5에서만 하단 CTA가 뜬다.

**독립 검증**: 튜토리얼은 ViewModel이 없어 단위 테스트가 없다([R-013](research.md#r-013-튜토리얼-화면은-viewmodel을-두지-않는다)). 마무리의 T057 뒤에 기기에서 [quickstart.md §4.1](quickstart.md)의 9~11번(dot 5개, 스텝 5에서 [건너뛰기]가 사라지고 `꾹 시작하기`가 뜬다)과 §4.3의 3~5번(튜토리얼 뒤로가기), §4.5의 5번(예시 이미지 무반응)을 확인한다.

- [x] T039 [P] [US4] `MinoPaginationDots`·`Defaults`·`Preview`·`token/`을 신설한다 — 필요한 표면 셋(개수·선택 인덱스·탭 콜백)과 **"컴포넌트는 캐러셀을 모른다"** 는 제약은 [contracts/design-system-additions.md §2](contracts/design-system-additions.md). M3 패턴은 [design-system README §6.1](../../../core/design-system/README.md) `core/design-system/src/main/java/team/mino/core/designsystem/component/pagination/`
- [x] T040 [P] [US4] 튜토리얼 예시 이미지 **스텝 1~4**를 배치하고 안내 문구 5종을 더한다 — 문구 원문은 [data-model.md §5](data-model.md). **스텝 5 이미지는 Figma에 자리표시자만 있어 슬롯을 비운 채 둔다**([열린 항목 C](research.md#열린-항목)) `feature/onboarding/src/main/res/drawable-mdpi/` `feature/onboarding/src/main/res/drawable-xhdpi/` `feature/onboarding/src/main/res/drawable-xxhdpi/` `feature/onboarding/src/main/res/values/strings.xml`
- [x] T041 [US4] `TutorialStep`을 만든다. T040에 의존. 스텝 번호·안내 문구·예시 이미지 리소스를 **한 값에서** 낸다. 셋이 한 값에서 나오면 UX-004가 구조로 보장된다([data-model.md §5](data-model.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/model/TutorialStep.kt`
- [x] T042 [US4] `TutorialScreen`과 `tutorial/component/`를 만든다. T033·T039·T041에 의존. Figma `3798-167079`~`3798-167139`. 상단 [건너뛰기]와 하단 CTA는 **현재 페이지 인덱스 하나에서 갈린다**(TS-032). 예시 이미지에 클릭 처리를 붙이지 않는다(FR-020·EC-013) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialScreen.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/component/`
- [x] T043 [US4] `TutorialRoute`를 만든다. T042에 의존. **ViewModel을 두지 않는다**([R-013](research.md#r-013-튜토리얼-화면은-viewmodel을-두지-않는다)). 스텝 위치는 `rememberPagerState(pageCount = { 5 })` 하나이며 복원하지 않는다(EC-022). `BackHandler(enabled = page > 0)`으로 스텝 2~5에서만 한 스텝 앞으로 간다(FR-007·EC-014·EC-016) `feature/onboarding/src/main/java/team/mino/feature/onboarding/tutorial/screen/TutorialRoute.kt`

---

## 7단계: US5 - 온보딩을 끝낸 뒤 앱을 다시 켠다

**목표**: 완료한 설치는 온보딩을 다시 보지 않고, 중단한 설치는 마지막 스텝부터 이어간다. 스플래시가 완료 표시를 함께 읽어 온보딩 진입을 판정한다.

**독립 검증**: 재개 판정은 T008·T044, 진입 판정은 T048이 JVM에서 검증한다. 기기에서는 [quickstart.md §4.4](quickstart.md)의 1~6번(공동방 폼에서 강제 종료 후 재실행하면 공동방 생성 스텝, 공동방 1개 유지)과 §4.1의 12번(완주 후 재실행하면 메인 탭)을 확인한다.

이 단계의 T047~T049는 `docs/specs/splash-screen`에서 이관받은 작업이다. 설계와 계약은 [splash contracts/splash-entry-decision.md](../splash-screen/contracts/splash-entry-decision.md)가 갖고 실행만 여기서 한다 — `OnboardingProgressRepository`가 여기서 처음 생겨 두 변경을 나누면 어느 브랜치도 빌드되지 않는다([splash research.md R-019](../splash-screen/research.md)).

- [x] T048 [US5] [until:T047] `ResolveSplashEntryUseCaseTest`를 **네 조합 전수**로 확장한다 — `등록+미완료 → Onboarding`과 `미등록+완료 → Onboarding`을 더하고, 두 Fake의 호출 기록으로 순서를 검증한다. 로컬 조회 실패가 `Main`으로 오판되지 않는 것도 함께 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
- [x] T045 [US5] `OnboardingFlowViewModel`에 `Start` 전이를 구현한다. T009·T017에 의존. 저장된 진행 상태를 1회 조회해 `ResolveOnboardingStepUseCase`로 재개 지점을 정하고 그 스텝을 연다(FR-023·TS-037). `isLoading`을 상태로 든다([ADR](../../adr/2026-07-25-uistate-isloading-over-sealed-status.md)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/flow/vm/OnboardingFlowViewModel.kt`
- [x] T046 [US5] `InviteRoute`의 재개 경로를 확인한다. T038·T045에 의존. 친구 초대 스텝에서 중단한 뒤 다시 켜면 저장된 `createdRoomId`로 초대 링크를 **다시 확보**하고 공동방을 새로 만들지 않는다(EC-021) `feature/onboarding/src/main/java/team/mino/feature/onboarding/invite/screen/InviteRoute.kt`
- [x] T047 [US5] `ResolveSplashEntryUseCase`에 `OnboardingProgressRepository`를 함께 주입해 두 근거를 조합한다. T005에 의존. 세 갈래는 splash `contracts/splash-entry-decision.md §2`, **`isRegistered()` 선행 호출 제약은 같은 문서 §3**. 순서를 바꾸면 컴파일도 테스트도 통과하면서 프로필 저장이 깨진다([ADR](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)). **같은 커밋에서 `SplashEntry`의 KDoc을 갱신한다** — 두 리프 주석이 "프로필이 없다/있다"로 낡은 의미를 들고 있다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
- [x] T049 [US5] `SplashActivity`의 온보딩 전환을 `ProfileLauncher` 직접 호출에서 `OnboardingLauncher`로 바꾼다. T010·T013에 의존. 고정할 성질 셋은 splash `contracts/splash-ui.md §5`, 교체 근거는 [contracts/onboarding-launcher.md §8](contracts/onboarding-launcher.md). `ProfileLauncher` 주입과 두 extra import가 스플래시에서 빠진다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. 세 스토리의 화면을 그래프에 올리는 합류 지점(T057)과 그 위의 백스택 규칙(T020)을 먼저 닫고, 이어서 디자인 대조, 회귀, 품질 게이트, quickstart의 기기 확인, 이관 작업의 마감을 둔다.

### 그래프 합류 — US1의 릴레이, US3의 친구 초대, US4의 튜토리얼

- [x] T057 `OnboardingNavHost`에 세 화면을 등록하고 `OnboardingShell`·`OnboardingActivity`에 콜백을 잇는다. T016·T018·T038·T043에 의존. `screen<OnboardingRelay>`·`screen<OnboardingInvite>`·`screen<OnboardingTutorial>` 셋을 그래프에 올리고, `InviteRoute`의 `onClose`와 `TutorialRoute`의 `onFinish`를 `OnboardingFlowIntent.InviteClosed`·`TutorialFinished`로 잇는다. `NavigateToInvite`·`NavigateToTutorial` SideEffect는 Activity가 `navController.navigate`로 실행한다([contracts/onboarding-flow-ui.md §1·§2.3](contracts/onboarding-flow-ui.md)). T020의 `popUpTo`가 여기서 만든 호출에 붙는다(FR-003·FR-008·FR-013·FR-019) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingShell.kt` `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`
- [x] T020 T057이 만든 `OnboardingNavHost`의 모든 `navigate` 호출에 `popUpTo(현재) { inclusive = true }`를 적용한다. T057에 의존. 온보딩 백스택에 앞 스텝이 남지 않는 것이 FR-006·TS-007의 구조적 보장이다([R-006](research.md#r-006-앞-스텝-복귀-차단은-백스택-정리로-루트-뒤로가기는-movetasktoback으로-만든다)) `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingNavHost.kt`

### 디자인 대조와 회귀

- [x] T050 [P] Figma 대조 — 친구 초대(`2314-95550`·`2370-67386`)·튜토리얼 5종(`3798-167079`~`3798-167139`)·`MinoPaginationDots`·`MinoTopNavigation` 아이콘 액션. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) §2·§6 `feature/onboarding/` `core/design-system/src/main/java/team/mino/core/designsystem/component/`
- [x] T051 [P] `MinoTopNavigation`·`MinoScaffold` 변경의 회귀를 확인한다 — `:feature:profile`·`:feature:roomform`·`:feature:splash`의 화면이 그대로 보이고 `./gradlew :feature:profile:test :feature:roomform:test :feature:splash:test`가 통과한다 `feature/profile/` `feature/roomform/` `feature/splash/`

### 품질 게이트

- [x] T052 `./gradlew :app:assembleQaDebug` 빌드를 확인한다 — 헌법 §품질 게이트가 정한 최소선 `app/`
- [x] T053 `./gradlew :core:domain:test :core:data:test :feature:onboarding:test` 단위 테스트 전량 통과를 확인한다 `core/domain/` `core/data/` `feature/onboarding/`
- [x] T055 `./gradlew ktlintCheck` 통과를 확인한다 `feature/onboarding/`

### 기기 확인과 마감

- [x] T054 [quickstart.md](quickstart.md) 검증을 실행한다 — §4.1~§4.5 수동 시나리오 전부 `docs/specs/onboarding-flow/quickstart.md`
- [x] T056 splash-screen 작업 목록의 T032·T033·T034를 완료로 닫도록 사용자에게 알린다. T047·T048·T049에 의존. **이 목록이 그 파일을 직접 고치지 않는다** — 이관 작업의 체크 상태는 사람이 확인해 닫는다([splash breakdown.md](../splash-screen/breakdown.md)) `docs/specs/splash-screen/breakdown.md`

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. 기반의 `core/` 작업(T003~T010)은 T001 없이도 할 수 있고, feature 골격(T011~T014)은 T001을 기다린다.
- **US1**은 기반만 있으면 시작할 수 있는 이 feature의 뼈대다. **US2**는 US1의 `OnboardingFlowViewModel`(T017)에 전이를 더하는 것이라 독립 모듈이 아니다. **US3**·**US4**의 도메인·데이터·디자인 시스템·에셋은 US1과 겹치지 않아 병렬로 진행할 수 있고, `MinoTopNavigation`(T033)만 둘이 공유한다. **US5**는 재개가 스텝 머신 위에 얹히므로 T017에 의존하며, 이관 작업(T047~T049)은 T005·T010·T013만 있으면 된다.
- **T057은 합류 지점이다.** 세 화면(T016·T038·T043)과 Activity(T018)가 모두 있어야 착수할 수 있고, T020의 백스택 규칙은 그 위에 붙는다. T057 전에는 그래프가 비어 있는데, 빈 `MinoNavHost`도 컴파일되므로 빌드·Lint·단위 테스트(T052·T053·T055)가 모두 통과한다 — 이 구간을 잡는 것은 T054의 수동 시나리오뿐이다. 그래서 스토리마다의 기기 확인은 T057 뒤에 한다.
- T015의 전이 표 테스트는 US2(T022)와 US5(T045)의 전이까지 덮으므로 T045까지 검증을 기다린다.
- `OnboardingActivity.kt`를 T018·T019·T021·T058·T057이 함께 고치고, `OnboardingFlowViewModel.kt`를 T017·T022·T045가 함께 고친다. 각각 한 사람이 순차로 처리한다.
- 커밋은 T047·T048·T049를 T005와 한 흐름으로 묶는다 — 나누면 `ResolveSplashEntryUseCase`가 존재하지 않는 타입을 참조해 어느 쪽 커밋도 빌드되지 않는다. T033·T034는 다른 feature가 쓰는 파일을 넓히므로 회귀 확인(T051)을 같은 PR에 넣는다.
- T056은 T047~T049가 끝난 뒤에 한다. 이 저장소에는 PR을 검증하는 CI가 없으므로 T052·T053·T055는 로컬에서 직접 돌린다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
