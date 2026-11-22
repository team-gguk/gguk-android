---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 방 상세 (Room Detail)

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

**목적**: 어떤 스토리보다 먼저 필요한, 이 feature가 처음 정의하는 domain·navigation 타입.

- [x] T001 [P] `Place` 데이터 클래스를 만든다([data-model.md §1](data-model.md)) `core/domain/src/main/kotlin/team/mino/core/domain/model/Place.kt`
- [x] T002 [P] `PlaceRepository` 인터페이스(`observePlaces`·`sharePlaces`·`deletePlace`)를 만든다([contracts/place-repository.md](contracts/place-repository.md)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceRepository.kt`
- [x] T003 [P] `ImmersiveRoute` 빈 마커 인터페이스를 만든다([contracts/entry-dependencies.md](contracts/entry-dependencies.md)) `core/navigation/src/main/java/team/mino/core/navigation/screen/ImmersiveRoute.kt`

---

## 2단계: 기반

**목적**: 네 스토리가 모두 쓰는 데이터 레이어·`RoomRepository` 확장·화면 골격·네비게이션 배선. 데이터 → 도메인 확장 → 화면 골격 → 런처 정리 → 몰입 화면 배선 순으로 읽는다.

### 데이터 레이어 (`:core:data`) — US1(목록 구독)·US3(공유·삭제)이 쓴다, [R-014](research.md#r-014-배포된-서버-api-대조--pin이-place를-감싸는-실제-응답-구조-shareplaces-계약-확정)

- [x] T019 [P] `PinResponse`(서버 `Pin` 스키마 그대로)와 `PlaceResponse`를 한 파일에 정의한다. 서버 응답에 없는 `commentCount`·`isGgukPick`은 T023이 목데이터로 채운다 `core/data/src/main/java/team/mino/core/data/network/dto/response/PinResponse.kt`
- [x] T020 `PlaceApiService`를 만든다 — Ktor `HttpClient`로 `GET /api/v1/pins?roomId=`(목록)·`GET /api/v1/pins/{pinId}`(상세)·`POST /api/v1/pins/{pinId}/duplicate`(공유, body `{roomIds}`)를 호출한다(T019 의존) `core/data/src/main/java/team/mino/core/data/network/service/PlaceApiService.kt`
- [x] T021 `PlaceRemoteDataSource`와 `Impl`을 만든다 — `PlaceApiService` 호출 위임(T020 의존) `core/data/src/main/java/team/mino/core/data/datasource/PlaceRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PlaceRemoteDataSourceImpl.kt`
- [x] T022 [P] `PlaceRemoteDataSource`를 `@Binds @Singleton`으로 바인딩한다(T021 의존) `core/data/src/main/java/team/mino/core/data/datasource/di/PlaceDataSourceModule.kt`
- [x] T023 `PinResponse.toDomain(): Place` 매퍼를 만든다([data-model.md §1](data-model.md) 매핑 그대로). `commentCount`·`isGgukPick`은 서버 미노출이라 임시 목데이터/플레이스홀더로 둔다(T001, T019 의존) `core/data/src/main/java/team/mino/core/data/repository/mapper/PlaceMapper.kt`
- [x] T024 `PlaceRepositoryImpl`을 만든다 — `observePlaces`·`sharePlaces(pinId, targetRoomIds)` 구현(`POST /pins/{pinId}/duplicate` 위임, `409 DUPLICATE_PIN_IN_ROOM`은 `MinoDomainException`으로 매핑). `deletePlace`는 대응 엔드포인트가 없어 임시 목처리([R-014](research.md#r-014-배포된-서버-api-대조--pin이-place를-감싸는-실제-응답-구조-shareplaces-계약-확정))(T002, T021, T023 의존) `core/data/src/main/java/team/mino/core/data/repository/PlaceRepositoryImpl.kt`
- [x] T025 [P] `PlaceRepository`를 `@Binds @Singleton`으로 바인딩한다(T024 의존) `core/data/src/main/java/team/mino/core/data/repository/di/PlaceRepositoryModule.kt`

### `RoomRepository` 확장 (`:core:domain`·`:core:data`) — US4(초대·나가기·위임)가 쓴다, [R-015](research.md#r-015-roomrepository-확장--멤버-목록나가기방장-위임-api-확정-sys-007)

> room-list가 정의한 기존 `RoomRepository`·`RoomRepositoryImpl`에 이 feature가 필요한 메서드 4개를 더한다. room-list의 [breakdown.md](../room-list/breakdown.md)는 다시 열지 않고 이 묶음이 실제 반영을 맡는다([room-list/contracts/room-repository.md](../room-list/contracts/room-repository.md), [contracts/place-repository.md](contracts/place-repository.md) "`RoomRepository` 확장").

- [x] T063 [P] `RoomMember` 데이터 클래스를 만든다([data-model.md §1](data-model.md), [R-016](research.md#r-016-초대-링크-발급-api-확정-sys-006--roommember-신규-도입)) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomMember.kt`
- [x] T064 기존 `RoomRepository`에 `getMembers(roomId): List<RoomMember>`·`createInvitation(roomId): String`·`leaveRoom(roomId)`·`transferOwner(roomId, nextOwnerId)`를 더한다(T063 의존) `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt`
- [x] T065 [P] 기존 `RoomApiService`에 `GET /rooms/{roomId}/members`·`POST /rooms/{roomId}/invitations`·`DELETE /rooms/{roomId}/members/me`·`PUT /rooms/{roomId}/owner` 호출을 더한다 `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt`
- [x] T066 기존 `RoomRemoteDataSource`(+`Impl`)에 T065 대응 메서드를 더한다(T065 의존) `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSourceImpl.kt`
- [x] T067 기존 `RoomMapper`에 멤버 응답 `toDomain(): RoomMember` 매핑을 더한다(T063 의존) `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt`
- [x] T068 기존 `RoomRepositoryImpl`에 T064의 4개 메서드를 구현한다 — `409 OWNER_TRANSFER_REQUIRED`·`403 PERSONAL_ROOM_NOT_ALLOWED` 등 에러코드를 `MinoDomainException`으로 매핑([error_handling.md](../../conventions/error_handling.md))(T064, T066, T067 의존) `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`

### 화면 골격 (`:feature:room/detail/`) — 네 스토리 전부가 쓴다

- [x] T004 기존 파일에 `internal data class RoomDetailMain(val roomId: String) : Route, ImmersiveRoute`를 더한다([contracts/room-detail-main-contract.md](contracts/room-detail-main-contract.md), T003 의존) `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt`
- [x] T005 [P] `enum class PlaceViewType { LIST, CARD }`를 만든다([data-model.md §2](data-model.md)) `feature/room/src/main/java/team/mino/feature/room/detail/model/PlaceViewType.kt`
- [x] T006 `RoomDetailUiState`(`inviteCode`·`roomMembers` 필드 포함)·`LeaveDialogState`를 만든다([contracts/room-detail-main-contract.md](contracts/room-detail-main-contract.md), T001·T005·T063 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailUiState.kt`
- [x] T007 [P] `RoomDetailIntent` sealed interface를 전체 하위 타입과 함께 만든다([contracts/room-detail-main-contract.md](contracts/room-detail-main-contract.md)) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailIntent.kt`
- [x] T008 [P] `RoomDetailSideEffect` sealed interface를 만든다([contracts/room-detail-main-contract.md](contracts/room-detail-main-contract.md)) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailSideEffect.kt`
- [x] T009 `RoomDetailViewModel` 스켈레톤을 만든다 — `RoomRepository`·`PlaceRepository`·`RoomFormLauncher` 주입, 초기 상태 노출만(T002, T006~T008 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T010 `RoomDetailRoute`·`RoomDetailScreen` 스켈레톤을 만든다(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt` `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt`
- [x] T011 `roomGraph()`에 `screen<RoomDetailMain> { entry -> RoomDetailRoute(...) }`를 등록한다(T004, T010 의존) `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt`

### room-list ↔ room-detail 연결 배선 — Activity Launcher 스텁 제거, [R-002](research.md#r-002-화면-전환--navcontrollernavigatepopbackstackifresumed-roomdetaillauncher는-두지-않는다)

> room-list가 Activity 기반 방 상세 전환([room-list R-005](../room-list/research.md))을 폐기하고 nested Route로 바꿨다([room-list R-013·R-014](../room-list/research.md)). 그 정리를 room-detail이 맡기로 했다([PR #248 리뷰 스레드](https://github.com/mash-up-kr/Team-MINO-Android/pull/248)). T011 이후에 진행해 정리와 신설이 동시에 컴파일 불가 상태를 만들지 않게 한다.

- [x] T012 `NavigateToRoomDetail` 처리를 `navController.navigate(RoomDetailMain(effect.roomId))` 직접 호출로 바꾸고 기존 `roomDetailLauncher.launch(...)` 호출을 지운다(T011 의존) `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
- [x] T013 `roomDetailLauncher: RoomDetailLauncher` 생성자 주입을 지운다(T012 의존) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T014 `RoomDetailLauncher`를 삭제한다(T013 의존) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomDetailLauncher.kt`
- [x] T015 `EXTRA_ROOM_DETAIL_ROOM_ID` 상수를 지운다(T012 의존) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T016 `RoomDetailLauncherStub`·`bindRoomDetailLauncher`를 지운다. `RoomFormLauncher` 스텁 바인딩은 `:feature:roomform` 미구현 상태 그대로 유지한다(T014 의존) `feature/room/src/main/java/team/mino/feature/room/di/RoomLauncherStubModule.kt`
- [x] T017 테스트에서 `RoomDetailLauncher` 관련 fake·주입을 지운다(T013 의존) `feature/room/src/test/java/team/mino/feature/room/fake/FakeLaunchers.kt` `feature/room/src/test/java/team/mino/feature/room/main/vm/RoomListViewModelTest.kt`

### 몰입 화면 배선 (`:feature:main`) — [R-003](research.md#r-003-바텀-네비게이션-숨김은-corenavigation의-immersiveroute-마커-인터페이스로-판정)

- [x] T018 `ImmersiveRoute` 판정 기반 `bottomBar` 슬롯 조건부 렌더링을 더한다([contracts/entry-dependencies.md](contracts/entry-dependencies.md), T004 의존) `feature/main/src/main/java/team/mino/feature/main/MainShell.kt`

**체크포인트**: `:app:assembleQaDebug` 통과, 방 리스트 카드 클릭 시 방 상세(빈 화면이어도)로 nested Route 전환, 바텀 네비게이션 숨김.

---

## 3단계: US1 - 방 상세 진입 & 지도·바텀시트 탐색

**목표**: 방 카드 선택 시 그 방 장소만 표시된 지도와 `Half` 시트로 진입하고, `Peek`/`Half`/`Full` 3단 드래그와 `[X]` 복귀가 동작한다.

**독립 검증**: [quickstart.md 시나리오 1~2](quickstart.md) — 정렬·필터·장소 액션·멤버 관리 없이 진입·시트 전환·복귀만으로 검증한다(spec US1 TS-001~003·TS-013).

- [x] T026 [P] [US1] `:core:map` `MinoMap`을 래핑해 해당 방 장소만 마커로 오버레이하는 `RoomDetailMap`을 만든다(T001 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailMap.kt`
- [x] T027 [US1] `OnScreenEntered` 처리를 더한다 — `RoomRepository.getRoom(roomId)` 단건 조회 + `PlaceRepository.observePlaces(roomId)` 구독(T009, T002 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T028 [US1] `OnSheetDraggedUp`/`OnSheetDraggedDown` 처리를 더한다 — [분기 규칙](contracts/room-detail-main-contract.md)대로 `PEEK`/`HALF`/`FULL` 전이(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T029 [US1] `RoomDetailBottomSheet`를 만든다 — `Peek`/`Half`/`Full` 렌더 분기, 헤더(방 제목·설명·장소 수 인디케이터 `{N}개`/`999+개`·멤버 아바타, FR-001)(T026 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailBottomSheet.kt`
- [x] T030 [US1] 더보기[⋮] 위치 분기를 조립한다 — `Peek`은 상단, 그 외는 하단(FR-003, TS-010·TS-011)(T029 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt`
- [x] T031 [US1] `OnCloseClick` 처리를 더한다 — `NavigateBack` SideEffect 발행(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T032 [US1] `NavigateBack` 처리를 연결한다 — `navController.popBackStackIfResumed(entry)` 호출(FR-004, T031, T011 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt`
- [x] T033 [US1] 장소 0개 상태를 처리한다 — 마커 없음, 시트에 빈 상태 표시(EC-001)(T029 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailBottomSheet.kt`

---

## 4단계: US2 - 정렬·필터·뷰 전환

**목표**: 정렬 드롭다운·카테고리 칩으로 장소 목록을 재정렬·필터링하고, 리스트형/카드형 뷰를 전환한다.

**독립 검증**: [quickstart.md 시나리오 3](quickstart.md) — US1이 만든 목록 위에서 정렬·필터·뷰 전환만 검증한다(spec US2 TS-004~006).

- [x] T034 [US2] `OnSortSelected` 처리를 더한다 — `MapMarkerSortOption` 기준 `places` 재정렬(FR-005, T027 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T035 [US2] `OnCategoryFilterSelected` 처리를 더한다 — `PlaceCategoryFilter` 기준 필터링, 해당 카테고리가 없으면 빈 목록(FR-006, EC-003, T027 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T036 [US2] 정렬 드롭다운을 조립한다 — `MinoMenu` 재사용, 펼침 표시 순서 `꾹 Pick`/`전체`/`최신순`/`거리순`/`코멘트순`([R-004](research.md#r-004-정렬-드롭다운카테고리-칩은-room-list가-정의한-domain-enum을-재사용한다)·[R-013](research.md#r-013-더보기-메뉴정렬-드롭다운카테고리-칩은-coredesign-system의-minomenuminochip을-그대로-쓴다), T029, T034 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailBottomSheet.kt`
- [x] T037 [US2] 카테고리 칩을 조립한다 — `MinoChip` 재사용, `전체`/`카페`/`음식점` 3종 고정(T029, T035 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailBottomSheet.kt`
- [x] T038 [US2] `OnViewTypeSelected` 처리를 더한다 — `PlaceViewType` 토글(FR-007, T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T039 [P] [US2] 리스트형 장소 카드 `PlaceCardList`를 만든다(T001 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/PlaceCardList.kt`
- [x] T040 [P] [US2] 카드형 장소 카드 `PlaceCardGrid`를 만든다(T001 의존) `feature/room/src/main/java/team/mino/feature/room/detail/component/PlaceCardGrid.kt`
- [x] T041 [US2] 뷰 토글(좌측=리스트형/우측=카드형)과 `PlaceCardList`/`PlaceCardGrid`를 조립한다(T038, T039, T040 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt`

---

## 5단계: US3 - 장소 액션 (다른 방에 공유 / 장소 삭제)

**목표**: 장소 카드 더보기에서 다른 방에 공유하거나 삭제한다.

**독립 검증**: [quickstart.md 시나리오 4](quickstart.md) — 공유는 실제 API까지, 삭제는 UI 골격까지 검증한다(`deletePlace` 서버 엔드포인트 없음, [R-014](research.md#r-014-배포된-서버-api-대조--pin이-place를-감싸는-실제-응답-구조-shareplaces-계약-확정); spec US3 TS-007~009).

- [x] T042 [P] [US3] 장소 카드 더보기 `PlaceActionMenu`를 만든다 — "다른 방에 공유"·"장소 삭제" 2항목만 고정(`MinoMenu`, EC-007) `feature/room/src/main/java/team/mino/feature/room/detail/component/PlaceActionMenu.kt`
- [x] T043 [US3] `OnPlaceMoreClick` 처리를 더한다(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T044 [P] [US3] 방 선택 시트 `RoomSelectSheet`를 만든다 — `Peek`(디폴트, 240dp)/`Full`(방 4개 이하 416dp·5개 이상 448dp) 2단 드래그, 방 다중 선택. `RoomRepository.observeMyRooms()`를 재사용해 이미 저장된 방은 체크+비활성(EC-004, [R-010](research.md#r-010-sys-003-다른-방에-공유-시트는-featureroomdetailcomponent의-내부-바텀시트다)) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomSelectSheet.kt`
- [x] T045 [US3] `OnShareToOtherRoomClick`/`OnRoomSelectConfirm`/`OnRoomSelectDismiss` 처리를 더한다 — `PlaceRepository.sharePlaces(pinId, targetRoomIds)` 호출([contracts/place-repository.md](contracts/place-repository.md)), `409 DUPLICATE_PIN_IN_ROOM` 도메인 예외 처리, 성공 시 `ShowShareCompleteToast` 발행(FR-009, UX-002, T024 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T046 [P] [US3] 삭제 확인 모달 `PlaceDeleteConfirmDialog`를 만든다 — UX-001 문구 그대로 고정 `feature/room/src/main/java/team/mino/feature/room/detail/component/PlaceDeleteConfirmDialog.kt`
- [x] T047 [US3] `OnPlaceDeleteClick`/`OnPlaceDeleteConfirm`/`OnPlaceDeleteCancel` 처리를 더한다 — `PlaceRepository.deletePlace` 호출, `places` 즉시 갱신(FR-010, SC-003, T024 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T048 [US3] `PlaceActionMenu`·`RoomSelectSheet`·`PlaceDeleteConfirmDialog`를 조립한다(T042, T044, T046 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt`

---

## 6단계: US4 - 멤버 & 방 관리

**목표**: 친구 초대, 방 편집(방장 전용), 나가기/위임을 호출한다.

**독립 검증**: [quickstart.md 시나리오 5](quickstart.md) — 초대 코드 발급·나가기·위임은 실제 API까지([R-015](research.md#r-015-roomrepository-확장--멤버-목록나가기방장-위임-api-확정-sys-007)·[R-016](research.md#r-016-초대-링크-발급-api-확정-sys-006--roommember-신규-도입)), 링크 조립·복사·공유는 UI 골격까지, 방 편집은 `:feature:roomform` 구현 선행 필요(spec US4 TS-010~012).

- [x] T049 [P] [US4] 화면 더보기[⋮] `RoomMoreMenu`를 만든다 — `isOwner`·`isPersonalRoom` 분기로 방 편집(방장 전용)/나가기 노출 결정(`MinoMenu`, [분기 규칙](contracts/room-detail-main-contract.md)) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomMoreMenu.kt`
- [x] T050 [US4] `OnMoreMenuClick`/`OnMoreMenuDismiss` 처리를 더한다(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T051 [P] [US4] 초대 시트 `RoomInviteSheet`를 만든다 — 424dp 고정, 참여자 목록(`roomMembers: List<RoomMember>`) 스크롤 288dp, `inviteCode` 기반 초대 링크(`gguk.org/r/{code}`) 표시. 클립보드 복사·OS 공유 시트 연동은 [TBD]([R-016](research.md#r-016-초대-링크-발급-api-확정-sys-006--roommember-신규-도입)) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomInviteSheet.kt`
- [x] T052 [US4] `OnInviteClick`/`OnInviteSheetDismiss` 처리를 더한다 — `RoomRepository.getMembers`·`createInvitation`을 호출해 `roomMembers`·`inviteCode`를 채운다(T009, T068 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T053 [US4] `OnEditRoomClick` 처리를 더한다 — `NavigateToRoomForm` SideEffect 발행. 편집 모드 extra 키는 [TBD]라 `:feature:roomform` 전까지 임시 목데이터로 둔다([R-009](research.md#r-009-sys-001-방-편집은-roomformlauncher를-편집-모드로-재사용한다))(T009 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T054 [US4] `NavigateToRoomForm` 처리를 연결한다 — `roomFormLauncher.launch(activity, resultLauncher = editRoomResultLauncher)` 호출, 완료 결과 수신 시 `ShowEditCompleteSnackbar`(FR-012, T053 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt`
- [x] T055 [P] [US4] SYS-007 Flow A(일반 멤버 확인 모달) `RoomLeaveConfirmDialog`를 만든다([R-012](research.md#r-012-sys-007-나가기위임은-featureroomdetailcomponent의-내부-확인위임-모달이다)) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomLeaveConfirmDialog.kt`
- [x] T056 [P] [US4] SYS-007 Flow B(방장 확인+위임 모달) `RoomOwnerLeaveDialog`를 만든다([R-012](research.md#r-012-sys-007-나가기위임은-featureroomdetailcomponent의-내부-확인위임-모달이다)) `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomOwnerLeaveDialog.kt`
- [x] T057 [US4] `OnLeaveClick`/`OnLeaveConfirm`/`OnLeaveCancel`·`OnOwnerDelegateSelected`/`OnOwnerDelegateConfirm` 처리를 더한다 — [나가기 플로우 분기 규칙](contracts/room-detail-main-contract.md)대로 `leaveDialogState` 전이. `leaveRoom`의 `409 OWNER_TRANSFER_REQUIRED` 도메인 예외를 잡아 `DelegateOwner`로 전이(멤버 수 사전 조회 없음), `OnOwnerDelegateConfirm`은 `transferOwner` 성공 후 `leaveRoom` 재호출([R-015](research.md#r-015-roomrepository-확장--멤버-목록나가기방장-위임-api-확정-sys-007)). 완료 시 `NavigateToRoomList` 발행(T009, T068 의존) `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T058 [US4] `NavigateToRoomList` 처리를 연결한다 — `navController.popBackStackIfResumed(entry)`(T057, T011 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt`
- [x] T059 [US4] `RoomMoreMenu`·`RoomInviteSheet`·`RoomLeaveConfirmDialog`·`RoomOwnerLeaveDialog`를 조립한다(T049, T051, T055, T056 의존) `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 검증.

- [x] T060 방 상세 화면(SCR-005)을 실기기/에뮬레이터에서 Figma와 대조한다([figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)) [004 방 상세 annotation](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2400-270425&m=dev) `feature/room/src/main/java/team/mino/feature/room/detail/`
- [x] T061 quickstart 검증 시나리오 1~5를 수동 실행하고 결과를 기록한다 `docs/specs/room-detail/quickstart.md`
- [x] T062 `:app:assembleQaDebug`·`ktlintCheck` 통과를 확인한다 `feature/room/`

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. 기반은 데이터 레이어 → `RoomRepository` 확장 → 화면 골격 → 런처 정리 → 몰입 화면 배선 순으로 읽는다. 화면 골격의 `RoomDetailUiState`(T006)는 `RoomMember`(T063)를 읽으므로 `RoomRepository` 확장 묶음이 앞에 있다.
- 런처 정리(T012~T017)는 nested Route 등록(T011) 이후에 한다 — 정리와 신설이 동시에 컴파일 불가 상태를 만들지 않기 위해서다.
- **US1**은 기반만 있으면 시작할 수 있다. **US2**는 US1의 `RoomDetailBottomSheet`(T029)와 `OnScreenEntered`(T027) 위에 정렬·필터를 얹는다. **US3**은 데이터 레이어(T024)만, **US4**는 `RoomRepository` 확장(T068)과 `RoomFormLauncher` 스텁만 있으면 독립적으로 진행할 수 있다. T054의 실제 값 채움 검증은 `:feature:roomform` 구현이 선행돼야 한다([R-009](research.md#r-009-sys-001-방-편집은-roomformlauncher를-편집-모드로-재사용한다)).
- 네 스토리는 `RoomDetailViewModel.kt`·`RoomDetailScreen.kt`·`RoomDetailRoute.kt`를 함께 고치므로 나누지 않고 순차로 처리한다.
- 마무리(T060~T062)는 US1~US4 완료에 의존한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
