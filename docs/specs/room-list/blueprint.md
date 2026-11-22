---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 방 리스트 탭 (Room List Tab)

## 요약

방 리스트 탭([SCR-004])은 바텀 네비게이션 `저장` 탭이다. 지도 위 3단(`Peek`/`Half`/`Full`) 바텀시트로 내가 속한 모든 방의 장소 마커를 보여 주고(FR-001·FR-002·FR-003), `Full`에서 개인방을 최상단에 고정한 방 카드 목록을 정렬해(FR-004·FR-005) 방 상세로 들어가거나(FR-006) 새 공동방을 만든다(FR-007). 공동방이 0개면 Nudge와 Ghost Card로 생성을 유도하고(FR-008~FR-010), `Peek`/`Half`에서는 지도 위 정렬 드롭다운과 카테고리 칩으로 마커를 거른다(FR-011).

이 화면은 **탭 feature 모듈 `:feature:room`** 의 시작 화면이다([R-001](./research.md)). `:feature:main`의 셸이 `roomGraph()`로 그래프를 등록하고, 그래프의 목적지는 `RoomMain` 하나다. 시트 3단계는 Route가 아니라 `RoomListUiState.sheetLevel`이다([R-002](./research.md)). 방 상세(room-detail spec)와 장소 상세(place-detail spec)도 같은 목적지 안에서 `selectedRoomId`·`selectedPinId` 상태로 갈라 그려, 세 화면이 지도 한 벌을 공유한다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)). 방 데이터는 `:core:domain`의 `RoomRepository`·`RoomPlacesRepository`가 꾹 서버에서 가져오고([R-003](./research.md)), 공동방 생성 폼은 `:core:navigation`의 `RoomFormLauncher`로 연다([R-006](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Lifecycle 2.10.0, Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, Maps Compose 7.0.0(`:core:map`의 `MinoMap` 경유). `:feature:room`은 `team.mino.android.feature` 컨벤션 플러그인으로 구성하고(`:core:domain`·`:core:navigation`·`:core:design-system`·`:core:common:*`·`:core:error-handling`·`:core:analytics`가 딸려 온다), `:core:map`과 `maps-compose`만 직접 더한다. `:core:data`는 의존하지 않는다
- **저장소**: 원천은 꾹 서버(`https://api.gguk.org`)이고 `:core:data`가 Ktor 3.3.0으로 호출한다. 방 목록·장소 목록은 로컬에 캐시하지 않는다([data-model.md](./data-model.md))
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 `RoomListViewModel`을 JVM 단위 테스트한다. 저장소 의존은 `feature/room/src/test/.../fake/`의 테스트 더블로 바꾸고, 위치·권한 조회는 `FakeLocationContext`로 대신하며, 그 밖의 Android 스텁 호출은 `testOptions.unitTests.isReturnDefaultValues = true`로 연다. Compose UI 테스트는 두지 않는다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:room`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(진입 뒤 3초 안에 지도와 시트 렌더링)은 진입과 동시에 지도와 시트를 그리고, 방·장소 조회는 그 위에 비동기로 채우는 구조로 만족한다. SC-002(드래그 한 번에 인접 단계 전환)는 드래그 하나를 `OnSheetDraggedUp`/`OnSheetDraggedDown` 하나로 받고, 상태가 한 단계만 옮기는 전이로 만족한다. SC-003(공동방 0/1/2개 이상에서 `Half` 고정 dp)은 높이를 토큰 상수 세 개로 고정해 만족한다(UX-001). SC-004(공동방 0개 사용자의 90% 이상이 생성 폼에 도달)는 제품 지표라 계측 장치를 두지 않는다. 위치 권한이 없어도 기본 좌표로 지도를 그린다(EC-002)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 방 모델과 저장소 계약은 `:core:domain`에 한 벌만 있고 room-detail·group-room-form·홈이 같은 것을 쓴다([R-003](./research.md)). 방 카드·칩은 `:core:design-system`의 `MinoRoomCard`·`MinoChip`·`MinoMenu`를 그대로 쓰고 feature에 복제하지 않는다([R-004](./research.md)·[R-011](./research.md), [ADR 2026-08-18](../../adr/2026-08-18-room-card-components-in-design-system.md)). `Half` 높이는 `RoomListBottomSheetTokens` 한 곳이 정하고, 바텀 네비게이션 숨김 조건은 `RoomListUiState.shouldHideBottomNav` 하나가 계산한다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:room`은 `:core:domain`·`:core:navigation`·`:core:design-system`·`:core:map`·`:core:common:*`만 쓰고 `:core:data`와 `:feature:roomform`을 모른다. 공동방 생성 폼은 `RoomFormLauncher` 계약으로만 연다([R-006](./research.md)). 셸(`:feature:main`) → 탭 feature 의존은 헌법이 허용한 예외다. 셸은 `roomGraph()`와 `RoomGraph`만 알고, 바텀 네비게이션 숨김은 `:core:common:ui`의 `LocalBottomNavVisibility`로 받아 이 모듈의 화면 구성을 모른다. 저장소 구현의 바인딩은 `:core:data`의 `repository/di/`가 갖는다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-015에 있다. 방 상세를 별도 Route(`RoomDetailMain`)와 `ImmersiveRoute`로 두던 [R-013](./research.md)·[R-014](./research.md)의 배치는 [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)이 같은 목적지 안의 상태 분기와 `LocalBottomNavVisibility`로 대체했고, 그 뒤집힘은 [실패 기록 2026-09-02](../../failures/2026-09-02-entry-feature-for-place-detail.md)이 남긴다. 방 카드 소유는 [ADR 2026-08-18](../../adr/2026-08-18-room-card-components-in-design-system.md), 핀 클러스터 색 규칙은 [ADR 2026-09-05](../../adr/2026-09-05-map-pin-cluster-groups-by-room-color-only.md)이 기록한다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 구성 요소마다 spec의 FR·UX를 단다. 같은 모듈이 그리는 방 상세·장소 상세의 내부, 공동방 생성 폼의 입력과 검증, 시트 드래그 메커니즘 자체는 spec이 다른 문서에 넘긴 범위라 끌어오지 않았다. spec과 PRD가 갈리는 Nudge 재노출 규칙은 설계로 봉합하지 않고 미정으로 남겼다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(네트워크, HTTP, 인증)는 저장소가 `MinoDomainException`으로 올린다. `RoomListViewModel`은 조회를 `launchSafely`로 띄우고, 장소 상세 요청 해석처럼 화면이 결과를 고르는 경로는 `runCatchingDomain`·`onDomainFailure`로 소비한다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다. 화면 골격과 Route↔Screen 분리는 [feature-module.md](../../architecture/feature-module.md)를 따른다 |

## 구조

```text
feature/room/
├── build.gradle.kts                   # mino.android.feature + :core:map·maps-compose, isReturnDefaultValues
└── src/
    ├── main/java/team/mino/feature/room/
    │   ├── RoomNavigation.kt          # RoomGraph(public) · RoomMain(initialRoomId) · roomGraph()
    │   ├── component/                 # 세 화면 공용(RoomColorMapping·SheetParts 등)
    │   ├── main/                      # 방 리스트 — 이 spec의 범위
    │   │   ├── screen/RoomListRoute.kt
    │   │   ├── screen/RoomListScreen.kt
    │   │   ├── screen/RoomListScreenPreview.kt
    │   │   ├── vm/RoomListIntent.kt
    │   │   ├── vm/RoomListSideEffect.kt
    │   │   ├── vm/RoomListUiState.kt
    │   │   ├── vm/RoomListViewModel.kt
    │   │   ├── model/BottomSheetLevel.kt
    │   │   ├── model/MapPinUiModel.kt · MapPinClustering.kt
    │   │   ├── model/RoomCardUiModel.kt · RoomMemberSummaryMapping.kt · ProfileAvatarMapping.kt
    │   │   └── component/
    │   │       ├── RoomListMap.kt               # MinoMap 래핑, 마커·클러스터, DefaultMapCenter
    │   │       ├── RoomListBottomSheet.kt       # 3단 높이 토큰, 헤더 [+], 방 카드 목록
    │   │       ├── RoomListDraggableSheet.kt
    │   │       ├── RoomNudgeSheet.kt            # RoomNudgeSheet(Full 인라인) · RoomNudgeAutoSheet(자동 팝업)
    │   │       └── RoomGhostCard.kt
    │   ├── detail/                    # 방 상세 — room-detail spec 소유
    │   └── placedetail/               # 장소 상세 — place-detail spec 소유
    └── test/java/team/mino/feature/room/
        ├── fake/                      # FakeRoomRepository·FakeRoomPlacesRepository·FakeLocationContext·FakeLaunchers 등
        └── main/
            ├── vm/RoomListViewModelTest.kt
            └── model/MapPinClusteringTest.kt

core/domain/src/main/kotlin/team/mino/core/domain/
├── model/Room.kt · RoomThumbnail.kt · RoomMemberSummary.kt · RoomColor.kt
├── model/RoomListSortOption.kt · MapMarkerSortOption.kt · PlaceCategoryFilter.kt
└── repository/RoomRepository.kt · RoomPlacesRepository.kt

core/data/src/main/java/team/mino/core/data/
├── network/service/RoomApiService.kt  # room 태그 엔드포인트
├── network/service/PlaceApiService.kt # GET /api/v1/pins
├── datasource/RoomRemoteDataSource.kt(+Impl) · PlaceRemoteDataSource.kt(+Impl)
├── repository/RoomRepositoryImpl.kt · RoomPlacesRepositoryImpl.kt
├── repository/mapper/RoomMapper.kt · PlaceMapper.kt
└── repository/di/RoomRepositoryModule.kt · RoomPlacesRepositoryModule.kt

core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
├── RoomFormLauncher.kt                # 공동방 생성 폼 전환 계약
└── ExtraTag.kt                        # EXTRA_ROOM_FORM_RESULT_ROOM_ID

core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/LocalBottomNavVisibility.kt
core/design-system/src/main/java/team/mino/core/designsystem/component/
├── roomcard/                          # MinoRoomCard
├── chip/ · menu/                      # MinoChip · MinoMenu
└── roomthumbnail/

feature/main/src/main/java/team/mino/feature/main/
├── MainNavHost.kt                     # roomGraph(...) 등록
└── MainShell.kt                       # LocalBottomNavVisibility 제공, bottomBar 조건부
```

**구조 결정**: [SCR-004]는 바텀 네비게이션의 탭 그 자체라 **탭 feature**로 둔다. 셸의 그래프에 중첩되고 `XShell`·`XNavHost`·Activity를 갖지 않는다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). 모듈 이름은 화면이 아니라 도메인(방)을 따서 `room`이다. 방 상세와 장소 상세가 같은 모듈에 들어와 있는 것은 셋이 저장 탭의 지도 한 벌을 공유해야 하기 때문이다. 그래서 셋을 Route로 나누지 않고 `RoomMain` 하나 안의 시트 분기로 둔다([ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)). 시트 단계도 같은 이유로 상태다([R-002](./research.md)). 이 모듈 밖으로 나가는 전환은 둘뿐이다. feature 사이는 `:core:navigation`의 Launcher로, 셸이 아는 탭 전환은 `roomGraph()`의 콜백으로 나간다([feature-navigation.md](../../architecture/feature-navigation.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `RoomGraph` · `RoomMain` · `roomGraph()` | `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt` | 셸에 여는 유일한 표면이다. `RoomGraph`는 셸의 탭 목록이 참조하는 그래프 Route이고, 목적지는 `internal data class RoomMain(val initialRoomId: String? = null)` 하나다. `roomGraph(onOpenExternalMap, onOpenSourceLink, onNavigateToHome, initialRoomId)`가 `RoomMain`에 `RoomListRoute`를 붙인다. 탭에 다시 들어와도 백스택 복원으로 같은 `RoomListViewModel`이 남는다 | FR-001, FR-006 |
| `MainShell` · `MainNavHost`(기존, 등록만) | `feature/main/src/main/java/team/mino/feature/main/` | `roomGraph(...)`를 등록하고 `LocalBottomNavVisibility`를 제공한다. `bottomBar` 슬롯은 그 값이 거짓이면 바텀 네비게이션을 그리지 않는다. 셸은 이 탭의 화면 구성을 모른다 | FR-003, UX-002 |
| `RoomListRoute` | `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt` | `hiltViewModel()`로 `RoomListViewModel`을 얻는다. 화면이 보일 때마다(`ON_RESUME`) `OnScreenEntered`를 보낸다. 위치 권한 런처(`RequestMultiplePermissions`, FINE·COARSE)와 생성 폼 결과 런처(`StartActivityForResult`)를 들고 SideEffect를 실행한다. `RequestLocationPermission`이면 권한을 묻고, `NavigateToRoomForm`이면 `roomFormLauncher.launch(activity, resultLauncher)`를 부른다. 결과 Intent의 `EXTRA_ROOM_FORM_RESULT_ROOM_ID`를 `OnRoomFormResult`로 되돌린다. `state.shouldHideBottomNav`를 `DisposableEffect`로 `LocalBottomNavVisibility`에 쓰고, 화면을 벗어나면 `true`로 되돌린다. 방 상세가 열려 있으면 시스템 뒤로가기를 `OnCloseRoomDetailClick`으로 받는다. `detailContent`·`placeDetailContent` 슬롯에 room-detail·place-detail의 Route를 넣는다 | FR-001, FR-003, FR-006, FR-007, UX-002 |
| `RoomListScreen` | `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt` | 지도(`RoomListMap`)를 깔고, 상세 슬롯이 비어 있으면 리스트 시트를 그린다. 지도가 보이는 동안(시트가 지도를 가리는 높이를 알 수 있는 `Peek`/`Half`)에만 지도 위 컨트롤을 띄운다. 컨트롤은 정렬 드롭다운 트리거와 `MinoMenu`(5종), 카테고리 칩 `MinoChip`(전체/카페/음식점), 현재 위치 버튼이다. `Full`이면 셋 다 숨긴다. 시트 안에는 정렬 칩 행(`MinoChip` 3종)과 방 카드 목록을 둔다. 자동 팝업 `RoomNudgeAutoSheet`는 `state.isNudgeSheetVisible`일 때만 그린다 | FR-004, FR-005, FR-008, FR-011, UX-002 |
| `RoomListViewModel` | `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` | `MviContainer<RoomListUiState, RoomListSideEffect>`. init에서 `EnsureAnonymousSessionUseCase()`를 기다린 뒤 `RoomRepository.observeMyRooms()`를 구독한다. 받은 방은 `isPersonal`로 개인방과 공동방을 나누고, 공동방을 `roomListSort`로 정렬하며, `showNudge`·`showGhostCard`를 `groupRooms.isEmpty()`로 함께 계산한다. 방마다 `RoomPlacesRepository.observePlaces(roomId)`로 장소를, `RoomRepository.getMembers(roomId)`로 카드의 멤버 아바타를 채운다. `OnScreenEntered`는 500ms 안의 중복을 버린다. 구독을 다시 열고(이전 Job은 취소), OS 권한을 그 순간 조회한다. 권한이 있으면 현재 위치로, 없으면 `RequestLocationPermission`을 한 번 보내고 결과에 따라 현재 위치나 `DefaultMapCenter`로 카메라를 옮긴다([R-008](./research.md)). 시트 드래그는 한 단계씩만 옮긴다. `OnRoomCardClick`·`OnRoomFormResult(roomId)`는 `selectedRoomId`를 세워 방 상세로 바꾼다. `OnAddRoomClick`·`OnGhostCardClick`·`OnNudgeCreateClick`은 모두 `NavigateToRoomForm`을 보낸다. 조회 실패는 `launchSafely`로 받는다 | FR-001, FR-002, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-011 |
| `RoomListUiState` · `RoomListIntent` · `RoomListSideEffect` | `feature/room/src/main/java/team/mino/feature/room/main/vm/` | 화면 계약이다([화면 계약](./contracts/room-list-main-contract.md)). `sheetLevel`의 기본값은 `HALF`다. `showNudge`·`showGhostCard`는 `groupRooms`의 파생값이라 따로 세우지 않는다. `mapCenter`와 `mapCenterRequestId`가 같은 좌표로의 재이동까지 신호한다. 파생 값이 둘이다. `isNudgeSheetVisible`은 리스트 모드이고, 공동방이 0개이고, 팝업이 닫히지 않았고, `Full`이 아닐 때 참이다. `shouldHideBottomNav`는 방 상세 중이거나, 자동 팝업이 떴거나, `sheetLevel == FULL`일 때 참이다. SideEffect는 `RequestLocationPermission`·`NavigateToRoomForm`·`NavigateToHome`이다 | FR-001, FR-003, FR-008, FR-009, FR-010, UX-002 |
| `BottomSheetLevel` | `feature/room/src/main/java/team/mino/feature/room/main/model/BottomSheetLevel.kt` | `PEEK`·`HALF`·`FULL`. Route가 아니라 상태다([R-002](./research.md)) | FR-001, FR-003 |
| `RoomListBottomSheet` · `RoomListBottomSheetTokens` · `bottomSheetHeightOrNull()` · `RoomListRoomCardList` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListBottomSheet.kt` | 높이를 화면 비율이 아닌 dp 상수로 고정한다. `Peek` 88dp, `Half`는 공동방 0개면 256dp, 1개면 360dp, 2개 이상이면 380dp이고, `Full`은 전체 화면이라 `null`(지도가 가려짐)을 낸다. 헤더 우상단 `[+]`가 `onAddRoomClick`을 부른다. 카드 목록은 개인방을 맨 위에 고정하고 공동방을 이어 붙인다. 카드마다 `MinoRoomCard`로 썸네일·이름·설명·장소 수·멤버 아바타를 그린다. 공동방이 2개 이상이면 `Half` 높이 안에서 세 번째 카드가 잘려 스크롤 어포던스가 된다 | FR-002, FR-003, FR-004, FR-006, FR-007, UX-001, UX-003 |
| `RoomListDraggableSheet` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListDraggableSheet.kt` | 시트를 끄는 제스처를 위·아래 한 번의 신호(`onDraggedUp`/`onDraggedDown`)로 바꾼다. 드래그 인식과 높이 애니메이션의 메커니즘은 디자인 시스템 공용 컴포넌트의 범위라 이 모듈은 그 결과만 받는다(spec §3) | FR-001, FR-003, UX-002 |
| `RoomListMap` · `MapPinUiModel` · `MapPinClustering` · `DefaultMapCenter` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListMap.kt` · `main/model/` | `:core:map`의 `MinoMap`을 감싸 `mapPins`를 마커로 얹는다. 카메라는 `mapCenterRequestId`가 바뀔 때 `mapCenter`로 옮긴다. 시트가 가린 높이만큼 `contentPadding`을 받는다. 핀 색은 방 색이고 개인방은 기본 핀이다. 겹치는 핀을 같은 방끼리 묶는 규칙은 [ADR 2026-09-05](../../adr/2026-09-05-map-pin-cluster-groups-by-room-color-only.md)를 따른다. 권한이 없을 때의 기본 좌표가 `DefaultMapCenter`다(EC-002) | FR-001, FR-011 |
| 현재 위치 버튼(`RoomListCurrentLocationButton`) | `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt` | 지도 위 컨트롤과 함께 시트 바로 위에 뜨고 `OnCurrentLocationClick`을 보낸다. `Full`에서는 그리지 않는다. 공용 모듈로 올리지 않고 이 화면이 갖는다([R-010](./research.md)) | UX-002 |
| `RoomNudgeAutoSheet` · `RoomNudgeSheet` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomNudgeSheet.kt` | `RoomNudgeAutoSheet`는 공동방 0개 진입 시 자동으로 뜨는 딤 바텀시트다. `[공동방 만들기]`는 `OnNudgeCreateClick`을, `[나중에 만들래요]`와 딤 탭은 `OnNudgeDismissClick`을 보낸다. 닫힘은 팝업만 접는다. 공동방이 0개인 동안 진입마다 판정하되, `[나중에 만들래요]`로 닫으면 `RoomPreferencesRepository`에 닫은 시각을 저장하고 14일 동안 표출하지 않는다(PRD [SYS-009] Flow A). spec FR-008·EC-005·TS-014의 「닫았더라도 재진입마다 다시 표출」과 다르며, 그 spec 문장이 개정 대상이다(아래 미정 항목). `RoomNudgeSheet`는 `Full`의 개인방 카드 아래에 놓이는 인라인 유도 카드다 | FR-008, FR-010 |
| `RoomGhostCard` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomGhostCard.kt` | 공동방이 0개인 동안 방 카드 목록 하단에 `[+] 공동방 만들기` 카드를 상시 둔다. 클릭하면 `OnGhostCardClick`을 보낸다. 노출은 `showGhostCard`가 정하고 Nudge의 닫힘과 무관하다. 공동방이 생기면 `showGhostCard`가 거짓이 되어 사라진다 | FR-009, FR-010 |
| `RoomFormLauncher` · `EXTRA_ROOM_FORM_RESULT_ROOM_ID`(기존, 소비만) | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomFormLauncher.kt` · `ExtraTag.kt` | `RoomFormLauncher : ActivityLauncher`로 공동방 생성 폼(`:feature:roomform`)을 연다. 생성이 끝나면 결과 Intent에 만든 방의 id가 실려 온다. 폼의 입력과 검증은 group-room-form spec의 범위다([launcher 계약](./contracts/navigation-launchers.md), [R-006](./research.md)) | FR-007, FR-008, FR-009 |
| `Room` · `RoomThumbnail` · `RoomMemberSummary` · `RoomListSortOption` · `MapMarkerSortOption` · `PlaceCategoryFilter` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | 방 카드의 표시 단위와 두 정렬 집합이다. 지도 마커 정렬 5종과 방 카드 정렬 3종은 별개 enum으로 두고 합치지 않는다([R-007](./research.md)). 필드와 규칙은 [data-model.md](./data-model.md) | FR-004, FR-005, FR-011 |
| `RoomRepository`(`observeMyRooms`·`getMembers`) · `RoomPlacesRepository`(`observePlaces`) | `core/domain/src/main/kotlin/team/mino/core/domain/repository/` | 이 화면이 쓰는 데이터 계약이다. `observeMyRooms(): Flow<List<Room>>`은 개인방을 언제나 포함한다. `getMembers(roomId)`는 카드의 멤버 아바타를 낸다. `observePlaces(roomId, category, sort, currentLocation)`는 방의 장소를 낸다. ViewModel이 UseCase 없이 직접 부른다([repository 계약](./contracts/room-repository.md)) | FR-001, FR-004, FR-005, FR-011 |
| `RoomRepositoryImpl` · `RoomPlacesRepositoryImpl` · `RoomMapper` · `RoomApiService` · `PlaceApiService` | `core/data/src/main/java/team/mino/core/data/` | `GET /api/v1/rooms`·`GET /api/v1/rooms/{roomId}/members`·`GET /api/v1/pins`를 부르고 DTO를 도메인으로 바꾼다. 목록 응답의 `type`으로 `isPersonal`을, `thumbnailList`로 썸네일(이미지가 없으면 색+캐릭터)을, `pinCount`로 장소 수를, `lastSavedAt`·`commentCount`로 정렬 기준을 만든다. DTO는 이 모듈 밖으로 나가지 않는다 | FR-001, FR-004, FR-005, FR-011 |
| `MinoRoomCard` · `MinoChip` · `MinoMenu`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/` · `chip/` · `menu/` | 방 카드와 정렬 칩, 정렬 드롭다운을 맡는다. 표면은 바꾸지 않는다([R-004](./research.md)·[R-011](./research.md)) | FR-004, FR-005, FR-011 |

정렬과 필터는 클라이언트가 한다. `RoomListViewModel`이 장소를 전체로 받아 정렬하고 거른다([R-012](./research.md)). 서버 `GET /api/v1/pins`가 `sort`·`category`를 받지만 이 설계는 쓰지 않는다. 지금의 `최신순`은 정렬만 하고 최근 14일 필터를 두지 않아 TS-013을 만족하지 않는다. 이것은 구현 결함으로 남기고, 서버 파라미터로 옮길지는 그 수정 때 정한다(아래 미정 항목).

방 상세 화면 자체와 그 시트 상태 규칙은 room-detail spec이, 장소 상세는 place-detail spec이 정한다. 이 설계는 두 화면이 들어갈 슬롯(`detailContent`·`placeDetailContent`)과 `selectedRoomId`·`selectedPinId` 분기까지만 맡는다.

### 주요 흐름

**US1. 지도 & 3단 바텀시트 탐색**

1. 사용자가 `저장` 탭을 고르면 셸이 `RoomGraph`로 이동하고, `RoomMain`에 `RoomListRoute`가 그려진다. `RoomListViewModel` init이 익명 세션을 확보한 뒤 `observeMyRooms()`를 구독한다.
2. `ON_RESUME`에 `OnScreenEntered`가 온다. ViewModel은 OS 위치 권한을 그 순간 조회한다. 이미 허용됐으면 묻지 않고 현재 위치로 `mapCenter`를 옮긴다(TS-016). 없으면 `RequestLocationPermission`을 보내고, `RoomListRoute`가 시스템 권한 창을 띄운다. 결과는 `OnLocationPermissionResult`로 돌아오고, 거부되면 `DefaultMapCenter`로 초기화한다(EC-002).
3. 방 목록이 오면 방마다 `observePlaces(roomId)`가 장소를 채우고, `refreshMapPins()`가 모든 방의 장소를 방 색 핀으로 합친다. 장소가 하나도 없으면 마커 없이 개인방 카드만 보인다(EC-001).
4. 시트는 `HALF`로 시작한다. `RoomListBottomSheet`가 공동방 수에 따라 256/360/380dp를 고른다(FR-002, TS-002~TS-004).
5. 시트를 끌면 `RoomListDraggableSheet`가 `OnSheetDraggedUp`/`OnSheetDraggedDown`을 보내고, ViewModel이 한 단계씩 옮긴다(TS-015). `FULL`이 되면 `shouldHideBottomNav`가 참이 된다. `RoomListRoute`가 `LocalBottomNavVisibility`를 거짓으로 바꾸면 셸이 바텀 네비게이션을 숨긴다. 같은 때 `RoomListScreen`은 현재 위치 버튼과 지도 위 컨트롤을 숨긴다(FR-003, UX-002, TS-005).
6. `Peek`/`Half`에서 정렬 드롭다운(`OnMapSortSelected`)이나 카테고리 칩(`OnCategoryFilterSelected`)을 고르면 ViewModel이 상태를 바꾸고 `refreshMapPins()`로 마커를 다시 거른다. 해당 카테고리에 장소가 없으면 마커가 남지 않는다(FR-011, EC-006). 정렬과 필터를 어디서 하는지는 구성 요소 표 아래의 미정 사항을 따른다.
7. 방 상세에서 `[X]`로 돌아오면 `OnCloseRoomDetailClick`이 `selectedRoomId`를 비우고, 같은 ViewModel이 들고 있던 리스트 상태 위로 돌아온다. 복귀 때 시트 상태를 무엇으로 둘지는 room-detail spec FR-004가 정한다(EC-007).

**US2. 방 목록 조회 및 방 상세 진입 (Full)**

1. `Full`에서 `RoomListRoomCardList`가 개인방(`내 장소`) 카드를 맨 위에 고정하고 공동방 카드를 잇는다(FR-004, TS-006).
2. 정렬 칩을 고르면 `OnRoomListSortSelected`가 오고, ViewModel이 공동방만 `lastPlaceSavedAt`(최근 저장 순)이나 `commentCount`(코멘트 순) 내림차순으로 다시 정렬한다. 개인방은 그대로 맨 위다(FR-005, TS-007).
3. 카드를 누르면 `OnRoomCardClick(roomId)`가 `selectedRoomId`를 세운다. `RoomListRoute`가 `detailContent`에 그 방의 상세를 넣고, 지도는 그 방의 장소로 좁혀진다(FR-006, TS-008). 공동방이 0개면 목록에는 개인방 카드와 Ghost Card만 있다(EC-003).

**US3. 신규 공동방 생성**

1. 시트 우상단 `[+]`를 누르면 `OnAddRoomClick`이 오고, ViewModel이 `NavigateToRoomForm`을 보낸다. `RoomListRoute`가 `roomFormLauncher.launch(activity, resultLauncher)`로 생성 폼을 연다.
2. 방 이름 없이 완료할 수 없다는 규칙은 폼이 지킨다(EC-004, group-room-form spec).
3. 생성이 끝나면 결과 Intent의 `EXTRA_ROOM_FORM_RESULT_ROOM_ID`가 `OnRoomFormResult(createdRoomId)`로 온다. ViewModel은 목록 구독을 다시 열고 `selectedRoomId = createdRoomId`로 새 방의 상세를 연다(FR-007, TS-009). 폼을 저장 없이 닫아 id가 없으면 아무것도 바꾸지 않는다.

**US4. 공동방 생성 유도 (Nudge & Ghost Card)**

1. 공동방이 0개인 채로 탭에 들어오면 `showNudge`·`showGhostCard`가 참이 되고, `isNudgeSheetVisible`이 참이면 `RoomNudgeAutoSheet`가 자동으로 뜬다. 팝업이 뜬 동안에는 바텀 네비게이션도 숨긴다(FR-008, TS-010).
2. `[공동방 만들기]`는 `OnNudgeCreateClick` → `NavigateToRoomForm`으로 US3과 같은 길을 탄다.
3. `[나중에 만들래요]`는 `OnNudgeDismissClick`으로 팝업만 접는다. 시트와 목록은 그대로이고, 목록 하단의 `RoomGhostCard`는 남는다(FR-009, TS-011). Ghost Card를 누르면 US3과 같은 길을 탄다.
4. 탭을 벗어났다가 돌아오면 `OnScreenEntered`가 목록을 다시 읽고, 공동방이 여전히 0개면 Nudge를 다시 띄운다(FR-008, TS-014, EC-005). 재노출 억제 여부는 `RoomNudgeAutoSheet` 행의 미정 사항을 따른다.
5. 공동방이 1개 이상이면 `groupRooms.isEmpty()`가 거짓이라 Nudge와 Ghost Card가 모두 그려지지 않는다(FR-010, TS-012).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:04:47.272Z | 꾹(GGUK) API 1.0.0 | `GET /api/v1/rooms` RH_listRooms · `GET /api/v1/rooms/{roomId}/members` RH_listMembers · `GET /api/v1/pins` gV_listPins |

공동방 생성(`POST /api/v1/rooms`)은 생성 폼(`:feature:roomform`)이 부르므로 이 feature의 계약이 아니다. 이 feature가 드러내는 계약은 Repository 인터페이스와 화면 상태다([repository 계약](./contracts/room-repository.md), [화면 계약](./contracts/room-list-main-contract.md)).

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- Q: spec FR-008·EC-005·TS-014는 Nudge를 "닫았더라도 재진입마다 다시 표출"한다고 하고, PRD [SYS-009] Flow A와 현재 코드는 "닫은 뒤 14일 동안 표출하지 않음"이다. 설계는 어느 쪽을 따르는가? → A: 코드와 PRD(14일 억제)를 설계로 적는다. spec FR-008·EC-005·TS-014가 PRD에 뒤처진 것으로 보고, spec 개정은 이관 뒤 별도 작업으로 한다. (2026-11-22)
- Q: 지도 마커 정렬·필터(FR-011)를 클라이언트에서 계속 할 것인가, `GET /api/v1/pins`의 `sort`·`category`로 옮길 것인가? → A: 현재 코드(클라이언트 가공)를 설계로 적는다. `최신순`의 14일 필터가 없어 TS-013을 만족하지 않는 것은 구현 결함으로 보고하고, 서버 파라미터 전환은 그 수정 때 정한다. (2026-11-22)
