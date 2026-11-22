---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: [SCR-003] 홈 탭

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

**목적**: 스텁 상태인 `:feature:home`을 이 기능이 들어갈 수 있는 모양으로 만든다.

- [x] T001 의존성을 추가한다 — `:core:domain`·`:core:common:ui`·`:core:design-system`·`:core:map`(GeoPoint)·`:core:navigation` `feature/home/build.gradle.kts`
- [x] T002 플레이스홀더 `title: String`을 제거한다. 실제 필드는 T021이 채운다 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeUiState.kt`

---

## 2단계: 기반

**목적**: 다섯 스토리가 함께 쓰는 도메인·데이터 계층과 feature 골격, 그리고 `다른 방 저장`이 쓰는 공용 시트의 승격. 묶음과 작업마다 어느 스토리가 쓰는지 적는다.

### 도메인 모델 ([data-model.md §1](data-model.md))

- [x] T003 [P] `DeckSort` enum을 만든다 — **선언 순서가 곧 우선순위**(`GGUK_PICK`·`LATEST`·`NEAREST`). US1·US3이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/DeckSort.kt`
- [x] T004 [P] `PlaceLabel` enum을 만든다 — 서버 `labelGroup`과 1:1(`WORTH_VISITING`·`MANY_SAVES`·`MANY_COMMENTS`·`MANY_VIEWS`). US2가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceLabel.kt`
- [x] T005 [P] `PlaceCard`·`Registrant`를 만든다 — 저장 경과일 필드를 두지 않는다. US1·US2가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceCard.kt`
- [x] T006 [P] `Deck`·`DeckKey`를 만든다. US1·US3이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/Deck.kt`
- [x] T007 [P] `RoomSummary`를 만든다 — 기존 `Room`을 넓히지 않는 이유는 [data-model.md §1.2](data-model.md). US1·US3·US4가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomSummary.kt`
- [x] T008 [P] `DeckContext`·`NextDeck`을 만든다. US3이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/NextDeck.kt`

### Repository 계약 — US1~US5가 쓴다

- [x] T011 [P] `HomeDeckRepository` 인터페이스를 정의한다 — 시그니처는 [contracts/home-ui.md §4.2](contracts/home-ui.md) 그대로. `getDeck`의 `location: GeoPoint?`를 빠뜨리지 않는다(R-013). US1~US4가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/HomeDeckRepository.kt`
- [x] T012 [P] `HomePreferencesRepository` 인터페이스를 정의한다([contracts/home-ui.md §4.3](contracts/home-ui.md)). US1(시작 방)·US5(가이드 이력)가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/HomePreferencesRepository.kt`

### 데이터 계층 ([contracts/deck-api.md §4](contracts/deck-api.md)) — US1~US5가 쓴다

- [x] T013 [P] `CardResponse`를 만든다 — [contracts/deck-api.md §2.2](contracts/deck-api.md)의 응답 스키마를 그대로 옮긴다 `core/data/src/main/java/team/mino/core/data/network/dto/response/CardResponse.kt`
- [x] T014 `DeckRemoteDataSource` 인터페이스를 정의한다 — `getCards(roomId, sort, lat?, lng?)`. T013에 의존 `core/data/src/main/java/team/mino/core/data/datasource/DeckRemoteDataSource.kt`
- [x] T015 `DeckMockRemoteDataSourceImpl`을 구현한다 — **[contracts/deck-api.md §4](contracts/deck-api.md)의 "반드시 재현해야 하는 경우" 5종을 모두 재현한다.** 빠뜨리면 TS-005·TS-014·TS-017·TS-023·EC-013이 검증되지 않는다. T014에 의존. T070이 지운다 `core/data/src/main/java/team/mino/core/data/datasource/DeckMockRemoteDataSourceImpl.kt`
- [x] T016 [P] `DeckMapper`를 쓴다 — `CardResponse` → `PlaceCard`, `labelGroup` → `PlaceLabel`, `RoomResponse` → `RoomSummary`. T005·T007·T013에 의존 `core/data/src/main/java/team/mino/core/data/repository/mapper/DeckMapper.kt`
- [x] T017 `HomeDeckRepositoryImpl`을 구현한다 — **10장 절단을 다시 하지 않는다**(서버가 잘라 준다). `sort == NEAREST`인데 좌표가 `null`이면 요청하지 않고 빈 덱을 반환한다. T011·T014·T016에 의존 `core/data/src/main/java/team/mino/core/data/repository/HomeDeckRepositoryImpl.kt`
- [x] T018 [P] `HomePreferencesLocalDataSource`와 구현체를 쓴다 — 기존 `DataStoreModule`을 쓴다. 저장 대상은 마지막 방·가이드 이력 **둘뿐** `core/data/src/main/java/team/mino/core/data/datasource/HomePreferencesLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/HomePreferencesLocalDataSourceImpl.kt`
- [x] T019 `HomePreferencesRepositoryImpl`을 구현한다. T012·T018에 의존 `core/data/src/main/java/team/mino/core/data/repository/HomePreferencesRepositoryImpl.kt`
- [x] T020 [P] DataSource·Repository DI 모듈을 쓴다 — mock 바인딩은 **실서버 전환 지점 ②**([contracts/deck-api.md §4](contracts/deck-api.md)). T068이 실구현으로 바꾼다 `core/data/src/main/java/team/mino/core/data/datasource/di/DeckDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/di/HomeRepositoryModule.kt`

### feature 골격 — US1~US5 전부가 쓴다

- [x] T021 `HomeUiState`·`HomeIntent`·`HomeSideEffect`를 정의한다 — 필드·Intent 13종·SideEffect 4종은 [contracts/home-ui.md §2·§3](contracts/home-ui.md), [data-model.md §3](data-model.md)이 소유한다 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeUiState.kt` `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeIntent.kt` `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeSideEffect.kt`
- [x] T022 [P] `HomePhase`·`HomeTooltip`을 만든다(T021과 함께 쓰인다) `feature/home/src/main/java/team/mino/feature/home/main/model/HomePhase.kt` `feature/home/src/main/java/team/mino/feature/home/main/model/HomeTooltip.kt`
- [x] T023 `HomeViewModel` 골격을 만든다 — `MviContainer` 위임, `processIntent` 분기 뼈대만. 각 스토리가 자기 분기를 채운다. T021에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T024 콜백을 `onNavigateToPlaceDetail`·`onNavigateToRoomForm`·`onCreateRoomFromEmpty` 3종으로 교체하고 **스텁이 남긴 `onNavigateToSample`·`onRequestSampleResult`를 제거**한다([contracts/home-ui.md §1](contracts/home-ui.md)). `:feature:main`의 호출부도 함께 고친다 `feature/home/src/main/java/team/mino/feature/home/HomeNavigation.kt` `feature/main/src/main/java/team/mino/feature/main/`
- [x] T025 [P] `RoomColor` → (배경색·캐릭터 에셋) 대응표를 쓴다. 팔레트는 `:core:design-system`이 소유하고 대응만 여기서 한다(R-010). US1·US4가 쓴다 `feature/home/src/main/java/team/mino/feature/home/main/model/RoomColorUiModel.kt`
- [x] T026 [P] 방 캐릭터 이미지 에셋을 추가한다 — 배치 근거는 [`component-asset-placement.md`](../../conventions/component-asset-placement.md). T082가 12종으로 바꾼다 `feature/home/src/main/res/`

