---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 알림함 (Notifications)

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

**목적**: `:feature:notifications` 모듈을 빌드에 올린다. 이 단계가 끝나야 이후 모든 코드가 컴파일 대상이 된다.

- [x] T001 `:feature:notifications`를 빌드에 등록한다(`include(":feature:notifications")`, 기존 탭 feature 줄 옆) `settings.gradle.kts`
- [x] T002 `:feature:notifications`의 빌드 스크립트를 만든다 — `alias(libs.plugins.mino.android.feature)` · `namespace = "team.mino.feature.notifications"` · `testImplementation(libs.kotlinx.coroutines.test)`. `feature/home/build.gradle.kts`와 같은 형태다([blueprint.md §프로젝트 구조](blueprint.md)) `feature/notifications/build.gradle.kts`
- [x] T003 매니페스트를 만든다(다른 탭 feature 모듈과 같은 최소 형태) `feature/notifications/src/main/AndroidManifest.xml`

---

## 2단계: 기반

**목적**: 세 스토리가 공통으로 쓰는 도메인 모델·조회 계약·데이터 구현·도착지 해석. 묶음마다 어느 스토리가 쓰는지 제목에 적는다.

### 도메인 모델 (`:core:domain`) — US1·US2·US3가 모두 읽는다

- [x] T004 [P] `NotificationType` 6종 enum을 만든다. 서버 enum 대응은 [data-model.md §1.2](data-model.md)를 따르고, `UNKNOWN` 멤버를 두지 않는다(알 수 없는 값은 항목을 버린다) `core/domain/src/main/kotlin/team/mino/core/domain/model/NotificationType.kt`
- [x] T005 [P] `NotificationTarget`을 `Pin(pinId)` · `Room(roomId)` · `None` sealed로 만든다([data-model.md §1.3](data-model.md)). `placeId`를 싣지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/model/NotificationTarget.kt`
- [x] T006 `Notification` 모델을 만든다([data-model.md §1.1](data-model.md)). T004·T005에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/model/Notification.kt`
- [x] T007 [P] `NotificationPage`를 `items` + `hasNext`로 만든다([data-model.md §1.4](data-model.md)). T006에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/model/NotificationPage.kt`
- [x] T008 [P] `NotificationDestination`을 `PlaceDetail(pinId)` · `RoomDetail(roomId)` · `SaveErrorGuide` sealed로 만든다([data-model.md §1.5](data-model.md)). `Unreachable`을 두지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/model/NotificationDestination.kt`

### 조회 계약과 구현 — US1이 목록을 그리는 원천, US2·US3의 진입점

