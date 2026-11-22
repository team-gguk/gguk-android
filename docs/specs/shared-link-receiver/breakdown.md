---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 외부 공유 수신 방 선택 바텀시트 (Shared Link Receiver)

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

**목적**: 신규 feature 모듈 `:feature:sharereceiver`를 세우고, WorkManager를 프로젝트에 처음 들인다.

- [x] T001 `:feature:sharereceiver` 모듈을 만든다 — `alias(libs.plugins.mino.android.feature)` · `namespace = "team.mino.feature.sharereceiver"` · `testImplementation(libs.kotlinx.coroutines.test)`, 그리고 `include(":feature:sharereceiver")` `feature/sharereceiver/build.gradle.kts` `settings.gradle.kts`
- [x] T002 [P] WorkManager 의존성을 버전 카탈로그에 등록한다 — `androidx.work:work-runtime-ktx` · `androidx.hilt:hilt-work` · `androidx.hilt:hilt-compiler`(ksp) · `androidx.work:work-testing`. 신규 라이브러리 채택 근거는 [ADR 2026-08-26](../../adr/2026-08-26-workmanager-for-detached-requests.md) `gradle/libs.versions.toml`
- [x] T003 `:core:data`에 work-runtime-ktx·hilt-work(ksp `androidx-hilt-compiler`)와 `testImplementation(libs.androidx.work.testing)`을 더한다. T002에 의존 `core/data/build.gradle.kts`
- [x] T004 앱에 `implementation(project(":feature:sharereceiver"))`와 work-runtime-ktx·hilt-work를 더한다. T001·T002에 의존 `app/build.gradle.kts`
- [x] T005 WorkManager를 온디맨드로 초기화한다 — `MinoApplication`이 `Configuration.Provider`를 구현해 `HiltWorkerFactory`를 넘기고, 매니페스트에서 `androidx.startup.InitializationProvider`의 `WorkManagerInitializer`를 제거한다. T004에 의존 `app/src/main/java/team/mino/MinoApplication.kt` `app/src/main/AndroidManifest.xml`
- [x] T006 [P] 투명 테마 `Theme.Mino.Transparent`(투명 배경 · 창 전환 애니메이션 없음)를 정의한다. 속성 요구는 [contracts/share-intent.md §1](contracts/share-intent.md) `feature/sharereceiver/src/main/res/values/themes.xml`

---

## 2단계: 기반

**목적**: 여러 스토리가 함께 쓰는 도메인 타입·응답 봉투·세션 조회·디자인 시스템 컴포넌트를 놓는다. 작업마다 어느 스토리의 어느 작업이 쓰는지 적었다.