### 「방 선택 시트」 승격 — US2가 쓴다

spec FR-005와 R-017에 따라 홈이 사본을 만들지 않고 [SYS-002]가 구현해 둔 것을 승격해 쓴다.

- [x] T084 [P] `RoomPickerSheet`와 하위 컴포넌트(`RoomPickerList`·`RoomPickerHeader`·`RoomPickerActionArea`)를 `:feature:sharereceiver`에서 **승격**한다 — 공개 표면은 [SYS-002] 계약([`room-picker-sheet-ui.md`](../shared-link-receiver/contracts/room-picker-sheet-ui.md))이 소유하므로 **바꾸지 않는다**. 승격 기준은 [`component-asset-placement.md`](../../conventions/component-asset-placement.md) §2.1 `core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/`
- [x] T085 `:feature:sharereceiver`의 참조를 승격된 컴포넌트로 잇는다 — **두 feature를 건드리므로 홈 작업과 분리된 커밋으로 낸다.** 홈을 되돌릴 때 [SYS-002]가 함께 깨지지 않게 하는 것이 분리의 이유다. T084에 의존 `feature/sharereceiver/`

---

## 3단계: US1 - 카드 덱 스와이프 탐색

**목표**: 홈에 들어오면 현재 방의 덱이 보이고, 우측 영역 스와이프로 카드를 넘기고 되돌릴 수 있다.

**독립 검증**: 앱을 새로 설치해 홈에 진입하면 개인방 덱이 뜨고, 우측에서 좌→우로 넘기면 다음 카드가, 우→좌로 되돌리면 이전 카드가 온다. 좌측 드래그는 무반응이다([quickstart.md §4.2~4.4](quickstart.md)). 덱 로드·스와이프·되돌리기는 T027이 독립 검증한다.

