---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 외부 공유 수신 방 선택 바텀시트 (Shared Link Receiver)

## 요약

외부 앱이 OS 공유 시트로 넘긴 텍스트를 받아(FR-001), 그 안의 첫 URL 하나를 저장 대상으로 삼는다(FR-002). 앱 화면으로 전환하지 않고 딤 배경 위에 방 선택 시트만 띄우며(FR-003), 사용자가 방을 복수 선택하고 `[저장하기]`를 누르면 저장 요청을 예약한 뒤 토스트를 보이고 외부 앱으로 물러난다(FR-010·FR-011). 링크 분석·중복 판정·실패 알림은 요청을 받은 서버가 맡는다(FR-014·FR-015·FR-017).

이 화면은 **진입형 feature 모듈 `:feature:sharereceiver`** 이지만 셸·`NavHost`·Launcher를 두지 않는다. 투명 테마의 `ShareReceiverActivity`가 시트 Route를 직접 호스팅하고, `taskAffinity=""`로 앱의 태스크와 분리된다([R-008](./research.md)·[R-023](./research.md)). 시트가 떠 있는 동안 도착한 공유는 `onNewIntent`로 링크만 갈아끼운다([R-024](./research.md)). 세션은 도메인 조회 함수 `AnonymousAuthRepository.currentSession()`으로 로컬에서만 복원하고, 없으면 확보하지 않고 빈 목록으로 수렴한다([R-012](./research.md)·[R-020](./research.md)·[R-006](./research.md)). 저장은 `SharedPlaceRepository.scheduleSave()`가 WorkManager 워커 **하나**를 예약하고, 워커가 `POST /api/v1/rooms/pins`를 방 개수와 무관하게 한 번 부른다([R-004](./research.md)·[R-017](./research.md)·[R-021](./research.md)). 시트의 껍데기·헤더·목록·액션 영역은 홈과 함께 쓰는 `:core:common:ui`의 `roompicker` 컴포넌트이고, 방 카드·체크박스·썸네일 콜라주·스크롤 바는 `:core:design-system` 컴포넌트다([R-010](./research.md)·[R-019](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01, 시트 드래그는 foundation `AnchoredDraggableState`), Hilt 2.59.2, Ktor 3.3.0(kotlinx-serialization 1.9.0), Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, Coil 3.3.0(`:core:design-system`의 썸네일 콜라주), WorkManager 2.11.2(`androidx-work-runtime-ktx`) + `androidx-hilt-work` 1.3.0(`:core:data`). WorkManager는 `MinoApplication`이 `Configuration.Provider`로 `HiltWorkerFactory`를 붙이고 매니페스트에서 기본 `WorkManagerInitializer`를 걷어낸 온디맨드 초기화다([ADR 2026-08-26](../../adr/2026-08-26-workmanager-for-detached-requests.md)). feature 모듈은 `mino.android.feature` 컨벤션 플러그인으로 구성하며 `:core:data`를 의존하지 않는다
- **저장소**: 이 feature는 로컬 영속 데이터를 두지 않는다. 방 목록은 진입할 때마다 조회하고, 공유받은 링크는 Activity 인텐트 extra와 `SavedStateHandle`에만 실린다(FR-013). 저장 예약은 WorkManager가 보관한다
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 ViewModel·UseCase를 검증한다. `:core:data`는 `ktor-client-mock`의 `MockEngine`과 `androidx-work-testing`(`TestListenableWorkerBuilder`)으로 서비스·매퍼·워커 재시도 판정·예약을 검증한다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:sharereceiver`는 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(공유 선택 뒤 1초 안에 조작 가능)은 시트가 세션 확인·방 목록 조회·링크 분석을 기다리지 않고 먼저 뜨는 구조로 만족한다. 로딩 상태를 두지 않으며 아직 목록이 오지 않은 시점은 빈 목록과 같은 화면이다(UX-009·UX-010). SC-002·SC-005는 조작이 방 선택과 `[저장하기]`뿐이고 토스트 뒤 Activity가 스스로 끝나는 흐름으로 만족한다. SC-003·SC-004는 서버가 저장과 알림을 확정하는 범위라 클라이언트 계측을 두지 않는다. SC-006은 목록을 고정 높이 시트 안에서 세로 스크롤하는 것으로 만족한다. `[저장하기]` 이후의 요청은 Activity·프로세스가 끝나도 살아남아야 한다(spec §4 가정)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 시트 단계별 높이는 `RoomPickerSheet` 한 곳의 상수이고 `SheetStep`은 높이를 모른다. 개인방 최상단 정렬은 `GetRoomPickerRoomsUseCase` 하나, 개인방 식별자와 썸네일 URL 판정은 `RoomSummaryMapper` 하나가 갖는다. 시트 헤더·버튼 문구는 `:core:common:ui`의 `room_picker_*` 문자열이 갖고, 방 색 → 팔레트 대응은 feature의 `RoomColor.chip` 하나다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:sharereceiver`는 컨벤션 플러그인이 붙이는 `:core:domain`·`:core:design-system`·`:core:common:*`·`:core:navigation`·`:core:analytics`·`:core:error-handling`만 쓰고 `:core:data`와 다른 feature를 모른다. 세션 확인도 `:core:data`의 `internal` 제공자가 아니라 도메인 계약 `currentSession()`으로 한다([R-020](./research.md)). `:core:design-system`은 도메인을 모르며, 도메인 색이 필요한 썸네일 폴백은 슬롯으로 밀어내 `:core:common:ui`가 그린다([R-019](./research.md)). 워커·DataSource·Repository 구현과 그 바인딩은 `:core:data`의 `di/`에, feature가 쓰는 `Resources` 제공은 feature의 `di/`에 있다([dependency-injection.md](../../conventions/dependency-injection.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-024에 있고, 뒤집힌 결정(R-001·R-014)은 취소선과 `재검토됨`으로 남아 있다. 다른 feature를 구속하는 결정은 ADR이 기록한다. WorkManager 채택([ADR 2026-08-26](../../adr/2026-08-26-workmanager-for-detached-requests.md)), 응답 봉투 해제([ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md))다. 방 목록 DataSource 합병과 시트 컴포넌트의 공용 승격은 그 변경을 낸 feature의 기록이 갖는다([group-room-form research.md](../group-room-form/research.md) R-032, [home-deck-exploration research.md](../home-deck-exploration/research.md) R-017). 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고 spec에 없는 요구사항을 만들지 않았다. 조회 실패는 새 상태를 만들지 않고 FR-013의 빈 목록으로 수렴한다([R-006](./research.md)). 링크 분석 규칙, 알림함 화면, [SYS-003] 공유 시트, 세션 최초 확보처럼 spec이 다른 문서에 넘긴 범위는 끌어오지 않았다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 방 목록 조회 실패는 `MinoDomainException`으로 올라오고 ViewModel이 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비해 빈 목록으로 바꾼다. 신원 증명 없는 요청이 `MinoIdentityProofPlugin`의 `checkNotNull`에 닿지 않도록 세션 확인을 조회보다 앞에 둔다([R-012](./research.md)). 워커는 `MinoDomainException.Network`·`Http`만 재시도 판정에 쓰고 그 밖의 예외는 전파한다([R-016](./research.md)). 셸이 없어 `CollectUncaughtError`는 Activity가 직접 둔다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
feature/sharereceiver/
├── build.gradle.kts                          # mino.android.feature
└── src/
    ├── main/
    │   ├── AndroidManifest.xml               # ShareReceiverActivity: ACTION_SEND text/plain, exported,
    │   │                                     # singleTask, taskAffinity="", excludeFromRecents, 투명 테마
    │   ├── java/team/mino/feature/sharereceiver/
    │   │   ├── ShareReceiverActivity.kt      # + UncaughtErrorHost · SavedToast (private)
    │   │   ├── di/ShareReceiverResourcesModule.kt
    │   │   └── picker/
    │   │       ├── component/RoomPickerEmpty.kt
    │   │       ├── model/RoomColorUiModel.kt # RoomColor.chip
    │   │       ├── model/RoomPickerItem.kt   # RoomSummary.toRoomPickerItem(resources)
    │   │       ├── screen/ShareReceiverRoute.kt
    │   │       ├── screen/ShareReceiverScreen.kt
    │   │       └── vm/
    │   │           ├── ShareReceiverIntent.kt
    │   │           ├── ShareReceiverSideEffect.kt
    │   │           ├── ShareReceiverUiState.kt
    │   │           └── ShareReceiverViewModel.kt
    │   └── res/values/
    │       ├── strings.xml
    │       └── themes.xml                    # Theme.Mino.Transparent
    └── test/java/team/mino/feature/sharereceiver/
        ├── fake/                             # FakeAnonymousAuthRepository · FakeRoomRepository ·
        │                                     # FakeSharedPlaceRepository · FakeResources
        └── picker/vm/ShareReceiverViewModelTest.kt

core/common/ui/src/main/
├── java/team/mino/core/common/ui/component/
│   ├── roompicker/
│   │   ├── RoomPickerSheet.kt                # 딤 + AnchoredDraggable 2단 시트
│   │   ├── RoomPickerHeader.kt
│   │   ├── RoomPickerList.kt
│   │   ├── RoomPickerActionArea.kt
│   │   └── model/RoomPickerItem.kt · model/SheetStep.kt
│   ├── RoomThumbnailFallback.kt
│   └── RoomThumbnailFallbackPreview.kt
└── res/
    ├── values/strings.xml                    # room_picker_*
    └── drawable-{m,x,xx}hdpi/room_thumbnail_*.webp   # 13색

core/design-system/src/main/java/team/mino/core/designsystem/component/
├── roomcard/                                 # MinoRoomCheckBoxCard · RoomCardContent · MinoRoomCardDefaults · token/
├── checkbox/                                 # MinoCheckbox · MinoCheckboxDefaults · token/
├── roomthumbnail/                            # MinoRoomThumbnail(imageUrls, fallback 슬롯) · Defaults · token/
├── scrollbar/                                # MinoScrollBar · MinoScrollBarDefaults · token/
└── snackbar/                                 # MinoSnackbar (기존, 소비만)

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/RoomSummary.kt · model/RoomType.kt · model/SharedPlaceSaveRequest.kt
│   ├── repository/RoomRepository.kt         # getRooms(placeId)
│   ├── repository/SharedPlaceRepository.kt   # scheduleSave(request)
│   ├── repository/AnonymousAuthRepository.kt # currentSession()
│   ├── usecase/ExtractSharedUrlUseCase.kt
│   └── usecase/GetRoomPickerRoomsUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/
    ├── ExtractSharedUrlUseCaseTest.kt
    └── GetRoomPickerRoomsUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── network/dto/request/PinCreateRequest.kt
│   ├── network/dto/response/RoomSummaryResponse.kt · MinoResponse.kt
│   ├── network/service/RoomApiService.kt     # listRooms(showHasPlaceId)
│   ├── network/service/PinApiService.kt      # createPin(request)
│   ├── datasource/RoomRemoteDataSource.kt(+Impl) · di/RoomDataSourceModule.kt
│   ├── datasource/PinRemoteDataSource.kt(+Impl) · di/PinDataSourceModule.kt
│   ├── repository/RoomRepositoryImpl.kt
│   ├── repository/SharedPlaceRepositoryImpl.kt · di/SharedPlaceRepositoryModule.kt
│   ├── repository/AnonymousAuthRepositoryImpl.kt
│   ├── repository/mapper/RoomSummaryMapper.kt
│   ├── work/SharedPlaceSaveWorker.kt
│   └── work/di/WorkManagerModule.kt
└── test/java/team/mino/core/data/
    ├── network/RoomApiServiceTest.kt · network/PinApiServiceTest.kt
    ├── datasource/FakeRoomRemoteDataSource.kt
    ├── repository/RoomRepositoryImplTest.kt · repository/SharedPlaceRepositoryImplTest.kt
    ├── repository/AnonymousAuthRepositoryImplTest.kt
    ├── repository/mapper/RoomSummaryMapperTest.kt
    └── work/SharedPlaceSaveWorkerRetryTest.kt

app/src/main/AndroidManifest.xml · app/.../MinoApplication.kt   # WorkManager 온디맨드 초기화
settings.gradle.kts · app/build.gradle.kts                       # :feature:sharereceiver 등록
```

**구조 결정**: 이 화면은 OS 공유 인텐트로만 열리고 탭 셸에 들어가지 않으므로 **진입형 feature**다. 다만 [feature-module.md](../../architecture/feature-module.md)의 진입형 골격 중 `Shell`·`NavHost`·`Destinations`와 `:core:navigation`의 Launcher를 두지 않는다. 내부 전환 대상이 없고(UX-008), `MinoScaffold`의 불투명 배경이 딤 위 시트(FR-003·UX-001)를 가리며, 앱 안에서 이 화면을 여는 호출자가 없기 때문이다([R-008](./research.md)). 그래서 셸이 맡던 미처리 예외 수집은 Activity가, 화면 조회 로깅은 Route가 `AnalyticsTracker`를 직접 불러 대신한다. 화면 디렉터리는 화면 하나의 이름을 따 `picker/`다. 시트 4종과 `RoomPickerItem`·`SheetStep`은 홈 `다른 방 저장`과 함께 쓰는 공용 컴포넌트라 `:core:common:ui`에 있고, 이 feature에는 도메인 모델을 그 형태로 옮기는 변환과 빈 목록 안내만 남는다([home-deck-exploration research.md](../home-deck-exploration/research.md) R-017, [component-asset-placement.md](../../conventions/component-asset-placement.md)). Figma 디자인 시스템 인스턴스인 방 카드·체크박스·썸네일·스크롤 바는 `:core:design-system`이 갖는다([R-010](./research.md)). 워커는 `PinRemoteDataSource`를 부르는 데이터 계층 인프라라 `:core:data/work/`에 두고, feature는 도메인 예약 함수 하나만 부른다([R-017](./research.md), [core/data/README.md](../../../core/data/README.md)). 방 목록은 `room` 리소스의 단일 출처 `RoomRemoteDataSource.listRooms()`로 받는다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| 매니페스트 선언 · `Theme.Mino.Transparent` | `feature/sharereceiver/src/main/AndroidManifest.xml` · `res/values/themes.xml` | `ACTION_SEND` + `text/plain` 인텐트 필터로 OS 공유 대상에 꾹을 노출한다. `exported=true`·`launchMode=singleTask`·`taskAffinity=""`·`excludeFromRecents=true`로 앱 태스크와 섞이지 않는 자기 태스크에서 뜬다. 테마는 `windowIsTranslucent`·투명 배경·`windowAnimationStyle=@null`이라 뒤의 외부 앱이 계속 그려진다([share-intent 계약](./contracts/share-intent.md) §1, [R-023](./research.md)) | FR-001, FR-003, FR-011, UX-001, UX-010 |
| `ShareReceiverActivity` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/ShareReceiverActivity.kt` | `onCreate`에서 `ExtractSharedUrlUseCase`로 `EXTRA_TEXT`의 URL을 뽑아 `KEY_SHARED_URL` extra로 다시 싣고 Route를 호스팅한다. URL이 없으면 시트를 띄우지 않고 아무 요청도 보내지 않은 채 `finish()`한다. 이 경로는 알림함에 오류 알림을 남기지 못하므로 spec EC-002(FR-014)와 어긋나며 구현 결함으로 남긴다(아래 미정 항목). `onNewIntent`는 URL이 있을 때만 `setIntent`와 `sharedUrlReplacement` 상태로 링크를 넘기고, 없으면 무시한다([R-024](./research.md)). 저장 신호를 받으면 `saved`(`rememberSaveable`)로 시트를 걷고 `SavedToast`를 3초 보인 뒤 `finish()`한다. 토스트 중 새 링크가 오면 시트를 되살린다. 시스템 뒤로가기는 기본 동작으로 `finish()`된다 | FR-002, FR-003, FR-010, FR-011, FR-012, UX-006, UX-010 |
| `UncaughtErrorHost` · `SavedToast` | `ShareReceiverActivity.kt` (private) | `UncaughtErrorHost`는 셸 대신 `CollectUncaughtError` + `SnackbarHost`를 화면 분기 바깥에 한 번 둔다. `SavedToast`는 딤 위 화면 하단 40dp에 체크 아이콘이 달린 `MinoSnackbar`(`저장이 완료됐습니다.`)를 띄우고 3초 뒤 종료 콜백을 부른다 | FR-010, FR-011, UX-006 |
| `ShareReceiverRoute` · `ShareReceiverAnalyticsEntryPoint` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/screen/ShareReceiverRoute.kt` | 상태를 구독하고 인텐트를 넘긴다. Hilt `EntryPoint`로 꺼낸 `AnalyticsTracker`로 화면 조회를 `ShareReceiver`로 남긴다. 호스트가 내려준 교체 링크를 `SharedUrlReplaced`로 올린 뒤 소비를 알린다. `SavedAndFinish`·`Finish` 사이드 이펙트를 호스트 콜백으로 잇는다 | FR-010, FR-012, FR-013 |
| `ShareReceiverScreen` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/screen/ShareReceiverScreen.kt` | `RoomPickerSheet` 안에 위에서 아래로 헤더, 목록 자리, 액션 영역을 놓는다. 목록 자리만 `weight(1f)`를 받아 `isEmpty`면 `RoomPickerEmpty`, 아니면 `RoomPickerList`를 그린다. 헤더와 액션 영역은 자기 높이를 지켜 스크롤에서 빠진다. 액션 영역에만 `navigationBarsPadding`을 얹는다. 로딩 표현은 없다 | FR-004, FR-008, FR-009, FR-013, UX-004, UX-008, UX-009, UX-011 |
| `RoomPickerEmpty` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerEmpty.kt` | 방이 없을 때 목록 자리 가운데에 `저장할 방이 없어 지금은 저장할 수 없어요.` 한 줄만 둔다. 온보딩 이동·다시 불러오기 같은 조작을 두지 않는다. 세션 없음·조회 실패도 이 화면이다 | FR-013, UX-008, UX-011 |
| `ShareReceiverUiState` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverUiState.kt` | 필드는 `rooms: ImmutableList<RoomPickerItem>`·`selectedRoomIds: ImmutableSet<String>`·`sheetStep: SheetStep`(기본 `PEEK`)이다. `isSaveEnabled = selectedRoomIds.isNotEmpty()`, `isEmpty = rooms.isEmpty()`는 파생 값이다. 선택은 이 집합 한 곳에만 있다([data-model.md](./data-model.md) §5) | FR-007, FR-008, FR-009, FR-013 |
| `ShareReceiverIntent` · `ShareReceiverSideEffect` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/` | 인텐트는 `ToggleRoom(roomId)`·`ChangeStep(step)`·`Save`·`Dismiss`·`SharedUrlReplaced(url)` 다섯이다. 뒤로가기 외의 닫기 경로(딤 탭·아래 드래그)는 `Dismiss` 하나로 받는다. 사이드 이펙트는 `SavedAndFinish`·`Finish` 둘이다 | FR-007, FR-010, FR-012, UX-003 |
| `ShareReceiverViewModel` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModel.kt` | ① init에서 `currentSession()`이 `null`이면 조회 없이 빈 목록으로 둔다. 있으면 `GetRoomPickerRoomsUseCase()`를 부르고, 실패하면 빈 목록으로 수렴한다([R-006](./research.md)·[R-020](./research.md)). ② `ToggleRoom`은 선택 집합에서 넣고 빼며, `ChangeStep`은 단계만 바꿔 선택을 건드리지 않는다. ③ `SharedUrlReplaced`는 `savedStateHandle[KEY_SHARED_URL]`을 덮고 선택을 비우며 목록을 다시 조회하지 않는다. ④ `Save`는 `SharedPlaceSaveRequest(url, selectedRoomIds)`로 `scheduleSave`를 부르고 기다리지 않고 `SavedAndFinish`를 보낸다. ⑤ `Dismiss`는 아무것도 저장하지 않고 `Finish`를 보낸다. URL이 `SavedStateHandle`에 없으면 배선 버그로 `checkNotNull`이 던진다 | FR-005, FR-007, FR-010, FR-012, FR-013, FR-016, FR-017, FR-019, UX-007, UX-009, UX-010 |
| `RoomSummary.toRoomPickerItem` · `RoomColor.chip` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/model/RoomPickerItem.kt` · `RoomColorUiModel.kt` | 도메인 방을 카드 형태로 옮긴다. 빈 설명은 `null`로 접고, 장소 수는 `장소 %1$d개`로 포맷하며, 썸네일 URL은 그대로 넘긴다. `RoomColor` 13색을 `MinoRoomColor`로 대응시키고 `GRAY`는 `null`이다([ADR 2026-08-14](../../adr/2026-08-14-room-color-palette-in-design-system.md)) | FR-006 |
| `ShareReceiverResourcesModule` | `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/di/ShareReceiverResourcesModule.kt` | 위 변환이 쓰는 `Resources`를 `ViewModelComponent`에 제공한다 | FR-006 |
| 문자열 리소스 | `feature/sharereceiver/src/main/res/values/strings.xml` | 장소 수 포맷, 빈 목록 안내, 저장 완료 토스트 문구를 갖는다. 헤더·버튼 문구는 `:core:common:ui`의 `room_picker_*`가 그리며, 이 파일에 남은 `sharereceiver_header_*`·`sharereceiver_action_save`는 어느 코드도 읽지 않는다 | FR-006, FR-010, FR-013 |
| `RoomPickerSheet` · `SheetStep` | `core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/RoomPickerSheet.kt` · `model/SheetStep.kt` | 딤 배경 위 하단 정렬 시트의 껍데기다. `AnchoredDraggableState`로 `EXPANDED`·`PEEK`·`GONE` 세 앵커를 두고 높이는 콘텐츠와 무관한 고정값이다. `Peek` 436dp, 넓힌 단계는 방 4개 이하면 612dp, 5개 이상이면 644dp다. 딤 탭과 `GONE`까지 끌기는 `onDismissRequest`, 멈춘 단계는 `onStepChange`로 올리고 단계는 `step`으로 받는다([R-007](./research.md), [시트 UI 계약](./contracts/room-picker-sheet-ui.md) §3.1) | FR-003, FR-008, FR-012, UX-001, UX-005 |
| `RoomPickerHeader` · `RoomPickerActionArea` | `core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/` | 헤더는 `게시물 저장`과 `장소를 저장할 방을 선택해주세요.` 두 줄을 고정으로 그린다. 액션 영역은 `저장하기` 버튼 하나이고 `enabled`가 거짓이면 클릭을 받지 않는다 | FR-004, FR-009, FR-010, UX-002, UX-004 |
| `RoomPickerList` · `RoomPickerItem` | `core/common/ui/src/main/java/team/mino/core/common/ui/component/roompicker/RoomPickerList.kt` · `model/RoomPickerItem.kt` | `LazyColumn`에 `MinoRoomCheckBoxCard`를 늘어놓는다. 카드 본문 탭과 체크박스 탭이 모두 `onRoomToggle`로 모이고, 선택 여부는 `selectedRoomIds`에서만 읽는다. 썸네일은 `MinoRoomThumbnail` + `RoomThumbnailFallback` 슬롯이고, 오른쪽 끝에 `MinoScrollBar`를 겹친다. 중복 여부는 표시하지 않는다. `RoomPickerItem`은 `id`·`name`·`description?`·`placeCountLabel`·`thumbnailImageUrls`·`color: MinoRoomColor?`다 | FR-006, FR-007, FR-008, FR-016, UX-003, UX-005 |
| `RoomThumbnailFallback` · 캐릭터 에셋 | `core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt` · `core/common/ui/src/main/res/drawable-{m,x,xx}hdpi/room_thumbnail_*.webp` | 썸네일 이미지가 없는 방을 색별 캐릭터 이미지 한 장으로 그린다. `color == null`이면 회색이다([R-019](./research.md)) | FR-006 |
| `MinoRoomCheckBoxCard` · `MinoCheckbox` · `MinoRoomThumbnail` · `MinoScrollBar` | `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/` · `checkbox/` · `roomthumbnail/` · `scrollbar/` | 카드(`title`·`placeCountLabel`·`checked`·`onClick`·`thumbnail` 슬롯·`memo`), 체크박스, 최대 4장 콜라주와 `fallback` 슬롯, `LazyListState`를 따라가는 스크롤 표시다. 멤버 아바타는 넣지 않는다([시트 UI 계약](./contracts/room-picker-sheet-ui.md) §2) | FR-006, FR-007, UX-003, UX-005 |
| `ExtractSharedUrlUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ExtractSharedUrlUseCase.kt` | `invoke(sharedText): String?`. `https?://\S+`의 첫 매치 하나를 돌려주고 없으면 `null`이다. 도메인은 검사하지 않는다([R-002](./research.md)·[R-011](./research.md)) | FR-002 |
| `GetRoomPickerRoomsUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/GetRoomPickerRoomsUseCase.kt` | `invoke(placeId: String? = null)`. `getRooms(placeId)` 결과를 `RoomType.PERSONAL`이 앞에 오도록 안정 정렬하고 공동방은 서버 순서를 지킨다. 이 feature는 `placeId` 없이 부른다. 실패는 잡지 않는다 | FR-005 |
| `RoomSummary` · `RoomType` · `SharedPlaceSaveRequest` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `RoomSummary(id, name, description, type, color, placeCount, thumbnailImageUrls, hasPlace?, matchedPinId?)`이며 이 feature는 앞의 일곱만 쓴다([R-009](./research.md)). `RoomType`은 `PERSONAL`/`GROUP`이다. `SharedPlaceSaveRequest(url, roomIds)` 하나가 요청 하나다([R-021](./research.md)) | FR-005, FR-006, FR-010 |
| `RoomRepository.getRooms` · `AnonymousAuthRepository.currentSession` · `SharedPlaceRepository.scheduleSave` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/` | `suspend getRooms(placeId): List<RoomSummary>`는 실패를 `MinoDomainException`으로 전파한다. `suspend currentSession(): AnonymousSession?`은 네트워크 없이 로컬 세션을 돌려주고 던지지 않는다. `scheduleSave(request)`는 `suspend`가 아니며 반환값도 예외도 없다([R-017](./research.md)·[R-020](./research.md), [data-model.md](./data-model.md) §2) | FR-005, FR-010, FR-011, FR-019 |
| `RoomApiService.listRooms` · `RoomRemoteDataSource` · `RoomRepositoryImpl.getRooms` | `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt` · `datasource/RoomRemoteDataSource.kt` · `repository/RoomRepositoryImpl.kt` | `GET /api/v1/rooms`를 부르고 `MinoResponse<List<RoomSummaryResponse>>` 봉투를 서비스에서 벗긴다([R-018](./research.md)). `showHasPlaceId`가 `null`이면 쿼리를 붙이지 않고, `showUsers`는 쓰지 않는다. DataSource는 위임만 하고 RepositoryImpl은 매퍼를 적용한다 | FR-005, FR-006 |
| `RoomSummaryResponse` · `RoomSummaryMapper` | `core/data/src/main/java/team/mino/core/data/network/dto/response/RoomSummaryResponse.kt` · `repository/mapper/RoomSummaryMapper.kt` | `type == "personal"`만 `PERSONAL`이고 나머지는 `GROUP`이다. `description` `null`은 빈 문자열이다. `pinCount`는 `placeCount`가 되고, `thumbnailList`에서 `http(s)://`로 시작하지 않는 색상 키를 버린 뒤 앞 4장만 남긴다([R-022](./research.md)). 어긋난 값은 던지지 않고 흡수한다 | FR-005, FR-006 |
| `AnonymousAuthRepositoryImpl.currentSession` | `core/data/src/main/java/team/mino/core/data/repository/AnonymousAuthRepositoryImpl.kt` | `AnonymousAuthProvider.currentUserId()`로 SDK가 메모리에 복원한 uid를 읽어 `AnonymousSession`으로 감싼다. 발급으로 넘어가지 않는다 | FR-019, UX-010 |
| `SharedPlaceRepositoryImpl` · `SharedPlaceRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/SharedPlaceRepositoryImpl.kt` · `repository/di/SharedPlaceRepositoryModule.kt` | `OneTimeWorkRequest<SharedPlaceSaveWorker>` 하나를 `url`·`roomIds` 입력, `NetworkType.CONNECTED` 제약, 지수 백오프(초기 지연 `MIN_BACKOFF_MILLIS`)로 `enqueue`하고 기다리지 않는다. 고유 작업 이름을 쓰지 않는다. `@Singleton`으로 바인딩한다 | FR-010, FR-011, FR-014 |
| `SharedPlaceSaveWorker` · `WorkManagerModule` | `core/data/src/main/java/team/mino/core/data/work/` | `@HiltWorker` `CoroutineWorker`다. 입력이 없거나 `roomIds`가 비면 `require`로 던진다. `PinRemoteDataSource.createPin`을 한 번 부르고 성공이면 `success`, `Network`·5xx `Http`면 `retry`, 그 밖의 `Http`면 `failure`다. 다른 예외는 잡지 않는다([R-005](./research.md)·[R-016](./research.md)). `WorkManagerModule`은 `WorkManager.getInstance`를 `@Singleton`으로 제공한다 | FR-010, FR-014, FR-015, FR-017 |
| `PinApiService.createPin` · `PinRemoteDataSource.createPin` · `PinCreateRequest` | `core/data/src/main/java/team/mino/core/data/network/service/PinApiService.kt` · `datasource/PinRemoteDataSource.kt` · `network/dto/request/PinCreateRequest.kt` | `POST /api/v1/rooms/pins`에 `{ url, roomIds }`를 싣는다. `202` 본문은 읽지 않고 실패는 HTTP 상태 코드로만 갈린다. 신원 증명은 `MinoIdentityProofPlugin`이 싣는다. 링크 분석, 방마다의 저장·중복 판정, 실패·중복 알림은 이 요청을 받은 서버가 한다([저장 API 계약](./contracts/shared-place-save-api.md) §2·§3) | FR-010, FR-014, FR-015, FR-016, FR-017 |

### 주요 흐름

**US1. 외부 앱에서 공유한 게시물을 방에 저장한다**

1. 외부 앱에서 공유를 눌러 꾹을 고르면 OS가 `ACTION_SEND`(`text/plain`)를 `ShareReceiverActivity`로 보낸다. `taskAffinity=""`라 앱이 실행 중이어도 꾹의 태스크가 전면으로 나오지 않고, 투명 창 뒤에 외부 앱이 그대로 그려진다. 스플래시를 거치지 않는다.
2. `ShareReceiverActivity.onCreate`가 `ExtractSharedUrlUseCase`로 `EXTRA_TEXT`의 첫 URL을 뽑는다. 없으면 그대로 `finish()`한다. 있으면 `KEY_SHARED_URL` extra로 실어 `ShareReceiverRoute`를 띄운다. `ShareReceiverViewModel`은 그 값을 `SavedStateHandle`로 받는다.
3. `RoomPickerSheet`가 딤 위에 `Peek` 436dp로 곧바로 서고, `RoomPickerHeader`가 두 줄 문구를 보인다. 목록이 아직 비어 있어 그 자리는 `RoomPickerEmpty`이며, 로딩 표현은 없다.
4. ViewModel init이 `AnonymousAuthRepository.currentSession()`을 확인한다. 세션이 있으면 `GetRoomPickerRoomsUseCase`가 `RoomRepositoryImpl.getRooms()` → `RoomRemoteDataSource.listRooms()` → `RoomApiService`(`GET /api/v1/rooms`) 결과를 `RoomSummaryMapper`로 읽고 개인방을 맨 위로 정렬한다. 각 방은 `toRoomPickerItem`으로 카드 형태가 되어 `RoomPickerList`에 `MinoRoomCheckBoxCard`로 그려진다. 썸네일 URL이 없는 방은 `RoomThumbnailFallback`이 그린다.
5. 카드나 체크박스를 누르면 `ToggleRoom`이 선택 집합을 바꾸고, 하나 이상 골라지면 `isSaveEnabled`가 참이 되어 `[저장하기]`가 활성이 된다.
6. `[저장하기]`를 누르면 `Save`가 `SharedPlaceRepository.scheduleSave(SharedPlaceSaveRequest(url, roomIds))`를 부르고, `SharedPlaceRepositoryImpl`이 워커 하나를 예약한 즉시 돌아온다. ViewModel이 `SavedAndFinish`를 보내면 Activity가 시트를 걷고 `SavedToast`를 3초 보인 뒤 `finish()`한다. 사용자는 공유를 시작한 외부 앱으로 돌아간다.
7. 연결이 있으면 `SharedPlaceSaveWorker`가 `PinApiService.createPin`(`POST /api/v1/rooms/pins`)을 한 번 부른다. 서버는 `202`로 접수하고, 링크 분석과 방마다의 저장을 그 뒤에 수행한다. Activity와 프로세스가 끝나도 예약은 남는다.
8. 시트가 떠 있는 동안 또 공유가 오면 `singleTask`라 `onNewIntent`로 온다. URL이 있으면 `setIntent` 뒤 `sharedUrlReplacement`로 넘기고, Route가 `SharedUrlReplaced`를 올려 ViewModel이 링크를 덮고 선택을 비운다. 목록은 다시 조회하지 않는다. 토스트 중이었다면 시트가 되살아난다. URL이 없으면 무시하고 떠 있는 시트를 유지한다.
9. 뒤로가기·딤 탭·아래로 끝까지 끌기는 저장 없이 끝난다. 딤 탭과 끌기는 `Dismiss` → `Finish` → `finish()`로, 시스템 뒤로가기는 Activity의 기본 동작으로 닫힌다. 토스트는 없다.
10. 세션이 없거나 조회가 실패하거나 방이 0개면 카드 자리에 `RoomPickerEmpty`가 남고 `[저장하기]`는 비활성이다. 사용자는 시트를 닫고 외부 앱으로 돌아가며, 공유받은 링크는 어디에도 남지 않는다.

**US2. 시트를 끌어올려 방을 훑고 고른다**

1. 핸들이나 시트 영역을 위로 끌면 `RoomPickerSheet`의 `AnchoredDraggableState`가 `EXPANDED` 앵커에 멈춘다. 높이는 방이 4개 이하면 612dp, 5개 이상이면 644dp다. 멈춘 단계는 `onStepChange` → `ChangeStep`으로 `sheetStep`에 기록된다.
2. 목록 자리만 `weight(1f)`로 늘어나고 헤더와 `RoomPickerActionArea`는 그대로 고정된다. `RoomPickerList`의 `LazyColumn`만 스크롤하며, 담기지 않은 마지막 카드는 잘린 채 보이고 `MinoScrollBar`가 스크롤 위치를 보인다.
3. 아래쪽 방을 체크하고 해제하는 것은 US1의 5단계와 같다. 선택은 `selectedRoomIds`에만 있어 단계를 바꾸거나 스크롤해도 유지되고, 0개가 되면 `[저장하기]`가 다시 비활성이 된다.
4. 방이 1~2개여도 단계 구성과 높이는 같고, 카드 아래 남는 공간은 빈다.

**US3. 저장에 실패한 사실을 알림함에서 확인한다**

1. 토스트 뒤 사용자는 이미 외부 앱에 있다. `SharedPlaceSaveWorker`는 오프라인이면 `NetworkType.CONNECTED` 제약 때문에 실행되지 않고 기다리며, 연결이 돌아오면 요청을 보낸다.
2. 응답이 네트워크 오류나 5xx면 지수 백오프로 다시 보내고, 4xx면 그 실행을 실패로 확정한다. 도메인 예외가 아닌 예외는 전파되어 WorkManager가 그 실행을 `FAILED`로 둔다.
3. `202`로 접수된 뒤의 링크 분석 실패와 방마다의 중복은 서버가 판정해 알림함에 `장소를 저장하지 못했어요.`·`이미 저장해둔 곳이에요` 알림을 남긴다. 클라이언트는 그 결과를 관측하지 않으며, 알림함 화면은 이 feature의 범위 밖이다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:31:44.780Z(목록) · 2026-11-22T09:31:49.534Z, 2026-11-22T09:31:49.986Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/rooms` RH_listRooms · `POST /api/v1/rooms/pins` dM_create |

계약의 본문은 `contracts/`에 있다. 방 목록은 [room-list-api.md](./contracts/room-list-api.md), 저장은 [shared-place-save-api.md](./contracts/shared-place-save-api.md), OS 공유 인텐트는 [share-intent.md](./contracts/share-intent.md), 시트 UI 배치와 높이는 [room-picker-sheet-ui.md](./contracts/room-picker-sheet-ui.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- Q: 공유 텍스트에 URL이 없을 때 현재 코드는 아무 요청도 보내지 않고 `finish()`해, 알림함에 `장소를 저장하지 못했어요.` 알림이 남지 않는다(spec EC-002·FR-014). 이 어긋남을 설계에 어떻게 적는가? → A: 현재 코드를 설계로 적고, spec과의 어긋남은 구현 결함으로 보고한다. 수정은 이관 뒤 별도 작업으로 한다. (2026-11-22)
