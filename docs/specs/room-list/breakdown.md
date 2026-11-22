---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 방 리스트 탭 (Room List Tab)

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

**목적**: `:feature:room` 모듈 골격을 만들고 저장소에 등록한다.

- [x] T001 `:feature:room`을 빌드에 등록한다(`include(":feature:room")`). 빌드 스크립트에 컨벤션 플러그인과 `:core:domain`·`:core:navigation`·`:core:design-system`·`:core:map`·`:core:common:android`·`:core:common:ui` 의존을 두고, `:feature:main`이 `:feature:room`에 의존하게 한다 `settings.gradle.kts` `feature/room/build.gradle.kts` `feature/main/build.gradle.kts`
- [x] T002 [P] `RoomGraph`(public)·`roomGraph()` 등록 함수 스켈레톤(빈 컴포저블)을 쓰고 `:feature:main` 그래프에 등록한다 `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`

---

## 2단계: 기반

**목적**: `:core:domain` 모델·계약, `:core:data` 구현, 디자인 시스템 승격, 화면 상태 골격. US1~US4 전부가 이 위에 선다. 끝나면 `:app:assembleQaDebug`가 통과해야 한다(빈 화면이라도 그래프 조립 성공).

### 도메인 모델 (`:core:domain`) — US1~US4 전부가 쓴다([data-model.md §1](data-model.md))