- [x] T027 [P] [US1] [until:T032] 덱 로드·스와이프·되돌리기 테스트를 쓰고 실패를 확인한다 — TS-004·TS-005·EC-001·EC-003, `isTransitioning` 중 입력 무시(TS-007) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelDeckTest.kt`
- [x] T028 [P] [US1] 방 뱃지·방 캐릭터·인사 문구(FR-021)의 상단 셸을 쓴다. Figma 노드 2598-95698. T025·T026에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeTopShell.kt`
- [x] T029 [P] [US1] 카드를 쓴다 — 헤더(등록자 아바타 + 라벨 뱃지 + `[...]`)·장소명·주소·대표 이미지 2칸 그리드. **저장 경과일을 표시하지 않는다.** T005에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/PlaceCardItem.kt`
- [x] T030 [US1] 뒤로 겹쳐 보이는 스택과 전환 애니메이션(UX-001)을 쓴다. 제스처는 T031이 얹는다. T029에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/CardDeck.kt`
- [x] T031 [US1] 스와이프 제스처를 구현한다 — **시작점 x좌표가 카드 폭 절반 이상일 때만 소비**한다(FR-003, R-005). 탭과 드래그는 같은 `pointerInput`에서 터치 슬롭으로 가른다(R-006) `feature/home/src/main/java/team/mino/feature/home/main/component/CardDeck.kt`
- [x] T032 [US1] 덱 로드와 `SwipeForward`·`SwipeBackward`·`TransitionSettled` 처리를 구현한다 — **`SwipeForward`는 서버를 부르지 않는다**(FR-023, TS-035). `isTransitioning` 중 스와이프 Intent는 큐에 쌓지 않고 버린다(R-007). T011·T023에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T033 [US1] 시작 방 결정을 구현한다 — `HomePreferencesRepository.getLastRoomId()`가 `null`이면 `type == personal`인 방(FR-022, TS-032·TS-033). 방이 바뀔 때마다 `setLastRoomId`. T012·T019에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T034 [US1] Route와 Screen을 쓴다 — Route는 VM·state·sideEffect 연결과 `CollectDomainError`까지, Screen은 stateless. [`feature-module.md`](../../architecture/feature-module.md) §4를 따른다 `feature/home/src/main/java/team/mino/feature/home/main/screen/HomeScreen.kt` `feature/home/src/main/java/team/mino/feature/home/main/screen/HomeRoute.kt`
- [x] T082 [P] [US1] 방 캐릭터 에셋 **12종**을 추가한다 — T026의 단일 에셋으로는 variant마다 다른 소품 모양이 표현되지 않는다(R-015). Figma `Home_Avatar`(노드 4306:63718)를 `download_assets`로 밀도 3벌 export. variant는 `black`(색 미선택) + 11색이며 **`brown`이 없다**. 절차는 [`figma-design-fidelity.md`](../../conventions/figma-design-fidelity.md) §1.3 `feature/home/src/main/res/drawable-mdpi/` `feature/home/src/main/res/drawable-xhdpi/` `feature/home/src/main/res/drawable-xxhdpi/`
- [x] T083 [US1] `RoomCharacter`가 **방 색을 받아** 에셋을 고르도록 고치고 크기를 **126×172**로 정정한다 — `RoomColor` → 에셋 대응은 `RoomColorUiModel`이 갖는다(R-010·R-015). **`RoomColor.BROWN`은 협의 전까지 `black`으로 떨어뜨린다.** 호출부에서 현재 방의 색을 넘기는 배선까지 포함한다. T082에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeTopShell.kt` `feature/home/src/main/java/team/mino/feature/home/main/model/RoomColorUiModel.kt`

---

## 4단계: US2 - 카드 액션과 장소 상세 진입

**목표**: 카드의 `[...]`로 다른 방에 담고, 카드 본문을 눌러 상세로 간다. **두 「확인 이벤트」가 서로를 건드리지 않고, 홈은 어느 것도 서버로 보내지 않는다**(FR-023).

**독립 검증**: 카드 본문을 탭해 상세를 열고 돌아오면 카드와 잔여 수가 그대로다. 그냥 넘긴 카드는 순위가 그대로다([quickstart.md §4.5](quickstart.md)). `다른 방 저장`은 「방 선택 시트」에서 복수 선택으로 확정된다([quickstart.md §4.7a](quickstart.md)). 두 확인 이벤트의 독립은 T035·T090이 검증한다.

- [x] T035 [P] [US2] [until:T038] 두 확인 이벤트의 독립 테스트를 쓴다 — TS-013(탭은 덱을 안 건드림)·TS-034(**그때 기준** — 탭이 `recordPlaceOpened`를 부름. spec이 「홈은 부르지 않는다」로 뒤집어 T090·T089가 다시 닫는다)·TS-035(넘김은 서버를 안 부름)·EC-017(되돌려도 초기화는 취소 안 됨). **FR-023을 지키는 유일한 그물이다** `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelConfirmationTest.kt`
- [x] T036 [P] [US2] 액션 메뉴를 쓴다 — **`다른 방 저장` 한 항목만**(FR-005). 클릭한 카드 근처에서 열린다(UX-002) `feature/home/src/main/java/team/mino/feature/home/main/component/CardActionMenu.kt`
- [x] T037 [US2] `OpenActionMenu`·`DismissActionMenu`·`SaveToAnotherRoom` 처리를 구현한다 — 메뉴가 열린 채 스와이프하면 메뉴만 닫는다(EC-004·EC-005). T021·T023에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T038 [US2] `OpenPlaceDetail` 처리를 구현한다 — `recordPlaceOpened(pinId)`를 부르고 **결과를 기다리지 않고** `NavigateToPlaceDetail` SideEffect를 던진다(R-012). **덱의 진행 상태를 건드리지 않는다.** T011·T017에 의존. T089가 기록 호출을 걷는다 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T039 [US2] 라벨 뱃지 표시를 연결한다 — 4종 중 1종(FR-008, TS-014). T004·T029에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/PlaceCardItem.kt`
- [x] T040 [US2] `[...]` 버튼의 클릭 영역이 카드 제스처보다 우선하도록 배선한다 — EC-007. T031·T036에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/CardDeck.kt`
- [x] T090 [US2] [until:T089] 확인 이벤트 테스트를 갱신한다 — **홈이 초기화 기록을 중복해서 내보내지 않음**(뒤집힌 TS-034 — 탭이 하는 일은 상세로 보내는 것이 전부다), 복수 선택 저장이 `duplicatePin`에 목록을 그대로 넘김(TS-011a), 이미 저장된 방도 고를 수 있음(TS-011b), 선택이 비면 확정 비활성(EC-018) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelConfirmationTest.kt`
- [x] T086 [US2] `ToggleSaveTargetRoom`·`ConfirmSaveTargets`·`DismissSavePicker` Intent와 상태 `savePicker: SavePickerState?`를 더한다 — 시트가 둘이므로 상태도 둘이다([contracts/home-ui.md §2](contracts/home-ui.md), [data-model.md §3](data-model.md)) `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeIntent.kt` `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeUiState.kt` `feature/home/src/main/java/team/mino/feature/home/main/model/SavePickerState.kt`
- [x] T079 [US2] `HomeDeckRepository`에서 `recordPlaceOpened`·`savePinToRoom`을 **제거**한다 — 둘 다 `PlaceRepository`(`recordAccess`·`duplicatePin`)가 이미 소유한 동작이다(R-019). 함께 `getRoomSummaries` KDoc에 **순회 순서를 이 함수가 확정한다**는 계약을 적는다([contracts/home-ui.md §4.2·§4.2.1](contracts/home-ui.md)). 순회 순서의 구현은 US3의 T080이다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/HomeDeckRepository.kt`
- [x] T087 [US2] `다른 방 저장` 경로를 「방 선택 시트」로 교체한다 — **`pendingSavePinId` 플래그를 제거**하고, 확정 시 `PlaceRepository.duplicatePin(pinId, roomIds)`를 부른다. 선택이 비면 확정을 막는다(EC-018). T079·T084·T086에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T088 [US2] 「방 선택 시트」를 배선한다 — 「홈 방 시트」와 **다른 시트로 함께 존재**한다. 저장이 방 전환으로 뒤바뀌지 않는지가 검증 지점이다(FR-005·FR-017). T084·T086에 의존 `feature/home/src/main/java/team/mino/feature/home/main/screen/HomeScreen.kt`
- [x] T089 [US2] 상세 진입에서 **기록 호출을 걷어낸다** — T038이 부르던 `recordPlaceOpened`를 지우고 상세 이동 SideEffect만 던진다. 「경과일 초기화 확인」은 [SCR-006]이 소유하므로 홈이 같은 기록을 내보내면 카드 한 번 탭에 두 건이 쌓인다(FR-007·FR-023, [contracts/home-ui.md §4.2.1](contracts/home-ui.md)). **홈에 통로 자체를 남기지 않아**(T079) 되살리는 회귀가 컴파일에서 걸린다. 덱을 건드리지 않는 것은 그대로다. T079에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`

