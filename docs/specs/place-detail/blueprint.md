---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 장소 상세 & 코멘트 (Place Detail & Comments)

## 요약

장소 상세([SCR-006])는 지도 위 `Half`(369dp 고정)/`Full` 2단 바텀시트로 장소 하나의 등록자·장소명·주소, 액션 버튼 셋, 대표 이미지 캐러셀, 그 방의 코멘트를 보여 준다(FR-001~FR-008·FR-010·FR-011·FR-021). 코멘트를 쓰고 지우며(FR-012~FR-015·FR-028), [장소보기]·[원문보기]로 앱 밖으로 나가고(FR-016·FR-017), [다른방에 공유]로 [SYS-003] 방 선택 시트를 열고(FR-018·FR-022), 여러 방에 저장된 장소면 [저장된 방]으로 보는 방을 바꾼다(FR-023~FR-025). 열릴 때마다 「경과일 초기화 확인」을 기록한다(FR-026). 같은 장소를 닫았다 다시 열거나 이미 본 방으로 되돌아갈 때 ViewModel이 재사용되어 기록과 `Half` 초기화가 일어나지 않는 것은 spec FR-001·FR-025·FR-026과 어긋나며 구현 결함으로 남긴다(아래 미정 항목).

장소 상세는 **별도 모듈도, Route도, Activity도 아니다.** 탭 feature `:feature:room`의 유일한 목적지 `RoomMain` 안에서 `RoomListUiState.selectedPinId`가 세워지면 `RoomListScreen`의 `placeDetailContent` 슬롯에 그려지는 세 번째 시트 분기다. 지도(`RoomListMap`)와 카메라, [현재 위치]는 방 리스트·방 상세와 한 벌을 쓴다([R-017](./research.md), [R-025](./research.md), [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)). 화면의 식별자는 `pinId` 하나이고, 「지금 보고 있는 방」은 그 핀의 `roomId`다([R-004](./research.md)). 홈·알림 탭에서는 `:core:navigation`의 `PlaceDetailRequestHolder`에 요청을 남기고 저장 탭으로 옮긴다([R-018](./research.md)). 데이터는 `:core:domain`의 `PlaceRepository`·`PlaceCommentRepository`·`RoomRepository.getRooms(placeId)`가 꾹 서버에서 가져온다([R-008](./research.md), [R-023](./research.md), [R-024](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01, `HorizontalPager`·`AnchoredDraggable`·`TextFieldState`), Navigation Compose 2.9.5, Hilt 2.59.2(assisted inject로 `pinId`를 ViewModel에 넘긴다), Lifecycle 2.10.0, Ktor 3.3.0, Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, Coil 3.3.0(대표 이미지), maps-compose 7.0.0(`:core:map` 경유). `:feature:room`은 `mino.android.feature` 컨벤션 플러그인(`:core:domain`·`:core:navigation`·`:core:design-system`·`:core:common:*`·`:core:error-handling`·`:core:analytics`가 딸려 온다)에 `:core:map`·`maps-compose`만 더한다(`feature/room/build.gradle.kts`). `:core:data`는 의존하지 않는다. 코멘트 시각은 `kotlin.time.Instant`·`kotlin.time.Clock`이며 파일마다 `@OptIn(ExperimentalTime::class)`을 붙인다([R-026](./research.md))
- **저장소**: 원천은 꾹 서버(`https://api.gguk.org`)다. 이 feature는 로컬에 저장하지 않는다. 코멘트 초안도 화면 상태에만 둔다
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. 장소 상세 진입·닫기·홈 복귀·방 전환·카메라 우선순위는 `RoomListViewModelTest`가, 저장소·매퍼·서비스는 `:core:data`의 `PlaceRepositoryImplTest`·`PlaceCommentRepositoryImplTest`·`PlaceDetailMapperTest`·`PlaceCommentMapperTest`·`PinApiServiceTest`가, 시각 구간 판정은 `:core:common:kotlin`의 `ElapsedTimeTest`가 맡는다. `PlaceDetailViewModel`의 단위 테스트는 없다. `:feature:room`은 `testOptions.unitTests.isReturnDefaultValues = true`이고 `src/test/.../fake/`에 Repository·Launcher fake가 있다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:room`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`·`:core:common:kotlin`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(드래그 1회로 코멘트 도달)은 `Half`→`Full`이 드래그 한 번이고 코멘트가 시트의 같은 스크롤 축에 있어 만족한다. SC-002(`Half` 369dp 불변)는 `PlaceDetailSheet`의 상수 `HalfHeight` 하나로 만족한다. SC-004(장소보기가 무반응으로 끝나지 않음)는 `MainActivity.openExternalMap`이 `geo:` 검색 → 서버 `mapUrl` → 웹 지도 검색 순으로 받을 앱을 찾는 것으로 만족한다. SC-005(외부 앱 복귀 후 상태 유지)는 시트 단계·캐러셀 페이지를 ViewModel이, 스크롤과 입력 버퍼를 컴포지션이 들고 있어 만족한다. SC-009(방이 서로 엇갈리는 상태 0건)는 `selectedPinId`·`selectedRoomId`를 인텐트 하나로 함께 바꾸는 것으로 만족한다. SC-003·SC-006~SC-008·SC-010·SC-011은 제품 지표라 계측 장치를 두지 않는다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 지도·카메라·[현재 위치]는 `RoomListViewModel` 한 벌이고([R-025](./research.md)), 선택 핀 판정은 `refreshMapPins`의 `place.id == selectedPinId` 한 곳이다. `Half` 높이는 `placeDetailSheetHeightOrNull` 하나를 시트와 `RoomListScreen`이 함께 읽는다. [SYS-003] 공유 시트(`RoomShareSheet`)와 공유 완료 토스트(`showShareCompleted`)는 방 상세와 한 벌이고, 방 목록은 새 타입 없이 `RoomSummary`에 `hasPlace`·`matchedPinId`를 더해 쓴다([R-024](./research.md)). 시각 구간 판정은 알림과 함께 쓰는 `:core:common:kotlin`의 `elapsedTime` 하나다. 코멘트 표기의 기준 시각은 `commentsObservedAt` 한 필드에서만 나온다([R-026](./research.md)) |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:room`은 `:core:*`만 쓰고 다른 feature 모듈을 모른다. 홈·알림은 `:core:navigation`의 `PlaceDetailRequestHolder`로만 요청하고, 홈 탭 복귀와 외부 앱 실행은 `roomGraph()` 콜백으로 셸에 올린다. Repository 구현과 바인딩은 `:core:data`의 `repository/di/PlaceDetailRepositoryModule`·`datasource/di/`가 갖는다. `Clock` 바인딩은 그것을 요구하는 ViewModel을 가진 `:feature:room`의 `di/PlaceDetailClockModule`이 `ViewModelComponent`에 둔다([R-026](./research.md), [ADR 2026-08-02](../../adr/2026-08-02-di-binding-ownership.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-027에 있다. 진입형 Activity를 버리고 저장 탭에 편입한 결정은 [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md)가 기록하고, 그것이 대체한 [ADR 2026-08-29](../../adr/2026-08-29-entry-feature-for-cross-tab-immersive-screen.md)는 `Superseded`로 갱신됐으며, 되돌린 경위는 [failures/2026-09-02-entry-feature-for-place-detail.md](../../failures/2026-09-02-entry-feature-for-place-detail.md)에 있다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. [SYS-003] 방 선택 시트의 내부 규칙, [SYS-004] 지도 마커·카메라 규칙, [SYS-008] 외부 연동, 방 상세 화면, 공동방 생성 폼은 spec이 다른 문서에 넘긴 범위라 끌어오지 않고 그 표면을 쓰기만 한다. 코멘트의 역방향 페이징은 요구사항이 아니라 FR-010을 채우는 방식이다([R-011](./research.md)) |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패는 저장소가 `MinoDomainException`으로 올리고, `PlaceDetailViewModel`은 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비해 CEH에 닿지 않는다. 주 데이터(핀 상세·최신 코멘트) 실패는 `PlaceDetailUiState.loadError`로 화면 전체의 재시도 화면이 되고, 사용자 액션·이전 페이지·방 목록 실패는 `DomainErrorEmitter`로 나가 `PlaceDetailRoute`의 `CollectDomainError`가 스낵바로 띄운다([error_handling.md](../../conventions/error_handling.md) §5). 「경과일 초기화 확인」 실패와 탭 간 요청 해석 실패만 빈 소비로 삼킨다(같은 문서 §7-4, [R-007](./research.md)). 문구는 리프를 가르지 않는 feature 매핑 `placeDetailErrorMessageRes` 한 곳에서 고른다(같은 문서 §8) |

## 구조

```text
feature/room/
├── build.gradle.kts                          # mino.android.feature + :core:map·maps-compose, isReturnDefaultValues
└── src/
    ├── main/java/team/mino/feature/room/
    │   ├── RoomNavigation.kt                 # roomGraph(onOpenExternalMap, onOpenSourceLink, onNavigateToHome) — 장소 상세는 목적지가 아니다
    │   ├── ShareCompletedToast.kt            # showShareCompleted — 공유 완료 토스트(방 상세와 공용)
    │   ├── component/
    │   │   ├── RoomShareSheet.kt · RoomShareItem.kt   # [SYS-003] 방 선택 시트(방 상세와 공용)
    │   │   └── PlaceImage.kt · SheetParts.kt · RoomColorMapping.kt
    │   ├── di/PlaceDetailClockModule.kt      # kotlin.time.Clock → Clock.System (ViewModelComponent)
    │   ├── main/                             # 방 리스트(room-list). 장소 상세를 호스팅한다
    │   │   ├── screen/RoomListRoute.kt       # selectedPinId면 PlaceDetailRoute를 placeDetailContent로 넘긴다
    │   │   ├── screen/RoomListScreen.kt      # 지도 + 시트 세 갈래, 가려진 지도 높이 판정
    │   │   ├── component/RoomListMap.kt      # 선택 핀(RoomMapPin selected) 외형
    │   │   ├── model/MapPinUiModel.kt        # selected
    │   │   └── vm/RoomListViewModel.kt · RoomListUiState.kt · RoomListIntent.kt · RoomListSideEffect.kt
    │   └── placedetail/
    │       ├── screen/
    │       │   ├── PlaceDetailRoute.kt
    │       │   ├── PlaceDetailScreen.kt      # + LoadErrorContent · placeDetailErrorMessageRes
    │       │   └── PlaceDetailScreenPreview.kt
    │       ├── vm/
    │       │   ├── PlaceDetailIntent.kt
    │       │   ├── PlaceDetailSideEffect.kt
    │       │   ├── PlaceDetailUiState.kt     # + ShareSheetUiState · SavedRoomsSheetUiState
    │       │   └── PlaceDetailViewModel.kt
    │       ├── model/
    │       │   ├── PlaceSheetLevel.kt        # HALF/FULL
    │       │   ├── PlaceHeaderMode.kt        # EXPANDED/COLLAPSED
    │       │   ├── PlaceCommentUiModel.kt
    │       │   └── RoomPickerItem.kt
    │       └── component/
    │           ├── PlaceDetailSheet.kt       # 369dp 하한 2단 시트, placeDetailSheetHeightOrNull
    │           ├── PlaceDetailHeader.kt      # 확장형·축소형 헤더
    │           ├── PlaceActionRow.kt
    │           ├── PlaceImageCarousel.kt
    │           ├── PlaceCommentList.kt · PlaceCommentItem.kt · PlaceCommentEmpty.kt
    │           ├── PlaceCommentInput.kt · PlaceCommentMenu.kt
    │           ├── PlaceMapControls.kt       # [저장된 방] + [현재 위치]
    │           └── SavedRoomsSheet.kt
    ├── main/res/values/strings.xml           # placedetail_* 문구
    ├── main/res/drawable-*/placedetail_comment_empty.webp
    └── test/java/team/mino/feature/room/
        ├── main/vm/RoomListViewModelTest.kt
        └── fake/FakePlaceRepository.kt · FakeRoomRepository.kt · FakeLaunchers.kt · FakeLocationContext.kt 외

core/domain/src/main/kotlin/team/mino/core/domain/
├── model/PlaceDetail.kt                      # PlaceDetail · PlaceRegistrant
├── model/PlaceComment.kt                     # PlaceComment · PlaceCommentAuthor · PlaceCommentPage
├── model/RoomSummary.kt                      # hasPlace · matchedPinId
├── repository/PlaceRepository.kt             # getPlaceDetail · recordAccess · duplicatePin
├── repository/PlaceCommentRepository.kt      # getComments · addComment · deleteComment
├── repository/RoomRepository.kt              # getRooms(placeId: String? = null)
└── usecase/GetRoomPickerRoomsUseCase.kt

core/data/src/main/java/team/mino/core/data/
├── network/service/PinApiService.kt          # GET /pins/{pinId} · POST /pins/{pinId}/accesses · POST /pins/{pinId}/duplicate
├── network/service/CommentApiService.kt      # GET·POST /pins/{pinId}/comments · DELETE /pins/{pinId}/comments/{commentId}
├── network/service/RoomApiService.kt         # listRooms(showHasPlaceId)
├── network/dto/response/PinDetailResponse.kt · CommentResponse.kt · PaginationResponse.kt · RoomSummaryResponse.kt
├── network/dto/request/PinDuplicateRequest.kt · CommentCreateRequest.kt
├── datasource/PinRemoteDataSource(+Impl) · CommentRemoteDataSource(+Impl) · RoomRemoteDataSource(+Impl)
├── datasource/di/PinDataSourceModule.kt · CommentDataSourceModule.kt
├── repository/PlaceRepositoryImpl.kt · PlaceCommentRepositoryImpl.kt · RoomRepositoryImpl.kt
├── repository/mapper/PlaceDetailMapper.kt · PlaceCommentMapper.kt · RoomSummaryMapper.kt
└── repository/di/PlaceDetailRepositoryModule.kt · RoomRepositoryModule.kt

core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt   # PlaceDetailRequest · PlaceDetailEntryOrigin
core/common/kotlin/src/main/kotlin/team/mino/core/common/kotlin/util/ElapsedTime.kt          # ElapsedTime · elapsedTime
core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomMapPin.kt
core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/LocalBottomNavVisibility.kt
feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt · MainActivity.kt             # 홀더 요청·탭 전환·외부 앱 실행
```

**구조 결정**: 장소 상세는 저장 탭 지도 위의 시트 분기다. 지도와 카메라는 다시 만들 비용이 큰 캔버스라 방 리스트·방 상세·장소 상세가 같은 컴포지션 안에서 공유하고, 그래서 장소 상세는 Route가 아니라 `RoomMain` 안의 로컬 상태(`selectedPinId`)로 열고 닫는다([R-017](./research.md), [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), [feature-module.md](../../architecture/feature-module.md)). 화면 코드는 탭 feature의 화면 디렉터리 규칙대로 `placedetail/` 아래에 두고, 방 상세와 함께 쓰는 공유 시트·토스트·시트 부품만 모듈 공용 자리(`component/`, `ShareCompletedToast.kt`)에 둔다([component-asset-placement.md](../../conventions/component-asset-placement.md)). `PlaceDetailRoute`·`PlaceDetailScreen`은 `BoxScope` 확장이라 지도를 담은 `Box` 안에서 위치를 잡는다. ViewModel은 화면 인자가 아니라 `hiltViewModel(key = pinId)`의 assisted factory로 `pinId`를 받는다. 다른 탭의 진입은 Route 인자가 아니라 `:core:navigation`의 요청 홀더로 받는다 — 탭 전환이 백스택을 저장·복원해 새 인자가 반영되지 않기 때문이다([R-018](./research.md), [feature-navigation.md](../../architecture/feature-navigation.md)). 데이터 계층은 엔드포인트의 OpenAPI 태그 단위로 서비스를 나누고(`pin`은 `PinApiService`, `comment`는 `CommentApiService`), 응답 봉투는 서비스가 벗긴다([core/data/README.md](../../../core/data/README.md), [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md), [ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `RoomListRoute` · `RoomListScreen.placeDetailContent`(호스트) | `feature/room/src/main/java/team/mino/feature/room/main/screen/` | `selectedPinId != null`이면 `PlaceDetailRoute(pinId, onExit, onOpenExternalMap, onOpenSourceLink, onCurrentLocationClick, onSwitchRoom)`를 지도 위 슬롯에 그린다. 세 갈래의 우선순위는 장소 상세 → 방 상세 → 리스트다. `onExit`와 시스템 뒤로가기(`BackHandler`)는 같은 `RoomListIntent.OnClosePlaceDetailClick`으로 모인다. `onCurrentLocationClick`은 `RoomListIntent.OnCurrentLocationClick`, `onSwitchRoom(pinId, roomId)`는 `OnPlaceDetailRoomSwitched`로 잇는다. `rememberPlaceDetailSheetLevel`이 같은 key로 `PlaceDetailViewModel`을 다시 얻어 시트 단계만 읽고, `RoomListScreen`이 그 높이에서 내비게이션 바 인셋을 뺀 값을 지도 `contentPadding`의 아래쪽으로 실어 선택 핀이 가리지 않은 영역의 중앙에 오게 한다. 바텀 네비게이션은 `shouldHideBottomNav`(`selectedRoomId != null`이 참이면 숨김)로 내린다 — 장소 상세가 열려 있으면 `selectedRoomId`도 늘 세워져 있다 | FR-001, FR-002, FR-009, FR-020, FR-023, UX-001 |
| `RoomListViewModel`의 장소 상세 갈래 | `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` | ① `OnPlaceSelected(pinId)`(지도 마커·방 상세 목록)는 `selectedPinId`를 세우고 `returnsToHomeOnClose = false`, 이미 받은 장소 목록에서 좌표를 찾으면 카메라를 옮긴다. ② `init`에서 `PlaceDetailRequestHolder.pending`을 한 번 구독해, 요청이 오면 먼저 `consume()`하고 `getPlaceDetail(pinId)` 응답의 `roomId`·`location`으로 `selectedRoomId`·`selectedPinId`·카메라를 함께 세운다. `returnsToHomeOnClose`는 출처가 `HOME`일 때만 `true`다. 조회 실패는 아무것도 열지 않고 삼킨다. ③ `OnClosePlaceDetailClick`은 `selectedPinId`를 비워 그 방의 방 상세를 드러내고, `returnsToHomeOnClose`면 `selectedRoomId`까지 비운 뒤 `RoomListSideEffect.NavigateToHome`을 보낸다. ④ `OnPlaceDetailRoomSwitched`는 `selectedPinId`·`selectedRoomId`를 한 번에 바꾸고 `returnsToHomeOnClose`를 내린다(한 번 내리면 다시 오르지 않는다). ⑤ `refreshMapPins`가 `place.id == selectedPinId`로 선택 핀을 표시하고, 방 상세가 열려 있으므로 「지금 보고 있는 방」의 핀과 그 방 색만 남는다. ⑥ 진입에 딸린 자동 위치 이동(`OnScreenEntered`·`OnLocationPermissionResult`)은 장소 상세가 열려 있으면 위치 해석 앞뒤로 두 번 확인해 건너뛰고, 사용자가 누른 [현재 위치]만 막지 않는다([R-027](./research.md)) | FR-002, FR-009, FR-019, FR-025, FR-027 |
| `PlaceDetailRequestHolder` · `PlaceDetailRequest` · `PlaceDetailEntryOrigin` | `core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt` | `@ActivityRetainedScoped`. `pending: StateFlow<PlaceDetailRequest?>`, `request(pinId, origin)`, `consume()`. 출처는 `HOME`·`NOTIFICATION` 둘이고, 저장 탭은 `HOME`인지만 본다([진입 계약](./contracts/place-detail-entry.md)) | FR-009, FR-027 |
| `MainNavHost` · `MainActivity`(셸, 기존·소비만) | `feature/main/src/main/java/team/mino/feature/main/` | 홈의 `onNavigateToPlaceDetail(pinId)`는 `request(pinId, HOME)` 후 저장 탭으로, 알림 탭과 푸시 딥링크(`PUSH_DESTINATION_TYPE_PLACE`)는 `request(pinId, NOTIFICATION)` 후 저장 탭으로 옮긴다. `roomGraph(onNavigateToHome)`는 홈 탭으로 옮기며, 덱 위치는 탭 전환의 상태 저장·복원이 되살린다. `openExternalMap(mapUrl, query)`는 `geo:0,0?q=` 검색 → `mapUrl` → 웹 지도 검색 순으로 받을 앱을 찾고, `openSourceLink(url)`은 원문 링크를 연다. 알림이 어느 핀을 싣는지는 알림 쪽 계약이 정한다 | FR-009, FR-016, FR-017, FR-027 |
| `PlaceDetailRoute` | `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailRoute.kt` | `hiltViewModel(key = pinId)`로 ViewModel을 얻는다. 코멘트 입력 버퍼(`TextFieldState`)를 들고 그 변화를 `OnCommentDraftChange`로 옮기며, 초안이 비면 버퍼도 비운다. `BackHandler`는 공유 시트 → 저장된 방 시트 순으로 열린 시트부터 닫고, 없으면 `OnExitClick`이다. 사이드 이펙트를 실행한다. `Exit`는 `onExit()`, `OpenExternalMap`·`OpenSourceLink`는 셸 콜백, `ShowShareCompleted`는 `showShareCompleted`, `OpenCreateRoomForm`은 `RoomFormLauncher`(결과의 `EXTRA_ROOM_FORM_RESULT_ROOM_ID`를 `OnShareRoomFormResult`로), `SwitchRoom`은 `onSwitchRoom`이다. `CollectDomainError`로 방출된 실패를 `LocalSnackbarHostState`에 띄운다 | FR-009, FR-012, FR-014, FR-016, FR-017, FR-018, FR-022, FR-025, UX-009 |
| `PlaceDetailScreen` | `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailScreen.kt` | `loadError`가 있으면 지도를 덮는 `LoadErrorContent`(문구 + [다시 시도])만 그린다. 아니면 `PlaceDetailSheet`에 고정 헤더(`headerMode`에 맞는 헤더 하나)와 본문(`PlaceActionRow` → 사진이 있을 때만 `PlaceImageCarousel` → `친구들의 코멘트` 제목 → `PlaceCommentList` → `PlaceCommentInput`)을 하나의 스크롤 축에 얹는다. 시트 위에 `PlaceMapControls`를 시트 실측 높이만큼 띄워 얹고, `shareSheet`·`savedRoomsSheet`를 상태로만 띄운다. `ReportHeaderExpansion`이 최상단이면 확장형, 접고도 남은 스크롤 여유가 확장형 헤더 높이 이상일 때만 축소형으로 판정해 `OnHeaderExpansionChange`로 올리고([R-005](./research.md)), `KeepPositionOnPrepend`가 이전 페이지가 앞에 붙은 만큼 스크롤을 밀어 읽던 자리를 지킨다. `Full`일 때만 상태바 아래까지 되찾는다 | FR-001, FR-006, FR-007, FR-008, FR-010, FR-021, UX-001, UX-005, UX-007, UX-009 |
| `PlaceDetailUiState` · `ShareSheetUiState` · `SavedRoomsSheetUiState` | `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailUiState.kt` | `pinId`, `place: PlaceDetail?`(`null`이 로딩), `loadError`, `sheetLevel`(기본 `HALF`), `headerMode`(기본 `EXPANDED`, `sheetLevel`에서 파생하지 않는다), `carouselPage`, `comments`·`commentsObservedAt`·`commentPage`·`hasOlderComments`·`isLoadingOlderComments`, `commentDraft`·`isSubmittingComment`, `savedRooms: ImmutableList<RoomPickerItem>`, `shareSheet`·`savedRoomsSheet`(`null`이 닫힘)를 든다. 파생 값은 `isSubmitEnabled`(공백 아닌 입력이고 보내는 중이 아님), `isSourceEnabled`(`sourceUrl != null`), `isSavedRoomsVisible`(`hasPlace`인 방이 2개 이상), `ShareSheetUiState.isShareEnabled`(하나 이상 골랐고 보내는 중이 아님)다([화면 계약](./contracts/place-detail-main-contract.md)) | FR-001, FR-008, FR-013, FR-017, FR-018, FR-022, FR-023, FR-024 |
| `PlaceDetailIntent` · `PlaceDetailSideEffect` | `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/` | 시트 단계·헤더 밀도·캐러셀 페이지 변화, [나가기], [장소보기]·[원문보기], 초안 변경·등록·삭제·이전 페이지, 공유 시트 열기·토글·확정·닫기·새 방 만들기와 그 결과, [저장된 방] 열기·방 선택·닫기, [다시 시도]를 인텐트로 받는다. 사이드 이펙트는 `Exit`·`OpenExternalMap(mapUrl, query)`·`OpenSourceLink(url)`·`ShowShareCompleted`·`OpenCreateRoomForm`·`SwitchRoom(pinId, roomId)`이며 오류는 싣지 않는다 | FR-001~FR-018, FR-022, FR-024, FR-025 |
| `PlaceDetailViewModel`(+`Factory`) | `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailViewModel.kt` | `@AssistedInject(pinId)`에 `Clock`·`PlaceRepository`·`PlaceCommentRepository`·`GetRoomPickerRoomsUseCase`·`RoomFormLauncher`를 받는다. ① `init`에서 `recordAccess(pinId)`(결과를 보지 않는다), `getPlaceDetail(pinId)`(성공하면 그 `placeId`로 방 목록을 이어 부른다), `getComments(pinId, 0)`을 각각 띄운다. 이 셋은 ViewModel이 만들어질 때만 돈다. `hiltViewModel(key = pinId)`가 같은 핀에 이전 인스턴스를 돌려주므로, 같은 장소를 닫았다 다시 열거나 이미 본 방으로 되돌아가면 기록·조회가 다시 일어나지 않고 시트 단계도 이전 값으로 열린다. spec FR-001·FR-025·FR-026(EC-023)과 어긋나며 구현 결함으로 남긴다(아래 미정 항목). ② 이전 페이지는 받는 중이거나 남은 것이 없으면 무시하고, 받은 페이지를 목록 앞에 붙인다([R-011](./research.md)). ③ 등록은 `addComment` 성공 뒤 목록 끝에 붙이고 초안을 비운다. 실패하면 초안을 둔다. ④ 삭제는 확인 없이 `deleteComment` 성공 뒤 목록에서 뺀다. ⑤ 목록을 다시 만들 때마다 `clock.now()`를 한 번 읽어 `commentsObservedAt`에 싣는다([R-026](./research.md)). ⑥ 공유 시트는 받아 둔 `savedRooms`를 `RoomShareItem(alreadySaved = hasPlace)`로 옮겨 열고, 이미 저장된 방은 토글에서도 막는다. 확정은 `duplicatePin(pinId, selected)` 뒤 시트를 닫고 `ShowShareCompleted`를 보낸다. 새 방이 돌아오면 방 목록을 다시 받아 그 방을 고른 채 둔다. ⑦ [저장된 방] 시트는 `matchedPinId`가 있고 지금 `pinId`와 다른 방만 담아 연다. 방을 고르면 시트를 닫고 `SwitchRoom(matchedPinId, roomId)`를 보낸다([R-020](./research.md)). ⑧ 주 데이터 실패는 `loadError`, 나머지는 `emitDomainError`다 | FR-001, FR-009, FR-010, FR-013, FR-014, FR-015, FR-018, FR-019, FR-022, FR-024, FR-025, FR-026, FR-028, UX-007 |
| `PlaceDetailSheet` · `placeDetailSheetHeightOrNull` · `PlaceSheetLevel` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailSheet.kt` · `model/PlaceSheetLevel.kt` | `HALF`(369dp)와 `FULL`(화면 전체) 두 앵커의 드래그 시트. 369dp가 하한이라 아래로 끌어도 닫히지 않는다. 콘텐츠 스크롤과 시트 드래그를 중첩 스크롤로 잇고, 멈춘 단계를 `onLevelChange`로 올린다. `placeDetailSheetHeightOrNull`은 `HALF`면 369dp, `FULL`이면 `null`(지도가 안 보인다)이다 | FR-001, UX-001 |
| `PlaceDetailExpandedHeader` · `PlaceDetailCollapsedHeader` · `PlaceHeaderMode` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailHeader.kt` · `model/PlaceHeaderMode.kt` | 확장형은 첫 줄에 등록자 아바타(`avatarColor`, 없으면 기본)·닉네임·[나가기], 그 아래 장소명과 주소를 각각 한 줄 말줄임으로 둔다. 라벨·경과일·카테고리는 그리지 않는다. 축소형은 장소명(한 줄 말줄임)과 [나가기]만이다. [나가기]는 두 헤더에서 같은 오른쪽 자리, 같은 콜백이다 | FR-003, FR-004, FR-005, FR-008, UX-002, UX-005, UX-014 |
| `PlaceActionRow` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceActionRow.kt` | `장소보기`(강조)·`원문보기`·`다른방에 공유`를 한 행에 두고 `horizontalScroll`로 넘친 부분에 닿게 한다. 마지막 버튼이 오른쪽 경계에서 잘려 보인다. `원문보기`는 `isSourceEnabled`가 거짓이면 비활성이다. [다른방에 공유]는 늘 활성이다 | FR-006, FR-016, FR-017, FR-018, FR-022, UX-004 |
| `PlaceImageCarousel` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceImageCarousel.kt` | `HorizontalPager`에 좌우 여백(`contentPadding`)을 두어 다음 사진이 오른쪽 경계에 걸쳐 보이게 한다. 인디케이터는 없다. `currentPage`로 페이지를 되살리고 바뀐 페이지를 올린다. 사진이 0장이면 호출부가 부르지 않는다 | FR-007, UX-003, UX-009 |
| `PlaceCommentList` · `PlaceCommentItem` · `PlaceCommentEmpty` · `PlaceCommentUiModel` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/` · `model/PlaceCommentUiModel.kt` | 받은 순서(오래된 것이 위) 그대로 그리고, 맨 위 항목이 보이면 `onLoadOlderComments`를 올린다. 0건이면 캐릭터 일러스트와 `아직 코멘트가 없어요!`다. 항목은 작성자 아바타·닉네임·본문(높이 제한 없는 전문)과 오른쪽 아래 작성 시각이다. 시각은 `elapsedTime(createdAt, commentsObservedAt)` 결과를 `방금`·`N시간 전`·`N일 전`·`NNNN년 NN월 NN일` 문자열로 옮긴다. `canDelete`인 항목에만 [⋮]를 그린다 | FR-010, FR-011, FR-015, FR-021, FR-028, UX-008, UX-015 |
| `elapsedTime` · `ElapsedTime`(기존, 소비만) | `core/common/kotlin/src/main/kotlin/team/mino/core/common/kotlin/util/ElapsedTime.kt` | 경과가 1시간 미만(음수 포함)이면 `JustNow`, 24시간 미만 `HoursAgo`, 7일 미만 `DaysAgo`, 그 이상은 기기 시간대 기준의 `AbsoluteDate`다. 알림 목록과 함께 쓴다 | FR-028, UX-015 |
| `PlaceCommentMenu` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceCommentMenu.kt` | [⋮]에 붙는 `MinoMenu`로 `댓글 삭제` 한 항목만 둔다. 고르면 확인 없이 삭제를 올린다 | FR-015, UX-008 |
| `PlaceCommentInput` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceCommentInput.kt` | 자리표시자 `코멘트를 입력해 보세요.`와 `N/200` 카운터를 두고 201자째를 받지 않는다. 문자 종류는 거르지 않는다. [등록]은 `isSubmitEnabled`일 때만 활성이다 | FR-012, FR-013, FR-014, UX-006 |
| `PlaceMapControls` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceMapControls.kt` | `HALF`에서만 지도 오른쪽 아래에 [현재 위치]를, `isSavedRoomsVisible`일 때만 그 왼쪽에 [저장된 방]을 그린다. 단일 방 장소에서는 자리를 남기지 않는다. `FULL`에서는 둘 다 감춘다. [현재 위치]는 호출부 콜백으로 바로 올린다 | FR-023, UX-011, UX-013 |
| `SavedRoomsSheet` · `RoomPickerItem` | `feature/room/src/main/java/team/mino/feature/room/placedetail/component/SavedRoomsSheet.kt` · `model/RoomPickerItem.kt` | 442dp 고정 시트(하단 60dp 띠 포함), 312dp 고정 스크롤 영역에 `썸네일 · 방 이름 · 장소 N개 · >` 카드를 세로로 둔다. 체크박스·확정 CTA가 없고 카드 탭이 `onRoomSelected(matchedPinId, roomId)`다. `RoomPickerItem`은 `RoomSummary`에서 `hasPlace`를 `Boolean`으로 접고 `matchedPinId`를 그대로 옮긴 화면 모델이다 | FR-024, FR-025, UX-012 |
| `RoomShareSheet` · `RoomShareItem` · `showShareCompleted`(방 상세와 공용) | `feature/room/src/main/java/team/mino/feature/room/component/` · `feature/room/src/main/java/team/mino/feature/room/ShareCompletedToast.kt` | [SYS-003] 방 선택 시트. 상단에 장소명·주소·첫 사진을 싣고, `alreadySaved`인 방은 체크된 채 비활성이며, 고른 방이 없으면 [공유하기]가 비활성이다. [새 방 만들기]와 [공유하기]를 올린다. 모든 방이 비활성이어도 따로 안내하지 않는다. 시트의 시각 규칙은 [SYS-003] 소관이다([R-013](./research.md)). 완료 토스트는 화면을 바꾸지 않는다 | FR-018, FR-022, UX-010 |
| `RoomFormLauncher` · `EXTRA_ROOM_FORM_RESULT_ROOM_ID`(기존, 소비만) | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/` | 공유 시트의 [새 방 만들기]가 생성 모드로 `:feature:roomform`을 연다. 결과 계약은 [room-form-launcher.md](../group-room-form/contracts/room-form-launcher.md)가 정한다 | FR-022 |
| `RoomListMap` · `MapPinUiModel.selected` · `RoomMapPin` | `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListMap.kt` · `main/model/MapPinUiModel.kt` · `core/common/ui/.../component/RoomMapPin.kt` | 선택 핀을 `RoomMapPin(color, selected = true)` 외형으로 그린다. 색은 핀이 속한 방의 대표 색(개인방은 기본 핀)이다. `contentPadding`을 지도에 넘겨 카메라 타깃이 가리지 않은 영역의 중앙에 오게 한다 | FR-002, FR-025 |
| `PlaceDetailClockModule` | `feature/room/src/main/java/team/mino/feature/room/di/PlaceDetailClockModule.kt` | `ViewModelComponent`에 `Clock.System`을 `kotlin.time.Clock`으로 제공한다([R-026](./research.md)) | FR-028 |
| `PlaceDetail` · `PlaceRegistrant` · `PlaceComment` · `PlaceCommentAuthor` · `PlaceCommentPage` · `RoomSummary`(`hasPlace`·`matchedPinId`) | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `PlaceDetail`은 `pinId`·`roomId`·`placeId`·이름·주소·`location: GeoPoint`·`imageUrls`·`registrant`·`sourceUrl`·`mapUrl`이다. `PlaceComment`는 `id`·`content`·`createdAt: Instant`·`author`·`canDelete`, `PlaceCommentPage`는 `comments`·`page`·`hasOlder`다. `RoomSummary.hasPlace`·`matchedPinId`는 `placeId`를 실어 물었을 때만 값이 있고 `null`은 「묻지 않았다」다([data-model.md](./data-model.md)) | FR-002, FR-003, FR-005, FR-007, FR-010, FR-015, FR-016, FR-017, FR-018, FR-019, FR-023, FR-024, FR-027, FR-028 |
| `PlaceRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceRepository.kt` | `suspend getPlaceDetail(pinId): PlaceDetail`, `suspend recordAccess(pinId)`(실패를 삼킨다), `suspend duplicatePin(pinId, roomIds)`(빈 목록으로 부르지 않는다. 경합으로 이미 저장된 방이 섞이면 `409`가 `MinoDomainException`으로 올라온다)([place-repository.md](./contracts/place-repository.md)) | FR-002, FR-003, FR-018, FR-026, FR-027 |
| `PlaceCommentRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceCommentRepository.kt` | `suspend getComments(pinId, page): PlaceCommentPage`(0이 최신, 서버 기본 `pageSize`), `suspend addComment(pinId, content): PlaceComment`(앞뒤 공백은 서버가 다듬는다), `suspend deleteComment(pinId, commentId)`. 코멘트는 핀, 곧 (장소, 방) 쌍에 매달린다 | FR-010, FR-014, FR-015, FR-019 |
| `RoomRepository.getRooms(placeId)` · `GetRoomPickerRoomsUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` · `usecase/GetRoomPickerRoomsUseCase.kt` | `getRooms(placeId: String? = null)`. 유스케이스가 개인방을 먼저로 정렬해 준다. 한 번 받은 결과를 공유 시트와 [저장된 방]이 함께 쓴다 | FR-018, FR-022, FR-023, FR-024 |
| `PinApiService` · `PinRemoteDataSource` · `PlaceRepositoryImpl` · `PlaceDetailMapper` | `core/data/src/main/java/team/mino/core/data/` | `GET /api/v1/pins/{pinId}`를 `PinDetailResponse`로 받아 `PlaceDetail`로 바꾼다(아바타 색은 13색 팔레트로 해석하고 모르면 `null`). `POST /api/v1/pins/{pinId}/accesses`는 `runCatchingDomain` 안에서 실패를 버린다. `POST /api/v1/pins/{pinId}/duplicate`에 `PinDuplicateRequest(roomIds)`를 보낸다 | FR-003, FR-005, FR-007, FR-016, FR-017, FR-018, FR-026 |
| `CommentApiService` · `CommentRemoteDataSource` · `PlaceCommentRepositoryImpl` · `PlaceCommentMapper` | `core/data/src/main/java/team/mino/core/data/` | `GET /api/v1/pins/{pinId}/comments?page=`, `POST /api/v1/pins/{pinId}/comments`(`CommentCreateRequest(content)`), `DELETE /api/v1/pins/{pinId}/comments/{commentId}`를 부른다. `pagination.hasNext`를 `hasOlder`로 옮긴다 | FR-010, FR-014, FR-015, FR-019, FR-028 |
| `RoomApiService.listRooms(showHasPlaceId)` · `RoomRepositoryImpl` · `RoomSummaryMapper` | `core/data/src/main/java/team/mino/core/data/` | `GET /api/v1/rooms?showHasPlaceId=`의 `hasPlace`·`matchedPinId`를 옮긴다. 저장돼 있지 않은 방의 `matchedPinId`는 `null`로 지운다 | FR-018, FR-023, FR-024 |
| `PlaceDetailRepositoryModule` · `PinDataSourceModule` · `CommentDataSourceModule` | `core/data/src/main/java/team/mino/core/data/repository/di/` · `datasource/di/` | `PlaceRepository`·`PlaceCommentRepository`와 두 DataSource를 `SingletonComponent`에 바인딩한다 | FR-010, FR-026 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 이 feature가 고치지 않는다.

- 방 리스트(`RoomListViewModel`·`RoomListUiState`): 지도·카메라·`selectedRoomId`·바텀 네비게이션 숨김을 소유한다. 장소 상세는 위 「장소 상세 갈래」만 쓴다.
- 방 상세(`detail/`): 지도 마커·목록에서 `RoomDetailSideEffect.NavigateToPlaceDetail(pinId)`로 `pinId`를 넘기기까지만 맡고, 장소 상세가 닫히면 그 아래에서 그대로 드러난다.
- 홈(`:feature:home`)·알림(`:feature:notifications`): 지목한 `pinId`를 셸 콜백으로 올리기까지만 맡는다. 홈 덱의 카드 위치 보존은 홈과 셸의 탭 전환이 맡는다.

### 주요 흐름

**US1. 장소 상세 진입 및 `Half` 요약 조회**

1. 저장 탭 안에서는 지도 마커 탭(`RoomListMap.onPinClick`)과 방 상세 목록의 `NavigateToPlaceDetail(pinId)`가 `RoomListIntent.OnPlaceSelected(pinId)`로 모인다. `RoomListViewModel`이 `selectedPinId`를 세우고 카메라를 그 좌표로 옮기며 선택 핀을 표시한다. 「지금 보고 있는 방」은 열려 있던 방 상세의 방이다.
2. 홈 카드는 `onNavigateToPlaceDetail(pinId)` → `request(pinId, HOME)` → 저장 탭 전환, 알림 탭·푸시는 `request(pinId, NOTIFICATION)` → 저장 탭 전환이다. `RoomListViewModel`이 요청을 비우고 `getPlaceDetail(pinId)`의 `roomId`·`location`으로 방·핀·카메라를 함께 세운다. 진입에 딸린 자동 위치 이동은 장소 상세가 열려 있어 건너뛴다(R-027). 바텀 네비게이션은 `selectedRoomId != null`로 숨는다.
3. `RoomListRoute`가 `placeDetailContent`로 `PlaceDetailRoute(pinId)`를 그리고, `hiltViewModel(key = pinId)`가 `PlaceDetailViewModel`을 만든다. `init`이 `recordAccess`, `getPlaceDetail`(→ 이어서 `GetRoomPickerRoomsUseCase(placeId)`), `getComments(page = 0)`을 함께 시작한다. 시트는 `HALF`(369dp)로 뜨고 지도와 선택 핀이 그 위로 보인다. 같은 핀을 다시 여는 경우 ViewModel이 재사용되어 이 단계가 다시 돌지 않는다(구현 결함, 아래 미정 항목).
4. 헤더에 등록자 아바타·닉네임·[나가기], 장소명·주소가 한 줄씩 말줄임으로 그려지고, 그 아래 액션 행이 선다. 지도 위 오른쪽 아래에 [현재 위치]가 선다. 핀 상세나 첫 코멘트 페이지가 실패하면 `LoadErrorContent`가 지도를 덮고 [다시 시도]가 `OnRetryLoadClick`으로 두 조회만 다시 부른다.
5. [나가기]나 시스템 뒤로가기(열린 시트가 없을 때)는 `OnExitClick` → `Exit` → `onExit()` → `RoomListIntent.OnClosePlaceDetailClick`이다. 기본은 `selectedPinId`만 비워 그 방의 방 상세 `Half`가 드러난다. 홈 카드로 들어와 방을 바꾸지 않았다면 `selectedRoomId`까지 비우고 `NavigateToHome`으로 홈 탭에 돌아간다. 시트를 아래로 끌어서는 닫히지 않는다.

**US2. `Full` 승격과 스크롤 헤더 전환**

1. 시트를 위로 끌면 `PlaceDetailSheet`가 `FULL`에 멈추고 `OnSheetLevelChange(FULL)`이 들어온다. `PlaceMapControls`가 사라지고, 화면이 상태바 아래까지 되찾는다. 아래로 끌면 `HALF`로 돌아온다.
2. `FULL`에서 콘텐츠를 아래로 스크롤하면 `ReportHeaderExpansion`이 접고도 남는 스크롤 여유가 확장형 헤더 높이 이상인지 보고 `OnHeaderExpansionChange(false)`를 올려 축소형 헤더(장소명 + [나가기])로 바꾼다. 여유가 모자라는 길이에서는 확장형에 머문다. 최상단에 닿으면 `OnHeaderExpansionChange(true)`로 확장형으로 돌아온다. [나가기]는 두 헤더에서 같은 자리다.

**US3. 대표 이미지 캐러셀 조회**

1. `place.imageUrls`가 비어 있지 않으면 액션 행 아래에 `PlaceImageCarousel`이 선다. 다음 사진의 일부가 오른쪽 경계에 걸쳐 보인다. 0장이면 영역이 통째로 빠진다.
2. 좌우로 넘기면 `OnCarouselPageChange(page)`가 `carouselPage`에 남아, 외부 앱에 다녀오거나 시트가 다시 그려져도 같은 장에서 이어진다.

**US4. 코멘트 조회·작성·삭제**

1. 첫 응답(`page = 0`, 최신)이 오면 `commentsObservedAt = clock.now()`와 함께 목록이 서고, 오래된 것이 위로 그려진다. 0건이면 빈 상태다. 각 항목은 아바타·닉네임·전문·작성 시각을 그린다.
2. 목록 맨 위 항목이 보이면 `OnLoadOlderComments`가 다음 페이지를 받아 목록 앞에 붙이고, `KeepPositionOnPrepend`가 읽던 자리를 지킨다. 실패하면 목록을 두고 스낵바를 띄운다.
3. 입력하면 `TextFieldState` → `OnCommentDraftChange`로 초안이 오르고 카운터가 `N/200`으로 바뀐다. 201자째는 입력되지 않는다. 공백이 아닌 글자가 생기면 [등록]이 켜진다.
4. [등록]은 `OnSubmitCommentClick` → `addComment(pinId, content)` → `POST /api/v1/pins/{pinId}/comments`다. 성공하면 돌아온 코멘트를 목록 끝(입력창 바로 위)에 붙이고 기준 시각을 새로 읽어 `방금`으로 그리며 초안과 버퍼를 비운다. 보내는 동안 [등록]이 잠긴다.
5. 내 코멘트의 [⋮] → `댓글 삭제`는 `OnDeleteCommentClick` → `deleteComment` → `DELETE /api/v1/pins/{pinId}/comments/{commentId}`이고, 성공하면 곧바로 목록에서 빠진다. 남의 코멘트에는 [⋮]가 없다.

**US5. 외부 연동 (장소보기 · 원문보기)**

1. [장소보기]는 `OnOpenMapClick` → `OpenExternalMap(mapUrl, name)` → `MainActivity.openExternalMap`이 `geo:` 검색을 먼저 시도하고, 받을 앱이 없으면 `mapUrl`을, 그것도 없으면 웹 지도 검색을 연다.
2. [원문보기]는 `sourceUrl`이 있을 때만 켜지고, `OpenSourceLink(url)` → `MainActivity.openSourceLink`가 링크를 연다.
3. 앱 밖에서 돌아오면 `RoomMain`과 두 ViewModel이 그대로라 시트 단계·스크롤·캐러셀 페이지·입력 중이던 글이 남아 있다.

**US6. 다른 방에 공유 호출**

1. [다른방에 공유]는 `OnShareClick`으로 진입 때 받아 둔 `savedRooms`를 `RoomShareItem`으로 옮겨 `RoomShareSheet`를 연다. 이미 그 장소가 있는 방은 체크된 채 비활성이다. 모든 방이 그렇다면 [공유하기]도 비활성으로 남고 따로 안내하지 않는다.
2. 방을 고르면 `OnShareRoomToggle`이 `selectedRoomIds`를 바꾸고, [공유하기]는 `OnShareConfirmClick` → `duplicatePin(pinId, selected)` → `POST /api/v1/pins/{pinId}/duplicate`다. 성공하면 시트를 닫고 공유 완료 토스트를 띄우며 장소 상세는 그 단계 그대로다. 실패하면 시트와 선택을 둔 채 스낵바를 띄운다.
3. [새 방 만들기]는 `OpenCreateRoomForm` → `RoomFormLauncher`(생성 모드)다. 돌아온 방 id가 있으면 방 목록을 다시 받아 시트를 갈아 끼우고 그 방을 고른 채 둔다.
4. 시트는 딤 바깥 탭·아래로 끌기·뒤로가기로 닫히고 선택은 버려진다.

**US7. 저장된 방 전환**

1. 방 목록에서 `hasPlace`인 방이 둘 이상이면 `HALF`의 [현재 위치] 왼쪽에 [저장된 방]이 선다. 하나뿐이면 버튼이 없다.
2. [저장된 방]은 `OnSavedRoomsClick`으로 `matchedPinId`가 있고 지금 `pinId`와 다른 방만 담아 `SavedRoomsSheet`(442dp)를 연다.
3. 카드를 누르면 `OnSavedRoomSelected(matchedPinId, roomId)` → 시트 닫기 → `SwitchRoom` → `onSwitchRoom` → `RoomListIntent.OnPlaceDetailRoomSwitched`가 `selectedPinId`·`selectedRoomId`를 한 번에 바꾸고 홈 복귀 예외를 내린다. 지도는 그 방의 핀과 색으로 다시 그려지고, [나가기]는 그 방의 방 상세로 간다.
4. 새 `pinId`로 `PlaceDetailRoute`가 다시 그려지면 `hiltViewModel(key = pinId)`가 새 `PlaceDetailViewModel`을 만들어 `HALF`·첫 장·빈 초안에서 시작하고, 접근 기록·핀 상세·그 방의 코멘트를 다시 받는다. 장소명·주소·사진은 같은 장소라 그대로다. 이미 본 방의 핀으로 되돌아가면 이전 ViewModel이 재사용되어 기록·조회가 다시 일어나지 않는다(구현 결함, 아래 미정 항목).
5. 시트를 닫기만 하면(딤·끌기·뒤로가기) 보고 있는 방은 그대로다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:32:39.231Z(`pins` 목록) · 2026-11-22T09:32:44.530Z(`rooms` 목록) · 2026-11-22T09:32:56.268Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/pins/{pinId}` gV_getPinDetail · `POST /api/v1/pins/{pinId}/accesses` gV_recordAccess · `POST /api/v1/pins/{pinId}/duplicate` gV_duplicatePin · `GET /api/v1/rooms` RH_listRooms · `GET /api/v1/pins/{pinId}/comments` kB_list · `POST /api/v1/pins/{pinId}/comments` kB_create · `DELETE /api/v1/pins/{pinId}/comments/{commentId}` kB_delete |

계약의 본문은 `contracts/`에 있다. 서버 대조는 [place-api.md](./contracts/place-api.md)와 [comment-api.md](./contracts/comment-api.md), 도메인 저장소는 [place-repository.md](./contracts/place-repository.md), 진입과 복귀는 [place-detail-entry.md](./contracts/place-detail-entry.md), 화면의 상태와 이벤트는 [place-detail-main-contract.md](./contracts/place-detail-main-contract.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- Q: 현재 코드가 spec과 어긋나는 곳을 설계에 어떻게 적는가? `PlaceDetailViewModel`은 `hiltViewModel(key = pinId)`로 `RoomMain`의 ViewModelStore에 남고, 접근 기록·핀 상세·코멘트 조회를 `init`에서만 한다. 그래서 같은 장소를 닫았다 다시 열거나 [저장된 방]으로 이미 본 방의 핀에 되돌아가면 ① 「경과일 초기화 확인」이 다시 기록되지 않고(spec FR-026, EC-023), ② 시트가 `Half`가 아니라 이전 단계로 열리며(spec FR-001), ③ 방 전환 뒤 「새로 진입한 것과 같은 상태」로 시작하지 않는다(spec FR-025). → A: 현재 코드를 설계로 적고, spec과의 어긋남은 구현 결함으로 보고한다. 수정은 이관 뒤 별도 작업으로 한다. (2026-11-22)