- [x] T004 [P] `Room` 데이터 클래스를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/Room.kt`
- [x] T005 [P] `RoomThumbnail` sealed interface(`ColorAndCharacter`/`Collage`)를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomThumbnail.kt`
- [x] T006 [P] `RoomMemberSummary`를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomMemberSummary.kt`
- [x] T007 [P] `RoomListSortOption` enum을 만든다(US2) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomListSortOption.kt`
- [x] T008 [P] `MapMarkerSortOption` enum을 만든다(US1) `core/domain/src/main/kotlin/team/mino/core/domain/model/MapMarkerSortOption.kt`
- [x] T009 [P] `PlaceCategoryFilter` enum을 만든다(US1) `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceCategoryFilter.kt`
- [x] T010 `RoomRepository` 인터페이스에 `observeMyRooms()`·`getRoom()`을 둔다(T004 의존, [contracts/room-repository.md](contracts/room-repository.md)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt`

### 네비게이션 계약 (`:core:navigation`) — US2·US3이 쓴다([contracts/navigation-launchers.md](contracts/navigation-launchers.md))

- [x] T012 [P] `RoomFormLauncher : ActivityLauncher` 인터페이스를 만든다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomFormLauncher.kt`

### 데이터 레이어 (`:core:data`) — US1·US2·US4의 방 데이터([contracts/room-repository.md §구현 위치](contracts/room-repository.md), 백엔드 draft 갭은 [R-012](research.md#r-012-백엔드-draft-api-참고--room-필드-갭은-구현-단계의-임시-목데이터로-메운다))

- [x] T013 [P] `RoomSummaryResponse`를 만든다 — draft `GET /api/v1/rooms` 응답 필드(`id`·`type`·`name`·`description`·`color`·`ownerId`·`inviteCode`·`createdAt`·`pinCount`·`memberCount`·옵션 `hasPlace`·`users`) 기준 `core/data/src/main/java/team/mino/core/data/network/dto/response/RoomSummaryResponse.kt`
- [x] T014 `RoomApiService`를 만든다 — Ktor `HttpClient`로 `GET /api/v1/rooms` 호출(T013 의존) `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt`
- [x] T015 `RoomRemoteDataSource`(+`Impl`)를 만든다 — `RoomApiService` 호출 위임(T014 의존) `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSourceImpl.kt`
- [x] T016 [P] `RoomDataSourceModule`에 `@Binds @Singleton`을 둔다(T015 의존) `core/data/src/main/java/team/mino/core/data/datasource/di/RoomDataSourceModule.kt`
- [x] T017 `RoomSummaryResponse.toDomain(): Room` 매퍼를 만든다. draft에 없는 필드(썸네일 콜라주·`visibleAvatarUrls`·`lastPlaceSavedAt`·`commentCount`)는 임시 목데이터/플레이스홀더로 채운다(T004~T006, T013 의존, [R-012](research.md#r-012-백엔드-draft-api-참고--room-필드-갭은-구현-단계의-임시-목데이터로-메운다)) `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt`
- [x] T018 `RoomRepositoryImpl`에 `observeMyRooms()`·`getRoom()`을 구현한다(T010, T015, T017 의존) `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`
- [x] T019 [P] `RoomRepositoryModule`에 `@Binds @Singleton`을 둔다(T018 의존) `core/data/src/main/java/team/mino/core/data/repository/di/RoomRepositoryModule.kt`

### 디자인 시스템 승격 (`:core:design-system`) — US2의 방 카드가 쓴다([ADR 2026-08-18](../../adr/2026-08-18-room-card-components-in-design-system.md), [R-004](research.md#r-004-방-카드방-색상-칩-컴포넌트는-coredesign-system-승격-대상))

- [x] T020 `:feature:sample`의 `MinoRoomCard.kt`·`MinoRoomCardDefaults.kt`·`MinoRoomCheckBoxCard.kt`·`MinoChipRoom.kt`·`MinoHeaderRoom.kt`·`MinoHeaderRoomDefaults.kt`·`RoomCardContent.kt`·`token/RoomCardTokens.kt`·`token/ChipRoomTokens.kt`·`token/HeaderRoomTokens.kt`를 `roomcard/`(및 하위 `token/`)로 옮긴다. 컴포넌트는 stateless 그대로 두고(도메인 모델을 파라미터로 받지 않음, ADR 「결정」) 시그니처를 바꾸지 않는다 `feature/sample/src/main/java/team/mino/feature/sample/main/component/` `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/`
- [x] T021 `:feature:sample`의 `RoomCardPreview.kt`·`ChipRoomPreview.kt`·`HeaderRoomPreview.kt`를 지우고(ADR 「결과」), 필요하면 `core/design-system` 쪽에 동등한 Preview를 새로 쓴다(T020 의존) `feature/sample/src/main/java/team/mino/feature/sample/main/component/` `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/`

### 화면 상태 골격 (`:feature:room`) — US1~US4 전부가 쓴다([contracts/room-list-main-contract.md](contracts/room-list-main-contract.md), [data-model.md §2](data-model.md))

- [x] T022 `BottomSheetLevel` enum(`PEEK`/`HALF`/`FULL`)을 만든다 `feature/room/src/main/java/team/mino/feature/room/main/model/BottomSheetLevel.kt`
- [x] T023 `RoomListUiState`에 계약의 모든 필드를 둔다(T004~T009, T022 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListUiState.kt`
- [x] T024 [P] `RoomListIntent`에 계약의 모든 Intent를 둔다 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListIntent.kt`
- [x] T025 [P] `RoomListSideEffect`에 계약의 모든 SideEffect를 둔다 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListSideEffect.kt`
- [x] T026 `RoomListViewModel` 스켈레톤을 쓴다 — 초기 상태 노출만, Intent 분기는 각 스토리 단계에서 더한다(T010, T018, T023~T025 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T027 `RoomListRoute`·`RoomListScreen` 스켈레톤을 쓴다 — `RoomListRoute`는 `sheetLevelOverride: BottomSheetLevel?` 시작 인자를 받는다([data-model.md §2](data-model.md), EC-007 대비)(T026 의존) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt` `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`

---

## 3단계: US1 - 지도 & 3단 바텀시트 탐색

**목표**: 탭 진입 시 지도와 `Half` 시트가 뜨고, 드래그로 `Peek`/`Half`/`Full`을 전환하며, 정렬 드롭다운·카테고리 칩으로 지도 마커를 필터링한다.

**독립 검증**: [quickstart.md](quickstart.md) 1~3번 시나리오(TS-001~005, TS-013, TS-015, TS-016). `RoomDetailLauncher`·`RoomFormLauncher`가 스텁이어도 지도·시트·필터는 이 스토리만으로 검증된다.

- [x] T029 [P] [US1] `:core:map` `MinoMap`을 래핑하고 `personalRoom`·`groupRooms` 장소 마커를 오버레이한다 `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListMap.kt`
- [x] T030 [US1] `RoomListViewModel`에 초기 `sheetLevel` 결정 로직을 더한다 — `sheetLevelOverride`가 `null`이면 `HALF`+공동방 수 기준 높이(FR-002), 값이 있으면 그대로 사용(EC-007, T023·T027 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T031 [US1] `RoomListViewModel`에 `OnScreenEntered` 처리를 더한다 — `ContextCompat.checkSelfPermission`로 즉시 조회([R-008](research.md#r-008-위치-권한-조건부-요청은-상태-저장-없이-os-권한-조회로-판정)), 이미 허용이면 실제 위치로 `mapCenter` 설정, 미허용이면 `RequestLocationPermission` SideEffect 발행(T026 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T032 [US1] `RoomListViewModel`에 `OnLocationPermissionResult` 처리를 더한다 — `granted=false`면 기본 디폴트 좌표로 `mapCenter` 설정(EC-002), `true`면 실제 위치로 설정 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T033 [US1] `RoomListRoute`에 위치 권한 런처를 연결한다 — `RequestLocationPermission` SideEffect 구독 시 `[FINE, COARSE]` 권한 요청, 결과를 `OnLocationPermissionResult`로 전달(T031 의존) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
- [x] T034 [US1] `Peek`(88dp)/`Half`(256/360/380dp, 공동방 수 기준)/`Full` 렌더 분기를 가진 바텀시트를 만든다(FR-002) `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListBottomSheet.kt`
- [x] T035 [US1] `RoomListViewModel`에 `OnSheetDraggedUp`/`OnSheetDraggedDown` 분기를 더한다 — [contracts/room-list-main-contract.md 「분기 규칙 — 시트 드래그 전이」](contracts/room-list-main-contract.md) 표 그대로(T026 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T036 [US1] `RoomListScreen`에 정렬 드롭다운을 조립한다 — `:core:design-system` `MinoMenu` 재사용, `OnMapSortSelected` 연결([R-011](research.md#r-011-정렬-드롭다운카테고리-칩은-coredesign-system의-minomenuminochip을-그대로-쓴다)) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`
- [x] T037 [US1] `RoomListScreen`에 카테고리 칩을 조립한다 — `:core:design-system` `MinoChip` 재사용, `OnCategoryFilterSelected` 연결 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`
- [x] T038 [US1] `RoomListViewModel`에 `OnMapSortSelected`·`OnCategoryFilterSelected` 처리를 더한다 — `RoomListMap` 마커 필터링에 반영 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T039 [US1] 현재 위치 버튼을 최소 구현한다 — `OnCurrentLocationClick` 처리로 `mapCenter` 갱신, `sheetLevel == FULL`일 때 숨김(UX-002, [R-010](research.md#r-010-현재-위치-버튼은-room-list가-최소-구현하고-coremap-승격은-별도-결정으로-미룬다)) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt` `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`

---

## 4단계: US2 - 방 목록 조회 및 방 상세 진입 (Full)

**목표**: `Full` 시트에서 개인방 고정 + 공동방 목록을 정렬해 훑고, 방 카드 선택으로 방 상세에 진입한다.

**독립 검증**: [quickstart.md](quickstart.md) 4번 시나리오(TS-006~008, EC-003). 방 상세 전환은 스텁 호출까지만 확인된다.

- [x] T040 [P] [US2] `RoomListBottomSheet`의 `Full` 분기에 방 카드 목록 렌더를 더한다 — 개인방(`내 장소`) 최상단 고정 + 공동방, `:core:design-system` `MinoRoomCard`(T020) 사용(FR-004) `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListBottomSheet.kt`
- [x] T041 [US2] `RoomCardUiModel`(또는 `Room.toRoomCardParams()` 확장 함수)을 만든다 — `MinoRoomCard`는 stateless라 `Room`을 모른다(ADR 「결정」). `Room` → `title`·`placeCountLabel`·`participantImageUrls`·`coverImageUrl`·`memo` 매핑을 이 feature가 소유한다(T004, T020 의존) `feature/room/src/main/java/team/mino/feature/room/main/model/RoomCardUiModel.kt`
- [x] T042 [US2] `RoomListScreen`에 정렬 칩(전체/최근 저장 순/코멘트 순)을 조립한다 — `MinoChip` 재사용, `OnRoomListSortSelected` 연결 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`
- [x] T043 [US2] `RoomListViewModel`에 `OnRoomListSortSelected` 처리를 더한다 — 개인방 고정을 유지한 채 공동방만 재정렬(FR-005) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T044 [US2] `RoomListViewModel`에 `OnRoomCardClick` 처리를 더한다 — `NavigateToRoomDetail` SideEffect 발행 `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`

---

## 5단계: US3 - 신규 공동방 생성

**목표**: 시트 `[+]`로 공동방 생성 폼을 호출하고, 생성 완료 시 방 상세로 직행한다.

**독립 검증**: [quickstart.md](quickstart.md) 5번 시나리오(TS-009, EC-004). 폼 전환은 스텁 호출까지만 확인된다.

- [x] T046 [US3] `RoomListViewModel`에 `OnAddRoomClick` 처리를 더한다 — `NavigateToRoomForm` SideEffect 발행(FR-007) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T047 [US3] `RoomListRoute`에 `RoomFormLauncher` 호출을 연결한다 — `resultLauncher`로 결과 수신(T028 의존) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
- [x] T048 [US3] `RoomListViewModel`에 `OnRoomFormResult` 처리를 더한다 — `createdRoomId`가 있으면 `NavigateToRoomDetail`로 체이닝(FR-007, T044 재사용) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`

---

## 6단계: US4 - 공동방 생성 유도 (Nudge & Ghost Card)

**목표**: 공동방 0개인 사용자에게 Nudge와 Ghost Card로 첫 공동방 생성을 유도한다.

**독립 검증**: [quickstart.md](quickstart.md) 6번 시나리오(TS-010~012, TS-014, EC-005).

- [x] T049 [P] [US4] `RoomNudgeSheet`를 만든다 `feature/room/src/main/java/team/mino/feature/room/main/component/RoomNudgeSheet.kt`
- [x] T050 [P] [US4] `RoomGhostCard`를 만든다 `feature/room/src/main/java/team/mino/feature/room/main/component/RoomGhostCard.kt`
- [x] T051 [US4] `RoomListViewModel`의 `RoomRepository.observeMyRooms()` 구독 리듀서에서 `groupRooms` 갱신마다 `showNudge`·`showGhostCard`를 `groupRooms.isEmpty()` 파생값으로 계산한다(T018, T026 의존, [contracts/room-list-main-contract.md 「분기 규칙 — Nudge·Ghost Card 노출」](contracts/room-list-main-contract.md)) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T052 [US4] `RoomListViewModel`에 `OnNudgeCreateClick` 처리를 더한다 — `NavigateToRoomForm` 재사용(T046과 같은 SideEffect) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T053 [US4] `RoomListViewModel`에 `OnNudgeDismissClick` 처리를 더한다 — `showNudge`만 로컬로 `false`로 접고 `groupRooms`는 그대로 둔다(재진입 시 재계산, TS-014, [R-009](research.md#r-009-nudge-재노출은-클라이언트-상태를-두지-않는다)) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T054 [US4] `RoomListScreen`에 `RoomNudgeSheet`·`RoomGhostCard`를 조립하고 `showNudge`/`showGhostCard`를 바인딩한다 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`

---

## 마무리

**목적**: 전체 스토리에 걸친 최종 검증.

- [x] T055 [quickstart.md](quickstart.md) 1~6번 시나리오를 수동으로 검증한다(7번은 `room-detail`[이슈 #161] 구현 이후로 보류) `docs/specs/room-list/quickstart.md`
- [x] T056 `./gradlew :app:assembleQaDebug` 통과를 확인한다(최소 게이트, `docs/constitution.md` 「검증 장치의 한계」) `app/`
- [x] T057 [P] `ktlintCheck` 통과를 확인한다 `feature/room/`

---

## 폐기된 작업

- [x] T003 [P] [dropped] 기존 `ExtraTag.kt`에 `EXTRA_ROOM_DETAIL_ROOM_ID` 상수를 더한다(`EXTRA_SAMPLE_*` 패턴 그대로) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
  - **폐기 사유**: 방 상세를 Activity 진입형 feature로 열던 설계(`RoomDetailLauncher`)의 작업이다. 방 상세는 `:feature:room` 안에서 `selectedRoomId` 상태로 열리는 구조로 바뀌었다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [R-013](research.md#r-013-scr-005-방-상세는-featureroom의-nested-route다-roomdetaillauncher-폐기)).
  - **조치**: 해당 계약·스텁·배선은 코드에 남아 있지 않다. 조치 불필요
- [x] T011 [P] [dropped] `RoomDetailLauncher : ActivityLauncher` 인터페이스를 만든다(T003 의존) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomDetailLauncher.kt`
  - **폐기 사유**: 방 상세를 Activity 진입형 feature로 열던 설계(`RoomDetailLauncher`)의 작업이다. 방 상세는 `:feature:room` 안에서 `selectedRoomId` 상태로 열리는 구조로 바뀌었다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [R-013](research.md#r-013-scr-005-방-상세는-featureroom의-nested-route다-roomdetaillauncher-폐기)).
  - **조치**: 해당 계약·스텁·배선은 코드에 남아 있지 않다. 조치 불필요
- [x] T028 [dropped] `RoomDetailLauncher`·`RoomFormLauncher`의 임시 스텁 구현 + `@Binds`를 쓴다. 두 대상 모듈이 없어 Hilt 그래프 컴파일이 막히는 문제의 임시 조치이며, 대상 모듈이 생기면 이 파일을 지우고 그 모듈의 `di/`가 바인딩을 넘겨받는다([R-005](research.md#r-005-scr-005-방-상세-전환은-activity-기반-진입형-feature-계약으로-모델링-재검토됨2026-08-26)·[R-006](research.md#r-006-sys-001-공동방-생성-폼-진입도-activity-기반-계약으로-모델링), [quickstart.md 선행 조건](quickstart.md))(T011, T012 의존) `feature/room/src/main/java/team/mino/feature/room/di/RoomLauncherStubModule.kt`
  - **폐기 사유**: 방 상세를 Activity 진입형 feature로 열던 설계(`RoomDetailLauncher`)의 작업이다. 방 상세는 `:feature:room` 안에서 `selectedRoomId` 상태로 열리는 구조로 바뀌었다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [R-013](research.md#r-013-scr-005-방-상세는-featureroom의-nested-route다-roomdetaillauncher-폐기)).
  - **조치**: 해당 계약·스텁·배선은 코드에 남아 있지 않다. 조치 불필요
- [x] T045 [US2] [dropped] `RoomListRoute`에 `RoomDetailLauncher` 호출을 연결한다 — `roomDetailLauncher.launch(activity) { putExtra(EXTRA_ROOM_DETAIL_ROOM_ID, roomId) }`(T028, T044 의존) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
  - **폐기 사유**: 방 상세를 Activity 진입형 feature로 열던 설계(`RoomDetailLauncher`)의 작업이다. 방 상세는 `:feature:room` 안에서 `selectedRoomId` 상태로 열리는 구조로 바뀌었다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [R-013](research.md#r-013-scr-005-방-상세는-featureroom의-nested-route다-roomdetaillauncher-폐기)).
  - **조치**: 해당 계약·스텁·배선은 코드에 남아 있지 않다. 조치 불필요

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. 기반은 도메인 → 네비게이션 계약 → 데이터 → 디자인 시스템 승격 → 화면 상태 골격 순으로 읽으며, 끝나면 모든 스토리가 시작할 수 있다.
- **US1**은 기반만으로 완결 검증되는 MVP다. **US2**는 US1의 `RoomListBottomSheet.kt`(T034) 위에 `Full` 분기(T040)를 얹는다. **US3**은 런처 스텁(T028)만 있으면 독립적이고, `NavigateToRoomDetail`(T044)을 재사용한다. **US4**는 US1의 `RoomListScreen` 조립(T036~T039) 뒤에 컴포넌트를 붙이고 US3의 `NavigateToRoomForm`(T046)을 재사용한다.
- `RoomListViewModel.kt`·`RoomListScreen.kt`·`RoomListRoute.kt`를 여러 스토리가 이어서 고치므로, 그 파일에 닿는 작업은 스토리 사이에서도 순차로 처리한다.
- 마무리는 US1~US4가 모두 끝난 뒤다. 실기기 종단 검증(T055)은 익명 세션 확보와 Maps API 키 제한 설정에 의존한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