---

## 5단계: US3 - 정렬·방 자동 전환과 소진 완료

**목표**: 덱을 소진할 때마다 시스템이 다음에 볼 덱을 스스로 정해 이어 붙이고, 볼 것이 떨어지면 완료를 알린다. 자동 전환은 한 정렬로 모든 방을 훑은 뒤 다음 정렬로 넘어간다(FR-011·FR-012·FR-025). **이 spec의 핵심이다.**

**독립 검증**: 한 덱을 끝까지 넘기면 같은 정렬의 다음 방으로 전환되고, 모든 방을 확인해야 다음 정렬로 넘어가며 칩 표시가 따라 옮겨진다([quickstart.md §4.6](quickstart.md)). 전환 규칙은 JVM 단위 테스트(T075, [quickstart.md §3.1](quickstart.md))가, 화면 상태는 T091이 독립 검증한다.

- [x] T009 [P] [US3] [until:T010] 전환 규칙 테스트를 쓰고 실패를 확인한다 — TS-015·TS-016·TS-017·TS-018·TS-019·TS-021·TS-024·EC-009. T075가 다시 쓴다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveNextDeckUseCaseTest.kt`
- [x] T041 [P] [US3] [until:T051] 화면 상태 쪽 테스트를 쓴다 — 예고 툴팁 덱당 1회(spec §4 가정), 칩 표시와 실제 덱의 일치(UX-004), `가까운순`에 좌표가 없으면 빈 덱 처리(EC-009) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelTransitionTest.kt`
- [x] T010 [US3] 전환 규칙을 구현한다 — 판정 순서는 [contracts/home-ui.md §4.1](contracts/home-ui.md)이 소유한다. 부수효과·I/O 없는 순수 함수. T003·T006·T007·T008에 의존. T076이 규칙을 다시 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveNextDeckUseCase.kt`
- [x] T042 [P] [US3] 정렬 칩을 쓴다 — 3종을 왼쪽부터 `꾹 Pick`·`최신순`·`가까운순` 순으로, 현재 덱의 정렬을 선택 표시(FR-009) `feature/home/src/main/java/team/mino/feature/home/main/component/SortChipRow.kt`
- [x] T043 [P] [US3] 툴팁 2종을 쓴다 — 3초 후 페이드아웃. **조작을 막지 않는다**(UX-003) `feature/home/src/main/java/team/mino/feature/home/main/component/HomeTooltipOverlay.kt`
- [x] T044 [P] [US3] 완료 안내를 쓴다 — 상단은 그대로 두고 카드 자리에만 일러스트와 `꾹 눌러둔 장소를 모두 둘러봤어요`. **CTA 버튼을 두지 않는다**(FR-014). Figma 노드 3388-199413 `feature/home/src/main/java/team/mino/feature/home/main/component/AllExhaustedContent.kt`
- [x] T045 [P] [US3] 빈 상태 안내와 `[공동방 만들기]` CTA를 쓴다(FR-020, EC-011) `feature/home/src/main/java/team/mino/feature/home/main/component/EmptyContent.kt`
- [x] T046 [US3] 소진 감지와 전환 배선을 구현한다 — 잔여 0이면 `ResolveNextDeckUseCase`를 호출하고 결과대로 `SameRoom`·`NextRoom`·`AllExhausted`를 처리한다. **전환 시점마다 다시 판정한다**(FR-011). T010·T032에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T047 [US3] 고른 덱의 후보가 0장으로 판명되면 그 덱도 소진으로 보고 규칙을 다시 적용한다 — EC-013. **빈 덱을 노출하지 않는다.** T046에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T048 [US3] `SelectSort` 처리를 구현한다 — 칩 직접 선택 시 즉시 전환하되, 건너뛴 덱은 다시 온다(FR-010, TS-020·TS-021). T046에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T049 [US3] 방 전환 시 정렬을 `꾹 Pick`으로 초기화하고 방 전환 툴팁을 3초 노출하며(FR-012·FR-016), 되돌리기 이력을 초기화한다(EC-003). T043·T046에 의존. T092가 정렬 초기화를 걷는다 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T050 [US3] 예고 툴팁 판정을 구현한다 — 잔여 2장 이하가 되면 **실제로 다음에 올** 덱·방을 가리킨다. 예고 대상이 없으면 노출하지 않고(TS-023), 덱당 1회만 띄운다. T043·T046에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T051 [US3] `가까운순` 전환 시 위치 권한 흐름을 배선한다 — `RequestLocationPermission` SideEffect를 던지고 `LocationPermissionResult(location)`로 받는다. 거부(`null`)면 좌표 없이 `getDeck`을 불러 빈 덱을 받고 소진으로 흡수한다(EC-009, R-009·R-013). T017·T046에 의존. T093이 정렬 단위로 정정한다 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T074 [P] [US3] `NextRoom`에 `sort`를 더한다 — 자동 전환이 정렬을 유지하므로(FR-012) 「다음 방」과 「그 방의 어느 정렬」이 한 답이다. 종전 `NextRoom(roomId)`는 방이 바뀌면 정렬이 초기화된다는 폐기된 규칙에 기댄 형태였다([data-model.md §1.1](data-model.md)). US4의 T077·T078도 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/NextDeck.kt`
- [x] T075 [US3] [until:T076] 전환 규칙 테스트를 **다시 쓴다** — 격자 순회로 판정이 바뀌었다(R-014). TS-015·TS-016·TS-017·TS-019·TS-019a·TS-021·TS-024·EC-009. 담당 TS 목록은 [quickstart.md §3.1](quickstart.md) 첫 표가 소유한다. **구현 전에 실패를 확인한다.** T074에 의존 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveNextDeckUseCaseTest.kt`
- [x] T081 [P] [US3] [until:T080] 순회 순서 테스트를 쓴다 — 개인방이 먼저 오고 공동방이 생성 오래된 순으로 이어진다(TS-019a). 응답을 뒤섞어 넣어도 같은 순서가 나오는지 본다 `core/data/src/test/java/team/mino/core/data/repository/HomeDeckRepositoryImplTest.kt`
- [x] T091 [US3] [until:T093] 화면 상태 테스트를 갱신한다 — 자동 방 전환이 정렬을 유지(TS-015), 모든 방을 확인해야 정렬이 넘어가고 첫 방부터 다시 훑음(TS-016), 정렬 전환 자체에는 툴팁이 없음(TS-018), 권한 거부가 `가까운순`을 모든 방에 대해 소진 처리(EC-009), 장소 있는 방이 하나뿐일 때(EC-019) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelTransitionTest.kt`
- [x] T076 [US3] 전환 규칙을 **다시 쓴다** — 「아직 소진되지 않은 (정렬, 방) 칸 중 순서상 가장 앞선 것」. 방 순서는 `context.rooms`를 **받은 순서 그대로** 훑고 재배치하지 않는다. 판정은 [contracts/home-ui.md §4.1](contracts/home-ui.md) 「자동 전환」이 소유한다(R-014). T074·T075에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveNextDeckUseCase.kt`
- [x] T080 [US3] `getRoomSummaries`가 **순회 순서를 확정**하게 한다 — 개인방(`type == personal`) 먼저, 그다음 `createdAt` 오래된 순. 응답 순서에 기대지 않는다(FR-012, R-014). 재료가 `GET /api/v1/rooms` 응답에 다 있는 것은 [contracts/deck-api.md §1](contracts/deck-api.md)이 확인했다. T079에 의존 `core/data/src/main/java/team/mino/core/data/repository/HomeDeckRepositoryImpl.kt`
- [x] T092 [US3] 자동 방 전환에서 **정렬 초기화를 걷는다** — `NextRoom(roomId, sort)`가 실어 온 정렬을 그대로 쓴다. 방 전환 툴팁과 되돌리기 이력 초기화는 유지한다(FR-012·FR-016, EC-003). T074·T076에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T093 [US3] 권한 거부 처리를 **정렬 단위로** 정정한다 — 거부 시 `가까운순 × 모든 방`을 소진 집합에 넣고 판정을 다시 부른다. **방마다 다시 묻지 않는다**(EC-009). 좌표 없는 `getDeck`을 방마다 부르던 흐름이 사라진다. T076에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T094 [US3] 예고 툴팁 문구를 **2갈래로** 정정한다 — 같은 정렬의 다음 방이면 그 방을, 정렬이 넘어갈 차례면 `곧 {정렬 이름}으로 이동해요!`. `home_tooltip_next_sort_*` 3종을 이 문구로 바꾼다(FR-015, TS-022·TS-022a). T076에 의존 `feature/home/src/main/res/values/strings.xml`
- [x] T095 [US3] 완료 안내에서 정렬 칩을 **`꾹 Pick` 선택 상태로** 표시한다 — 남은 칸이 없어 도달한 화면이므로 칩이 마지막으로 보던 정렬에 머물지 않는다(FR-014). T092에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T096 [P] [US3] 완료 안내 일러스트를 **209×209**로 재export해 교체한다 — Figma 노드 5073:101117(R-018) `feature/home/src/main/res/drawable-mdpi/home_all_exhausted_illustration.webp` `feature/home/src/main/res/drawable-xhdpi/home_all_exhausted_illustration.webp` `feature/home/src/main/res/drawable-xxhdpi/home_all_exhausted_illustration.webp`
- [ ] T097 [US3] ⚠️ **잠긴 작업** — 완료 안내 문구(`home_all_exhausted_message`)를 `모든 장소를 다 봤어요!`로 교체한다. **spec FR-014와 PRD [SCR-003] Flow E 개정이 머지된 뒤에 착수한다.** 지금 착수하면 구현이 명세를 앞지른다(R-018) `feature/home/src/main/res/values/strings.xml`
- [x] T098 [US3] 방 전환 툴팁의 위치를 **`position = Left`·`align = Center`**로 교체하고 조립부 오프셋을 시안값으로 맞춘다 — 툴팁 본문이 캐릭터 왼쪽에 놓이고 화살표가 오른쪽 변 세로 중앙에서 캐릭터를 가리킨다(R-016, [contracts/home-ui.md §5](contracts/home-ui.md)). **`position`은 화살표가 붙는 변이 아니라 말풍선이 놓이는 방향이다**(`MinoTooltip.kt` KDoc) `feature/home/src/main/java/team/mino/feature/home/main/component/HomeTooltipOverlay.kt`

---

## 6단계: US4 - 방 직접 변경

**목표**: 상단 방 뱃지나 캐릭터를 눌러 다른 방으로 문맥을 옮긴다. 수동 변경만 정렬을 `꾹 Pick`으로 되감고, 탐색 범위를 고른 방으로 한정한다(FR-024).

**독립 검증**: 방 뱃지와 캐릭터 어느 쪽을 눌러도 같은 시트가 열리고, 방 카드를 누르면 즉시 그 방의 `꾹 Pick` 덱으로 바뀐다. 장소 0개인 방을 고르면 그 방을 단 채 완료 안내가 뜬다([quickstart.md §4.7](quickstart.md)). 수동 변경 규칙은 T077이, 시트 동작은 T099가 독립 검증한다.

- [x] T052 [P] [US4] [until:T055] 시트 테스트를 쓴다 — 현재 방 재선택 시 덱을 다시 구성하지 않는다(EC-014) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelRoomSheetTest.kt`
- [x] T077 [P] [US4] [until:T078] 수동 변경 규칙 테스트를 쓰고 실패를 확인한다 — TS-028·TS-028b·TS-028c, EC-020·EC-022, 그리고 **어떤 입력에서도 `NextRoom`을 내지 않는다**(FR-024·SC-008). T074에 의존 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveRoomEntryDeckUseCaseTest.kt`
- [x] T099 [US4] [until:T100] 시트 테스트를 갱신한다 — 수동 변경이 정렬을 `꾹 Pick`으로 되감음(TS-028a), `꾹 Pick`이 소진된 방은 그 방의 남은 덱을 엶(TS-028b), **장소 0개인 방을 고르면 그 방을 단 채 완료 안내**(TS-028c·EC-020), 소진한 방을 다시 골라도 덱이 되살아나지 않음(EC-021) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelRoomSheetTest.kt`
- [x] T053 [P] [US4] 「홈 방 시트」를 쓴다 — **400dp 고정 높이·3열 그리드·70dp 썸네일 + 방 이름**, 첫 칸은 `방 만들기`. **체크박스도 확정 버튼도 없다**(FR-018). Figma 노드 2809-139468. T007·T025에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeRoomSheet.kt`
- [x] T054 [US4] 방 뱃지·캐릭터에 클릭을 붙여 `OpenRoomSheet`를 발행한다(FR-017, TS-025·TS-026). T028에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeTopShell.kt`
- [x] T055 [US4] `SelectRoom`·`DismissRoomSheet` 처리를 구현한다 — 선택이 곧 확정이고, 현재 방을 다시 고르면 시트만 닫는다(EC-014). `방 만들기`는 `NavigateToRoomForm`(EC-015). T049·T053에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T078 [US4] 수동 변경 규칙을 만든다 — 탐색 범위를 `roomId` 하나로 한정한다. 판정은 [contracts/home-ui.md §4.1](contracts/home-ui.md) 「수동 방 변경」이 소유한다. T074·T077에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveRoomEntryDeckUseCase.kt`
- [x] T100 [US4] `selectRoom`이 **`ResolveRoomEntryDeckUseCase`를 쓰도록** 교체한다 — 정렬을 `꾹 Pick`으로 되감고, 그 칸이 소진이면 그 방의 남은 덱 중 최고 순위를 열고, 세 칸 모두 소진이면 **그 방의 뱃지·캐릭터를 단 채** `AllExhausted`로 간다. **`advance()`로 넘기지 않는다** — 그것이 장소 0개인 방을 고르면 다른 방으로 튕기던 원인이다(FR-024·SC-008). T078·T092에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T101 [US4] **장소 0개인 방도 고를 수 있는지** 확인한다 — 체크·비활성으로 막지 않는다(EC-022). 막고 있다면 걷는다. T100에 의존 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeRoomSheet.kt`