- [x] T007 [P] 응답 봉투 DTO `MinoResponse<T>`를 만든다. `internal`이며 `ApiService` 밖으로 나가지 않는다([ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)). US1의 T020이 쓴다 `core/data/src/main/java/team/mino/core/data/network/dto/response/MinoResponse.kt`
- [x] T008 [P] 도메인 모델 `RoomType`·`RoomSummary`를 만든다. 필드와 검증 규칙은 [data-model.md §1.1~1.2](data-model.md). US1의 T022~T024, US2의 T043이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomType.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomSummary.kt`
- [x] T009 [P] 도메인 모델 `SharedPlaceSaveRequest`를 만든다([data-model.md §1.3](data-model.md)). US1의 T025·T029가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/SharedPlaceSaveRequest.kt`
- [x] T010 [P] `WorkManager` 인스턴스를 제공하는 `WorkManagerModule`을 만든다. US1의 T029가 쓴다. T003·T005에 의존 `core/data/src/main/java/team/mino/core/data/work/di/WorkManagerModule.kt`
- [x] T059 [P] `AnonymousAuthRepository`에 `suspend fun currentSession(): AnonymousSession?`을 더한다. 기존 `ensureSession()`은 손대지 않는다([data-model.md §2.3](data-model.md), [R-020](research.md#r-020-로컬-세션-조회를-도메인-계약으로-노출한다)). US1의 T032가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/AnonymousAuthRepository.kt`
- [x] T060 `AnonymousAuthRepositoryImpl`에 `currentSession()`을 구현한다. `ensureSession()`의 잠금 밖 빠른 경로와 같은 `AnonymousAuthProvider.currentUserId()` 호출을 쓰되 **발급(`signInAnonymously()`)으로 넘어가지 않는다**. US1의 T032가 쓴다. T059에 의존 `core/data/src/main/java/team/mino/core/data/repository/AnonymousAuthRepositoryImpl.kt`
- [x] T011 [P] `MinoCheckbox`를 신설한다 — `MinoCheckbox.kt`·`MinoCheckboxDefaults.kt`·`token/CheckboxTokens.kt`·`CheckboxPreview.kt`. 구현은 `MinoRoomCheckBoxCard`의 `private fun RoomCheckBox`를 그대로 옮기고 `role = Role.Checkbox`를 유지한다([contracts/room-picker-sheet-ui.md §2.3](contracts/room-picker-sheet-ui.md)). US1의 T038이 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/checkbox/`
- [x] T012 [P] `MinoRoomThumbnail`을 신설한다 — `MinoRoomThumbnail.kt`·`MinoRoomThumbnailDefaults.kt`·`token/RoomThumbnailTokens.kt`·`RoomThumbnailPreview.kt`. **콜라주 배치(1·2·3·4장)만 소유하고 색·캐릭터를 알지 않는다** — 빈 목록이면 `fallback: @Composable () -> Unit` 슬롯을 그린다([contracts/room-picker-sheet-ui.md §2.2](contracts/room-picker-sheet-ui.md)). US1의 T038이 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/roomthumbnail/`
- [x] T013 방 카드 일가(`MinoRoomCard.kt`·`MinoRoomCheckBoxCard.kt`·`RoomCardContent.kt`·`MinoRoomCardDefaults.kt`·`RoomCardPreview.kt`·`token/RoomCardTokens.kt`)를 `:feature:sample`에서 `:core:design-system`으로 옮기고 **원본을 삭제**한다. 옮기면서 `coverImageUrl: String?`을 `thumbnail: @Composable () -> Unit` 슬롯으로 바꾸고 `private fun RoomCheckBox`·`RoomCardCover`를 제거해 T011·T012로 대체한다([R-010](research.md#r-010-featuresample의-방-카드-일가를-coredesign-system으로-이관한다), [contracts/room-picker-sheet-ui.md §2.1](contracts/room-picker-sheet-ui.md)). US1의 T038이 쓴다. T011·T012에 의존 `feature/sample/src/main/java/team/mino/feature/sample/main/component/` `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/`
- [x] T014 [P] `MinoScrollBar`를 신설한다 — `MinoScrollBar.kt`·`MinoScrollBarDefaults.kt`·`token/ScrollBarTokens.kt`·`ScrollBarPreview.kt`([contracts/room-picker-sheet-ui.md §2.4](contracts/room-picker-sheet-ui.md)). US2의 T045가 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/scrollbar/`
- [x] T058 [P] 썸네일 폴백을 `:core:common:ui`로 승격한다. 한 번에 닫아야 빌드가 깨지지 않는 리팩터다([component-asset-placement.md §2.2·§2.3](../../conventions/component-asset-placement.md)) — ① `room_thumbnail_*.webp` 13종을 밀도 3벌 **모두** 옮긴다 ② `color: MinoRoomColor?`를 받아 대응 이미지 한 장을 그리는 `RoomThumbnailFallback`을 신설한다. `null`은 회색 방이다([contracts/room-picker-sheet-ui.md §2.2.1](contracts/room-picker-sheet-ui.md)) ③ `RoomPreviewCard`를 새 컴포넌트 호출로 바꾸고 `RoomColorUiModel`의 `thumbnailRes`를 삭제한다. 도메인 → 팔레트 매핑은 같은 파일의 기존 `RoomColor.chip`을 그대로 쓴다. US1의 T038이 쓴다 `feature/roomform/src/main/res/` `core/common/ui/src/main/res/` `core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomPreviewCard.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomColorUiModel.kt`

---

## 3단계: US1 - 외부 앱에서 공유한 게시물을 방에 저장한다

**목표**: OS 공유 시트에서 꾹을 고르면 앱의 화면을 전면으로 끌어올리지 않고 딤 배경 위에 방 선택 시트가 곧바로 뜨고, 방을 골라 `[저장하기]`를 누르면 선택한 방 전체에 대한 저장 요청 **한 건**이 접수된 뒤 토스트를 남기고 외부 앱으로 물러난다. 저장할 방이 없으면 같은 시트에 안내를 노출한다.

**독립 검증**: [quickstart.md §3](quickstart.md)의 adb `ACTION_SEND` 주입으로 시트를 띄우고 §4.1·§4.2·§4.4·§4.5(TS-001~TS-009, TS-022~TS-028, EC-013)를 통과시킨다. 앱을 띄워둔 채로도 한 번 밟는다 — `force-stop` 전제만 밟으면 TS-027·TS-028이 검증되지 않는다. 시트는 `Peek` 한 단계만 있어도 이 스토리가 성립한다.

### 테스트

- [x] T015 [P] [US1] [until:T018] `ExtractSharedUrlUseCaseTest`를 쓴다 — 문구+URL 1개(TS-007) · URL 여러 개면 첫 번째(EC-003) · URL 없음이면 `null`(EC-002) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ExtractSharedUrlUseCaseTest.kt`
- [x] T016 [P] [US1] [until:T024] `GetRoomPickerRoomsUseCaseTest`를 쓴다 — `PERSONAL`이 최상단으로 오고 나머지는 서버 순서를 유지한다(FR-005) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/GetRoomPickerRoomsUseCaseTest.kt`
- [x] T017 [P] [US1] [until:T032] `ShareReceiverViewModelTest`를 `RoomRepository`·`SharedPlaceRepository`·`AnonymousAuthRepository` Fake로 세운다. 토글로 `selectedRoomIds`가 갱신되고(FR-007), 선택 0개면 저장이 비활성이며(FR-009), 조회 실패·세션 없음이 모두 빈 목록으로 수렴하고([R-006](research.md#r-006-방-목록-조회-실패는-fr-013의-방-0개-경로로-수렴시킨다)), `Save`가 `scheduleSave()`를 **한 번** 부른 뒤 `SavedAndFinish`를 낸다 `feature/sharereceiver/src/test/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModelTest.kt` `feature/sharereceiver/src/test/java/team/mino/feature/sharereceiver/fake/`
- [x] T070 [US1] [until:T068] 같은 `ShareReceiverViewModelTest`에 `SharedUrlReplaced` 케이스를 더한다 — 링크가 새 URL로 갈리고 `selectedRoomIds`가 비워지되 `rooms`는 그대로 유지된다(EC-013, [R-024](research.md#r-024-시트가-떠-있는-동안-도착한-공유는-onnewintent로-갈아끼운다)). T017과 같은 파일이다 `feature/sharereceiver/src/test/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModelTest.kt`
- [x] T048 [P] [US1] [until:T029] `SharedPlaceRepositoryImplTest`를 쓴다 — `roomIds` N개가 워커 N건으로 예약되고 각 `inputData`의 `roomId`가 서로 다름을 검증한다([R-014](research.md#r-014-저장-요청은-방마다-워커-하나다-재검토됨2026-08-28)). 이 기대는 [R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다)이 뒤집었고 T071이 고친다 `core/data/src/test/java/team/mino/core/data/repository/SharedPlaceRepositoryImplTest.kt`
- [x] T071 [US1] [until:T064] `SharedPlaceRepositoryImplTest`를 갱신한다 — `roomIds` N개가 워커 **1건**으로 예약되고 그 `inputData`에 `roomIds`가 모두 실림을 검증한다([R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다), [quickstart.md §5.4](quickstart.md)). T048과 같은 파일이다 `core/data/src/test/java/team/mino/core/data/repository/SharedPlaceRepositoryImplTest.kt`

### 도메인·데이터

- [x] T018 [US1] `ExtractSharedUrlUseCase`를 구현한다([data-model.md §3](data-model.md), [R-011](research.md#r-011-공유-텍스트의-url-추출은-도메인-usecase가-소유한다)) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ExtractSharedUrlUseCase.kt`
- [x] T019 [P] [US1] `RoomSummaryResponse` DTO를 만든다. 필드 대응은 [contracts/room-list-api.md §1.1](contracts/room-list-api.md). 썸네일 필드명은 T065가 고친다 `core/data/src/main/java/team/mino/core/data/network/dto/response/RoomSummaryResponse.kt`
- [x] T020 [US1] `RoomApiService`를 신설한다 — `suspend fun listRooms(): List<RoomSummaryResponse>`. `MinoResponse<List<RoomSummaryResponse>>.data`로 봉투를 벗긴다. T007·T019에 의존 `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt`
- [x] T021 [US1] `RoomListRemoteDataSource`(+`Impl`)와 그 DI 모듈을 만든다. 기존 `RoomRemoteDataSource`·`RoomDataSourceModule`은 건드리지 않는다([R-015](research.md#r-015-이-feature가-쓰는-두-엔드포인트만-실서버로-붙이고-전용-datasource를-신설한다)). T020에 의존 `core/data/src/main/java/team/mino/core/data/datasource/RoomListRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/RoomListRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/RoomListDataSourceModule.kt`
- [x] T022 [US1] `RoomSummaryMapper`를 만든다 — `description` null → `""`, `type` 미상 → `GROUP`, 썸네일 5장 이상이면 앞 4장([data-model.md §1.2](data-model.md)). 색상 키 필터는 T066이 더한다. T008·T019에 의존 `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomSummaryMapper.kt`
- [x] T023 [US1] `RoomRepository`에 `suspend fun getRooms(): List<RoomSummary>`를 더하고, `RoomRepositoryImpl`이 두 DataSource를 함께 주입받게 한다(목록만 실서버, 나머지 셋은 mock 유지). T021·T022에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`
- [x] T024 [US1] `GetRoomPickerRoomsUseCase`를 구현한다(T016을 통과시킨다). 개인방 최상단 고정만 하고 그 밖의 정렬을 하지 않는다. T023에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/GetRoomPickerRoomsUseCase.kt`
- [x] T025 [US1] `SharedPlaceRepository` 인터페이스를 신설한다 — `fun scheduleSave(request: SharedPlaceSaveRequest)`. `suspend`가 아니며 전송용 함수를 두지 않는다([data-model.md §2.2](data-model.md), [R-017](research.md#r-017-화면은-예약만-알고-전송은-coredata-안에서-끝난다-경계는-유효--방-단위-분해-문장은-r-021에서-바뀜)). T009에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/SharedPlaceRepository.kt`
- [x] T026 [P] [US1] `PinCreateRequest` DTO와 `PinApiService`(`suspend fun createPin(roomId: String, request: PinCreateRequest)`)를 신설한다. `202` 본문을 읽지 않는다([contracts/shared-place-save-api.md §1·§4](contracts/shared-place-save-api.md)). 엔드포인트와 시그니처는 T061·T062가 고친다 `core/data/src/main/java/team/mino/core/data/network/dto/request/PinCreateRequest.kt` `core/data/src/main/java/team/mino/core/data/network/service/PinApiService.kt`
- [x] T027 [US1] `PinRemoteDataSource`(+`Impl`)와 `PinDataSourceModule`을 만든다. mock 구현을 두지 않는다([R-013](research.md#r-013-저장-계약이-확정됐다--post-apiv1roomsroomidpins-mock을-만들지-않는다-엔드포인트는-재검토됨2026-08-28--새-결정은-r-021--mock을-두지-않는다는-결정은-유효)). T026에 의존 `core/data/src/main/java/team/mino/core/data/datasource/PinRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PinRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/PinDataSourceModule.kt`
- [x] T028 [US1] `SharedPlaceSaveWorker`를 신설한다 — `@HiltWorker` + `@AssistedInject`로 `PinRemoteDataSource`를 받고, `inputData`의 `url`·`roomId`로 요청 한 건을 보낸 뒤 성공을 확정한다. 입력 키는 [data-model.md §4.1](data-model.md). 재시도·실패 판정은 US3의 T049가 더하고, 입력의 배열화는 T063이 고친다. T027에 의존 `core/data/src/main/java/team/mino/core/data/work/SharedPlaceSaveWorker.kt`
- [x] T029 [US1] `SharedPlaceRepositoryImpl`과 그 DI 모듈을 만든다 — `roomIds`를 방 단위로 쪼개 `SharedPlaceSaveWorker`를 **N개** 예약한다(T048을 통과시킨다, [R-014](research.md#r-014-저장-요청은-방마다-워커-하나다-재검토됨2026-08-28)). [R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다)이 이 설계를 뒤집었고 T064가 워커 하나로 고친다. T010·T025·T028에 의존 `core/data/src/main/java/team/mino/core/data/repository/SharedPlaceRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/SharedPlaceRepositoryModule.kt`
- [x] T061 [US1] `PinCreateRequest`에 `roomIds`를 더한다. 저장 대상 방이 경로에서 본문으로 옮겨간다([contracts/shared-place-save-api.md §1.1](contracts/shared-place-save-api.md), [R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다)) `core/data/src/main/java/team/mino/core/data/network/dto/request/PinCreateRequest.kt`
- [x] T062 [US1] `PinApiService`의 엔드포인트·시그니처를 바꾼다 — `roomId` 파라미터를 지우고 `client.post("api/v1/rooms/pins")`로 부른다. 종전 `api/v1/rooms/{roomId}/pins`는 서버에서 삭제됐다([blueprint.md §인터페이스 계약](blueprint.md)). T061에 의존 `core/data/src/main/java/team/mino/core/data/network/service/PinApiService.kt`
- [x] T063 [US1] `SharedPlaceSaveWorker`의 입력을 배열로 바꾼다 — `inputData`의 `roomId` 한 건을 `roomIds` 배열로 바꾸고 요청 한 건을 보낸다. 입력 키는 [data-model.md §4.1](data-model.md). T062에 의존 `core/data/src/main/java/team/mino/core/data/work/SharedPlaceSaveWorker.kt`
- [x] T064 [US1] `SharedPlaceRepositoryImpl`이 워커를 **하나만** 예약하도록 고친다(T071을 통과시킨다) — `roomIds.map { }` 분해를 걷어내고 방 전체를 한 `inputData`에 싣는다. 방 단위 분해는 이제 서버가 한다([R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다)). T063에 의존 `core/data/src/main/java/team/mino/core/data/repository/SharedPlaceRepositoryImpl.kt`
- [x] T065 [P] [US1] `RoomSummaryResponse`의 썸네일 필드명을 `thumbnailList`로 바꾼다. 요청했던 `thumbnailImageUrls`가 아니라 이 이름으로 배포됐다([R-022](research.md#r-022-서버-썸네일-필드는-thumbnaillist이고-색상-키가-섞여-온다), [contracts/room-list-api.md §1.1](contracts/room-list-api.md)) `core/data/src/main/java/team/mino/core/data/network/dto/response/RoomSummaryResponse.kt`
- [x] T066 [US1] `RoomSummaryMapper`가 색상 키를 버리게 한다 — `thumbnailList`는 이미지 URL 목록이거나 색상 키 하나다. `http://`·`https://`로 시작하지 않는 원소를 걸러낸 뒤 앞 4장을 취하고, 걸러져 빈 배열이 되면 기존 폴백 경로로 수렴한다([R-022](research.md#r-022-서버-썸네일-필드는-thumbnaillist이고-색상-키가-섞여-온다)). T065에 의존 `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomSummaryMapper.kt`

### UI

- [x] T030 [P] [US1] MVI 슬롯 `ShareReceiverUiState`·`ShareReceiverIntent`·`ShareReceiverSideEffect`를 만든다. 슬롯 정의는 [data-model.md §5.1·§5.4·§5.5](data-model.md). `sheetStep`과 `ChangeStep`은 US2의 T042가 더한다 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverUiState.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverIntent.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverSideEffect.kt`
- [x] T031 [US1] `RoomPickerItem` UiModel과 `RoomSummary` → `RoomPickerItem` 변환을 만든다. 빈 `description`은 `null`로 접고, `placeCountLabel` 포맷을 UI가 정하며, 도메인 `RoomColor`를 `MinoRoomColor?`로 옮긴다(`GRAY` → `null`). 이 매핑을 feature가 소유하는 근거는 [방 색상 팔레트 ADR](../../adr/2026-08-14-room-color-palette-in-design-system.md)([data-model.md §5.2](data-model.md)). T008에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/model/RoomPickerItem.kt`
- [x] T032 [US1] `ShareReceiverViewModel`을 구현한다(T017을 통과시킨다) — `AnonymousAuthRepository.currentSession()`으로 세션을 확인한 **뒤에** 방 목록을 조회하고(`ensureSession()`을 부르지 않는다 — [R-012](research.md#r-012-세션은-currentuserid로만-복원하고-ensuresession을-호출하지-않는다-ensuresession을-부르지-않는다는-결정은-유효--호출-경로는-r-020에서-바뀜)·[R-020](research.md#r-020-로컬-세션-조회를-도메인-계약으로-노출한다)), 실패·세션 없음은 빈 목록으로 수렴시키며, `Save`에서 `SharedPlaceRepository.scheduleSave()`를 호출한다. T024·T025·T030·T031·T059·T060에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModel.kt`
- [x] T033 [US1] `ShareReceiverActivity`와 매니페스트를 작성한다 — `ACTION_SEND`/`text/plain` intent-filter, `exported=true`, `Theme.Mino.Transparent`, `excludeFromRecents`, `launchMode=singleTask`. `EXTRA_TEXT`에서 URL을 뽑아 없으면 아무 요청도 보내지 않고 즉시 `finish()`한다([contracts/share-intent.md](contracts/share-intent.md)). `taskAffinity`는 T067이 더한다. T006·T018에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/ShareReceiverActivity.kt` `feature/sharereceiver/src/main/AndroidManifest.xml`
- [x] T034 [US1] `ShareReceiverRoute`를 작성한다. 상태 수집·SideEffect 소비를 맡고, `Shell`을 두지 않으므로 화면 조회 로깅은 `AnalyticsTracker`를 직접 호출한다([R-008](research.md#r-008-진입형-feature이나-shellnavhostlauncher를-두지-않는다)). T032에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/screen/ShareReceiverRoute.kt`
- [x] T036 [US1] `RoomPickerSheet`를 작성한다 — 딤 배경 `Box`(탭하면 닫힘 — EC-001) 위에 `Peek` 436dp 고정 높이 컨테이너와 핸들을 그린다. 2단 드래그는 US2의 T043이 더한다([contracts/room-picker-sheet-ui.md §3.1](contracts/room-picker-sheet-ui.md)) `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerSheet.kt`
- [x] T037 [P] [US1] `RoomPickerHeader`를 작성하고 문구 `게시물 저장`·`장소를 저장할 방을 선택해주세요.`(FR-004)를 리소스로 둔다 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerHeader.kt` `feature/sharereceiver/src/main/res/values/strings.xml`
- [x] T038 [US1] `RoomPickerList`를 작성한다 — `LazyColumn` + `MinoRoomCheckBoxCard`이며 `onClick`·`onCheckedChange` 모두 같은 `ToggleRoom`을 올린다(UX-003). 카드의 `thumbnail` 슬롯에 `MinoRoomThumbnail`을, 그 `fallback` 슬롯에 `RoomThumbnailFallback(item.color)`를 넘겨 두 모듈로 갈린 썸네일을 여기서 잇는다. T011·T012·T013·T031·T058에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerList.kt`
- [x] T039 [US1] `RoomPickerEmpty`와 안내 문구 리소스를 작성한다(FR-013, UX-011). T037과 같은 문자열 리소스 파일을 고친다 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerEmpty.kt` `feature/sharereceiver/src/main/res/values/strings.xml`
- [x] T035 [US1] `ShareReceiverScreen`을 작성한다. 시트·헤더·목록·빈 목록·액션 영역을 조립하는 상태 없는 Composable이다. T036~T039에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/screen/ShareReceiverScreen.kt`
- [x] T040 [US1] 하단 액션 영역을 배선한다 — `MinoActionArea`로 `저장하기` 버튼을 놓고 `selectedRoomIds`가 비면 비활성으로 둔다(FR-009, FR-010, UX-002). T030·T035에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/screen/ShareReceiverScreen.kt`
- [x] T041 [US1] 저장 완료 피드백과 종료를 배선한다 — `SavedAndFinish`를 받아 시트를 걷고 `MinoSnackbar`(체크 아이콘, 화면 하단 40dp)를 **3초** 띄운 뒤 `finish()`한다. `MinoSnackbar`가 지속 시간을 갖지 않으므로 Activity가 3초를 센다. `Finish`는 토스트 없이 즉시 종료한다([contracts/room-picker-sheet-ui.md §4](contracts/room-picker-sheet-ui.md)). T033·T034에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/ShareReceiverActivity.kt`
- [x] T067 [US1] 매니페스트에 `android:taskAffinity=""`를 더한다. 이 한 줄이 없으면 기본 affinity가 `applicationId`라 앱이 실행 중일 때 꾹의 태스크가 통째로 전면으로 올라온다(FR-003, TS-027, TS-028 — [contracts/share-intent.md §1](contracts/share-intent.md), [R-023](research.md#r-023-공유-수신-activity는-앱-태스크에서-분리한다--taskaffinity)) `feature/sharereceiver/src/main/AndroidManifest.xml`
- [x] T068 [US1] `SharedUrlReplaced` 슬롯과 ViewModel 처리를 더한다(T070을 통과시킨다) — `ShareReceiverIntent`에 `SharedUrlReplaced(url)`를 더하고, ViewModel이 `savedStateHandle[KEY_SHARED_URL]`을 덮고 `selectedRoomIds`를 비운다. `rooms`는 다시 조회하지 않는다 — 다시 조회하면 두 번째 공유에서만 SC-001·UX-009가 깨진다([data-model.md §5.4·§6](data-model.md)). T030·T032에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverIntent.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModel.kt`
- [x] T069 [US1] `ShareReceiverActivity.onNewIntent`를 배선한다 — 새 인텐트에서 URL을 뽑아 `setIntent()`로 태스크 레코드를 갈아끼운 뒤 시트에 넘기고, URL이 없으면 무시해 떠 있는 시트를 유지하며, 저장 완료 토스트 단계였다면 되돌린다. `recreate()`를 쓰지 않는 이유는 [R-024](research.md#r-024-시트가-떠-있는-동안-도착한-공유는-onnewintent로-갈아끼운다)([contracts/share-intent.md §2.3](contracts/share-intent.md)). T067·T068에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/ShareReceiverActivity.kt`

---

## 4단계: US2 - 시트를 끌어올려 방을 훑고 고른다

**목표**: 방이 많은 사용자가 시트를 `Full`로 끌어올려 목록 전체를 훑고, 스크롤한 뒤에도 헤더와 `[저장하기]`에 바로 닿으며, 단계를 오가도 선택이 유지된다.

**독립 검증**: [quickstart.md §4.3](quickstart.md)의 TS-011~TS-014·TS-020·TS-021과 §4.2의 TS-015·TS-016. 높이는 Layout Inspector로 실측한다.

- [x] T042 [US2] `SheetStep` enum을 만들고 `ShareReceiverUiState`에 `sheetStep`, `ShareReceiverIntent`에 `ChangeStep(step)`을 더해 ViewModel이 갱신하게 한다. 이 타입은 dp를 알지 않는다([data-model.md §5.3](data-model.md)) `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/model/SheetStep.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverUiState.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverIntent.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModel.kt`
- [x] T043 [US2] `RoomPickerSheet`에 `AnchoredDraggable` 2단 앵커를 적용한다 — `Peek` 436dp / `Full` 612dp(방 4개 이하) / `Full` 644dp(방 5개 이상). 방 개수와 무관하게 단계 구성은 같다(EC-005, TS-020). 근거는 [R-007](research.md#r-007-2단-고정-높이-시트는-anchoreddraggable로-직접-구현한다)·[contracts/room-picker-sheet-ui.md §3.1](contracts/room-picker-sheet-ui.md). T036·T042에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerSheet.kt`
- [x] T044 [US2] 헤더·액션 영역을 고정하고 목록 스크롤을 분리한다 — `RoomPickerList`의 `LazyColumn`이 시트 높이에서 헤더 94dp와 액션 영역 102dp를 뺀 공간만 차지하게 한다(UX-004, [contracts/room-picker-sheet-ui.md §3.2](contracts/room-picker-sheet-ui.md)). T038·T043에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerList.kt`
- [x] T045 [US2] `MinoScrollBar`를 `RoomPickerList` 오른쪽 끝에 결합한다 — Figma `013-1-2` 기준 `x=366`·`width=9`(UX-005). T014·T044에 의존 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/component/RoomPickerList.kt`

---

## 5단계: US3 - 저장에 실패한 사실을 알림함에서 확인한다

**목표**: 저장 요청이 Activity·프로세스 종료와 오프라인을 넘어 살아남고, 재시도할 값어치가 있는 실패만 재시도된다. 방 단위로 갈라 처리하는 주체는 서버다([R-021](research.md#r-021-저장은-요청-하나로-여러-방에-보내고-워커도-하나다)) — 클라이언트가 지키는 것은 요청 한 건의 재시도 판정이다. `장소를 저장하지 못했어요.`·`이미 저장해둔 곳이에요` 알림 자체는 `202` 이후 서버가 만들고(FR-014·FR-015), 알림함 화면은 이 feature의 범위 밖이다([contracts/shared-place-save-api.md §3](contracts/shared-place-save-api.md)).

**독립 검증**: [quickstart.md §5](quickstart.md) — §5.1~§5.3(Activity·프로세스 종료 후 생존), §5.4(방을 여러 개 골라도 요청 1건에 `roomIds`가 모두 실린다, TS-019), §5.5(4xx 무재시도 단위 테스트).

- [x] T046 [P] [US3] [until:T049] `SharedPlaceSaveWorkerRetryTest`를 쓴다 — `TestListenableWorkerBuilder` + `ktor-client-mock`으로 4xx는 `Result.failure()`, 5xx·네트워크 오류는 `Result.retry()`임을 검증한다([quickstart.md §5.5](quickstart.md)) `core/data/src/test/java/team/mino/core/data/work/SharedPlaceSaveWorkerRetryTest.kt`
- [x] T047 [US3] [until:T049] 같은 테스트 파일에 도메인 예외가 아닌 예외의 전파 검증을 더한다 — 워커가 삼키지 않고 던진다([R-016](research.md#r-016-워커는-minodomainexception만-재시도-판정에-쓰고-그-밖의-예외는-전파한다)). T046과 같은 파일이다 `core/data/src/test/java/team/mino/core/data/work/SharedPlaceSaveWorkerRetryTest.kt`
- [x] T049 [US3] `SharedPlaceSaveWorker`에 재시도 판정을 더한다(T046·T047을 통과시킨다) — `MinoDomainException.Network`와 5xx `Http`는 `Result.retry()`, 4xx `Http`는 `Result.failure()`, 그 밖의 예외는 잡지 않고 전파한다([R-005](research.md#r-005-워커는-네트워크-제약--지수-백오프로-재시도하고-4xx는-즉시-실패로-확정한다-재시도-정책은-유효--실행-단위는-r-014를-거쳐-r-021에서-다시-바뀜)·[R-016](research.md#r-016-워커는-minodomainexception만-재시도-판정에-쓰고-그-밖의-예외는-전파한다), [contracts/shared-place-save-api.md §1.2](contracts/shared-place-save-api.md)). T028에 의존 `core/data/src/main/java/team/mino/core/data/work/SharedPlaceSaveWorker.kt`
- [x] T050 [US3] `SharedPlaceRepositoryImpl`의 `OneTimeWorkRequest`에 `NetworkType.CONNECTED` 제약과 지수 백오프를 지정한다 — 오프라인에서는 실행되지 않고 대기한다(EC-009). T029에 의존 `core/data/src/main/java/team/mino/core/data/repository/SharedPlaceRepositoryImpl.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 확인과 문서, 그리고 [quickstart.md](quickstart.md)의 절차 실행과 품질 게이트.

- [x] T051 [P] 이관 잔재를 확인한다 — [quickstart.md §6](quickstart.md)의 grep 두 건(`feature/sample/`의 방 카드 참조, `core/design-system/`의 `team.mino.feature.sample` 참조)이 모두 비어 있어야 한다 `docs/specs/shared-link-receiver/quickstart.md`
- [x] T052 [P] 이관된 Preview를 확인한다 — `MinoRoomCheckBoxCard`가 체크/미체크 × 메모 있음/없음 네 조합으로 렌더되는지 Android Studio Preview로 본다 `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/RoomCardPreview.kt`
- [x] T053 [P] `core/data/README.md` §3 디렉토리 구조에 신규 패키지 `network/service/`·`work/`를 반영한다 `core/data/README.md`
- [x] T054 빌드 게이트 — `./gradlew :app:assembleQaDebug` 성공([헌법](../../constitution.md) §품질 게이트) `app/`
- [x] T055 Lint 게이트 — `./gradlew lintDebug -Dorg.gradle.jvmargs="-XX:-TieredCompilation"` 위반 0건 또는 문서화된 예외([quickstart.md §2](quickstart.md)) `docs/specs/shared-link-receiver/quickstart.md`
- [x] T056 실기기 검증 — [quickstart.md §4·§5](quickstart.md)의 시나리오를 수행하고 §7 완료 판정 표를 채운다. `force-stop` 없이 앱을 띄워둔 채 공유하는 경로(TS-027·TS-028)와 시트가 떠 있는 동안의 재공유(EC-013)를 반드시 포함하고, §4.1의 `dumpsys` 태스크 분리 확인을 함께 남긴다 `docs/specs/shared-link-receiver/quickstart.md`
- [x] T057 디자인 대조 — 시트·헤더·목록과 Figma `013-1-1`~`013-1-3`·`013-2`의 높이·문구·카드 구성을 대조한다([figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)) `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/`

---

## 의존성과 실행 순서

- **셋업 → 기반 → US1 → US2 → US3 → 마무리**의 순서다. 셋업 안에서는 T003·T004·T005가 T002의 카탈로그 등록에 걸린다. 기반은 T010만 T003·T005에, T060은 T059에, T013은 T011·T012에 걸리고 나머지는 서로 독립이다. T058은 `:feature:roomform`을 함께 고치므로 그 모듈을 건드리는 다른 작업과 겹치지 않게 잡는다.
- **US1**은 기반만 있으면 시작할 수 있고, 그것만으로 배포 가능한 증분이다. 데이터 경로는 방 목록(T019~T024, T065·T066)과 저장(T025~T029, T061~T064) 두 갈래로 서로 닿지 않는다. 저장 갈래 안에서는 T061 → T062 → T063 → T064가 한 줄로 이어지고, 태스크 분리·재공유(T067~T069)는 `:feature:sharereceiver`만 건드린다.
- **US2**는 US1의 `RoomPickerSheet`(T036)·`RoomPickerList`(T038)·MVI 슬롯(T030) 위에 얹힌다. 시트를 두 벌 만들지 않으므로 US1과 파일을 공유한다.
- **US3**는 US1의 워커(T028·T063)와 예약(T029·T064) 위에 얹힌다. US2와는 무관하다.
- 마무리의 T051~T053은 대응 구현이 끝나는 대로, T054~T057은 세 스토리가 모두 닫힌 뒤에 한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
