---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: [SCR-003] 홈 탭

## 요약

홈 탭은 한 번에 한 방·한 정렬의 카드 덱(최대 10장)을 보여 준다. 화면 우측 영역에서 좌→우로 밀면 넘기고, 우→좌로 밀면 넘긴 역순으로 되돌린다(FR-001~FR-004). 상단에는 방 뱃지·방 캐릭터·인사 문구와 정렬 칩 3종이 있다(FR-009·FR-021). 덱을 다 넘기면 (정렬, 방) 격자를 「정렬 우선, 그 안에서 방 순서」로 훑어 다음 칸을 연다. 자동 전환은 정렬을 유지하고, 지금 정렬로 모든 방을 확인한 뒤에만 다음 정렬로 넘어간다(FR-011~FR-013·FR-025). 남은 칸이 없으면 카드 자리에만 완료 안내를 띄운다(FR-014). 「홈 방 시트」에서 방을 직접 고르면 그 방 안에서만 다음 덱을 찾는다(FR-024). 카드 `[...]`의 `다른 방 저장`은 「방 선택 시트」로 여러 방에 담는다(FR-005).

홈은 **탭 feature `:feature:home`** 이다. Activity·Shell·NavHost를 갖지 않고, 셸(`:feature:main`)이 `homeGraph()`로 그래프를 등록한다. 밖으로 나가는 전환 셋만 콜백으로 내보내고, 방 시트·액션 메뉴·가이드는 `HomeUiState`의 상태로 둔다([contracts/home-ui.md](./contracts/home-ui.md) §1). 전환 규칙은 `:core:domain`의 순수 UseCase 둘이 정한다. 자동 전환은 `ResolveNextDeckUseCase`가, 수동 방 변경은 `ResolveRoomEntryDeckUseCase`가 맡는다([R-003](./research.md)·[R-014](./research.md)). 덱은 `GET /api/v1/rooms/{roomId}/cards`가, 방 목록은 `GET /api/v1/rooms`가 준다. 방 순회 순서는 `HomeDeckRepositoryImpl`이 정한다. 현재 방·정렬·소진 여부·되돌리기 이력은 화면에만 두고, 기기에는 마지막으로 보던 방과 가이드를 닫은 이력 둘만 저장한다([R-004](./research.md)). 홈은 「경과일 초기화 확인」을 서버로 보내지 않는다. 그 기록은 이동해 간 [SCR-006] 장소 상세가 한다([R-012](./research.md)·[R-019](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Ktor 3.3.0(`:core:data`), Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, androidx-datastore-preferences 1.2.1(`:core:data`). `:feature:home`은 `team.mino.android.feature` 컨벤션 플러그인만 쓰고(`feature/home/build.gradle.kts`), 테스트에 kotlinx-coroutines-test를 더한다. `:core:data`는 의존하지 않는다. 좌표 타입은 `:core:common:kotlin`의 `team.mino.core.common.kotlin.geo.GeoPoint`이고, 현재 위치는 `:core:common:android`의 `Context.currentDeviceLocation()`으로 얻는다
- **저장소**: 원천은 꾹 서버(`https://api.gguk.org`)다. 기기에는 `:core:data`의 공유 `DataStore<Preferences>`에 키 두 개(`home_last_room_id`·`home_guide_dismissed`)만 둔다(FR-019·FR-022, [R-004](./research.md))
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. 전환 규칙은 `:core:domain`의 `ResolveNextDeckUseCaseTest`·`ResolveRoomEntryDeckUseCaseTest`, 화면 상태는 `:feature:home`의 `HomeViewModel*Test`가 `src/test/.../fake/`의 Repository fake로 검증한다. `:core:data`의 `DeckApiServiceTest`는 `ktor-client-mock`의 `MockEngine`을 쓰고, 서버가 마음대로 재현해 주지 않는 응답(후보 0건, 10장 미만, 라벨 4종 혼합 등)은 `DeckApiFixtures`가 든다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:home`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001·SC-002·SC-004는 전환마다 소진 집합으로 UseCase를 다시 부르는 처리로 만족한다. 방이나 정렬에 들어올 때 계산해 두지 않는다(FR-011). SC-003(칩과 덱 일치)은 `HomeUiState.sort`가 칩과 덱을 함께 정하는 구조로 만족한다. SC-005는 `isTransitioning`인 동안 스와이프 의도를 큐에 쌓지 않고 버리는 처리로 만족한다([R-007](./research.md)). SC-006은 탭과 드래그를 한 `pointerInput`에서 터치 슬롭으로 가르고 `[...]`가 down을 먼저 소비하는 처리로 만족한다([R-006](./research.md)). SC-007은 `home_last_room_id`, SC-008은 `NextRoom`을 내지 않는 `ResolveRoomEntryDeckUseCase`로 만족한다. 계측 장치는 두지 않는다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 전환 규칙은 두 UseCase에만 있고 ViewModel은 그 결과를 따른다. 방 색과 캐릭터 에셋·팔레트의 대응은 `RoomColorUiModel.kt` 한 곳이 갖는다([R-010](./research.md)·[R-015](./research.md)). `다른 방 저장`은 홈 전용 함수를 두지 않고 `PlaceRepository.duplicatePin`을 쓴다. 「방 선택 시트」도 사본 없이 `:core:common:ui`의 것을 쓴다([R-017](./research.md)·[R-019](./research.md)) |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:home`은 컨벤션 플러그인이 붙이는 `:core:*` 모듈만 쓰고 다른 feature를 모른다. 셸(`:feature:main`) → 탭 feature 방향의 의존만 있다. `:core:domain`의 UseCase·모델은 Android를 모른다. `HomeDeckRepository`·`HomePreferencesRepository`의 구현과 바인딩은 `:core:data`의 `repository/di/HomeRepositoryModule`이, DataSource 바인딩은 `datasource/di/`가 갖는다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-019에 있다. 팔레트와 도메인 색의 대응을 feature가 갖는다는 결정은 [ADR 2026-08-14](../../adr/2026-08-14-room-color-palette-in-design-system.md)가 기록한다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 순위 산출·라벨 판정·장소 복제·장소 상세 내부·공동방 생성 흐름·위치 권한 UI처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않는다. 완료 안내 문구는 spec FR-014의 현재 값을 그대로 쓴다. 주 데이터 로드 실패 화면(`HomePhase.ERROR`)은 요구사항이 아니라 [error_handling.md](../../conventions/error_handling.md) §5를 따르는 처리다. 현재 코드가 spec과 어긋나는 다섯 곳은 설계로 확정하지 않고 구현 결함으로 남긴다(아래 미정 항목) |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패는 `MinoDomainException`으로 올라온다. `HomeViewModel`은 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비한다. 주 데이터(방 목록·덱) 실패는 `HomeUiState.loadError`와 `HomePhase.ERROR`로, `다른 방 저장` 실패는 `DomainErrorEmitter`로 보낸다. `HomeRoute`가 `CollectDomainError`로 스낵바를 띄우고 `HomeScreen`이 `loadError`를 그린다([error_handling.md](../../conventions/error_handling.md) §5·§6). `ResolveRoomEntryDeckUseCase`가 `NextRoom`을 내는 계약 위반은 `error()`로 버그로 전파한다 |

## 구조

```text
feature/home/
├── build.gradle.kts                            # team.mino.android.feature + testImplementation(coroutines-test)
└── src/
    ├── main/
    │   ├── java/team/mino/feature/home/
    │   │   ├── HomeNavigation.kt               # HomeGraph(public)·HomeMain(internal)·homeGraph() — 유일한 공개 표면
    │   │   └── main/
    │   │       ├── screen/
    │   │       │   ├── HomeRoute.kt            # ViewModel 연결, SideEffect·DomainError 수집, 위치 권한 launcher
    │   │       │   └── HomeScreen.kt           # 상단·칩·카드 자리·시트 둘·가이드 팝업 조립
    │   │       ├── vm/
    │   │       │   ├── HomeViewModel.kt
    │   │       │   ├── HomeUiState.kt
    │   │       │   ├── HomeIntent.kt
    │   │       │   └── HomeSideEffect.kt
    │   │       ├── model/
    │   │       │   ├── HomePhase.kt            # LOADING/DECK/ALL_EXHAUSTED/EMPTY/ERROR
    │   │       │   ├── HomeTooltip.kt          # RoomChanged · DeckAhead.NextSort · DeckAhead.NextRoom
    │   │       │   ├── SavePickerState.kt      # 「방 선택 시트」의 pinId·selectedRoomIds
    │   │       │   └── RoomColorUiModel.kt     # RoomColor.chip(MinoRoomColor?) · RoomColor.character(@DrawableRes)
    │   │       └── component/
    │   │           ├── HomeTopShell.kt         # HomeTopShell · RoomBadge · RoomCharacter(126×172)
    │   │           ├── SortChipRow.kt          # MinoCategory 3개
    │   │           ├── CardDeck.kt             # 스택·제스처·전환 애니메이션
    │   │           ├── PlaceCardItem.kt        # 헤더(아바타·라벨·[...])·장소명·주소·이미지 2칸
    │   │           ├── CardActionMenu.kt       # MinoMenu 팝업, `다른 방 저장` 한 항목
    │   │           ├── HomeRoomSheet.kt        # 「홈 방 시트」 ModalBottomSheet
    │   │           ├── HomeTooltipOverlay.kt   # MinoTooltip(position = Left, align = Center)
    │   │           ├── HomeGuideOverlay.kt
    │   │           ├── AllExhaustedContent.kt  # 209×209 일러스트 + 완료 문구
    │   │           └── EmptyContent.kt         # 빈 상태 + `공동방 만들기`
    │   └── res/
    │       ├── drawable/home_guide_*.xml       # 가이드 화살표·손 그림
    │       ├── drawable-{m,x,xx}hdpi/home_room_character_{black,blue,cyan,green,light_blue,lime,orange,pink,purple,red,red_orange,violet}.webp
    │       ├── drawable-{m,x,xx}hdpi/home_all_exhausted_illustration.webp
    │       └── values/strings.xml
    └── test/java/team/mino/feature/home/
        ├── fake/FakeHomeDeckRepository.kt · FakeHomePreferencesRepository.kt · FakePlaceRepository.kt
        └── main/vm/HomeViewModel{Deck,Transition,RoomSheet,Confirmation,Guide}Test.kt

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/
│   │   ├── Deck.kt                             # Deck · DeckKey
│   │   ├── DeckSort.kt                         # GGUK_PICK/LATEST/NEAREST — 선언 순서가 우선순위
│   │   ├── NextDeck.kt                         # DeckContext · NextDeck(SameRoom/NextRoom/AllExhausted)
│   │   ├── PlaceCard.kt                        # PlaceCard · Registrant
│   │   ├── PlaceLabel.kt
│   │   └── RoomSummary.kt                      # 방 목록 화면들과 공용
│   ├── repository/
│   │   ├── HomeDeckRepository.kt
│   │   ├── HomePreferencesRepository.kt
│   │   └── PlaceRepository.kt                  # place-detail 소유. 홈은 duplicatePin만 부른다
│   └── usecase/
│       ├── ResolveNextDeckUseCase.kt
│       └── ResolveRoomEntryDeckUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/
    └── ResolveNextDeckUseCaseTest.kt · ResolveRoomEntryDeckUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── network/service/DeckApiService.kt       # GET api/v1/rooms/{roomId}/cards
│   ├── network/dto/response/CardResponse.kt    # CardFeedResponse · CardResponse · CardPlaceResponse · CardCreatedByResponse
│   ├── datasource/
│   │   ├── DeckRemoteDataSource.kt · DeckRemoteDataSourceImpl.kt
│   │   ├── HomePreferencesLocalDataSource.kt · HomePreferencesLocalDataSourceImpl.kt
│   │   └── di/DeckDataSourceModule.kt · di/HomePreferencesDataSourceModule.kt
│   └── repository/
│       ├── HomeDeckRepositoryImpl.kt           # 방 순회 순서를 정한다. RoomRemoteDataSource.listRooms 사용
│       ├── HomePreferencesRepositoryImpl.kt
│       ├── mapper/DeckMapper.kt                # CardResponse → PlaceCard, labelGroup → PlaceLabel
│       └── di/HomeRepositoryModule.kt
└── test/java/team/mino/core/data/
    ├── network/DeckApiServiceTest.kt · network/DeckApiFixtures.kt
    ├── datasource/DeckRemoteDataSourceImplTest.kt · datasource/HomePreferencesLocalDataSourceImplTest.kt
    └── repository/HomeDeckRepositoryImplTest.kt · repository/mapper/DeckMapperTest.kt

core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/
├── RoomPickerSheet.kt · RoomPickerHeader.kt · RoomPickerList.kt · RoomPickerActionArea.kt
└── model/RoomPickerItem.kt · model/SheetStep.kt   # [SYS-002]와 공용 「방 선택 시트」
```

**구조 결정**: 홈은 셸의 탭 그래프에 편입되는 탭 feature라 `HomeActivity`·`HomeShell`·`HomeNavHost`·`di/`를 두지 않는다([feature-module.md](../../architecture/feature-module.md)). 화면이 한 장이므로 `main/` 하나만 두고, 방 시트·액션 메뉴·가이드는 같은 화면 위의 오버레이라 `component/`에 둔다. 컴포넌트와 에셋의 모듈은 [component-asset-placement.md](../../conventions/component-asset-placement.md)로 정했다. 방 캐릭터 12종과 「홈 방 시트」는 사용처가 홈뿐이라 `:feature:home`에 둔다([R-011](./research.md)·[R-015](./research.md)). 「방 선택 시트」는 세 번째 사용처라 `:core:common:ui`로 올린 것을 쓴다([R-017](./research.md)). 전환 규칙은 데이터 출처와 무관한 정책이라 Repository가 아니라 UseCase에 둔다([R-003](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `HomeGraph` · `homeGraph()` | `feature/home/src/main/java/team/mino/feature/home/HomeNavigation.kt` | `NavGraphBuilder.homeGraph(onNavigateToPlaceDetail: (pinId: String) -> Unit, onNavigateToRoomForm: () -> Unit, onCreateRoomFromEmpty: () -> Unit)`. 시작 목적지는 `internal` `HomeMain` 하나다. 밖으로 나가는 전환 셋만 콜백으로 받는다. `방 만들기`([SYS-001] 폼)와 빈 상태 CTA([SYS-009])는 셸이 같은 곳으로 보내더라도 따로 내보낸다 | FR-007, FR-018, FR-020 |
| `HomeRoute` | `feature/home/.../main/screen/HomeRoute.kt` | `hiltViewModel()`로 상태를 구독한다. `NavigateToPlaceDetail`·`NavigateToRoomForm`은 콜백으로 올린다. `RequestLocationPermission`은 `RequestMultiplePermissions`(coarse·fine)로 묻고, 하나라도 허용되면 `currentDeviceLocation()`을, 아니면 `null`을 `LocationPermissionResult`로 돌려준다([R-009](./research.md)). `ShowSaveResult`는 `다른 방에 저장했어요` 스낵바로, `DomainErrorEmitter`는 `CollectDomainError`로 받아 스낵바로 띄운다 | FR-005, FR-007, FR-011, FR-025 |
| `HomeScreen` | `feature/home/.../main/screen/HomeScreen.kt` | 상태와 `onIntent`만으로 그린다. 상단 셸·정렬 칩·방 캐릭터·툴팁은 어느 `phase`에서도 남기고, 카드 자리만 `phase`로 가른다(`DECK` → `CardDeck`, `ALL_EXHAUSTED` → `AllExhaustedContent`, `EMPTY` → `EmptyContent`, `ERROR` → 로드 실패 문구, `LOADING` → 빈 자리). `isRoomSheetOpen`이면 `HomeRoomSheet`를, `savePicker != null`이면 `RoomPickerSheet`를 띄운다. `isGuideVisible`이면 창 원점 `Popup`에 `HomeGuideOverlay`를 띄우고 뒤 계층을 흐린다 | FR-005, FR-014, FR-017, FR-019, FR-020, FR-021, UX-004 |
| `HomeViewModel` | `feature/home/.../main/vm/HomeViewModel.kt` | `MviContainer<HomeUiState, HomeSideEffect>` + `DomainErrorEmitter`. `processIntent(intent: HomeIntent)` 하나로 받는다. 화면에 그리지 않는 판정 값(`rooms`·`exhausted: Set<DeckKey>`·`previewedDecks`·`grantedLocation`·`hasShownCard`)은 필드로 든다. 시작 방은 마지막으로 보던 방 → 개인방 → 첫 방 순으로 정하고, 바뀌었을 때만 저장한다. 넘김은 서버를 부르지 않는다. 덱이 비면 소진 집합에 넣고 UseCase를 다시 부른다. `NEAREST`인데 좌표가 없으면 권한을 묻고, 거부되면 `NEAREST × 모든 방`을 소진에 넣는다. 저장 장소가 0개인 방은 요청 없이 세 칸을 소진 처리한다. 툴팁은 3초 타이머로 하나만 띄운다. `isGuideVisible`이면 `DismissGuide`와 `LocationPermissionResult`를 뺀 의도를 버리고, `isTransitioning`이면 스와이프를 버린다 | FR-001, FR-002, FR-004, FR-007, FR-010, FR-011, FR-012, FR-013, FR-014, FR-015, FR-016, FR-019, FR-020, FR-022, FR-023, FR-024, FR-025, UX-001, UX-003, UX-004 |
| `HomeUiState` · `HomeIntent` · `HomeSideEffect` | `feature/home/.../main/vm/` | 상태 필드는 `phase`·`room`·`rooms`·`sort`·`cards`·`isTransitioning`·`tooltip`·`actionMenuTarget`·`isRoomSheetOpen`·`savePicker`·`isGuideVisible`·`undoStack`·`loadError`다. 의도 16종과 SideEffect 4종(`NavigateToPlaceDetail(pinId)`·`NavigateToRoomForm`·`RequestLocationPermission`·`ShowSaveResult`)이 있다. 목록과 거르는 규칙은 [contracts/home-ui.md](./contracts/home-ui.md) §2·§3이 갖는다 | FR-001, FR-002, FR-005, FR-007, FR-010, FR-017, FR-018, FR-019, UX-001 |
| `HomePhase` · `HomeTooltip` · `SavePickerState` | `feature/home/.../main/model/` | `HomePhase`는 `ALL_EXHAUSTED`와 `EMPTY`를 나눈다. CTA는 `EMPTY`에만 붙는다. `HomeTooltip`은 `RoomChanged(roomName)`·`DeckAhead.NextSort(sort)`·`DeckAhead.NextRoom(roomName)`이고 문구는 화면이 조립한다. `SavePickerState(pinId, selectedRoomIds: Set<String>)`가 비어 있으면 `저장하기`가 비활성이다 | FR-005, FR-014, FR-015, FR-016, FR-020 |
| `RoomColor.chip` · `RoomColor.character` | `feature/home/.../main/model/RoomColorUiModel.kt` | 도메인 색 → `MinoRoomColor?`(팔레트에 없는 `GRAY`는 `null`), 도메인 색 → 캐릭터 에셋. `GRAY`와 `BROWN`은 `home_room_character_black`으로 떨어진다(시안에 `brown` variant가 없다, [R-015](./research.md)) | FR-021 |
| `HomeTopShell` · `RoomBadge` · `RoomCharacter` | `feature/home/.../main/component/HomeTopShell.kt` | 방 뱃지(방 이름)·인사 문구(`꾹 눌러둔 장소, 다시 꺼내볼까요?`)·126×172 방 캐릭터. 뱃지와 캐릭터를 누르면 같은 `OpenRoomSheet`가 나간다. 캐릭터는 칩 행보다 뒤에 그려 겹치는 띠의 탭을 받는다 | FR-017, FR-021 |
| `SortChipRow` | `feature/home/.../main/component/SortChipRow.kt` | `MinoCategory` 세 개를 `꾹 Pick`·`최신순`·`가까운순` 순서로 놓고 `sort`만 선택 상태로 그린다. 탭은 `SelectSort(sort)`다 | FR-009, FR-010, UX-004 |
| `CardDeck` | `feature/home/.../main/component/CardDeck.kt` | 남은 카드를 뒤에서 겹쳐 그린다. 한 `pointerInput`에서 터치 슬롭 미만은 탭(`onCardClick`), 이상은 드래그로 가른다. 드래그는 시작점이 덱 영역(화면 폭) 절반보다 오른쪽일 때만 소비하고, 카드 폭 기준 임계값을 넘겨야 확정한다. 확정하면 의도를 바로 보내고, 전환을 시작한 제스처만 애니메이션이 끝날 때 `TransitionSettled`를 보낸다([R-005](./research.md)·[R-006](./research.md)·[R-007](./research.md)) | FR-001, FR-002, FR-003, FR-007, UX-001 |
| `PlaceCardItem` | `feature/home/.../main/component/PlaceCardItem.kt` | 등록자 `MinoAvatar`·장소분류 라벨 뱃지·`[...]`·장소명·주소·대표 이미지 2칸(`MinoAsyncImage`). 라벨 문구와 색은 `PlaceLabel`에서 고른다. 맨 앞 카드에만 `[...]` 클릭 영역을 붙인다 | FR-005, FR-008 |
| `CardActionMenu` | `feature/home/.../main/component/CardActionMenu.kt` | `[...]` 노드를 앵커로 바로 아래 오른쪽 맞춤 `Popup`에 `MinoMenu`를 띄운다. 항목은 `다른 방 저장` 하나다. 바깥 탭은 `onDismissRequest`이고, 스와이프로 닫는 경로는 ViewModel이 판정한다 | FR-005, UX-002 |
| `HomeRoomSheet` | `feature/home/.../main/component/HomeRoomSheet.kt` | `ModalBottomSheet` 400dp 고정 높이에 `방 리스트` 제목과 3열 `LazyVerticalGrid`를 둔다. 첫 칸은 `방 만들기`이고, 방 칸은 썸네일(사진이 없으면 `RoomThumbnailFallback`)과 이름이다. 누르는 것이 곧 확정이고 체크박스·확정 버튼이 없다. 지금 방은 접근성 선택 상태로만 표시한다. 썸네일은 `MinoRoomThumbnailDefaults.size`(80dp)로 그린다. spec FR-018(70dp)과 어긋나며 구현 결함으로 남긴다(아래 미정 항목) | FR-017, FR-018 |
| `RoomPickerSheet` · `RoomPickerHeader` · `RoomPickerList` · `RoomPickerActionArea` · `RoomPickerItem` | `core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/` | [SYS-002]와 공용 「방 선택 시트」. 홈은 `rooms`를 `RoomPickerItem`으로 바꿔 넘기고, 체크박스 복수 선택과 `저장하기`(`enabled = selectedRoomIds.isNotEmpty()`)를 쓴다. 이미 저장된 방도 막지 않는다. 표면은 [SYS-002] 계약이 갖고 홈은 바꾸지 않는다([R-017](./research.md)) | FR-005 |
| `HomeTooltipOverlay` | `feature/home/.../main/component/HomeTooltipOverlay.kt` | `MinoTooltip(position = TooltipPosition.Left, align = TooltipAlign.Center)`로 캐릭터 왼쪽에 띄운다. 위치는 호출부의 오프셋이 정한다([R-016](./research.md)). 문구는 `{방 이름}방이에요.`·`다음은 {방 이름}방이에요.`·`곧 {정렬 이름}으로 이동해요!`다. 입력을 받지 않아 조작을 막지 않는다 | FR-015, FR-016, UX-003 |
| `HomeGuideOverlay` | `feature/home/.../main/component/HomeGuideOverlay.kt` | 상태바까지 덮는 딤, 손 그림·화살표, 안내 문구 두 개, 하단 `시작하기` 버튼(`onDismiss`). 딤 위에 맨 앞 카드·방 뱃지·캐릭터를 원색으로 다시 그린다. 닫기가 우측 상단이 아니라 하단 버튼이다. spec US5 3단계와 어긋나며 구현 결함으로 남긴다(아래 미정 항목) | FR-019 |
| `AllExhaustedContent` | `feature/home/.../main/component/AllExhaustedContent.kt` | 카드 자리에 209×209 일러스트와 `꾹 눌러둔 장소를 모두 둘러봤어요`를 놓는다. CTA는 없다 | FR-014 |
| `EmptyContent` | `feature/home/.../main/component/EmptyContent.kt` | `아직 둘러볼 장소가 없어요`와 `공동방 만들기` `MinoButton`을 놓는다. 버튼은 `onCreateRoomFromEmpty`로 나간다 | FR-020 |
| `DeckSort` · `PlaceLabel` · `PlaceCard` · `Registrant` · `Deck` · `DeckKey` · `DeckContext` · `NextDeck` · `RoomSummary` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | 필드와 검증 규칙은 [data-model.md](./data-model.md)가 갖는다. `DeckSort`의 선언 순서가 정렬 우선순위다. `NextDeck.NextRoom(roomId, sort)`는 자동 전환이 유지하는 정렬을 함께 싣는다. `RoomSummary.placeCount`가 0인 방은 자동 순회에서 빠진다 | FR-004, FR-008, FR-009, FR-011, FR-013, FR-025 |
| `ResolveNextDeckUseCase` | `core/domain/.../usecase/ResolveNextDeckUseCase.kt` | `operator fun invoke(context: DeckContext): NextDeck`. `DeckSort` 순서로, 그 안에서 `context.rooms` 순서로 훑는다. `placeCount > 0`이고 소진되지 않은 첫 칸이 현재 방이면 `SameRoom(sort)`, 아니면 `NextRoom(roomId, sort)`를 낸다. 남은 칸이 없으면 `AllExhausted`다. 방 순서를 바꾸지 않고 상태를 갖지 않는다([R-014](./research.md)) | FR-010, FR-011, FR-012, FR-013, FR-014, FR-025 |
| `ResolveRoomEntryDeckUseCase` | `core/domain/.../usecase/ResolveRoomEntryDeckUseCase.kt` | `operator fun invoke(context: DeckContext, roomId: String): NextDeck`. 고른 방에서 소진되지 않은 첫 정렬이 있으면 `SameRoom(sort)`, 없으면 `AllExhausted`를 낸다. `NextRoom`은 내지 않는다. 저장 장소가 0개인 방은 호출부가 세 칸을 소진에 넣어 `AllExhausted`로 떨어진다 | FR-014, FR-024 |
| `HomeDeckRepository` | `core/domain/.../repository/HomeDeckRepository.kt` | `suspend fun getRoomSummaries(): List<RoomSummary>`(순회 순서로 정렬된 목록), `suspend fun getDeck(roomId: String, sort: DeckSort, location: GeoPoint? = null): Deck`. 「경과일 초기화 확인」을 알리는 함수는 없다([contracts/home-ui.md](./contracts/home-ui.md) §4.2) | FR-004, FR-012, FR-013, FR-023 |
| `HomeDeckRepositoryImpl` | `core/data/.../repository/HomeDeckRepositoryImpl.kt` | `RoomRemoteDataSource.listRooms()` 응답을 `type == personal` 먼저, 그다음 `createdAt` 오름차순으로 다시 놓아 도메인으로 옮긴다. 응답 순서에 기대지 않는다. `NEAREST`인데 `location == null`이면 요청 없이 빈 덱을 돌려준다([R-013](./research.md)). 좌표는 `NEAREST`에만 싣는다. 서버가 자른 10장을 그대로 담는다 | FR-004, FR-011, FR-012 |
| `DeckRemoteDataSource` · `DeckRemoteDataSourceImpl` · `DeckApiService` · `CardResponse` · `DeckMapper` | `core/data/.../datasource/` · `network/service/` · `network/dto/response/` · `repository/mapper/` | `GET api/v1/rooms/{roomId}/cards`에 `sort`(`ggukPick`/`latest`/`nearby`, 도메인 → 문자열 대응은 `DeckRemoteDataSourceImpl`)·`lat`·`lng`를 실어 `MinoResponse<CardFeedResponse>`의 `cards`를 받는다. `room`은 받지 않는다. `DeckMapper`가 `labelGroup`을 `PlaceLabel`로 옮기고, 모르는 값은 `WORTH_VISITING`으로 읽는다 | FR-004, FR-008 |
| `HomePreferencesRepository` · `HomePreferencesRepositoryImpl` · `HomePreferencesLocalDataSource(Impl)` | `core/domain/.../repository/` · `core/data/.../repository/` · `core/data/.../datasource/` | `getLastRoomId()`·`setLastRoomId(roomId)`·`isGuideDismissed()`·`dismissGuide()`. DataStore 키 `home_last_room_id`·`home_guide_dismissed`만 쓴다 | FR-019, FR-022 |
| `PlaceRepository.duplicatePin`(기존, 호출만) | `core/domain/.../repository/PlaceRepository.kt` | `suspend fun duplicatePin(pinId: String, roomIds: List<String>)`. place-detail spec이 소유하고 홈은 표면을 바꾸지 않는다. `409`는 `MinoDomainException`으로 올라온다. 홈은 같은 리포지토리의 `recordAccess`를 부르지 않는다([R-019](./research.md)) | FR-005, FR-023 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다.

- 셸(`feature/main/.../MainNavHost.kt`)이 `homeGraph()`를 등록한다. `onNavigateToPlaceDetail`은 핀을 `PlaceDetailEntryOrigin.HOME`으로 홀더에 남기고 저장 탭으로 옮긴다. `onNavigateToRoomForm`과 `onCreateRoomFromEmpty`는 지금 둘 다 방 생성 폼으로 간다.
- 「경과일 초기화 확인」은 이동해 간 [SCR-006] 장소 상세가 열리면서 기록한다(`docs/specs/place-detail/spec.md` FR-026).

### 주요 흐름

**US1. 카드 덱 스와이프 탐색**

1. 셸이 홈 탭을 열면 `HomeViewModel` init의 `start()`가 `isGuideDismissed()`로 가이드 노출을 정한다. 이어 `getRoomSummaries()`로 순회 순서의 방 목록을 받아 필드와 `HomeUiState.rooms`에 둔다.
2. 시작 방을 `getLastRoomId()`의 방 → `RoomType.PERSONAL` → 첫 방 순으로 고른다. 저장값과 다르면 `setLastRoomId()`로 저장한다. 방이 하나도 없으면 `EMPTY`로 끝낸다.
3. `openDeck(room, GGUK_PICK)` → `loadDeck` → `HomeDeckRepositoryImpl.getDeck()` → `DeckApiService`(`GET /api/v1/rooms/{roomId}/cards?sort=ggukPick`) 순으로 받는다. 받은 카드가 있으면 `phase = DECK`, `cards`, 빈 `undoStack`으로 바꾼다. 화면에는 상단 셸, 정렬 칩, 겹친 덱이 보인다.
4. `CardDeck`이 화면 오른쪽 절반에서 시작한 드래그를 임계값 넘게 좌→우로 놓으면 `SwipeForward`가 나간다. ViewModel은 맨 앞 카드를 `cards`에서 덜어 `undoStack` 뒤에 쌓고 `isTransitioning = true`로 둔다. 서버는 부르지 않는다. 애니메이션이 끝나면 `TransitionSettled`가 `isTransitioning`을 내린다. 그 사이 들어온 스와이프는 버린다.
5. 우→좌로 놓으면 `SwipeBackward`가 `undoStack`의 마지막 카드를 맨 앞으로 되돌린다. 비어 있으면 아무것도 하지 않는다. 왼쪽 절반에서 시작한 드래그는 `CardDeck`이 소비하지 않는다.
6. 방이나 정렬이 바뀌어 새 덱이 열리면 `undoStack`을 비운다.

**US2. 카드 액션과 장소 상세 진입**

1. `[...]`를 누르면 `OpenActionMenu(pinId)`가 `actionMenuTarget`을 세운다. `PlaceCardItem` 안의 `CardActionMenu`가 그 버튼 아래에 `다른 방 저장` 한 항목을 연다. 메뉴가 열린 채 스와이프하면 메뉴만 닫히고, 바깥을 탭하면 `DismissActionMenu`가 나간다.
2. `다른 방 저장`을 고르면 `SaveToAnotherRoom(pinId)`가 메뉴를 닫고 `savePicker = SavePickerState(pinId)`를 세운다. `HomeScreen`이 `RoomPickerSheet`를 연다. 덱과 `undoStack`은 그대로다.
3. 체크박스는 `ToggleSaveTargetRoom(roomId)`로 선택을 넣고 뺀다. 선택이 비어 있으면 `저장하기`가 비활성이다. `ConfirmSaveTargets`가 시트를 닫고 `PlaceRepository.duplicatePin(pinId, roomIds)`(`POST /api/v1/pins/{pinId}/duplicate`)를 부른다. 성공하면 `ShowSaveResult` 스낵바가, 실패하면 `emitDomainError`가 스낵바로 이어진다.
4. 카드 본문을 탭하면 `OpenPlaceDetail(pinId)`가 `NavigateToPlaceDetail(pinId)`만 보낸다. `HomeRoute` → 셸이 [SCR-006] 장소 상세로 보낸다. 덱·소진·되돌리기 이력은 바뀌지 않는다. 홈은 기록 요청을 보내지 않는다.

**US3. 정렬·방 자동 전환과 소진 완료**

1. 넘긴 뒤 잔여가 2장 이하가 되면 `showDeckAhead()`가 지금 칸을 소진에 넣은 문맥으로 `ResolveNextDeckUseCase`를 부른다. `SameRoom(sort)`면 `DeckAhead.NextSort(sort)`, `NextRoom`이면 `DeckAhead.NextRoom(방 이름)`을 3초 띄우고, `AllExhausted`면 띄우지 않는다. 같은 칸에서는 한 번만 띄운다. 되돌려서 잔여가 2장을 넘으면 다시 띄울 수 있게 푼다. 정렬이 넘어가면서 방도 첫 방으로 바뀌는 칸에서는 `NextRoom` 안내가 뜬다. spec FR-015(정렬이 넘어갈 차례면 `곧 {정렬 이름}으로 이동해요!`)와 어긋나며 구현 결함으로 남긴다(아래 미정 항목).
2. 마지막 카드를 넘기면 `exhaustCurrentDeck()`가 그 칸을 소진에 넣고 `advance()`가 `ResolveNextDeckUseCase`를 다시 부른다. 전환 시점마다 새로 판정한다.
3. `SameRoom(sort)`면 같은 방의 그 정렬 덱을 연다(장소가 있는 방이 하나뿐일 때가 그렇다). `NextRoom(roomId, sort)`면 `switchRoom()`이 마지막 방을 저장하고, 정렬은 실려 온 값 그대로 방과 함께 바꾸며 `RoomChanged` 툴팁을 3초 띄운 뒤 덱을 연다. 칩은 `sort`를 따라 갱신된다.
4. 받은 덱이 0장이면 노출하지 않고 그 칸을 소진에 넣어 다시 판정한다. 저장 장소가 0개인 방은 요청 없이 세 칸을 소진에 넣는다.
5. 다음 칸이 `NEAREST`인데 좌표가 없으면 `phase = LOADING`으로 두고 `RequestLocationPermission`을 보낸다. 허용되면 받은 좌표로 그 덱을 연다. 거부되면 `NEAREST × 모든 방`을 소진에 넣고 다시 판정한다.
6. 사용자가 칩을 누르면 `SelectSort(sort)`가 지금 칸을 소진에 넣지 않고 그 정렬의 덱을 연다. 건너뛴 칸은 이후 자동 순회가 다시 데려온다. 누른 정렬의 덱이 비어 있으면 다른 칸으로 넘기지 않고, 칩을 그 정렬에 둔 채 완료 안내(카드를 한 장도 띄운 적 없으면 빈 상태)를 띄운다. spec FR-014(남은 칸이 있으면 완료 안내가 아니다, 칩은 `꾹 Pick`)·EC-013과 어긋나며 구현 결함으로 남긴다(아래 미정 항목).
7. `AllExhausted`면 `showNoDeck(GGUK_PICK)`이 상단을 둔 채 카드 자리를 `ALL_EXHAUSTED`로 바꾸고 칩을 `꾹 Pick`에 둔다. 스스로 다시 순환하지 않는다.
8. 홈에 들어온 뒤 카드를 한 장도 띄우지 못하고 `AllExhausted`에 닿았으면 `EMPTY`로 가르고 `EmptyContent`의 `공동방 만들기`를 보인다.

**US4. 방 직접 변경**

1. 방 뱃지나 캐릭터를 누르면 `OpenRoomSheet`가 `isRoomSheetOpen = true`로 바꿔 `HomeRoomSheet`가 열린다. `방 만들기` 칸은 시트를 닫고 `onNavigateToRoomForm`으로 나간다.
2. 방 칸을 누르면 `SelectRoom(roomId)`가 들어온다. 지금 방이면 시트만 닫는다. 다른 방이면 `setLastRoomId()` 뒤 `enterRoom()`이 `ResolveRoomEntryDeckUseCase(context, roomId)`를 부른다.
3. `SameRoom(sort)`면 시트를 닫고 `undoStack`을 비운 뒤 `RoomChanged` 툴팁을 띄우고, 그 방의 소진되지 않은 최우선 정렬(대개 `꾹 Pick`)의 덱을 연다. 그 덱이 비어 있으면 같은 방 안에서 다시 판정한다. 소진 상태는 되살리지 않는다.
4. `AllExhausted`면 그 방의 뱃지·캐릭터를 단 채 칩을 `꾹 Pick`에 두고 카드 자리를 완료 안내로 바꾼다. 다른 방으로 넘기지 않는다. 이 경로에서는 방이 바뀌어도 `RoomChanged` 툴팁을 띄우지 않는다. spec FR-016과 어긋나며 구현 결함으로 남긴다(아래 미정 항목).

**US5. 홈 최초 진입 가이드**

1. `isGuideDismissed()`가 거짓이면 `isGuideVisible = true`가 된다. `HomeScreen`이 창 원점 `Popup`에 `HomeGuideOverlay`를 띄우고 뒤 계층을 흐린다. 딤 위에는 맨 앞 카드·방 뱃지·캐릭터가 원색으로 다시 그려지고, 안내 문구 두 개가 함께 놓인다.
2. 가이드가 떠 있는 동안 `HomeViewModel`은 `DismissGuide`와 권한 응답을 뺀 모든 의도를 버린다. 볼 카드가 없어도 가이드가 먼저 뜨고, 닫은 뒤 빈 상태가 보인다.
3. 하단 `시작하기`가 `DismissGuide`를 보내면 `isGuideVisible = false`가 되고 `dismissGuide()`가 `home_guide_dismissed`를 저장한다. 이후 진입에서는 뜨지 않는다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:31:14.909Z(`cards` 목록) · 2026-11-22T09:31:18.206Z(`rooms` 목록) · 2026-11-22T09:31:18.705Z(`duplicate` 목록) · 2026-11-22T09:31:26.616Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/rooms/{roomId}/cards` PB_listCards · `GET /api/v1/rooms` RH_listRooms · `POST /api/v1/pins/{pinId}/duplicate` gV_duplicatePin |

계약의 본문은 `contracts/`에 있다. 서버 계약과 홈이 기대는 성질은 [deck-api.md](./contracts/deck-api.md), 모듈 표면·의도·SideEffect·도메인 계약은 [home-ui.md](./contracts/home-ui.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- Q: 현재 코드가 spec과 어긋나는 다섯 곳을 설계에 어떻게 적는가? ① 「홈 방 시트」의 썸네일이 80dp다(spec FR-018은 70dp). ② 정렬이 넘어가면서 첫 방으로 돌아가는 칸을 예고할 때 `곧 {정렬 이름}으로 이동해요!`가 아니라 다음 방 안내가 뜬다(spec FR-015, TS-022a). ③ 칩으로 고른 정렬의 덱이 비어 있으면, 남은 칸이 있어도 그 칩을 둔 채 완료 안내(또는 빈 상태)를 띄운다(spec FR-014·EC-013). ④ 수동으로 고른 방의 세 칸이 모두 소진이면 방이 바뀌어도 방 전환 툴팁을 띄우지 않는다(spec FR-016). ⑤ 가이드를 닫는 것이 우측 상단 닫기가 아니라 하단 `시작하기` 버튼이다(spec US5 3단계). → A: 현재 코드를 설계로 적고, spec과의 어긋남은 구현 결함으로 보고한다. 수정은 이관 뒤 별도 작업으로 한다. (2026-11-22)