---

## 7단계: US5 - 홈 최초 진입 가이드

**목표**: 앱 생애에 한 번, 홈을 처음 연 사용자에게 조작 방법을 알려준다.

**독립 검증**: 새로 설치하고 홈에 진입하면 딤과 안내 문구 2개가 뜬다. 딤 상태에서 아무 조작도 먹지 않고, 닫은 뒤 앱을 껐다 켜도 다시 뜨지 않는다([quickstart.md §4.1](quickstart.md)). 조작 차단과 이력 판정은 T056이 독립 검증한다.

- [x] T056 [P] [US5] [until:T059] 가이드 테스트를 쓴다 — `isGuideVisible` 중 `DismissGuide` 외 Intent를 전부 버린다(TS-030), 닫은 이력이 있으면 노출하지 않는다(TS-031) `feature/home/src/test/java/team/mino/feature/home/main/vm/HomeViewModelGuideTest.kt`
- [x] T057 [P] [US5] 가이드 오버레이를 쓴다 — 화면 전체 딤, 카드 위 손 아이콘 + `좌우로 스와이프하며 카드를 탐색해 보세요.`, 상단을 가리키는 `방 뱃지와 토끼를 클릭하면 방을 변경할 수 있어요`, 우측 상단 닫기. **문구 2개다**(FR-019). Figma 노드 4334-216197 `feature/home/src/main/java/team/mino/feature/home/main/component/HomeGuideOverlay.kt`
- [x] T058 [US5] 가이드 노출 판정과 `DismissGuide` 처리를 구현한다 — `isGuideDismissed()`로 판정하고 닫으면 `dismissGuide()`로 영속 저장한다. T012·T019에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T059 [US5] 가이드 중 조작 차단을 배선한다 — `isGuideVisible == true`면 `DismissGuide`를 뺀 모든 Intent를 버린다(TS-030). T058에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`
- [x] T060 [US5] 볼 카드가 없어도 가이드를 먼저 노출하고, 닫은 뒤 빈 상태를 보여주도록 배선한다 — EC-016. 가이드는 `phase`와 직교한다. T045·T058에 의존 `feature/home/src/main/java/team/mino/feature/home/main/vm/HomeViewModel.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. 실서버 전환은 US1이 만든 카드·화면과 다섯 스토리의 ViewModel 테스트를 함께 고치므로 여기서 닫는다. 이어서 디자인 대조, 에러 경로, quickstart의 기기 확인, 품질 게이트를 둔다.

