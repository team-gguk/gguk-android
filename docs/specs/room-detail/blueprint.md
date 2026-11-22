---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 방 상세 (Room Detail)

## 요약

방 리스트에서 방을 고르면 그 방에 저장된 장소만 지도와 3단(`Peek` 88dp / `Half` 444dp / `Full`) 바텀시트로 탐색한다(FR-001·FR-002). 처음 진입하면 시트는 `Half`이고, [X]로 닫으면 방 리스트로 돌아간다(FR-004). 방 리스트가 방 상세의 단계를 이어받지 않는 것과 재진입 시 `Half`로 시작하지 않는 것은 spec FR-001·FR-004·UX-003과 어긋나며 구현 결함으로 남긴다(아래 미정 항목). 장소 목록은 정렬·카테고리·리스트형/카드형으로 바꿔 보고(FR-005~FR-007), 장소 카드 [...]로 다른 방에 공유하거나 삭제한다(FR-008~FR-010·FR-014). 시트 헤더에서 친구 초대, 방 편집, 방 나가기를 연다(FR-011~FR-013).

방 상세는 **별도 모듈도, 별도 Route도 아니다.** 탭 feature `:feature:room`의 유일한 목적지 `RoomMain` 안에서 `RoomListUiState.selectedRoomId`가 세워지면 `RoomListScreen`의 `detailContent` 슬롯에 그려진다. 지도(`RoomListMap`)는 방 리스트·방 상세·장소 상세가 한 컴포지션에서 함께 쓴다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)). 시트 단계는 화면 상태다([R-005](./research.md)). 장소 목록은 서버가 정렬·필터·페이지를 처리하는 `GET /api/v1/pins`로 20개씩 받는다. 공유는 장소 상세와 한 벌인 [SYS-003] 시트로 `POST /api/v1/pins/{pinId}/duplicate`를 부르고, 초대·나가기·방장 위임은 `RoomRepository`의 방 단위 API를 쓴다([R-014](./research.md)·[R-015](./research.md)·[R-016](./research.md)). 방 편집은 `RoomFormLauncher`를 편집 모드로 연다([R-009](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2(assisted inject로 `roomId`를 ViewModel에 넘긴다), Ktor 3.3.0, Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, Coil 3.3.0(장소 사진), maps-compose 7.0.0(`:core:map` 경유). `:feature:room`은 `mino.android.feature` 컨벤션 플러그인에 `:core:map`·`maps-compose`만 더한다(`feature/room/build.gradle.kts`). `:core:data`는 의존하지 않는다
- **저장소**: 원천은 꾹 서버(`https://api.gguk.org`)다. 이 feature는 로컬에 저장하지 않는다
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. `:feature:room`은 `testOptions.unitTests.isReturnDefaultValues = true`이고 `src/test/.../fake/`에 Repository·Launcher fake가 있다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:room`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(진입 3초 안에 지도와 `Half` 시트)은 지도를 새로 만들지 않고 방 리스트의 지도를 그대로 쓰는 구조와, 방 조회·멤버 조회·첫 페이지 조회를 함께 시작하는 처리로 만족한다. 계측 장치는 두지 않는다. SC-002(드래그 한 번에 인접 단계)는 `OnSheetDraggedUp`/`Down`이 한 단계씩만 옮기는 전이로 만족한다. SC-003(삭제 즉시 반영)은 삭제 성공 직후 목록과 헤더 개수를 함께 갱신하는 처리로 만족한다. SC-004(공유 중 화면 이탈 없음)는 공유 완료가 화면 전환 없이 토스트만 띄우는 것으로 만족한다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 정렬·카테고리는 `:core:domain`의 `MapMarkerSortOption`·`PlaceCategoryFilter` 하나를 방 리스트와 함께 쓰고([R-004](./research.md)), 시트 단계는 `BottomSheetLevel` 하나를 쓴다([R-005](./research.md)). [SYS-003] 공유 시트(`RoomShareSheet`)와 공유 완료 토스트(`showShareCompleted`)는 장소 상세와 한 벌이고, 공유 API도 `PlaceRepository.duplicatePin` 하나다. 멤버 목록은 초대 시트와 위임 선택이 `RoomMember` 하나를 쓴다([R-016](./research.md)) |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:room`은 `:core:domain`·`:core:navigation`·`:core:design-system`·`:core:common:*`·`:core:map`만 쓰고 다른 feature 모듈을 모른다. 방 편집은 `:core:navigation`의 `RoomFormLauncher` 계약으로만 `:feature:roomform`을 연다. 탭 셸은 방 상세의 존재를 모르고, 바텀 네비게이션 숨김은 `:core:common:ui`의 `LocalBottomNavVisibility`로 화면이 요청한다. Repository 구현과 바인딩은 `:core:data`의 `repository/di/`가 갖는다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-016에 있다. 방 상세를 Route로 나누지 않고 지도를 공유하는 구조는 [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)가, 나가기 분기를 멤버 수로 먼저 고르게 된 경위는 [failures/2026-08-30-leave-flow-member-count.md](../../failures/2026-08-30-leave-flow-member-count.md)가 기록한다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. 장소 상세 화면의 구성, 방 편집 폼, 초대·나가기 정책 자체, 지도 카메라·마커 규칙은 spec이 다른 문서에 넘긴 범위라 끌어오지 않고 그 표면을 쓰기만 한다. 장소 목록의 페이지 나누기는 요구사항이 아니라 FR-001을 채우는 방식이다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 위반(아래에 정당화) | 예상 가능한 실패는 `MinoDomainException`으로 올라오고, ViewModel은 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비해 CEH에 닿지 않는다. 주 데이터(방·첫 페이지) 실패는 `RoomDetailUiState.loadError`로, 사용자 액션 실패는 `DomainErrorEmitter`로 보낸다. 그러나 `RoomDetailRoute`가 `CollectDomainError`를 두지 않아 방출된 실패가 화면에 닿지 않고, `RoomDetailScreen`은 `loadError`를 그리지 않는다. [error_handling.md](../../conventions/error_handling.md) §5와 어긋나며 구현 결함으로 남긴다(아래 미정 항목). `409 OWNER_TRANSFER_REQUIRED`만 ViewModel이 지역 분기한다 |

## 구조

```text
feature/room/
├── build.gradle.kts                          # mino.android.feature + :core:map·maps-compose, isReturnDefaultValues
└── src/
    ├── main/java/team/mino/feature/room/
    │   ├── RoomNavigation.kt                 # RoomGraph·RoomMain(initialRoomId)·roomGraph() — 방 상세는 목적지가 아니다
    │   ├── ShareCompletedToast.kt            # showShareCompleted — 공유 완료 3초 토스트(장소 상세와 공용)
    │   ├── component/
    │   │   ├── RoomShareSheet.kt             # [SYS-003] 방 선택 시트(장소 상세와 공용)
    │   │   ├── RoomShareItem.kt              # RoomSummary → RoomShareItem(alreadySaved)
    │   │   ├── PlaceImage.kt · RoomColorMapping.kt · SheetParts.kt
    │   ├── main/                             # 방 리스트(room-list). 방 상세를 호스팅한다
    │   │   ├── screen/RoomListRoute.kt       # selectedRoomId면 RoomDetailRoute를 detailContent로 넘긴다
    │   │   ├── screen/RoomListScreen.kt      # 지도 + detailContent 슬롯
    │   │   ├── model/BottomSheetLevel.kt     # PEEK/HALF/FULL
    │   │   └── vm/RoomListViewModel.kt · RoomListUiState.kt · RoomListIntent.kt
    │   └── detail/
    │       ├── screen/
    │       │   ├── RoomDetailRoute.kt
    │       │   ├── RoomDetailScreen.kt
    │       │   └── RoomDetailScreenPreview.kt
    │       ├── vm/
    │       │   ├── RoomDetailIntent.kt
    │       │   ├── RoomDetailSideEffect.kt
    │       │   ├── RoomDetailUiState.kt      # + LeaveDialogState
    │       │   └── RoomDetailViewModel.kt
    │       ├── model/
    │       │   ├── PlaceViewType.kt          # LIST/CARD
    │       │   └── MockPlaceThumbnail.kt     # 사진 없는 장소의 대체 이미지
    │       └── component/
    │           ├── RoomDetailBottomSheet.kt  # 헤더·정렬·카테고리·뷰 토글·지도 위 컨트롤(+Preview)
    │           ├── RoomDetailDraggableSheet.kt
    │           ├── RoomMemberAvatarStack.kt · token/RoomMemberAvatarStackTokens.kt
    │           ├── RoomMoreMenu.kt
    │           ├── PlaceCardList.kt · PlaceCardGrid.kt · LazyListLoadMore.kt (+Preview)
    │           ├── PlaceActionMenu.kt
    │           ├── PlaceDeleteConfirmDialog.kt (+Preview)
    │           ├── RoomInviteSheet.kt (+Preview)
    │           ├── RoomConfirmDialog.kt
    │           ├── RoomLeaveConfirmDialog.kt (+Preview)
    │           └── RoomOwnerLeaveDialog.kt (+Preview)
    └── test/java/team/mino/feature/room/
        └── fake/FakeRoomRepository.kt · FakeRoomPlacesRepository.kt · FakePlaceRepository.kt ·
                FakeProfileRepository.kt · FakeLaunchers.kt · FakeLocationContext.kt

core/domain/src/main/kotlin/team/mino/core/domain/
├── model/Place.kt · RoomMember.kt · MapMarkerSortOption.kt · PlaceCategoryFilter.kt
├── repository/RoomPlacesRepository.kt        # observePlaces·getPlacesPage·deletePlace, DEFAULT_PLACES_PAGE_SIZE
├── repository/PlaceRepository.kt             # duplicatePin
├── repository/RoomRepository.kt              # getRoom·getRooms(placeId)·getMembers·createInvitation·leaveRoom·transferOwner
├── usecase/GetRoomPickerRoomsUseCase.kt
└── invite/InviteLinkBuilder.kt

core/data/src/main/java/team/mino/core/data/
├── network/service/PlaceApiService.kt        # GET /pins, DELETE /pins/{pinId}
├── network/service/PinApiService.kt          # POST /pins/{pinId}/duplicate
├── network/service/RoomApiService.kt         # rooms·members·invitations·owner
├── network/dto/response/PinResponse.kt · RoomResponse.kt · RoomSummaryResponse.kt · InvitationResponse.kt
├── network/dto/request/PinDuplicateRequest.kt
├── datasource/PlaceRemoteDataSource(+Impl) · PinRemoteDataSource(+Impl) · RoomRemoteDataSource(+Impl)
├── repository/RoomPlacesRepositoryImpl.kt · PlaceRepositoryImpl.kt · RoomRepositoryImpl.kt
├── repository/mapper/PlaceMapper.kt · RoomMapper.kt · RoomSummaryMapper.kt
├── repository/di/RoomPlacesRepositoryModule.kt · PlaceDetailRepositoryModule.kt · RoomRepositoryModule.kt
└── invite/InviteLinkBuilderImpl.kt · invite/di/InviteLinkModule.kt

core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomFormLauncher.kt · ExtraTag.kt
core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/LocalBottomNavVisibility.kt
```

**구조 결정**: 방 상세는 저장 탭 지도 위의 시트 분기다. 지도와 카메라는 다시 만들 비용이 큰 캔버스라 방 리스트·방 상세·장소 상세가 같은 컴포지션 안에서 공유하고, 그래서 방 상세는 Route가 아니라 `RoomMain` 안의 로컬 상태(`selectedRoomId`)로 열고 닫는다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [feature-module.md](../../architecture/feature-module.md)). 화면 코드는 탭 feature의 화면 디렉터리 규칙대로 `detail/` 아래에 둔다([R-001](./research.md)). `RoomDetailRoute`·`RoomDetailScreen`은 `BoxScope` 확장이라 지도를 담은 `Box` 안에서 위치를 잡는다. ViewModel은 화면 인자가 아니라 `hiltViewModel(key = roomId)`의 assisted factory로 `roomId`를 받는다. 공유·초대·나가기는 Activity 전환이 아니라 이 화면의 시트·다이얼로그다([R-010](./research.md)·[R-011](./research.md)·[R-012](./research.md)). 데이터 계층은 엔드포인트의 OpenAPI 태그 단위로 서비스를 나누고([core/data/README.md](../../../core/data/README.md)), 방 단위 동작은 `RoomRepository`, 방의 장소 목록은 `RoomPlacesRepository`, 핀 한 개의 동작은 `PlaceRepository`가 맡는다([R-008](./research.md)·[R-015](./research.md)). 메뉴·칩·헤더는 `:core:design-system` 컴포넌트를 조립한다([R-013](./research.md), [component-asset-placement.md](../../conventions/component-asset-placement.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `RoomListRoute` · `RoomListScreen.detailContent`(호스트) | `feature/room/src/main/java/team/mino/feature/room/main/screen/` | `selectedRoomId != null`이면 `RoomDetailRoute(roomId, onBack, onCurrentLocationClick, onOpenPlaceDetail, onLeaveRoom)`를 지도 위 슬롯에 그린다. `onBack`은 `RoomListIntent.OnCloseRoomDetailClick`으로 `selectedRoomId`만 비우고, 방 리스트는 자기 `sheetLevel`을 그대로 유지한다. 방 상세의 단계를 넘겨받지 않으므로 방 상세 `Full`에서 닫아도 방 리스트는 이전 단계로 돌아온다. spec FR-004·UX-003(TS-002)과 어긋나며 구현 결함으로 남긴다(아래 미정 항목). `onOpenPlaceDetail(pinId)`는 `RoomListIntent.OnPlaceSelected`로, `onLeaveRoom(message)`은 방 상세를 닫고 이 Route의 스코프에서 토스트를 띄운다. 이 Route는 방 리스트 소관이고 방 상세는 이 세 콜백만 쓴다 | FR-004, FR-013, UX-003 |
| `RoomListViewModel`의 지도 갈래(소비만) | `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` | `selectedRoomId`가 있으면 그 방의 핀만 지도에 남기고, 지도 마커 탭과 [현재 위치]를 처리한다. 방 상세는 지도를 그리지 않는다 | FR-001 |
| `RoomDetailRoute` | `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt` | `ON_RESUME`마다 `OnScreenEntered`, 컴포지션을 떠날 때 `OnScreenExited`를 보낸다. `BackHandler`는 `dismissibleOverlayIntent`가 있을 때만 켜서 열린 오버레이부터 닫는다. 사이드 이펙트를 실행한다. `NavigateBack`은 `onBack()`, `NavigateToRoomForm`은 `RoomFormLauncher`에 `EXTRA_ROOM_FORM_ROOM_ID`를 실어 결과를 받고, `NavigateToCreateRoomForm`은 생성 모드로 연다. 공유 완료는 `showShareCompleted`, 편집 완료는 `방 편집이 완료되었어요` 스낵바, 초대는 OS 공유 시트와 클립보드로 처리한다. `DomainErrorEmitter`의 실패를 수집하지 않는다(`CollectDomainError` 없음). 헌법 P-005([error_handling.md](../../conventions/error_handling.md) §5)와 어긋나며 구현 결함으로 남긴다(아래 미정 항목) | FR-004, FR-009, FR-011, FR-012, FR-013, UX-002 |
| `RoomDetailScreen` | `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt` | 지도 위에 `RoomDetailMapControls`(정렬 트리거 + 카테고리)와 [현재 위치] 버튼을 `Full`이 아닐 때만 얹는다. `RoomDetailBottomSheet`를 그리고 `viewType`에 따라 `PlaceCardList`/`PlaceCardGrid`를 본문 슬롯에 넣는다. 장소가 없으면 빈 상태를 그린다. `loadError`는 상태에 담기기만 하고 화면에 그리지 않는다. 헌법 P-005([error_handling.md](../../conventions/error_handling.md) §5)와 어긋나며 구현 결함으로 남긴다(아래 미정 항목). 공유 시트, 삭제 모달, 초대 시트, `leaveDialogState`별 모달을 상태로만 띄운다 | FR-001, FR-005, FR-006, FR-007, FR-009, FR-010, FR-011, FR-013 |
| `RoomDetailUiState` · `LeaveDialogState` | `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailUiState.kt` | 방(`room`), `sheetLevel`(기본 `HALF`), 장소 목록과 페이지 상태, `sortOption`·`categoryFilter`·`viewType`, `isOwner`·`isPersonalRoom`, 메뉴·공유·초대·삭제·나가기 오버레이 상태, `loadError`를 든다. 파생 값 `isShareEnabled`(하나 이상 골랐고 보내는 중이 아님)와 `dismissibleOverlayIntent`(얼럿 → 시트 → 메뉴 순)를 둔다. `LeaveDialogState`는 `None`·`ConfirmMember`·`ConfirmOwnerSingle`·`ConfirmOwnerDelegateIntro`·`DelegateOwner`다([화면 계약](./contracts/room-detail-main-contract.md)) | FR-001, FR-002, FR-009, FR-013 |
| `RoomDetailIntent` · `RoomDetailSideEffect` | `feature/room/src/main/java/team/mino/feature/room/detail/vm/` | 진입·이탈, 시트 드래그, 정렬·카테고리·뷰 선택, 다음 페이지, 닫기, 장소 탭·더보기·공유·삭제, 공유 시트 토글·확정·새 방 만들기와 그 결과, 더보기·초대·편집·나가기·위임과 편집 결과를 인텐트로 받는다. 사이드 이펙트는 `NavigateBack`·`NavigateToPlaceDetail(pinId)`·`NavigateToRoomForm`·`NavigateToCreateRoomForm`·`ShowShareCompleteToast`·`ShowEditCompleteSnackbar`·`LeaveRoomCompleted(message)`·`ShareInviteLink(link)`·`CopyInviteLink(link)`다 | FR-001~FR-013 |
| `RoomDetailViewModel`(+`Factory`) | `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt` | ① 진입하면 `getRoom`과 `currentUserId`를 함께 불러 `isOwner`·`isPersonalRoom`을 정하고, `getMembers`로 헤더 아바타를 채우고, 첫 페이지를 받는다. ② 시트는 한 번에 한 단계만 옮긴다. 화면을 떠나면(`OnScreenExited`) 오버레이 상태만 지우고 `sheetLevel`은 두므로, `hiltViewModel(key = roomId)`가 같은 인스턴스를 돌려주는 재진입에서는 이전 단계로 열린다. spec FR-001(진입 기본값 `Half`)과 어긋나며 구현 결함으로 남긴다(아래 미정 항목). ③ 정렬·카테고리가 바뀌면 진행 중인 조회를 취소하고 0페이지부터 다시 받는다. 거리순은 마지막으로 알려진 위치가 없으면 바꾸지 않는다. ④ 다음 페이지는 로딩 중이거나 남은 페이지가 없으면 무시한다. ⑤ 공유 시트를 열 때 `GetRoomPickerRoomsUseCase(place.placeId)`로 이미 담긴 방을 받고, 확정하면 `duplicatePin(place.id, selected)` 후 토스트를 보낸다. ⑥ 삭제 확정은 `deletePlace` 성공 뒤 목록에서 빼고 `room.placeCount`를 1 줄인다. ⑦ 초대는 `getMembers`와 `createInvitation`을 함께 부르고 `InviteLinkBuilder`로 링크를 만든다. ⑧ 나가기는 `OnLeaveClick` 시점에 방장 여부와 멤버 수로 모달을 고르고, `leaveRoom`의 `409`가 오면 위임 선택으로 넘어간다. 위임 확정은 `transferOwner` 뒤 `isOwner`를 내리고 `leaveRoom`을 잇는다([R-015](./research.md), [failures/2026-08-30](../../failures/2026-08-30-leave-flow-member-count.md)). ⑨ 편집 결과가 `UPDATED`면 방을 다시 불러 스낵바를 보낸다 | FR-001, FR-002, FR-005, FR-006, FR-009, FR-010, FR-011, FR-012, FR-013, UX-002 |
| `RoomDetailBottomSheet` · `RoomDetailDraggableSheet` · `RoomDetailMapControls` | `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomDetailBottomSheet.kt` · `RoomDetailDraggableSheet.kt` | 시트 높이는 `Peek` 88dp 이상, `Half` 444dp 고정, `Full`은 화면 전체다. 드래그 결과를 `onDraggedUp`/`onDraggedDown`으로 올린다. 헤더는 `MinoHeaderRoom`(방 제목·설명·`formatPlaceCountText` — 999개 초과는 `999+개`)과 첫 줄(멤버 아바타 + [⋮] + [X])로 세 단계 공통이다. [X]는 모든 단계에서 보인다. `Full`의 둘째 줄은 정렬 드롭다운과 뷰 토글, 그 아래 카테고리 줄이다. 정렬 메뉴는 `MapMarkerSortOption.entries` 순서(꾹 Pick → 전체 → 최신순 → 거리순 → 코멘트순)로 그린다. `Peek`은 헤더만 그린다 | FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007 |
| `RoomMoreMenu` | `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomMoreMenu.kt` | 헤더 [⋮] 버튼에 붙는 `MinoMenu`. 방장이면 `방 편집`·`방 나가기`, 멤버면 `방 나가기`만 보인다. 개인방이면 버튼과 메뉴를 그리지 않는다. 펼침 방향은 `Peek`에서는 버튼 위, `Half`/`Full`에서는 버튼 아래다 | FR-003, FR-012, FR-013 |
| `RoomMemberAvatarStack` | `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomMemberAvatarStack.kt` | 헤더 첫 줄의 멤버 아바타 그룹과 [친구 +] 버튼. overflow는 99까지 표기한다. 개인방이면 [친구 +]를 그리지 않는다 | FR-001, FR-011 |
| `PlaceCardList` · `PlaceCardGrid` · `LazyListLoadMoreEffect` | `feature/room/src/main/java/team/mino/feature/room/detail/component/` | 리스트형·카드형 장소 카드. 본문 탭은 `onPlaceClick`, [...]는 `onPlaceMoreClick`으로 올리고 카드 옆에 `actionMenu` 슬롯을 그린다. 끝에서 5개 안쪽에 닿으면 `onLoadMore`를 부른다. 사진이 없으면 `mockPlaceThumbnailUrl()`을 쓴다 | FR-001, FR-007, FR-008 |
| `PlaceViewType` | `feature/room/src/main/java/team/mino/feature/room/detail/model/PlaceViewType.kt` | `LIST`(좌측 아이콘)·`CARD`(우측 아이콘). 화면 전용 상태다([R-006](./research.md)) | FR-007 |
| `PlaceActionMenu` | `feature/room/src/main/java/team/mino/feature/room/detail/component/PlaceActionMenu.kt` | `MinoMenu`에 `다른 방에 공유`·`장소 삭제` 두 항목만 둔다 | FR-008, FR-014 |
| `PlaceDeleteConfirmDialog` · `RoomConfirmDialog` | `feature/room/src/main/java/team/mino/feature/room/detail/component/` | 제목 `이 장소를 삭제할까요?`, 본문 `장소에 등록된 사진과 댓글이 모두 삭제되며, 다시 되돌릴 수 없어요.`의 확인 모달. [삭제]·[취소]를 올린다. `RoomConfirmDialog`는 이 화면 모달들의 공용 틀이다 | FR-010, UX-001 |
| `RoomShareSheet` · `RoomShareItem` · `showShareCompleted` | `feature/room/src/main/java/team/mino/feature/room/component/` · `feature/room/src/main/java/team/mino/feature/room/ShareCompletedToast.kt` | 장소 상세와 함께 쓰는 [SYS-003] 방 선택 시트(`Peek` 기본 / `Full`, 중복 선택). 이미 담긴 방(`alreadySaved`)은 체크된 채 비활성이다. [+ 새 방 만들기]와 [공유하기]를 올린다. 완료 토스트는 3초 뒤 사라지고 화면을 바꾸지 않는다 | FR-009, UX-002 |
| `RoomInviteSheet` | `feature/room/src/main/java/team/mino/feature/room/detail/component/RoomInviteSheet.kt` | 424dp 고정 초대 시트. 참여자 목록(`RoomMember`)은 288dp 스크롤 영역이다. [초대하기]·[링크 복사하기]를 올린다. 코드가 오기 전에는 발급 중 상태를 그린다 | FR-011 |
| `RoomLeaveConfirmDialog` · `RoomOwnerLeaveDialog` | `feature/room/src/main/java/team/mino/feature/room/detail/component/` | 일반 멤버 확인 모달, 1인 방장 확인 모달, 방장 위임 안내, 위임 대상 선택(방장 본인 제외, 단일 선택)을 `leaveDialogState`로 갈라 그린다 | FR-013 |
| `RoomFormLauncher` · `EXTRA_ROOM_FORM_ROOM_ID` · `EXTRA_ROOM_FORM_RESULT_OUTCOME`/`ROOM_FORM_OUTCOME_UPDATED` · `EXTRA_ROOM_FORM_RESULT_ROOM_ID`(기존, 소비만) | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/` | 방 ID를 실으면 편집 모드, 없으면 생성 모드로 `:feature:roomform`을 연다. 결과 계약은 [room-form-launcher.md](../group-room-form/contracts/room-form-launcher.md)가 정한다 | FR-009, FR-012 |
| `Place` · `RoomMember` · `MapMarkerSortOption` · `PlaceCategoryFilter` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `Place`는 서버 `Pin`과 그 안의 `place`를 합친 표현이다. `id`는 `Pin.id`(공유·삭제·장소 상세가 쓴다), `placeId`는 `Pin.place.id`(이미 담긴 방을 묻는 데 쓴다)다. `RoomMember`는 멤버 목록 응답 그대로다. 두 enum은 방 리스트와 함께 쓴다([data-model.md](./data-model.md)) | FR-001, FR-005, FR-006, FR-009, FR-011, FR-013 |
| `RoomPlacesRepository` · `DEFAULT_PLACES_PAGE_SIZE` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomPlacesRepository.kt` | 이 feature가 쓰는 표면은 `suspend getPlacesPage(roomId, category, sort, currentLocation, page, pageSize = 20): List<Place>`와 `suspend deletePlace(roomId, pinId)`다. 정렬·필터는 서버가 한다. 결과가 `pageSize`보다 적으면 마지막 페이지다 | FR-001, FR-005, FR-006, FR-010 |
| `PlaceRepository.duplicatePin` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceRepository.kt` | `suspend duplicatePin(pinId, roomIds)`. 빈 목록으로는 부르지 않는다. 대상 방에 이미 같은 장소가 있으면 `409`가 `MinoDomainException`으로 올라온다 | FR-009 |
| `RoomRepository`(이 feature가 쓰는 표면) · `GetRoomPickerRoomsUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` · `usecase/GetRoomPickerRoomsUseCase.kt` | `getRoom(roomId)`·`getMembers(roomId)`·`createInvitation(roomId): String`·`leaveRoom(roomId)`·`transferOwner(roomId, nextOwnerId)`를 쓴다. 공유 후보는 `GetRoomPickerRoomsUseCase(placeId)`가 `getRooms(placeId)` 결과를 개인방 먼저로 정렬해 주고, 각 `RoomSummary.hasPlace`가 이미 담긴 방을 알린다 | FR-001, FR-009, FR-011, FR-012, FR-013 |
| `InviteLinkBuilder` | `core/domain/src/main/kotlin/team/mino/core/domain/invite/InviteLinkBuilder.kt` · `core/data/.../invite/InviteLinkBuilderImpl.kt` | 초대 코드로 링크를 조립한다([ADR 2026-08-24](../../adr/2026-08-24-invite-link-assembly-domain-interface.md)) | FR-011 |
| `PlaceApiService` · `PlaceRemoteDataSource` · `RoomPlacesRepositoryImpl` · `RoomPlacesRepositoryModule` · `PlaceMapper` | `core/data/src/main/java/team/mino/core/data/` | `GET /api/v1/pins`에 `roomId`·`category`·`sort`·`lat`·`lng`·`page`·`pageSize`를 싣고 `MinoResponse` 봉투를 벗긴다. `DELETE /api/v1/pins/{pinId}`를 부른다. `PinResponse`를 `Place`로 바꾸며 DTO는 Repository 밖으로 나가지 않는다 | FR-001, FR-005, FR-006, FR-010 |
| `PinApiService` · `PinRemoteDataSource` · `PlaceRepositoryImpl` | `core/data/src/main/java/team/mino/core/data/` | `POST /api/v1/pins/{pinId}/duplicate`에 `PinDuplicateRequest(roomIds)`를 보낸다 | FR-009 |
| `RoomApiService` · `RoomRemoteDataSource` · `RoomRepositoryImpl` · `RoomMapper` · `RoomSummaryMapper` | `core/data/src/main/java/team/mino/core/data/` | 방 단건·목록(`showHasPlaceId`), 멤버 목록, 초대 코드 발급, 나가기, 방장 위임을 맡는다. `hasPlace`는 `null`을 `false`로 메우지 않는다 | FR-001, FR-009, FR-011, FR-013 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 이 feature가 고치지 않는다.

- 방 리스트(`RoomListViewModel`·`RoomListUiState`): `selectedRoomId`로 방 상세를 열고 닫으며, 방 상세가 열려 있으면 `shouldHideBottomNav`로 `LocalBottomNavVisibility`를 내린다. 닫을 때 방 목록을 다시 불러 나간 방을 지운다.
- 장소 상세(`placedetail/`): `selectedPinId`로 열린다. 방 상세는 `pinId`를 넘기기까지만 맡는다.
- `ProfileRepository.currentUserId()`(profile 소유): 방장 판정에 쓴다.

### 주요 흐름

**US1. 방 상세 진입 & 지도·바텀시트 탐색**

1. 방 리스트에서 방 카드를 누르면 `RoomListViewModel`이 `selectedRoomId`를 세우고 지도에 그 방의 핀만 남긴다. `RoomListRoute`가 `detailContent`로 `RoomDetailRoute(roomId)`를 그리고, `hiltViewModel(key = roomId)`가 `RoomDetailViewModel`을 만든다. 바텀 네비게이션은 방 리스트 쪽이 숨긴다.
2. `ON_RESUME`에서 `OnScreenEntered`가 들어오면 ViewModel이 `getRoom`·`currentUserId`, `getMembers`, `getPlacesPage(page = 0)`을 함께 시작한다. 화면은 `sheetLevel = HALF`(444dp)로 뜨고, 헤더에 방 제목·설명·`{N}개`(999 초과는 `999+개`)·멤버 아바타가 채워진다. 장소가 없으면 빈 상태다(EC-001). 방이나 첫 페이지가 실패하면 `loadError`에 담기지만 화면은 그리지 않는다. 헌법 P-005와 어긋나며 구현 결함으로 남긴다(아래 미정 항목).
3. 시트를 위로 끌면 `RoomDetailDraggableSheet` → `OnSheetDraggedUp`으로 `PEEK → HALF → FULL`, 아래로 끌면 역순으로 한 단계씩 옮긴다. `Full`에서는 지도 위 컨트롤을 감추고 둘째 줄에 정렬·뷰 토글을 그린다. `Peek`에서는 헤더만 남는다.
4. 장소 카드를 누르면 `OnPlaceClick` → `NavigateToPlaceDetail(place.id)` → `onOpenPlaceDetail` → `RoomListIntent.OnPlaceSelected(pinId)`로 장소 상세가 같은 지도 위에 열린다. 지도 마커 탭은 `RoomListViewModel`이 직접 받는다.
5. 목록 끝에 다가가면 `OnPlacesLoadMore`가 다음 20개를 이어 붙인다. 추가 로드 실패는 목록을 지우지 않고 `DomainErrorEmitter`로 방출되지만, Route가 수집하지 않아 스낵바가 뜨지 않는다. 헌법 P-005와 어긋나며 구현 결함으로 남긴다(아래 미정 항목).
6. [X]를 누르면 `OnCloseClick` → `NavigateBack` → `onBack()` → `RoomListIntent.OnCloseRoomDetailClick`이 `selectedRoomId`를 비우고, 지도에 모든 방의 핀을 되돌리고, 방 목록을 다시 불러온다. 방 리스트는 방 상세를 열기 전 자기 단계로 돌아온다. 방 상세의 단계(`Half`→`Half`, `Full`→`Full`)를 이어받지 않는 것은 spec FR-004·UX-003과 어긋나며 구현 결함으로 남긴다(아래 미정 항목). 컴포지션을 떠날 때 `OnScreenExited`가 오버레이 상태를 지운다. `sheetLevel`은 지우지 않아 같은 방에 다시 들어오면 이전 단계로 열리며, spec FR-001과 어긋나 구현 결함으로 남긴다(아래 미정 항목). 시스템 뒤로가기는 열린 오버레이가 있으면 그것부터 닫고, 없으면 방 리스트의 `BackHandler`가 같은 복귀를 한다.

**US2. 정렬·필터·뷰 전환**

1. 정렬 트리거(지도 위, 또는 `Full`의 시트 둘째 줄)를 누르면 `MinoMenu`가 `꾹 Pick`/`전체`/`최신순`/`거리순`/`코멘트순`을 그린다. 고르면 `OnSortSelected(option)`이 들어오고 ViewModel이 진행 중인 조회를 취소한 뒤 0페이지부터 `getPlacesPage(sort = option)`로 다시 받는다. `거리순`은 마지막으로 알려진 위치를 `currentLocation`으로 싣고, 위치가 없으면 정렬을 바꾸지 않는다.
2. 카테고리(`전체`/`카페`/`음식점`)를 누르면 `OnCategoryFilterSelected`가 같은 방식으로 `category`를 바꿔 다시 받는다. 결과가 없으면 빈 상태다(EC-003).
3. 뷰 토글의 좌측·우측 아이콘은 `OnViewTypeSelected(LIST/CARD)`로 `viewType`만 바꾸고, `RoomDetailScreen`이 `PlaceCardList`와 `PlaceCardGrid` 중 하나를 그린다. 다시 조회하지 않는다.

**US3. 장소 액션 (다른 방에 공유 / 장소 삭제)**

1. 장소 카드의 [...]를 누르면 `OnPlaceMoreClick`이 `menuTargetPlace`를 세우고, 그 카드 옆에 `PlaceActionMenu`(`다른 방에 공유`·`장소 삭제`)가 뜬다.
2. [다른 방에 공유]를 고르면 `OnShareToOtherRoomClick`이 `placeToShare`를 세우고, ViewModel이 `GetRoomPickerRoomsUseCase(place.placeId)`로 후보를 받아 `RoomShareItem`으로 바꾼다. `RoomShareSheet`가 `Peek`으로 열리고, 이미 담긴 방은 체크된 채 비활성이다(EC-004).
3. 방을 고르면 `OnRoomSelectToggle`이 `shareSelectedRoomIds`를 바꾸고 `isShareEnabled`가 [공유하기]를 켠다. [공유하기]를 누르면 `OnRoomSelectConfirm` → `PlaceRepository.duplicatePin(place.id, selected)` → `POST /api/v1/pins/{pinId}/duplicate`가 나간다. 성공하면 시트를 닫고 `ShowShareCompleteToast`로 3초 토스트를 띄우며 화면은 그대로다. 실패하면 시트를 둔 채 `DomainErrorEmitter`로 방출한다(수집 결함은 위 US1과 같다).
4. [+ 새 방 만들기]는 `NavigateToCreateRoomForm`으로 `RoomFormLauncher`를 생성 모드로 연다. 돌아온 `EXTRA_ROOM_FORM_RESULT_ROOM_ID`가 있으면 후보를 다시 받아 그 방을 고른 상태로 둔다.
5. [장소 삭제]를 고르면 `placeToDelete`가 세워져 `PlaceDeleteConfirmDialog`가 뜬다. [삭제]는 `RoomPlacesRepository.deletePlace(roomId, place.id)` → `DELETE /api/v1/pins/{pinId}`를 부르고, 성공하면 목록에서 빼고 헤더 개수를 1 줄인다. 핀은 방 하나에 속하므로 다른 방의 사본은 남는다. [취소]는 모달만 닫는다.

**US4. 멤버 & 방 관리**

1. [친구 +]를 누르면 `OnInviteClick`이 `showInviteSheet`를 켜고 `getMembers`(`GET /api/v1/rooms/{roomId}/members`)와 `createInvitation`(`POST /api/v1/rooms/{roomId}/invitations`)을 함께 부른다. `RoomInviteSheet`가 참여자 목록을 그리고, 코드가 오면 [초대하기]는 `ShareInviteLink`(OS 공유 시트), [링크 복사하기]는 `CopyInviteLink`(클립보드 + 스낵바)로 이어진다. 개인방에는 [친구 +]가 없다.
2. [⋮]를 누르면 `OnMoreMenuClick`으로 `RoomMoreMenu`가 뜬다. `Peek`에서는 버튼 위로, 그 외에는 버튼 아래로 펼친다. 방장에게만 `방 편집`이 보이고(EC-006), 개인방에는 버튼이 없어 `방 나가기`도 없다(EC-002·EC-005).
3. [방 편집]은 `NavigateToRoomForm` → `RoomFormLauncher`에 `EXTRA_ROOM_FORM_ROOM_ID`를 실어 편집 모드로 연다. 결과가 `ROOM_FORM_OUTCOME_UPDATED`면 `OnRoomFormResult(true)`가 방을 다시 불러오고 `방 편집이 완료되었어요` 스낵바를 띄운다. 취소면 아무것도 하지 않는다.
4. [방 나가기]는 `OnLeaveClick`에서 바로 모달을 고른다. 일반 멤버는 `ConfirmMember`, 멤버가 2명 이상인 방의 방장은 `ConfirmOwnerDelegateIntro`, 혼자인 방장은 `ConfirmOwnerSingle`이다. 확인하면 `leaveRoom`(`DELETE /api/v1/rooms/{roomId}/members/me`)을 부르고, 성공하면 `LeaveRoomCompleted("방을 나갔어요")` → `onLeaveRoom`이 방 상세를 닫고 토스트를 띄운다. 그 사이 상황이 바뀌어 `409`가 오면 위임 선택으로 넘어간다.
5. 위임 안내의 [다음]은 `DelegateOwner`로 넘어가 방장 본인을 뺀 멤버 목록을 받는다. 대상을 고르고 확정하면 `transferOwner`(`PUT /api/v1/rooms/{roomId}/owner`)가 성공하는 즉시 `isOwner = false`로 모달을 닫고, 이어서 `leaveRoom`이 성공하면 `LeaveRoomCompleted("방장을 넘기고 나갔어요")`를 보낸다. [이전으로]는 안내 모달로 돌아간다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:04:45.948Z(`pin` 목록) · 2026-11-22T09:04:46.612Z(`room` 목록) · 2026-11-22T09:04:54.517Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/pins` gV_listPins · `DELETE /api/v1/pins/{pinId}` gV_deletePin · `POST /api/v1/pins/{pinId}/duplicate` gV_duplicatePin · `GET /api/v1/rooms` RH_listRooms · `GET /api/v1/rooms/{roomId}` RH_getRoomDetail · `GET /api/v1/rooms/{roomId}/members` RH_listMembers · `POST /api/v1/rooms/{roomId}/invitations` OB_createInvitation · `DELETE /api/v1/rooms/{roomId}/members/me` RH_leaveRoom · `PUT /api/v1/rooms/{roomId}/owner` RH_transferOwner |

계약의 본문은 `contracts/`에 있다. 장소 목록·삭제·공유와 방 단위 확장은 [place-repository.md](./contracts/place-repository.md), 화면의 상태와 이벤트는 [room-detail-main-contract.md](./contracts/room-detail-main-contract.md), 다른 feature로 나가는 전환은 [entry-dependencies.md](./contracts/entry-dependencies.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 복잡도 추적

| 위반 | 필요한 이유 | 더 단순한 대안을 기각한 이유 |
|---|---|---|
| [P-005] `RoomDetailRoute`가 `DomainErrorEmitter`를 수집하지 않고(`CollectDomainError` 없음), `RoomDetailScreen`이 `loadError`를 그리지 않는다([error_handling.md](../../conventions/error_handling.md) §5) | 이번 작업은 구 형식 문서를 sdd-android 형식으로 옮기는 이관이라 문서 형식만 바꾸고 코드를 고치지 않는다. blueprint는 현재 코드의 설계를 적는다 | 이관 중에 설계만 고쳐 적으면 문서와 코드가 어긋난다. 수정은 이관 뒤 별도 작업으로 한다(아래 미정 항목) |

## 미정 항목

### 확정된 항목

- Q: 현재 코드가 spec·헌법과 어긋나는 네 곳을 설계에 어떻게 적는가? ① [X]로 닫을 때 방 상세의 시트 단계를 방 리스트에 넘기지 않는다(spec FR-004·UX-003, TS-002). ② 화면을 떠날 때 `sheetLevel`을 `HALF`로 되돌리지 않아 같은 방에 다시 들어오면 이전 단계로 열린다(spec FR-001). ③ `RoomDetailRoute`가 `CollectDomainError`로 `DomainErrorEmitter`를 수집하지 않는다(헌법 P-005). ④ `RoomDetailScreen`이 `loadError`를 그리지 않는다(헌법 P-005). → A: 현재 코드를 설계로 적고, spec·헌법과의 어긋남은 구현 결함으로 보고한다. 수정은 이관 뒤 별도 작업으로 한다. (2026-11-22)