- [x] T009 `NotificationRepository`를 만든다 — `suspend fun getNotifications(page: Int): NotificationPage`([contracts/notification-repository.md §1](contracts/notification-repository.md)). `pageSize`를 인자로 열지 않는다. T007에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/NotificationRepository.kt`
- [x] T010 응답 DTO를 만든다 — 응답 항목 7필드와 `payload`의 세 갈래([contracts/notification-api.md §1](contracts/notification-api.md)). 기존 `PaginationResponse`를 재사용한다 `core/data/src/main/java/team/mino/core/data/network/dto/response/NotificationResponse.kt`
- [x] T011 `NotificationApiService`를 만든다 — `GET /api/v1/notifications`, `page`를 문자열로 넘기고 `pageSize`는 보내지 않는다. 기존 `RoomApiService`의 형태와 인증 경로를 따른다([contracts/notification-api.md §1](contracts/notification-api.md)). T010에 의존 `core/data/src/main/java/team/mino/core/data/network/service/NotificationApiService.kt`
- [x] T016 [P] [until:T012] `NotificationMapperTest`를 쓴다 — 알 수 없는 `type` 항목만 버리고 나머지는 남는지, `payload` 세 갈래가 각각 옳게 흡수되는지 `core/data/src/test/java/team/mino/core/data/repository/mapper/NotificationMapperTest.kt`
- [x] T012 응답 → 도메인 매퍼를 만든다. 알 수 없는 `type`의 항목을 버리되 목록 전체를 실패시키지 않고(`RoomSummaryMapper`의 선례), `payload`를 `NotificationTarget` 세 갈래로 흡수한다. T006·T010에 의존 `core/data/src/main/java/team/mino/core/data/repository/mapper/NotificationMapper.kt`
- [x] T013 원격 DataSource 인터페이스와 구현을 만든다. T011에 의존 `core/data/src/main/java/team/mino/core/data/datasource/NotificationRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/NotificationRemoteDataSourceImpl.kt`
- [x] T014 `NotificationRepositoryImpl`을 만든다 — 실패를 `Result`로 감싸지 않고 던진다([contracts/notification-repository.md §1](contracts/notification-repository.md)). T009·T012·T013에 의존 `core/data/src/main/java/team/mino/core/data/repository/NotificationRepositoryImpl.kt`
- [x] T015 [P] T013·T014의 Hilt 바인딩을 더한다([contracts/notification-repository.md §4](contracts/notification-repository.md)) `core/data/src/main/java/team/mino/core/data/datasource/di/NotificationDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/di/NotificationRepositoryModule.kt`

### 도착지 해석 — US2·US3가 쓴다

- [x] T018 [P] [until:T017] `ResolveNotificationDestinationUseCaseTest`를 쓴다 — 세 갈래가 각각 옳은 도착지를 내는지. 같은 모듈의 `ResolvePushDestinationUseCaseTest`와 같은 형태다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveNotificationDestinationUseCaseTest.kt`
- [x] T017 `ResolveNotificationDestinationUseCase`를 만든다 — `suspend`가 아니고 저장소를 주입받지 않는 순수 매핑이다([contracts/notification-repository.md §2](contracts/notification-repository.md), [R-008](research.md#r-008-도착지-해석은-usecase가-소유하되-순수-매핑이다)). T005·T008에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveNotificationDestinationUseCase.kt`

---

## 3단계: US1 - 알림 목록 조회

**목표**: 알림 탭에서 받은 알림을 최신순으로 훑어본다. 목록·빈 상태·오류 세 화면과 20건 단위 이어 붙이기가 여기서 완성된다(FR-001~004·006·012·015~019).

**독립 검증**: [quickstart.md §4.1·§4.2·§4.4·§4.5](quickstart.md)를 통과한다 — 알림 탭에 들어가 최신순 20건이 그려지는지, 끝까지 스크롤하면 다음 20건이 이어 붙는지, 0건이면 `받은 알림이 없어요`가, 조회에 실패하면 재시도 가능한 오류가 뜨는지 본다. 행을 눌렀을 때의 이동은 US2의 몫이라 여기서는 확인하지 않는다.

### 화면 모델과 상태

- [x] T019 [P] [US1] `NotificationThumbnail`을 `Image(url: String?)` · `SaveError` 두 갈래로 만든다([data-model.md §2.2](data-model.md)) `feature/notifications/src/main/java/team/mino/feature/notifications/main/model/NotificationThumbnail.kt`
- [x] T021 [P] [US1] [until:T020] `ElapsedTimeFormatterTest`를 쓴다 — SC-005의 경계값 6개(59분/60분/23시간 59분/24시간/6일 23시간/7일) `feature/notifications/src/test/java/team/mino/feature/notifications/main/util/ElapsedTimeFormatterTest.kt`
- [x] T020 [P] [US1] FR-003의 네 구간 경과 시간 포맷터를 만든다. 목록을 받은 시점에 한 번만 계산한다([R-012](research.md#r-012-경과-시간은-목록을-받은-시점에-한-번만-계산한다)) `feature/notifications/src/main/java/team/mino/feature/notifications/main/util/ElapsedTimeFormatter.kt`
- [x] T022 [US1] `NotificationItemUiModel`을 만든다([data-model.md §2.1](data-model.md)). T019·T020에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/model/NotificationItemUiModel.kt`
- [x] T023 [US1] `NotificationUiState`를 만든다 — `phase`(Loading·Content·Empty·Error) · `isAppending` · `appendError`([contracts/notification-ui.md §4.2](contracts/notification-ui.md)). `Loading`과 `Empty`를 가르는 것이 UX-001의 요구다(조회가 끝나 0건임이 확정된 뒤에만 빈 상태). T022에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationUiState.kt`
- [x] T024 [P] [US1] `NotificationIntent`를 만든다 — `Load` · `Retry` · `ReachedEnd` · `RetryAppend` · `NotificationClicked(id)` · `SaveErrorGuideBackClicked`([contracts/notification-ui.md §2](contracts/notification-ui.md)) `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationIntent.kt`
- [x] T025 [P] [US1] `NotificationSideEffect` 네 갈래를 만든다([contracts/notification-ui.md §3](contracts/notification-ui.md)) `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationSideEffect.kt`

### ViewModel

- [x] T027 [US1] [until:T026] `NotificationViewModelTest`를 쓴다 — Fake `NotificationRepository`로 최신순 유지·페이지 이어 붙임·`hasNext` 소진·첫 페이지 실패(`Error`)·추가 페이지 실패(`appendError`, 이미 그린 목록 유지)를 덮는다. `:feature:home`의 ViewModel 테스트 방식을 따른다 `feature/notifications/src/test/java/team/mino/feature/notifications/main/vm/NotificationViewModelTest.kt`
- [x] T026 [US1] `NotificationViewModel`을 만든다 — 첫 페이지 조회와 페이지 이어 붙이기. `hasNext == false`거나 `isAppending`이면 `ReachedEnd`를 무시한다(EC-018). 실패는 첫 페이지와 추가 페이지를 갈라 담는다([R-011](research.md#r-011-실패의-성격이-통로를-가른다)). T009·T023·T024·T025에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationViewModel.kt`

### 화면

- [x] T028 [P] [US1] 알림 행을 만든다 — 썸네일·유형 문구·대상 이름·경과 시간 네 요소, 행 전체가 클릭 영역(UX-005), 한 줄 말줄임으로 높이 고정(UX-007), 읽음 여부 표현 없음(FR-016·UX-009 — 건수 배지도 강조도 두지 않는다)([contracts/notification-ui.md §4.3](contracts/notification-ui.md)). T019에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/NotificationRow.kt`
- [x] T029 [P] [US1] 빈 상태를 만든다 — 스팟 일러스트 + `받은 알림이 없어요`(FR-006) `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/NotificationEmptyContent.kt`
- [x] T030 [P] [US1] 재시도 가능한 오류 상태를 만든다(UX-002·EC-001) `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/NotificationErrorContent.kt`
- [x] T031 [P] [US1] 목록 끝의 `isAppending`·`appendError` 표시를 만든다(UX-011·UX-012·EC-016) `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/NotificationListFooter.kt`
- [x] T032 [US1] `NotificationScreen`을 만든다 — 상단 `알림` 제목과 네 상태 분기. 목록이 화면 최상단부터 시작한다(FR-017·UX-010). 목록 끝 도달을 감지해 `ReachedEnd`를 자동 발생시킨다(UX-011). T028~T031에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationScreen.kt`
- [x] T033 [US1] `NotificationRoute`를 만든다 — 상태 구독과 SideEffect 수집. T026·T032에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationRoute.kt`
- [x] T034 [US1] 그래프를 만든다 — `NotificationGraph`(public) · `NotificationMain`(internal) · `notificationGraph()`([contracts/notification-ui.md §1](contracts/notification-ui.md)). T033에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt`
- [x] T035 [US1] 썸네일·빈 상태·오류 상태에 쓰는 에셋을 넣는다 — 배치 판정은 [`component-asset-placement.md`](../../conventions/component-asset-placement.md)를 따르고, 값은 Figma 원본과 대조한다([`figma-design-fidelity.md`](../../conventions/figma-design-fidelity.md)) `feature/notifications/src/main/res/`

### 셸 배선

- [x] T036 [US1] `MainDestinations.kt`에서 `Notification` Route를 지우고, `MainTab.kt`의 `NOTIFICATION.route`를 `NotificationGraph`로 바꾼다([contracts/notification-ui.md §1](contracts/notification-ui.md)). T034에 의존 `feature/main/src/main/java/team/mino/feature/main/MainDestinations.kt` `feature/main/src/main/java/team/mino/feature/main/MainTab.kt`
- [x] T037 [US1] `screen<Notification> { MainTabPlaceholderScreen(...) }`을 `notificationGraph(...)` 호출로 교체한다. T036에 의존 `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`
- [x] T038 [US1] 푸시 딥링크의 알림 탭 낙하가 콜드(`startTab`)·웜(`pendingTab`) 두 경로 모두 성립하는지 확인한다 — `MainActivity.resolvePendingPushDestination()`이 `MainTab.NOTIFICATION`을 돌려주는 갈래([contracts/notification-ui.md §1](contracts/notification-ui.md), [push-deeplink-contract §5](../push-notification/contracts/push-deeplink-contract.md)). T037에 의존 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`

---

## 4단계: US2 - 알림 클릭 후 대상 화면 이동

**목표**: 알림을 눌러 그 알림이 가리키는 화면으로 곧바로 간다. 장소 대상은 장소 상세로, 공동방 참가는 방 상세로 — 둘 다 저장 탭 안의 화면이라 홀더를 지난다(FR-005·020·022).

**독립 검증**: [quickstart.md §4.6](quickstart.md)을 통과한다 — 장소 대상 알림을 눌러 그 알림이 실어 온 핀의 방 기준으로 장소 상세가 열리는지, 공동방 참가 알림을 눌러 그 방의 방 상세가 열리는지, 두 경우 모두 방을 고르는 단계가 없는지 본다. 클릭 분기와 중복 탭 차단은 `NotificationViewModelTest`(T043)가 독립 검증한다.

- [x] T043 [US2] [until:T039] `NotificationViewModelTest`에 클릭 분기 테스트를 더한다 — 세 갈래가 각각 옳은 SideEffect를 내는지, 빠른 두 번 탭이 한 번만 방출되는지(EC-011) `feature/notifications/src/test/java/team/mino/feature/notifications/main/vm/NotificationViewModelTest.kt`
- [x] T039 [US2] `NotificationViewModel`에 `NotificationClicked` 처리를 더한다 — 도메인 목록에서 `id`로 찾아 T017을 태우고 SideEffect를 방출한다. 처리 중 같은 Intent를 무시한다(EC-011, [contracts/notification-ui.md §2](contracts/notification-ui.md)). T017·T026에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationViewModel.kt`
- [x] T040 [US2] `notificationGraph()`에 `onNavigateToPlaceDetail: (pinId) -> Unit`·`onNavigateToRoomDetail: (roomId) -> Unit` 두 콜백을 더하고 `NotificationRoute`가 SideEffect를 그리로 흘리게 한다([contracts/notification-ui.md §1·§3](contracts/notification-ui.md)). T034·T039에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt` `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationRoute.kt`
- [x] T041 [US2] `MainShell`과 `MainNavHost`에 `onRequestRoomDetail: (roomId: String) -> Unit` 파라미터를 더하고, `MainActivity`가 `roomDetailRequestHolder::request`를 넘긴다 — 홀더는 이미 주입돼 있고 푸시 소비 경로에서만 쓰이고 있다([contracts/notification-ui.md §1](contracts/notification-ui.md)) `feature/main/src/main/java/team/mino/feature/main/MainShell.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt` `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`
- [x] T042 [US2] `notificationGraph(...)` 호출에 두 람다를 채운다 — 장소는 `onRequestPlaceDetail(pinId, PlaceDetailEntryOrigin.NOTIFICATION)`, 방은 `onRequestRoomDetail(roomId)`, 둘 다 뒤에 `navigateToTab(MainTab.SAVED)`([R-010](research.md#r-010-방-대상-알림은-roomdetailrequestholder로-저장-탭에-요청한다)·[R-014](research.md#r-014-장소-상세-진입은-activity가-아니라-저장-탭-홀더를-지난다)). `NOTIFICATION` origin이 UX-013·UX-016을 집행한다 — 알림에서 왔다고 화면의 소속도 나가기 규칙도 달라지지 않는다. T040·T041에 의존 `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`

---

## 5단계: US3 - 저장 오류 안내 확인

**목표**: 저장 오류 알림을 눌러 실패 조건 3줄을 읽는다. 이 화면만은 알림 탭 안에 머물러 바텀 네비게이션이 계속 보인다(FR-010·011).

**독립 검증**: [quickstart.md §4.7](quickstart.md)을 통과한다 — 저장 오류 알림을 눌러 `확인해주세요` 안내 화면이 열리고 바텀 네비게이션이 유지되는지, 뒤로가기가 목록으로 되돌리는지, 다른 탭에 갔다 오면 안내가 아니라 목록이 보이는지 본다.

- [x] T044 [US3] 저장 오류 안내 화면을 만든다 — 스팟 일러스트 + `확인해주세요` + 고정 3줄. ViewModel을 갖지 않는다(EC-013, [contracts/notification-ui.md §4.4](contracts/notification-ui.md)) `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/SaveErrorGuideScreen.kt`
- [x] T045 [US3] `SaveErrorGuide`(internal Route)를 더하고 같은 그래프의 두 번째 목적지로 등록한다 — 그래야 바텀 네비게이션이 배선 없이 유지되고(UX-008), 탭을 떠났다 오면 안내가 아니라 목록이 보인다([R-002](research.md#r-002-저장-오류-안내-화면은-같은-그래프의-두-번째-목적지로-둔다)). T034·T044에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt`
- [x] T046 [US3] `NotificationRoute`가 `NavigateToSaveErrorGuide` SideEffect를 받아 `NavController`로 이동시킨다([contracts/notification-ui.md §3](contracts/notification-ui.md)). T039·T045에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationRoute.kt`
- [x] T047 [US3] 안내 화면의 상단 뒤로가기와 시스템 뒤로가기가 모두 목록으로 되돌리는지 확인한다(FR-011·EC-014). T046에 의존 `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/SaveErrorGuideScreen.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 확인 — 문서 관례, 품질 게이트, quickstart 실행.

- [x] T048 [P] 새 문서를 만들지 않는다는 것을 확인한다 — `feature/*`는 README를 두지 않는 관례이고(README는 `core/*`만 갖는다), `CLAUDE.md` 문서 네비게이션 표도 개별 feature 모듈을 싣지 않으므로 헌법 「새 문서 추가 시 `CLAUDE.md` 표에 한 줄 추가」 조항이 걸리지 않는다([`constitution.md`](../../constitution.md) I). 관례가 바뀌어 README를 두게 되면 그때 같은 변경에서 표를 갱신한다 `feature/notifications/`
- [x] T049 품질 게이트를 실행한다 — `./gradlew :feature:notifications:testDebugUnitTest :core:domain:test :core:data:testDebugUnitTest`와 `lintDebug`. Compose Lint 위반 처리는 [`compose-lint.md`](../../conventions/compose-lint.md)를 따른다 `feature/notifications/` `core/domain/` `core/data/`
- [x] T050 [quickstart.md](quickstart.md) 검증을 실행한다 — §5가 나열한 「검증되지 않는 것」은 제외한다. 성능 지표 셋을 번호로 확인한다 — `SC-001`(탭 진입 후 2초 이내 첫 화면) · `SC-002`(스크롤 중 프레임 드랍 없음) · `SC-011`(첫 화면을 위해 20건을 넘는 알림을 기다리지 않음). 나머지 SC는 결과 지표라 별도 측정 대상이 아니다 `docs/specs/notifications/quickstart.md`

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. T001~T003은 순차다(모듈 등록 → 빌드 스크립트 → 매니페스트).
- 기반은 도메인 모델 → 조회 계약과 구현 → 도착지 해석 순으로 읽는다. 데이터 계열(T010~T016)과 도착지 계열(T017·T018)은 서로 독립이라 나눠 진행할 수 있다.
- 스토리 작업은 실제로 읽거나 컴파일 대상으로 삼는 기반 작업에만 의존한다. US1의 화면 모델(T019~T022)은 도메인 모델(T004~T008)만 있으면 시작할 수 있다.
- **US1**은 다른 스토리에 의존하지 않는다. **US2**는 US1의 `NotificationViewModel`(T026)과 그래프(T034)를 확장하고 T017을 쓴다. **US3**는 US1의 그래프(T034)에 두 번째 목적지를 더하며, `NotificationRoute`의 이동(T046)이 US2의 클릭 처리(T039)를 전제한다.
- T027·T043과 T026·T039는 같은 테스트·ViewModel 파일을 고치므로 나누지 않고 순차로 처리한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