### 실서버 전환 — `/cards` 배포 후

`GET /api/v1/rooms/{roomId}/cards`가 배포되어 [contracts/deck-api.md §4](contracts/deck-api.md)의 전환 지점 셋을 닫는다. 인터페이스(`DeckRemoteDataSource`)·Mapper·Repository·화면은 바뀌지 않는다.

- [x] T071 [until:T067] 서비스·DataSource 테스트와 픽스처를 쓴다 — **mock이 재현하던 계약 §4의 「반드시 재현해야 하는 경우」를 픽스처로 이관한다.** 실서버는 짧은 덱·0건 정렬·전부 `worthVisiting`을 마음대로 만들어 주지 않으므로, 이관하지 않으면 TS-005·TS-014·TS-017·TS-023·EC-013을 검사할 자리가 사라진다 `core/data/src/test/java/team/mino/core/data/network/DeckApiFixtures.kt` `core/data/src/test/java/team/mino/core/data/network/DeckApiServiceTest.kt` `core/data/src/test/java/team/mino/core/data/datasource/DeckRemoteDataSourceImplTest.kt`
- [x] T066 `DeckApiService`를 만든다 — `GET api/v1/rooms/{roomId}/cards`, `sort`·`lat`·`lng` 질의, `MinoResponse<List<CardResponse>>` 봉투 벗기기(계약 §2.1·2.2) `core/data/src/main/java/team/mino/core/data/network/service/DeckApiService.kt`
- [x] T067 `DeckRemoteDataSourceImpl`을 만든다 — 전환 지점 ①. 도메인 `DeckSort` → 서버 문자열(`ggukPick`·`latest`·`nearby`) 대응을 이 파일이 소유한다. T066에 의존 `core/data/src/main/java/team/mino/core/data/datasource/DeckRemoteDataSourceImpl.kt`
- [x] T068 `@Binds` 인자를 mock → 실구현으로 교체한다 — 전환 지점 ②. T067에 의존 `core/data/src/main/java/team/mino/core/data/datasource/di/DeckDataSourceModule.kt`
- [x] T069 `CardResponse`를 배포 스키마와 대조한다 — 전환 지점 ③. 필드는 일치하나 스키마에 `required`가 없어 **모든 필드에 기본값을 둔다**. 한 필드가 빠졌다고 덱 전체가 직렬화 실패로 떨어지지 않게 하는 방어이며, `DeckMapper`의 「카드 한 장 때문에 덱이 실패하지 않는다」를 응답을 읽는 자리까지 잇는 것이다 `core/data/src/main/java/team/mino/core/data/network/dto/response/CardResponse.kt`
- [x] T070 mock을 제거한다 — mock DataSource·`DeckMockStore`와 그 테스트를 삭제한다. T068에 의존 `core/data/src/main/java/team/mino/core/data/datasource/DeckMockRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/mock/DeckMockStore.kt` `core/data/src/test/java/team/mino/core/data/datasource/DeckMockRemoteDataSourceImplTest.kt`
- [x] T073 등록자 아바타를 실제 서버 표현으로 정정한다 — 실기기에서 덱 조회가 `JsonConvertException: Field 'id' is required ... CardAvatarResponse`로 죽었다. `/cards` 문서만 아바타를 `{ id: integer }`로 적었고 실제 응답에는 그 필드가 없다. `CardAvatarResponse`를 지우고 프로필과 같은 `AvatarResponse`(`{ color }`)를 쓰며, 색→아바타 대응표는 `ProfileMapper`가 계속 단독으로 소유한다(`toProfileAvatarOrNull` 공유). 도메인 `Registrant.avatarId: Int?`를 `avatar: ProfileAvatar?`로 바꾼다. 기본 아바타로 메우지 않고 「고르지 않음」을 그대로 실으며 대체 표시는 feature가 정한다 `core/data/src/main/java/team/mino/core/data/network/dto/response/CardResponse.kt` `core/data/src/main/java/team/mino/core/data/repository/mapper/DeckMapper.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceCard.kt` `feature/home/src/main/java/team/mino/feature/home/main/component/PlaceCardItem.kt`

### 디자인 대조

- [x] T061 [P] Figma 대조 — 상단 셸·카드·정렬 칩·시트·툴팁·가이드의 색·치수·타이포를 원본과 맞춘다. 값이 일치하는 토큰이 있으면 토큰, 없으면 실측값. 절차는 [`figma-design-fidelity.md`](../../conventions/figma-design-fidelity.md) `feature/home/src/main/java/team/mino/feature/home/main/component/`
- [x] T062 [P] 정렬 칩이 Figma 디자인 시스템 컴포넌트로 존재하는지 확인하고, 그렇다면 `:core:design-system`으로 옮긴다 — [`component-asset-placement.md`](../../conventions/component-asset-placement.md) `feature/home/src/main/java/team/mino/feature/home/main/component/SortChipRow.kt`
- [x] T102 [P] 시안 재대조 — [quickstart.md §4.9](quickstart.md)의 4항목. **방 캐릭터 12종**·**툴팁 위치**·**완료 안내 일러스트**는 바뀐 값이고, **「홈 방 시트」 썸네일(노드 4306:63731)은 변경 없음 확인만** 한다. 절차는 [`figma-design-fidelity.md`](../../conventions/figma-design-fidelity.md) §4. T083·T096·T098에 의존 `docs/specs/home-deck-exploration/quickstart.md`

### 에러 경로

- [x] T063 도메인 에러 경로를 확인한다 — `다른 방 저장` 409(중복)를 포함한 실패가 `HomeRoute`의 `CollectDomainError`로 스낵바에 뜨는지. [`error_handling.md`](../../conventions/error_handling.md) §5·§6 `feature/home/src/main/java/team/mino/feature/home/main/screen/HomeRoute.kt`

### 기기 확인

- [x] T065 [quickstart.md §4](quickstart.md)의 수동 시나리오 8절 전부를 실행한다 `docs/specs/home-deck-exploration/quickstart.md`
- [x] T072 실서버로 [quickstart.md §4](quickstart.md)를 다시 수행한다 — 특히 **저장한 장소가 그 방의 덱에 실제로 뜨는지**, 정렬 3종 전환, 위치 권한 거부 시 `가까운순`이 빈 덱→소진으로 흡수되는지(EC-009). T073에 의존 `docs/specs/home-deck-exploration/quickstart.md`
- [x] T103 현행 spec 기준으로 [quickstart.md §4](quickstart.md)를 다시 수행한다 — 특히 **§4.6(축이 뒤집힌 자동 전환)**·**§4.7(수동 변경과 빈 방)**·**§4.7a(`다른 방 저장` 시트 교체)**. T097이 잠긴 동안 §4.9의 3번은 **미검증**으로 남긴다. T092·T100에 의존 `docs/specs/home-deck-exploration/quickstart.md`

### 품질 게이트

- [x] T064 `./gradlew :app:assembleQaDebug` 통과를 확인한다 — 헌법이 정한 빌드 확인의 최소선 `app/`
- [x] T104 `./gradlew :app:assembleQaDebug`와 `:core:domain:test`·`:feature:home:testDebugUnitTest`·`:core:data:test` 통과를 확인한다 — 도메인 계약이 바뀌어 기존 테스트가 함께 깨지는 자리를 여기서 잡는다 `core/domain/` `core/data/` `feature/home/`

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리(US1~US5) → 마무리**의 순서다. 기반은 도메인 모델 → Repository 계약 → 데이터 계층 → feature 골격 → 「방 선택 시트」 승격 순으로 읽는다. 기반이 다 끝나기를 기다리지 않고, 스토리는 자기가 쓰는 기반 산출물만 있으면 시작할 수 있다.
- **US1**은 다른 스토리에 의존하지 않는다. **US2**는 US1의 카드·제스처(T029·T031) 위에 얹히고, 시트 교체(T087·T088)는 기반의 승격(T084)을 전제로 한다. **US3**은 US1의 덱 로드(T032) 위에 얹히고, 순회 순서(T080)는 US2의 T079가 정한 계약을 구현한다. **US4**는 US1의 상단 셸(T028), US3의 방 전환 처리(T049·T092)와 `NextRoom` 형태(T074)를 쓴다. **US5**는 다른 스토리와 직교하며, 딤이 조작을 막는 배선만 US1~US4의 Intent 처리와 닿는다.
- 스토리 안의 작업 가운데 뒤쪽 것은 앞 작업이 세운 규칙을 고친다(US2의 T089가 T038을, US3의 T076이 T010을, T092가 T049를, T093이 T051을). US2의 T079는 `HomeDeckRepository`의 두 함수를 지우므로 T087·T089가 끝날 때까지 `:feature:home`의 컴파일이 서지 않는다.
- `HomeViewModel.kt`는 다섯 스토리가 함께 고치는 유일한 파일이라 그 작업들은 나누지 않고 순차로 처리한다. 같은 테스트 파일을 다시 쓰는 작업(T009·T075, T035·T090, T041·T091, T052·T099)도 순차다.
- T097은 spec FR-014와 PRD [SCR-003] Flow E의 개정이 머지된 뒤에만 착수한다. 마무리의 실서버 전환은 T071 → T066 → T067 → T068 → T070 순이며 T073은 그 뒤다. T102는 T083·T096·T098 이후, T103은 T092·T100 이후다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
