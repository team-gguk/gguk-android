---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 장소 상세 & 코멘트 (Place Detail & Comments)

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

## 1단계: 기반

**목적**: 여러 스토리가 함께 쓰는 도메인 계약, 디자인 시스템 확장, `:core:data` 실구현, 화면의 MVI 계약과 골격. 묶음마다 어느 스토리가 쓰는지 제목에 적는다. 화면 골격은 UI 라운드에 진입형 모듈 `:feature:placedetail`에 만들었고, 마무리의 구조 전환(T073~T077)이 `:feature:room`의 `placedetail/`로 옮긴다 — 그 작업들의 경로는 작업 당시의 것이다.

### 도메인 모델과 Repository 계약 (`:core:domain`) — US1·US3·US4·US5·US6이 쓴다

- [x] T007 [P] `PlaceDetail`을 만든다 — `PlaceRegistrant` 중첩 포함([data-model.md §1](data-model.md)). US1·US3·US5·US6 전부가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceDetail.kt`
- [x] T008 [P] `PlaceComment`를 만든다 — `PlaceCommentAuthor`·`PlaceCommentPage` 포함([data-model.md §2](data-model.md)). US4가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceComment.kt`
- [x] T009 `PlaceRepository`를 만든다 — `getPlaceDetail`·`recordAccess`·`duplicatePin` 3종. `recordAccess`가 예외를 던지지 않는다는 규약을 KDoc에 적는다([contracts/place-repository.md §1](contracts/place-repository.md)). T007에 의존. US1·US6이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceRepository.kt`
- [x] T010 `PlaceCommentRepository`를 만든다 — `getComments`·`addComment`·`deleteComment`([contracts/place-repository.md §2](contracts/place-repository.md)). T008에 의존. US4가 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceCommentRepository.kt`

### 디자인 시스템 확장 (`:core:design-system`) — US1의 헤더와 지도 버튼 행이 쓴다

확장형 헤더(T027)와 지도 버튼 행이 `:core:design-system`에 없는 자산을 요구해 더한 작업이다. [component-asset-placement.md](../../conventions/component-asset-placement.md) §1.2·§3이 셋 모두를 `:core:design-system` 소유로 판정한다.

- [x] T066 `MyLocation` 아이콘을 더한다 — Figma `Icon/Normal/My Location`(노드 `4170:130927`) `core/design-system/src/main/java/team/mino/core/designsystem/foundation/icons/`
- [x] T067 원형 아웃라인 아이콘 버튼을 신설한다 — Figma `Button/Icon/Outlined`(정의 `2400:132990`)는 기존 `MinoIconButton`의 `Button/Button`(`16215:37602`)과 별도 컴포넌트셋이라 배치 규약 §3이 분리를 요구한다. 40×40 · padding 10 · border 1 `Line/Normal/Neutral` · 완전 원형 · 아이콘 20. T027을 막고 있다 `core/design-system/src/main/java/team/mino/core/designsystem/component/button/`
- [x] T068 `ContentBadgeColor`에 Light Blue 축을 더한다 — 같은 컴포넌트셋의 Color variant라 배치 규약 §3이 기존 컴포넌트 확장을 요구한다. 토큰 `AccentForegroundLightBlue`는 이미 있다. T027을 막고 있다 `core/design-system/src/main/java/team/mino/core/designsystem/component/contentbadge/`

### 데이터 레이어 (`:core:data`) — US1·US4·US6·US7이 쓴다, [R-023](research.md#r-023-fake-repository를-걷어내고-coredata에-실구현을-둔다)

계약 근거는 2026-09-01T21:46:23+09:00 시점의 서버 문서다. 남은 서버 협의 항목은 [contracts/place-api.md §5](contracts/place-api.md)의 1건(아바타 색 enum 불일치)이다.

- [x] T054 [P] 응답 DTO `PinDetailResponse`·`PlaceResponse`·`CommentResponse`·`CommentPageResponse`를 만든다 `core/data/src/main/java/team/mino/core/data/network/dto/response/`
- [x] T055 `PinApiService`에 `getPinDetail`·`recordAccess`·`duplicatePin`을 더한다([contracts/place-api.md §1·2·4](contracts/place-api.md)) `core/data/src/main/java/team/mino/core/data/network/service/PinApiService.kt`
- [x] T056 [P] `CommentApiService`를 신설한다 — 코멘트 3종([contracts/comment-api.md](contracts/comment-api.md)) `core/data/src/main/java/team/mino/core/data/network/service/CommentApiService.kt`
- [x] T057 `PinRemoteDataSource`(+Impl)에 3종을 더하고 `CommentRemoteDataSource`(+Impl)를 신설한다 `core/data/src/main/java/team/mino/core/data/datasource/PinRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PinRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/CommentRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/CommentRemoteDataSourceImpl.kt`
- [x] T058 [P] `PlaceDetailMapper`를 만든다 — `PinDetailResponse` → `PlaceDetail`. `label`을 채우지 않는다 — `PlaceLabel` 타입이 삭제됐다(T088, [R-021](research.md#r-021-장소분류-라벨을-걷어내고-헤더에-등록자-닉네임을-둔다)). `createdBy.avatar.color`는 13색 팔레트로 해석하고 모르는 값은 `null`로 떨어뜨린다([contracts/place-api.md §1.3](contracts/place-api.md)) `core/data/src/main/java/team/mino/core/data/repository/mapper/PlaceDetailMapper.kt`
- [x] T059 [P] `PlaceCommentMapper`를 만든다 — `hasNext` → `hasOlder`, `createdAt`을 `Instant.parse`로 `kotlin.time.Instant`에 옮긴다(FR-028, [contracts/comment-api.md §1.3](contracts/comment-api.md)). `PlaceMapper.kt`의 `savedAt`과 같은 형태이며 `@file:OptIn(ExperimentalTime::class)`도 따른다. 표기 환산은 feature 소관이라 하지 않는다(T091) `core/data/src/main/java/team/mino/core/data/repository/mapper/PlaceCommentMapper.kt`
- [x] T060 `PlaceRepositoryImpl`·`PlaceCommentRepositoryImpl`을 만들고 `repository/di/`에 바인딩을 더한다 — 바인딩은 구현을 가진 `:core:data`가 소유한다([ADR 2026-08-02](../../adr/2026-08-02-di-binding-ownership.md)). T057·T058·T059에 의존 `core/data/src/main/java/team/mino/core/data/repository/PlaceRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/PlaceCommentRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/`
- [x] T061 `RoomSummary`에 `hasPlace: Boolean?`·`matchedPinId: String?`을 더하고 `RoomRepository.getRooms(placeId: String? = null)`로 넓힌다 — `RoomApiService.listRooms(showHasPlaceId)`·`RoomSummaryMapper`·`RoomRepositoryImpl` 반영([data-model.md §3](data-model.md), [contracts/place-repository.md §3](contracts/place-repository.md)). 기본 인자라 기존 호출자(`GetRoomPickerRoomsUseCase`·`:feature:sharereceiver`·`RoomListViewModel`)가 깨지지 않는지 확인한다. US6·US7이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomSummary.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt` `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomSummaryMapper.kt` `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`

### MVI 계약과 화면 골격 — US1~US7 전부가 쓴다

- [x] T020 [P] `PlaceSheetLevel`·`PlaceHeaderMode`를 만든다([data-model.md §5](data-model.md)). US1·US2가 쓴다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/model/PlaceSheetLevel.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/model/PlaceHeaderMode.kt`
- [x] T021 [P] `PlaceCommentUiModel`·`RoomPickerItem`을 만든다([contracts/place-detail-main-contract.md §2.1·2.2](contracts/place-detail-main-contract.md)). US4·US6이 쓴다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/model/PlaceCommentUiModel.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/model/RoomPickerItem.kt`
- [x] T022 `PlaceDetailUiState`·`PlaceDetailIntent`·`PlaceDetailSideEffect`를 만든다 — 계약을 그대로 옮긴다([contracts/place-detail-main-contract.md §2~4](contracts/place-detail-main-contract.md)). T020·T021에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/`
- [x] T023 `PlaceDetailViewModel`을 만든다 — `MviContainer` 위임, `savedStateHandle.toRoute<PlaceDetailMain>()`로 `pinId` 복원, 진입 로딩 순서([contracts/place-detail-main-contract.md §5](contracts/place-detail-main-contract.md) — `recordAccess`는 결과를 기다리지 않고 나머지는 병렬). 방 정보는 `GetRoomPickerRoomsUseCase`를 주입받아 `id == place.roomId`인 방에서 `roomColor`를, 목록 전체로 공유 시트를 채운다([R-015](research.md#r-015-ui-라운드의-방-정보는-인자-없는-getrooms로-받고-마커는-두-조회가-끝난-뒤-그린다-재검토됨2026-09-02)). 에러는 `launchSafely`로 흘린다([error_handling.md](../../conventions/error_handling.md)). 「경과일 초기화 확인」은 진입 경로와 무관하게 열 때마다 기록하며 디바운스하지 않는다(SC-010·EC-023). T009·T010·T022에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/PlaceDetailViewModel.kt`
- [x] T024 `PlaceDetailRoute`(stateful)·`PlaceDetailScreen`(stateless 골격)을 만든다 — `CollectSideEffect`·`CollectDomainError` 연결([contracts/place-detail-main-contract.md §7](contracts/place-detail-main-contract.md)). T023에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailRoute.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailScreen.kt`

---

## 2단계: US1 - 장소 상세 진입 및 `Half` 요약 조회

**목표**: 지도 위로 369dp 시트가 올라와 등록자 아바타·닉네임, 장소명·주소, 액션 버튼, 이미지 상단이 한눈에 보인다.

**독립 검증**: [quickstart.md §4](quickstart.md) 1~6행 — 저장 탭에서 마커를 눌러 `Half` 요약과 헤더 첫 줄(아바타 + 등록자 닉네임 + [나가기]), 라벨 부재, 바텀 네비게이션 숨김을 확인한다(TS-001~TS-003·TS-008~TS-010).

- [x] T026 [P] [US1] `PlaceDetailSheet`를 만든다 — `Half` 369dp 고정 앵커와 시트 골격(FR-001·SC-002·UX-001 — 시트가 화면을 다 덮지 않아 지도와 선택 핀이 계속 보인다). `Full` 승격은 US2가 붙인다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailSheet.kt`
- [x] T027 [US1] `PlaceDetailHeader`를 만든다 — 확장형 헤더: 등록자 아바타(`MinoProfileAvatar`, 없으면 기본 아바타 EC-004) + 라벨 + [나가기]가 한 줄, 그 아래 장소명·주소 각 한 줄에 `...` 생략(FR-003·FR-004). T089가 라벨 자리를 닉네임으로 바꾼다. T026에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailHeader.kt`
- [x] T028 [P] [US1] `PlaceActionRow`를 만든다 — `장소보기`·`원문보기`·`다른방에 공유` 3종을 한 행에 두고 가로 스크롤, `장소보기`는 강조 스타일(FR-006·UX-004). 클릭 배선은 US5·US6이 붙인다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceActionRow.kt`
- [x] T031 [P] [US1] `PlaceDetailScreenPreview`를 만든다 — 로딩(`place == null`)·기본·긴 장소명/주소·등록자 없음 상태 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailScreenPreview.kt`
- [x] T088 [P] [US1] `PlaceLabel.kt`를 삭제하고 `PlaceDetail`의 `label` 필드를 제거하며, `PlaceRepository` KDoc에서 사실이 아니게 된 두 문단을 정리한다([R-021](research.md#r-021-장소분류-라벨을-걷어내고-헤더에-등록자-닉네임을-둔다), [contracts/place-repository.md §1](contracts/place-repository.md)). `PlaceCard`는 자기 라벨 표현을 따로 가지므로 영향받지 않는지 확인한다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceLabel.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceDetail.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/PlaceRepository.kt`
- [x] T089 [US1] 확장형 헤더의 라벨 자리를 등록자 닉네임으로 바꾼다 — 아바타 + 닉네임 + [나가기]가 한 줄, 닉네임은 한 줄 유지 + `...` 생략이며 [나가기] 자리를 침범하지 않는다(FR-005·TS-008·TS-009). 헤더 첫 줄은 「누가 이 장소를 담았는가」만 말한다(UX-014). 축소형 헤더는 장소명 + [나가기] 그대로다(UX-005). T074·T088에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailHeader.kt`

---

## 3단계: US2 - `Full` 승격과 스크롤 헤더 전환

**목표**: 시트를 끌어올려 전체 내용을 훑고, 스크롤 위치에 따라 헤더가 축소형으로 바뀌어 장소명이 항상 보인다.

**독립 검증**: [quickstart.md §4](quickstart.md) 8·10행과 [§6](quickstart.md) 1·14행 — `Half`↔`Full` 전환, `Half` 하한, 상태바 영역, 코멘트 0건 화면의 헤더 안정성을 확인한다(TS-011~TS-015·TS-055·EC-006·EC-007).

- [x] T032 [US2] `PlaceDetailSheet`에 `Half`↔`Full` 2단 앵커와 드래그 처리를 더한다 — `Peek`으로 머무는 중간 상태를 만들지 않는다(FR-001·TS-015). T026에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailSheet.kt`
- [x] T033 [US2] `PlaceDetailSheet`에 콘텐츠 단일 스크롤 축을 구성한다 — 헤더 아래 액션 행·캐러셀·코멘트 목록·입력 영역이 하나의 스크롤을 공유한다([spec.md §4](spec.md) 가정, EC-015·SC-001 — 드래그 1회로 코멘트 영역까지 도달). T032에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailSheet.kt`
- [x] T034 [US2] `PlaceDetailHeader`에 축소형 헤더(장소명 + [나가기])와 상단 고정을 더한다(FR-008·UX-002·UX-005). T027에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailHeader.kt`
- [x] T035 [US2] `PlaceDetailViewModel`에 `OnScrollOffsetChange` 처리를 더한다 — `headerMode`를 스크롤 위치로 판정하고 `sheetLevel`에서 파생시키지 않는다([R-005](research.md#r-005-시트-2단halffull과-헤더-확장축소는-화면-상태다)). 콘텐츠가 화면보다 짧으면 확장형 고정(EC-007). T103이 판정을 화면으로 옮긴다. T023·T033에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/PlaceDetailViewModel.kt`

---

## 4단계: US3 - 대표 이미지 캐러셀 조회

**목표**: 원문 게시글의 사진을 좌우로 넘겨 본다.

**독립 검증**: 이미지가 여러 장·1장·0장인 장소를 열어 spec US3의 TS-016·TS-017·EC-008~EC-010을 확인하고, [quickstart.md §8](quickstart.md) 2행(외부 앱 복귀 후 캐러셀 장 유지)을 본다.

- [x] T036 [P] [US3] `PlaceImageCarousel`을 만든다 — 가로 스와이프 순회, 다음 장이 우측 경계에 걸쳐 보이게 배치(FR-007·UX-003). `MinoAsyncImage` 사용, 로드 실패 시 자리표시자(EC-010) `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceImageCarousel.kt`
- [x] T037 [US3] 이미지 0장일 때 캐러셀 영역 자체를 노출하지 않고 액션 행 아래에 코멘트 영역이 바로 이어지게 한다(EC-009). T033·T036에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailScreen.kt`

---

## 5단계: US4 - 코멘트 조회·작성·삭제

**목표**: 같은 방 멤버의 코멘트를 작성 시각과 함께 읽고, 남기고, 내 것을 지운다.

**독립 검증**: [quickstart.md §6](quickstart.md) 2~13행 — 오름차순 목록과 역방향 페이징, 작성 시각 네 구간(TS-050~TS-054), 201자 차단·공백 차단, 내 코멘트 삭제, 띄워 둔 채로는 표기가 바뀌지 않는 것(EC-028)을 확인한다.

- [x] T038 [P] [US4] `PlaceCommentItem`을 만든다 — 작성자 아바타·닉네임·본문. 본문은 높이 제한 없이 전문 노출(FR-010·FR-021). `canDelete`일 때만 우측 [⋮] 노출(FR-015·UX-008) `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceCommentItem.kt`
- [x] T039 [P] [US4] `PlaceCommentEmpty`를 만든다 — 캐릭터 일러스트 + `아직 코멘트가 없어요!`(FR-011) `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceCommentEmpty.kt`
- [x] T040 [US4] `PlaceCommentList`를 만든다 — 오래된 것이 위인 오름차순, 위로 스크롤 시 이전 페이지를 목록 앞에 붙이는 역방향 페이징([R-011](research.md#r-011-코멘트는-역방향-페이징으로-싣는다)). T033·T038·T039에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceCommentList.kt`
- [x] T041 [US4] `PlaceCommentInput`을 만든다 — `MinoTextArea` + `N/200` 카운터 + [등록]. 201자째를 받지 않아 카운터를 `200/200`으로 고정하고(EC-011), 공백만이면 [등록] 비활성(FR-012·FR-013·UX-006·EC-012). 목록 마지막 아래에 놓인다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceCommentInput.kt`
- [x] T042 [US4] `PlaceCommentMenu`를 만든다 — `MinoMenu`로 `댓글 삭제` 한 항목, 확인 절차 없이 즉시 삭제(FR-015·TS-025). T038에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceCommentMenu.kt`
- [x] T043 [US4] `PlaceDetailViewModel`에 코멘트 Intent 처리를 더한다 — `OnCommentDraftChange`·`OnSubmitCommentClick`·`OnDeleteCommentClick`·`OnLoadOlderComments`. 등록은 반환된 코멘트를 목록 맨 아래에 덧붙이고 다시 조회하지 않으며(FR-014·UX-007·SC-003), 삭제 후 0건이면 빈 상태로 전환한다(EC-014). T023·T040·T041·T042에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/PlaceDetailViewModel.kt`
- [x] T090 [P] [US4] `PlaceComment`에 `createdAt: kotlin.time.Instant`를 더하고 "작성 시각을 담지 않는다"는 KDoc 문단을 지운다([data-model.md §2](data-model.md)). `@OptIn(ExperimentalTime::class)`을 함께 붙인다 — Kotlin 2.2.10에서 `kotlin.time.Instant`가 실험적이고 전역 opt-in이 없다. `Place.kt`의 형태를 따른다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceComment.kt`
- [x] T099 [P] [US4] `PlaceDetailClockModule`을 신설한다 — `kotlin.time.Clock`을 `@Provides`로 제공하고 `ViewModelComponent`에 설치한다([R-026](research.md#r-026-지금은-주입한-clock에서-오고-판정-기준-시각을-상태에-싣는다), [contracts/place-detail-main-contract.md §6.1](contracts/place-detail-main-contract.md)). 요구하는 곳이 이 모듈의 ViewModel 하나라 앱 전역 그래프에 올리지 않는다 — `:feature:sharereceiver`의 `ShareReceiverResourcesModule` KDoc 형태를 따라 이유를 적는다. 모듈과 `@Provides`는 `internal`로 닫는다([ADR 2026-08-02](../../adr/2026-08-02-di-binding-ownership.md)) `feature/room/src/main/java/team/mino/feature/room/di/PlaceDetailClockModule.kt`
- [x] T100 [US4] 기준 시각을 배선한다 — `PlaceDetailViewModel` 생성자에 `clock: Clock`을 받고 `PlaceDetailUiState`에 `commentsObservedAt: Instant = Instant.DISTANT_PAST`를 더한다. 코멘트 목록 상태를 다시 만들 때마다(최초 조회·이전 페이지·등록 후·삭제 후 네 자리) `clock.now()`로 갱신한다([contracts/place-detail-main-contract.md §3·§6.1](contracts/place-detail-main-contract.md)). 등록 직후 `방금`(TS-054)이 이 갱신으로 성립하고, 목록을 둔 채 시간만 흐르는 동안 갱신되지 않는 것이 EC-028이다. T075·T090·T099에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailViewModel.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailUiState.kt`
- [x] T091 [US4] `PlaceCommentUiModel`에 `createdAt`과 경과 시간 → 표기 환산 함수를 더하고 `PlaceCommentItem`의 본문 우측 아래에 배치한다 — 1시간 미만 `방금`(음수 포함) / 24시간 미만 `N시간 전` / 7일 미만 `N일 전` / 그 이상 `NNNN년 NN월 NN일`(FR-028·EC-028·EC-029, [contracts/place-detail-main-contract.md §6](contracts/place-detail-main-contract.md)). 환산 함수의 입력은 `(createdAt, commentsObservedAt)` 둘이고 함수 안에서 `Clock.System.now()`를 부르지 않으며([§6.1](contracts/place-detail-main-contract.md)), 컴포지션 시점의 순수 함수라 실시간 갱신하지 않는다. 문자열은 `:feature:room`의 리소스가 소유한다. 판정 기준은 UX-015·SC-011이다. T074·T090·T100에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/model/PlaceCommentUiModel.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceCommentItem.kt` `feature/room/src/main/res/values/strings.xml`

---

## 6단계: US5 - 외부 연동 (장소보기 · 원문보기)

**목표**: 길찾기와 원문 확인을 외부 앱으로 넘기고, 돌아왔을 때 보던 상태가 그대로다.

**독립 검증**: [quickstart.md §8](quickstart.md) 1~3행 — [장소보기]가 지도 앱(없으면 브라우저)을 열고, 복귀 후 캐러셀 장이 유지되며, 원문이 없으면 [원문보기]가 비활성이다(TS-028~TS-031·EC-017·EC-018).

- [x] T044 [P] [US5] `OpenExternalMap` SideEffect 처리를 더한다 — 외부 지도 앱, 없으면 브라우저로 대체해 무반응으로 끝나지 않게 한다(FR-016·TS-029·SC-004). 어느 앱을 띄우고 질의를 어떻게 구성할지는 [spec.md §3.2](spec.md)가 비목표로 둔 `[TBD]`라 착수 시 정하고 근거를 남긴다. T030에 의존하고, T085가 `MainActivity`로 이식한다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailActivity.kt`
- [x] T045 [US5] `OpenSourceLink` SideEffect 처리를 더하고, `sourceUrl`이 없을 때 [원문보기]를 비활성으로 한다(FR-017·EC-017). 외부에서 열리지 않는 링크는 앱이 따로 처리하지 않는다(EC-018). T028·T030에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailActivity.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceActionRow.kt`
- [x] T046 [US5] 외부 앱 복귀 시 시트 단계·스크롤 위치·캐러셀 페이지·입력 중이던 코멘트가 보존되는지 확인하고 필요한 상태 보존 처리를 더한다(UX-009·TS-031·SC-005). T035·T037·T043에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/PlaceDetailViewModel.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailScreen.kt`

---

## 7단계: US6 - 다른 방에 공유 호출

**목표**: 보고 있는 장소를 다른 방에도 담되 화면을 잃지 않는다.

**독립 검증**: [quickstart.md §8](quickstart.md) 4~6행 — [다른방에 공유]로 방 선택 시트를 열어 이미 저장된 방이 체크+비활성인지, 방을 골라 공유한 뒤 완료 안내와 함께 상세에 남는지 확인한다(TS-032~TS-034·EC-019·EC-021). 시트 자체의 규칙은 마무리의 [SYS-003] 묶음(T115~T127)이 닫는다.

- [x] T047 [US6] `RoomShareSheet`를 만든다 — 상단에 대상 장소 카드(썸네일·장소명·주소), 목록은 `MinoRoomCheckBoxCard` 재사용(FR-018). 이미 저장된 방의 체크·비활성 표시는 `hasPlace`가 있어야 하므로 T062까지 붙이지 않는다([R-015](research.md#r-015-ui-라운드의-방-정보는-인자-없는-getrooms로-받고-마커는-두-조회가-끝난-뒤-그린다-재검토됨2026-09-02)). 시트 높이·시각 표현은 [SYS-003] 소관이라 `[TBD]`다([R-013](research.md#r-013-sys-003-방-선택-시트는-이-모듈의-내부-컴포넌트로-두되-내부-규칙은-tbd다)) — 착수 시 정한 값과 근거를 남긴다. T021에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/RoomShareSheet.kt`
- [x] T048 [US6] `PlaceDetailViewModel`에 공유 Intent 4종을 더한다 — `OnShareClick`·`OnShareRoomToggle`·`OnShareConfirmClick`·`OnShareSheetDismiss`. 하나도 고르지 않으면 [공유하기] 비활성(FR-022), 모든 방이 이미 저장된 경우 안내 문구 없이 상태로만 드러낸다(UX-010·EC-019). 시트를 닫아도 직전 단계·스크롤을 유지한다(EC-021). T023·T047에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/vm/PlaceDetailViewModel.kt`
- [x] T049 [US6] 공유 완료를 처리한다 — `ShowShareCompleted` SideEffect를 `LocalSnackbarHostState`로 `공유가 완료되었습니다.` 표출, 대상 방으로 이동하지 않고 현재 화면 유지(FR-018·TS-033). T118이 문구와 노출 시간을 바꾼다. T048에 의존 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailRoute.kt`
- [x] T062 [US6] `place` 도착 후 `getRooms(placeId = place.placeId)`로 `savedRooms`를 채우고, 공유 시트의 이미 저장된 방 판정을 `hasPlace`로 바꾼다(FR-018·FR-022, [contracts/place-detail-main-contract.md §3.1](contracts/place-detail-main-contract.md)). 고를 방이 없어도 사용자가 이유와 남은 선택지를 확인하고 빠져나가야 한다(SC-007) — 체크·비활성 카드가 곧 그 안내다(UX-010). T061·T075에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailViewModel.kt`

---

## 8단계: US7 - 저장된 방 전환

**목표**: 여러 방에 저장된 장소에서 보는 방을 바꾸면 핀 색·코멘트·[나가기] 목적지가 함께 따라온다.

**독립 검증**: [quickstart.md §7](quickstart.md) 1~7행 — 단일 방 장소에 [저장된 방]이 없고, 두 방 이상이면 지금 보는 방을 뺀 목록에서 고른 방으로 핀 색·코멘트·[나가기] 목적지가 함께 바뀐다(TS-040~TS-042·TS-048, SC-008 — [저장된 방] 한 번 + 방 카드 한 번). 구현 근거는 [R-020](research.md#r-020-저장된-방-전환fr-023fr-024fr-025을-matchedpinid로-구현한다)이다.

- [x] T092 [US7] `SavedRoomsSheetUiState`를 더하고, `isSavedRoomsEnabled`를 `false` 고정에서 `savedRooms.count { it.hasPlace == true } >= 2`로 바꾸며, 인텐트 3종(`OnSavedRoomsClick`·`OnSavedRoomSelected`·`OnSavedRoomsSheetDismiss`)과 SideEffect `SwitchRoom(pinId, roomId)`를 더한다([contracts/place-detail-main-contract.md §3.2·3.3·§4·§5](contracts/place-detail-main-contract.md)). `PlaceDetailIntent` KDoc의 "[저장된 방] 버튼의 Intent가 없다"를 지운다. T105가 노출/미노출로 바꾼다. T062에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/`
- [x] T093 [US7] `SavedRoomsSheet`를 신설한다 — 그 장소가 저장된 방 목록에서 지금 보고 있는 방을 뺀다(선택 표시가 아니라 제외, FR-024·TS-042·EC-026). 고르면 `matchedPinId`를 실어 올린다. 눌러도 아무 일이 없는 항목을 두지 않는다(UX-012). 치수는 FR-024가 못박은 값이다 — 시트 442dp 고정(하단 safe area 60dp 포함)·내부 스크롤 312dp 고정·체크박스와 확정 CTA 없음·카드 탭이 곧 확정([contracts/place-detail-main-contract.md §3.3](contracts/place-detail-main-contract.md)). [SYS-003] 소관인 `RoomShareSheet`(676dp)를 따르지 않고 카드 내부 표현만 참고한다. T092에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/SavedRoomsSheet.kt`
- [x] T094 [US7] `PlaceMapControls`에 [저장된 방] 버튼 활성/비활성을 배선한다 — 활성일 때만 시트가 열린다(FR-023·TS-040·TS-041). 활성 여부 자체가 「이 장소가 여러 방에 있다」를 알리며 별도 뱃지·문구를 두지 않는다(UX-011). `Full`에서 컨트롤 행이 함께 숨는 기존 동작은 유지한다(UX-013). 「활성/비활성」은 T105가 노출/미노출로 대체했다. T086·T092에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceMapControls.kt`
- [x] T095 [US7] `SwitchRoom` SideEffect를 `RoomListRoute`가 받아 `RoomListIntent.OnPlaceDetailRoomSwitched(pinId, roomId)`로 넘긴다 — `selectedPinId`·`selectedRoomId`가 함께 갱신되어 핀 색·코멘트·[나가기] 목적지가 따라온다(FR-025). 셋이 서로 다른 방을 가리키는 상태가 0건이어야 한다(SC-009). 코멘트 초안은 ViewModel이 새로 서면서 사라진다. T079·T092에 의존 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. UI 라운드의 정리, 진입형 모듈을 걷고 저장 탭에 편입하는 구조 전환, 실기기 검수에서 나온 정정, [SYS-003] 방 선택 시트의 결함 반영과 통합, 그리고 quickstart 실행과 품질 게이트를 둔다.

### UI 라운드 정리 (`:feature:placedetail`)

- [x] T050 [P] `PlaceDetailScreenPreview`를 보강한다 — 코멘트 0건/다수, 축소형 헤더, 이미지 0장, 원문 링크 없음, 공유 시트 열림 상태를 모두 덮는다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/screen/PlaceDetailScreenPreview.kt`
- [x] T051 [P] 하드코딩된 문구를 문자열·치수 리소스로 옮기고, Figma 실측값과 토큰 사용을 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)에 따라 대조한다 `feature/placedetail/src/main/res/`
- [x] T069 component의 lint error 5건을 해소한다 — 프리뷰 함수 3건(`SavedRoomsButton`·`CurrentLocationButton`·`PlaceMapControls`)의 `ComposeModifierMissing`과 `PlaceCommentList.kt:53,65`의 `ComposeModifierReused`. `lint.xml`이 `visibility-threshold=all`이라 private 프리뷰도 `Modifier` 파라미터를 요구한다. T052의 Lint 게이트가 요구한다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/`
- [x] T052 `./gradlew :app:assembleQaDebug` 통과를 확인한다(헌법 「품질 게이트」). Lint는 가능한 환경에서 `./gradlew lintDebug -Dorg.gradle.jvmargs="-XX:-TieredCompilation"`로 확인한다 `app/` `feature/placedetail/`

### 구조 전환 — 저장 탭 편입, [R-017](research.md#r-017-장소-상세를-featureroom에-편입하고-지도를-한-벌만-둔다)

진입형 껍데기(Activity·Shell·NavHost·Launcher·중복 지도·Fake)를 걷어내고 화면을 저장 탭의 세 번째 시트 분기로 만든다. 이식 대상의 출발지는 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/`, 도착지는 `feature/room/src/main/java/team/mino/feature/room/placedetail/`이다. 판정은 [quickstart.md §4](quickstart.md) 2행(지도가 다시 그려지지 않는다)이다.

- [x] T071 [P] `PlaceDetailRequestHolder`를 신설한다 — `@ActivityRetainedScoped`, `pending: StateFlow<String?>`·`request(pinId)`·`consume()`([contracts/place-detail-entry.md §3.1](contracts/place-detail-entry.md), [R-018](research.md#r-018-탭-간-진입은-공유-요청-홀더로-배선하고-placedetaillauncher를-폐기한다)). T082·T084가 쓴다 `core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt`
- [x] T072 [P] `PlaceDetailLauncher.kt`를 지우고 `ExtraTag.kt`에서 `EXTRA_PLACE_DETAIL_PIN_ID`를 제거한다([contracts/place-detail-entry.md §5](contracts/place-detail-entry.md)). T084·T087이 먼저 참조를 끊어야 컴파일이 통과한다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/PlaceDetailLauncher.kt` `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T073 [P] `main/model/` 4종(`PlaceSheetLevel`·`PlaceHeaderMode`·`PlaceCommentUiModel`·`RoomPickerItem`)을 이식한다 — 패키지 선언만 바꾼다. `RoomColorPalette.kt`는 `:feature:room`에 이미 있는 `RoomColorMapping`과 중복을 합친다 `feature/room/src/main/java/team/mino/feature/room/placedetail/model/` `feature/room/src/main/java/team/mino/feature/room/component/RoomColorMapping.kt`
- [x] T074 `main/component/`를 이식한다 — `PlaceDetailSheet`·`PlaceDetailHeader`·`PlaceActionRow`·`PlaceImageCarousel`·`SheetParts`·`PlaceCommentList`·`PlaceCommentItem`·`PlaceCommentEmpty`·`PlaceCommentInput`·`PlaceCommentMenu`·`PlaceMapControls`·`RoomShareSheet`. `PlaceDetailMap.kt`·`CurrentLocationButton.kt`·`SavedRoomsButton.kt`는 이식하지 않는다 — 지도·컨트롤 단일화([R-025](research.md#r-025-지도와-지도-위-컨트롤을-한-벌로-합친다))와 FR-023 구현(T093)이 대체한다. T073에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/`
- [x] T075 `main/vm/` 4종을 이식한다 — `PlaceDetailViewModel`은 `savedStateHandle.toRoute()` 대신 `@AssistedInject`로 `pinId`를 받고(`RoomDetailViewModel`과 같은 형태), `PlaceDetailUiState`에서 `roomColor` 필드를 제거한다([contracts/place-detail-main-contract.md §1·§3](contracts/place-detail-main-contract.md)). T073에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/`
- [x] T076 `main/screen/` 3종을 이식한다 — `PlaceDetailScreen`·`PlaceDetailRoute`를 `BoxScope` 확장으로 바꾸고 지도를 그리지 않는다(`RoomDetailScreen`과 같은 형태, [contracts/place-detail-main-contract.md §7](contracts/place-detail-main-contract.md)). `Full` 윗변 계산은 유지한다. T074·T075에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/`
- [x] T077 [P] `feature/placedetail`의 문자열을 `:feature:room` 리소스로 이식한다 — 이름 충돌 여부를 확인한다 `feature/room/src/main/res/values/strings.xml`
- [x] T078 [P] `MapPinUiModel`에 `selected: Boolean`을 더하고 `RoomListMap`의 `PlacePin`에서 `RoomMapPin(selected = pin.selected)`로 반영한다 — 선택 핀 전환(FR-002·TS-002, [contracts/place-detail-main-contract.md §2.4](contracts/place-detail-main-contract.md)). `:core:common:ui`의 `RoomMapPin`이 이미 두 외형을 가져 새 컴포넌트가 없다 `feature/room/src/main/java/team/mino/feature/room/main/model/MapPinUiModel.kt` `feature/room/src/main/java/team/mino/feature/room/main/component/RoomListMap.kt`
- [x] T079 `RoomListViewModel` 쪽에 `selectedPinId` 상태와 인텐트 3종(`OnPlaceSelected`·`OnClosePlaceDetailClick`·`OnPlaceDetailRoomSwitched`)을 더한다 — `OnClosePlaceDetailClick`이 `selectedPinId = null` 한 줄로 FR-009를 닫는다(TS-006). `mapPins` 계산에 `selected` 반영, 진입 시 `mapCenter`·`mapCenterRequestId` 갱신([contracts/place-detail-main-contract.md §2.1·2.2](contracts/place-detail-main-contract.md)). T078에 의존 `feature/room/src/main/java/team/mino/feature/room/main/vm/`
- [x] T080 `RoomListScreen`에 시트 세 갈래 분기를 더한다 — `selectedPinId` 우선, 그다음 `selectedRoomId`, 아니면 리스트. 지도 컨트롤 노출 판정(`isMapControlVisible`)에 장소 상세 시트 단계를 더한다([contracts/place-detail-main-contract.md §2.7](contracts/place-detail-main-contract.md)). T076·T079에 의존 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt`
- [x] T081 `RoomListRoute`에 장소 상세 슬롯 호출과 `BackHandler` 확장(`selectedPinId != null || selectedRoomId != null`)을 더하고, `LocalBottomNavVisibility` 판정식에 `selectedPinId == null`을 더한다 — 기존 `DisposableEffect`를 고치고 새로 만들지 않는다(FR-020, [R-019](research.md#r-019-바텀-네비게이션-숨김fr-020은-localbottomnavvisibility로-처리한다)). 슬롯이 닫히면 그 아래 방 상세 시트가 드러나는 것이 FR-009의 구현이다. 「아래로 드래그해 닫는 경우(EC-003)」는 T101이 폐기했다. T080에 의존 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
- [x] T082 `RoomListRoute`·`RoomListViewModel`에 `PlaceDetailRequestHolder.pending` 구독·소비를 배선한다 — `pinId`로 핀 상세를 조회해 `roomId`를 해석한 뒤 `selectedRoomId`·`selectedPinId`를 함께 세우고 `consume()`한다([contracts/place-detail-main-contract.md §2.3](contracts/place-detail-main-contract.md)). 둘을 함께 세우는 것이 FR-009의 전제다(EC-001·TS-007). 조회 실패 시 소비만 하고 아무것도 열지 않는다. T071·T079에 의존 `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt` `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt`
- [x] T083 `RoomDetailSideEffect.NavigateToPlaceDetail(placeId)`를 `pinId`로 바꾸고, `RoomDetailRoute`에서 `-> Unit`으로 흘리던 자리를 `RoomListRoute`가 넘기는 `onOpenPlaceDetail(pinId)` 콜백으로 바꾼다([contracts/place-detail-entry.md §2](contracts/place-detail-entry.md)). T079에 의존 `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailSideEffect.kt` `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt`
- [x] T084 `MainActivity`·`MainNavHost`에서 `placeDetailLauncher` 주입과 `launchPlaceDetail`을 `holder.request(pinId)` + `navigateToTab(MainTab.SAVED)`로 바꾼다([contracts/place-detail-entry.md §3.2](contracts/place-detail-entry.md)). 탭을 저장으로 옮기는 것이 FR-009의 귀착지를 만든다. 홈 진입의 [나가기] 목적지는 T113이 홈으로 다시 정했다. T071에 의존 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt`
- [x] T085 외부 지도·원문 열기 실행부(`openExternalMap`·`openSourceLink`·`startViewIntent`)를 `PlaceDetailActivity`에서 `MainActivity`로 이식하고, `OpenExternalMap`·`OpenSourceLink` SideEffect를 `RoomListRoute` 경유로 잇는다(FR-016·FR-017). `geo:` 우선 순서와 근거 주석을 그대로 옮긴다. T076·T084에 의존 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`
- [x] T086 `PlaceMapControls`의 [현재 위치]를 `RoomListViewModel`의 `OnCurrentLocationClick`에 연결한다 — 장소 상세가 자기 카메라 상태를 들지 않는다([R-025](research.md#r-025-지도와-지도-위-컨트롤을-한-벌로-합친다)). `RoomDetailScreen`의 같은 배선을 따른다. UI 라운드에서 `[TBD]`였던 [현재 위치] 동작이 여기서 닫힌다. T080에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceMapControls.kt`
- [x] T087 `:feature:placedetail` 모듈을 지운다 — `settings.gradle.kts`의 `include`, `app/build.gradle.kts`의 `implementation`, 디렉터리 전체. T072~T086이 모두 끝난 뒤 마지막에 한다 `settings.gradle.kts` `app/build.gradle.kts` `feature/placedetail/`

### 실기기 검수 반영

실기기에서 확인된 현상을 spec과 코드 어느 쪽의 문제인지 가른 뒤, 문서를 먼저 고치고 코드를 뒤따르게 한 작업이다.

- [x] T101 `Half`를 시트의 하한으로 한다 — spec에서 `EC-003`(아래로 드래그 = 나가기)·`TS-015`를 정정하고 `FR-001`에 369dp 하한을 명시했다(끌어 닫기는 PRD [SCR-006]과 Figma 주석 12번 어디에도 근거가 없었다). `PlaceDetailSheet`의 `SheetAnchor.GONE` 앵커와 `onExitRequest` 파라미터를 걷어 앵커를 `HALF`/`FULL` 둘로 맞췄다. 나가는 길은 [나가기]와 시스템 뒤로가기 둘이며 `RoomListIntent.OnClosePlaceDetailClick` 하나로 모인다. T081의 「드래그로 닫는 경로(EC-003)」는 이 작업으로 폐기된다. 함께 고친 문서는 [spec.md](spec.md) `FR-001`·`EC-003`·`TS-015`·§5, [quickstart.md §4](quickstart.md) 8행, [contracts/place-detail-entry.md §4](contracts/place-detail-entry.md), [R-005](research.md#r-005-시트-2단halffull과-헤더-확장축소는-화면-상태다) `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailSheet.kt` `docs/specs/place-detail/spec.md` `docs/specs/place-detail/quickstart.md` `docs/specs/place-detail/contracts/place-detail-entry.md` `docs/specs/place-detail/research.md`
- [x] T102 실기기 확인 — `Half`에서 시트를 아래로 끌어 놓았을 때 369dp에서 멈추고 닫히지 않는지, `Full`→`Half` 복귀와 [나가기]·뒤로가기가 그대로인지(`FR-001`·`EC-003`·`TS-014`·`TS-015`, [quickstart.md §4](quickstart.md) 7~9행). T101에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T103 헤더는 접고도 스크롤 여유가 남을 때만 접는다 — spec에서 `FR-008`에 조건을 더하고 `EC-007`을 경계 길이까지 넓혔으며 `TS-055`를 신설했다. 「대표 이미지 있음 + 코멘트 0건」의 `Full`에서 헤더가 접히며 넓어진 스크롤 영역이 스크롤 범위를 지워 최상단으로 되돌아가고, 최상단이 다시 확장형을 불러 왕복하던 되먹임이 원인이었다. 판정을 `PlaceDetailScreen`으로 모아 남은 스크롤 여유가 확장형 헤더 실측 높이보다 작으면 접지 않고, 펴는 조건은 최상단 하나로 남겼다. 인텐트는 `OnScrollOffsetChange(isAtTop)` → `OnHeaderExpansionChange(isExpanded)`로 바뀌었고 ViewModel은 결과만 싣는다. 함께 고친 문서는 [spec.md](spec.md) `FR-008`·`EC-007`·`TS-055`·§5, [quickstart.md §6](quickstart.md) 14행, [R-005](research.md#r-005-시트-2단halffull과-헤더-확장축소는-화면-상태다) `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailScreen.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/` `docs/specs/place-detail/spec.md` `docs/specs/place-detail/quickstart.md` `docs/specs/place-detail/research.md`
- [x] T104 실기기 확인 — 대표 이미지가 있고 코멘트가 0건인 장소를 `Full`로 열어 스크롤 영역을 위아래로 움직였을 때 헤더가 확장형에 머물고 화면이 떨리지 않는지, 코멘트가 많은 장소에서는 축소·복원이 예전대로인지(`FR-008`·`EC-007`·`TS-012`·`TS-013`·`TS-055`, [quickstart.md §6](quickstart.md) 14행). T103에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T105 [저장된 방] 버튼을 노출/미노출로 가른다 — PRD와 spec을 함께 개정해 `FR-023`(비활성으로 노출 → 노출하지 않는다)·`UX-011`·`EC-024`·`TS-040`·`TS-041`과 PRD [SCR-006]을 맞췄다. 비활성 버튼은 왜 못 누르는지 설명할 통로가 없고, 버튼의 유무가 중복 저장을 알린다는 `UX-011`의 취지는 그대로다. `PlaceDetailUiState.isSavedRoomsEnabled` → `isSavedRoomsVisible`, `PlaceMapControls`가 그 값으로 버튼을 그릴지 가르고 `SavedRoomsButton`은 `enabled` 파라미터를 잃었다. [현재 위치]가 `Alignment.End`라 행이 흔들리지 않는다. 비활성 프리뷰는 미노출 프리뷰로 대체했다. T094의 「활성/비활성 배선」은 이 작업으로 폐기된다. 함께 고친 문서는 [spec.md](spec.md), [quickstart.md §7](quickstart.md), [contracts/place-detail-main-contract.md §3.1·3.2·§4·§8](contracts/place-detail-main-contract.md), [contracts/place-api.md](contracts/place-api.md), [contracts/place-repository.md](contracts/place-repository.md), [R-024](research.md#r-024-방-목록은-roomsummary에-hasplacematchedpinid-두-필드를-늘려-재사용한다) `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailUiState.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceMapControls.kt` `docs/prd.md` `docs/specs/place-detail/spec.md` `docs/specs/place-detail/quickstart.md` `docs/specs/place-detail/contracts/`
- [x] T106 실기기 확인 — 한 방에만 저장된 장소에서 지도 우측 하단에 [현재 위치]만 서 있는지, 두 방 이상이면 [저장된 방]이 함께 나타나고 눌리는지(`FR-023`·`EC-024`·`TS-040`·`TS-041`, [quickstart.md §7](quickstart.md) 1~2행). T105에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T107 `Full`은 상태바 영역까지 덮는다 — spec에서 `TS-011`을 보강하고 §4 가정·§5 확정 항목을 더했다. 헤더 첫 줄이 상태바에 붙어 보인 원인은 셸(`MinoScaffold`)이 상단 인셋을 소비한 자리에서 시트가 시작하는데 헤더 위 여백이 12dp뿐이었던 것이다. 컨테이너를 상태바만큼 끌어올리는 두 시도가 실기기에서 빗나가 그 전제를 없앴다 — 시트가 `onGloballyPositioned`로 자기 윗변의 창 안 위치를 재서 상태바 높이와의 차이(`statusBarOverlap`)만큼만 위쪽 띠에 얹어, 어느 쪽이든 헤더가 상태바 아래 16dp에 선다(Figma `005-2-1 full`). 상태바 높이는 화면이 한 번 읽어 넘긴다(`statusBarInset`). 단계별로 켜고 끄지 않는다 — 단계는 앵커가 정착한 뒤에야 갱신되어 손을 떼는 순간 시트가 튄다. `Half`는 369dp 고정이라 서는 자리가 그대로다 `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailScreen.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailSheet.kt` `docs/specs/place-detail/spec.md`
- [x] T108 실기기 확인 — `Full`에서 시트가 상태바까지 덮고 헤더가 가리지 않는지, 올리는 도중 상단에 지도 띠가 비치지 않는지, `Half`의 시트 높이·지도 노출과 지도 컨트롤 위치가 그대로인지(`FR-001`·`TS-011`, [quickstart.md §4](quickstart.md) 10행). T107에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T109 선택 핀은 시트에 가리지 않은 지도의 중앙에 놓인다 — spec에서 `FR-002`에 중심의 기준을 명시하고 §5 확정 항목을 더했다. `:core:map`의 `MinoMap`에 `contentPadding`을 열고(maps-compose 7.0.0 → `GoogleMap.setPadding`), `RoomListScreen`이 위쪽은 `mapBleed`·아래쪽은 지금 선 시트가 가리는 높이를 넘긴다. 그 높이는 세 갈래(장소 상세 → 방 상세 → 리스트)에서 오고 장소 상세만 내비게이션 바 자리까지 덮어 그 인셋을 뺀다. `placeDetailSheetHeightOrNull`을 신설해 다른 두 시트의 같은 헬퍼와 짝을 맞추고, `isMapControlVisible`도 같은 값에서 갈리게 했다. 지도가 한 벌이라 방 상세·방 리스트에도 함께 적용된다([R-025](research.md#r-025-지도와-지도-위-컨트롤을-한-벌로-합친다)) `core/map/src/main/java/team/mino/core/map/MinoMap.kt` `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListScreen.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/component/PlaceDetailSheet.kt` `docs/specs/place-detail/spec.md`
- [x] T110 실기기 확인 — 장소 상세 진입 시 선택 핀이 시트 위 영역의 중앙에 오는지, 시트 단계를 바꿀 때 지도가 한 번만(정착 시점) 따라 움직이는지, 방 상세·방 리스트에서도 시트 위 영역 기준으로 자리 잡는지(`FR-002`, [quickstart.md §4](quickstart.md) 3-1행). T109에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T111 탭 간 진입도 카메라를 선택 핀으로 옮긴다 — spec에서 `EC-030`·`TS-056`을 신설하고 §5 확정 항목을 더했다. `FR-002`의 카메라 이동은 진입점 넷 전부에 걸리는데, 탭 간 요청 소비([contracts/place-detail-main-contract.md §2.3](contracts/place-detail-main-contract.md))가 카메라를 빼먹어 홈 진입에서 마커가 화면 밖에 남았다. 좌표는 핀 상세 응답의 `location`을 쓴다 — `placesByRoomId`는 홈 콜드 진입에서 비어 있다. 함께 `RoomListViewModel`의 자동 카메라 이동(`OnScreenEntered`·`OnLocationPermissionResult`)을 `selectedPinId != null`인 동안 건너뛴다([R-027](research.md#r-027-카메라-write가-둘이면-사용자의-지목이-이긴다), 같은 계약 §2.8). 사용자가 누른 [현재 위치]는 막지 않는다. 함께 고친 문서는 [spec.md](spec.md) `EC-030`·`TS-056`·§5, [quickstart.md §5](quickstart.md) 1-1·1-2행, [contracts/place-detail-main-contract.md §2.2·§2.3·§2.8](contracts/place-detail-main-contract.md), [contracts/place-detail-entry.md §3.2](contracts/place-detail-entry.md), [R-027](research.md#r-027-카메라-write가-둘이면-사용자의-지목이-이긴다), [room-list/contracts/room-list-main-contract.md](../room-list/contracts/room-list-main-contract.md) `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` `docs/specs/place-detail/spec.md` `docs/specs/place-detail/quickstart.md` `docs/specs/place-detail/contracts/` `docs/specs/place-detail/research.md`
- [x] T112 실기기 확인 — 현재 위치와 멀리 떨어진 장소를 홈 카드 덱에서 열었을 때 카메라가 그 장소로 옮겨가 선택 핀이 시트 위 영역의 중앙에 보이는지, 그 뒤 카메라가 현재 위치로 튀지 않는지, 저장 탭 안 진입(마커·장소 카드)과 [현재 위치] 버튼이 그대로인지(`FR-002`·`EC-030`·`TS-056`, [quickstart.md §5](quickstart.md) 1-1·1-2행). T111에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T113 홈에서 들어온 [나가기]는 홈으로 되돌린다 — PRD와 spec을 함께 개정해 `FR-009`·`TS-037`을 재정의하고 `TS-057`·`EC-031`·`EC-032`를 신설했다(홈 예외를 기각하던 근거인 PRD의 "진입 경로와 무관하게"에 홈 예외가 직접 새겨졌다). 예외 조건은 「진입 출처가 홈」 AND 「[저장된 방]으로 방을 바꾼 적이 없다」이고, 방을 바꾸면 소멸해 되돌려도 살아나지 않는다(`TS-057`·`EC-032`). 진입 출처는 요청과 함께 실어 보낸다 — `PlaceDetailRequestHolder.pending`이 `PlaceDetailRequest?`(`pinId` + `PlaceDetailEntryOrigin`)가 되고, 저장 탭은 여는 순간 `returnsToHomeOnClose: Boolean`으로 굳힌다. 홈으로 나갈 때 `selectedRoomId`도 비운다(`EC-031`). 탭 이동은 셸이 한다 — `RoomListSideEffect.NavigateToHome`을 `RoomListRoute` → `roomGraph` 콜백 → `MainNavHost`로 올리며, 구성 변경 때 다시 소비되지 않게 상태가 아니라 SideEffect다. `:feature:home`은 바뀌지 않는다. 함께 고친 문서는 [spec.md](spec.md) `FR-009`·`TS-037`·`TS-057`·`EC-031`·`EC-032`·§5, [quickstart.md §5](quickstart.md) 2·2-1~2-4·4행, [contracts/place-detail-entry.md §3.1·§3.2·§4](contracts/place-detail-entry.md), [contracts/place-detail-main-contract.md §1·§2.1·§2.2·§2.3·§2.6·§2.6.1](contracts/place-detail-main-contract.md), PRD [SCR-006] `core/navigation/src/main/java/team/mino/core/navigation/entry/PlaceDetailRequestHolder.kt` `feature/room/src/main/java/team/mino/feature/room/main/vm/` `feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt` `feature/room/src/main/java/team/mino/feature/room/RoomNavigation.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt` `docs/prd.md` `docs/specs/place-detail/spec.md` `docs/specs/place-detail/quickstart.md` `docs/specs/place-detail/contracts/`
- [x] T114 실기기 확인 — 홈 카드로 들어가 [나가기]·뒤로가기가 홈으로 되돌리고 덱 위치가 보존되는지, 그 직후 저장 탭을 눌렀을 때 방 상세가 아니라 방 리스트가 열리는지, [저장된 방]으로 방을 바꾼 뒤에는 바뀐 방의 방 상세로 나가는지, 저장 탭 안 진입(마커·장소 카드)과 방 상세 [X]는 그대로인지(`FR-009`·`TS-006`·`TS-037`·`TS-057`·`EC-031`·`EC-032`, [quickstart.md §5](quickstart.md) 2·2-1~2-4행). T113에 의존 `docs/specs/place-detail/quickstart.md`

### [SYS-003] 방 선택 시트 — 결함 반영과 한 벌 통합 (US6, room-detail)

「체크된 채 비활성」이 표시로만 있고 입력으로는 없어 이미 저장된 방이 복제 요청에 실리던 것을 막고, 방 상세와 장소 상세가 각자 만든 두 시트를 하나로 합친다. 판정은 두 진입점(방 상세 장소 카드 [⋮] · 장소 상세 액션 행)에서 연 시트가 같고, 이미 저장된 방이 복제 요청에 실리지 않는 것이다(place-detail `TS-032`~`TS-035`·`TS-058`·`EC-019`~`EC-021`, room-detail `EC-004`).

- [x] T115 시트 규칙을 Figma에서 확정하고 문서에 새긴다 — spec 유저 플로우 6의 Figma 링크에 프레임 3종(`2392-128669` peek · `2542-10516` full 4개 · `2392-128693` full 4개 이상)을 더하고, 1단계를 `Full`에서 `Peek`으로 정정했으며(근거였던 `2400-268884`는 섹션 제목이다), `TS-058`을 신설하고 §5에 확정 항목 3건(시트 단계 · 「체크된 채 비활성」 시각 표현 · 토스트 문구·노출 시간)을 더했다. §4 가정의 「누르기 전에 중복 상태를 미리 조회하지 않는다」는 `FR-023`과 어긋나 「버튼의 활성 여부가 저장 상태에 좌우되지 않는다」로 정정했다. 계약에 [§3.4](contracts/place-detail-main-contract.md)를 신설했다 `docs/specs/place-detail/spec.md` `docs/specs/place-detail/contracts/place-detail-main-contract.md`
- [x] T116 「체크된 채 비활성」 슬롯을 연다 — `MinoCheckbox`의 `enabled = false`를 입력 차단 + 43% 불투명도로 바꾸고(`CheckboxTokens.DISABLED_ALPHA`), `MinoRoomCheckBoxCard`·`RoomCardRow`에 `enabled`를 더해 카드 본문 탭까지 함께 잠근다. Figma `2862-175313`의 `Checkbox` 노드가 `opacity 43%`이고 색 토큰은 체크 상태와 같아 비활성용 색을 새로 두지 않았고, 그와 어긋나던 `MinoCheckbox`·`MinoCheckboxColors` KDoc을 고쳤다. [room-picker-sheet-ui.md §2.3](../shared-link-receiver/contracts/room-picker-sheet-ui.md)이 미리 열어 둔 자리이며 `:feature:sharereceiver`는 기본값(`true`)이라 그대로다. T115에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/checkbox/` `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/MinoRoomCheckBoxCard.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcard/RoomCardContent.kt`
- [x] T117 이미 저장된 방을 두 곳에서 막는다(FR-018·FR-022·EC-019·TS-034·TS-058) — `RoomShareSheet`가 `enabled = !room.hasPlace`를 넘겨 카드와 체크박스를 함께 잠그고, `PlaceDetailViewModel.toggleShareRoom`이 `hasPlace`인 방의 토글을 무시한다. T047이 T062로 미뤄 두었고 T062가 `checked` 판정만 옮긴 채 비활성을 빠뜨려, 이미 저장된 방이 `duplicatePin`에 실려 서버가 `409`로 거절하던 결함이다([contracts/place-api.md §3](contracts/place-api.md)). ViewModel 쪽 방어는 UI가 막는다는 전제를 서버 응답으로 확인하지 않기 위해서다. `RoomShareSheet` KDoc의 「`hasPlace`가 이번 라운드에 전부 `false`」를 지우고 모든 방이 저장된 상태의 프리뷰를 더했다. T116에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/component/RoomShareSheet.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/PlaceDetailViewModel.kt`
- [x] T118 공유 완료 토스트를 두 진입점이 나눠 쓰게 한다 — `ShareCompletedToast.kt`에 문구와 3초 노출을 모으고 `RoomDetailRoute`·`PlaceDetailRoute`가 함께 부른다. 문구는 Figma `2542-125820` 실측인 `공유가 완료됐습니다.`로 통일했다. `SnackbarDuration.Short`가 4초라 방 상세의 「띄우고 3초 뒤 거둔다」 패턴을 공용 헬퍼로 옮겼다. 문자열은 시트에 속하므로 `placedetail_share_completed` → `roomshare_completed`로 옮겼다. T115에 의존 `feature/room/src/main/java/team/mino/feature/room/ShareCompletedToast.kt` `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailRoute.kt` `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailRoute.kt` `feature/room/src/main/res/values/strings.xml`
- [x] T119 실기기 확인 — 두 방 중 한 방에만 저장된 장소에서 [다른방에 공유]를 열었을 때 이미 저장된 카드의 체크박스만 흐리고 방 이름·썸네일은 온전한지, 그 카드를 눌러도 아무 일이 없는지, 나머지 방을 골라 공유하면 실패 없이 완료 토스트가 3초 뒤 사라지는지, 방 상세에서 연 같은 시트의 토스트도 같은 문구인지(`FR-018`·`FR-022`·`EC-019`·`TS-033`·`TS-034`·`TS-058`). T117·T118에 의존 `feature/room/`
- [x] T120 두 벌이 각각 다른 절반씩만 Figma를 따르던 상태를 계약에 새긴다 — `detail/RoomSelectSheet`는 `Peek`/`Full` 2단·[새 방 만들기]·체크+비활성을 갖고도 카드·체크박스를 자체 조립했고, `placedetail/RoomShareSheet`는 디자인 시스템 컴포넌트·딤·스크롤바를 갖고도 676dp 1단에 [새 방 만들기]가 없었다. 두 spec은 이미 같은 것을 요구해 고칠 것이 없다. [contracts/place-detail-main-contract.md §3.4.3~§3.4.7](contracts/place-detail-main-contract.md)에 치수·단계 전환·소유 위치·두 진입점·토스트를 모으고, §4·§5에 [새 방 만들기] 인텐트 2종과 SideEffect 1종을 더했다 `docs/specs/place-detail/contracts/place-detail-main-contract.md`
- [x] T121 시트의 자리는 `:core:common:ui`가 아니라 `:feature:room` 모듈 루트다 — 두 사용처가 같은 feature 안이라 [component-asset-placement.md §1.2](../../conventions/component-asset-placement.md)의 「둘 이상의 feature」를 만족하지 않는다. [feature-module.md](../../architecture/feature-module.md)에 한 feature 안의 두 화면이 공유하는 컴포저블 자리가 비어 있어, `:feature:main`의 선례를 규칙으로 올렸다(「모듈 루트 `component/`」 절 신설). 시트가 받는 UiModel도 같은 자리에 둔다 `docs/architecture/feature-module.md` `feature/room/src/main/java/team/mino/feature/room/component/`
- [x] T122 통합 시트를 신설한다 — `Peek`(목록 240)/`Full`(416, 방 5개 이상 448) 2단, 헤더에 [새 방 만들기] 행, 이미 담긴 방은 체크+비활성. 시트 높이는 `목록 영역 + 260dp` 하나로 나온다(헤더 146 · 구분선 12 · 액션 102가 상수). 끄는 것은 손잡이만 받고, `Peek`에서 아래로 끌면 닫힘을 올린다. `placedetail/component/SheetParts.kt`도 두 화면이 함께 보게 되어 `component/`로 옮겼다. T121에 의존 `feature/room/src/main/java/team/mino/feature/room/component/RoomShareSheet.kt` `feature/room/src/main/java/team/mino/feature/room/component/RoomShareItem.kt` `feature/room/src/main/java/team/mino/feature/room/component/SheetParts.kt`
- [x] T123 장소 상세를 통합 시트로 갈아 끼우고 [새 방 만들기]를 배선한다 — `OnShareCreateRoomClick` → `OpenCreateRoomForm` → `PlaceDetailRoute`의 `createRoomResultLauncher` → `OnShareRoomFormResult`. 돌아오면 목록을 다시 받아 새 방을 선택된 상태로 얹는다(`EC-020`) — 방 생성 화면이 방 id 하나만 돌려줘 이름·썸네일 없이는 카드를 세울 수 없다. `RoomFormLauncher`를 ViewModel에 주입해 Route가 쓰는 것은 `RoomDetailViewModel.roomFormLauncher`와 같은 형태다. T122에 의존 `feature/room/src/main/java/team/mino/feature/room/placedetail/vm/` `feature/room/src/main/java/team/mino/feature/room/placedetail/screen/PlaceDetailRoute.kt`
- [x] T124 방 상세를 통합 시트로 갈아 끼우고 「이미 저장된 방」을 실제로 판정한다(room-detail `EC-004`) — 목록 출처를 `observeMyRooms()`에서 `GetRoomPickerRoomsUseCase(place.placeId)`로 바꿨다(그전까지 `alreadySavedRoomIds`가 언제나 빈 집합이었다). 묻는 키가 장소라 `Place`에 `placeId`를 더했다(서버 `Pin.place.id`, 기존 `Place.id`는 `Pin.id`). 선택 상태도 화면 로컬에서 `RoomDetailUiState`로 올렸다. 함께 고친 문서는 [room-detail/spec.md §5](../room-detail/spec.md), [room-detail/data-model.md §1](../room-detail/data-model.md). T122에 의존 `feature/room/src/main/java/team/mino/feature/room/detail/vm/` `feature/room/src/main/java/team/mino/feature/room/detail/screen/` `core/domain/src/main/kotlin/team/mino/core/domain/model/Place.kt`
- [x] T125 같은 엔드포인트를 가리키던 두 갈래를 하나로 모은다 — `RoomPlacesRepository.sharePlaces`를 걷고 방 상세도 `PlaceRepository.duplicatePin`을 쓴다. 그 인터페이스 KDoc이 예고해 둔 정리이며, 딸려서 `PlaceRemoteDataSource.duplicatePin`·`PlaceApiService.duplicatePin`도 사라졌다(`PinApiService` 쪽 한 벌만 남는다). T124에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomPlacesRepository.kt` `core/data/src/main/java/team/mino/core/data/repository/RoomPlacesRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/PlaceRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PlaceRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/network/service/PlaceApiService.kt` `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailViewModel.kt`
- [x] T126 걷어낸 것을 정리한다 — `detail/component/RoomSelectSheet.kt`·`RoomSelectSheetPreview.kt`, `placedetail/component/RoomShareSheet.kt`, `RoomDetailScreen`의 `RoomDetailRoomSelectOverlay`, `RoomDetailUiState.showRoomSelectSheet`·`myRooms`. 문자열도 시트 소유로 옮겼다(`placedetail_share_confirm` → `roomshare_confirm`, `placedetail_room_place_count` → `room_place_count`, 신설 `roomshare_create_room`) `feature/room/src/main/java/team/mino/feature/room/detail/component/` `feature/room/src/main/java/team/mino/feature/room/placedetail/component/RoomShareSheet.kt` `feature/room/src/main/java/team/mino/feature/room/detail/screen/RoomDetailScreen.kt` `feature/room/src/main/java/team/mino/feature/room/detail/vm/RoomDetailUiState.kt` `feature/room/src/main/res/values/strings.xml`
- [x] T127 실기기 확인 — 두 진입점에서 연 시트가 같은 모양인지(`Peek`으로 올라오고, 위로 끌면 펼쳐지고, `Peek`에서 아래로 끌면 닫히는지), 이미 담긴 방이 양쪽 모두에서 체크+비활성인지, [새 방 만들기]로 만든 방이 시트에 선택된 채 나타나는지, 방 상세의 공유가 예전처럼 되는지(place-detail `TS-032`~`TS-035`·`TS-058`·`EC-019`~`EC-021`, room-detail `TS-007`·`EC-004`). T123·T124·T125에 의존 `feature/room/`

### quickstart 실행과 품질 게이트

- [x] T098 잔여 참조 정리를 확인한다 — `placedetail` 모듈·`PlaceDetailLauncher`·`EXTRA_PLACE_DETAIL_PIN_ID`·`PlaceLabel`을 참조하는 코드가 저장소에 없다([quickstart.md §2·§11](quickstart.md)). T087·T088에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T053 [quickstart.md §4~§9](quickstart.md)의 기능 시나리오를 수행한다 — 구조 전환·헤더 닉네임과 코멘트 시각·API 연결·저장된 방 전환을 차례로 확인한다 `docs/specs/place-detail/quickstart.md`
- [x] T064 실 데이터 기준으로 「경과일 초기화 확인」이 진입마다 1회 나가는지, 비행기 모드에서 실패해도 화면이 정상인지 확인한다(FR-026·EC-022·EC-023, [quickstart.md §9](quickstart.md)) `docs/specs/place-detail/quickstart.md`
- [x] T096 회귀 확인 — [quickstart.md §10](quickstart.md)의 6건. 특히 4·5번(넛지 팝업 아래 지도가 하얗게 남던 결함, 공동방 생성 직후 지도)은 T081이 `LocalBottomNavVisibility` 판정식을 직접 건드리므로 반드시 본다. T081에 의존 `docs/specs/place-detail/quickstart.md`
- [x] T097 품질 게이트 — `./gradlew :app:assembleQaDebug`와 `./gradlew :core:domain:test :core:data:test :feature:room:test`, `./gradlew lintDebug -Dorg.gradle.jvmargs="-XX:-TieredCompilation"`(헌법 「품질 게이트」, [quickstart.md §3](quickstart.md)). 기존 `RoomListViewModelTest`가 깨지면 구조 전환이 회귀를 만든 것이다 `core/domain/` `core/data/` `feature/room/` `app/`

---

## 폐기된 작업

UI 라운드에서 완료됐으나 구조 전환([R-017](research.md#r-017-장소-상세를-featureroom에-편입하고-지도를-한-벌만-둔다))과 실 API 연결([R-023](research.md#r-023-fake-repository를-걷어내고-coredata에-실구현을-둔다))로 산출물이 사라진 작업 20건이다. 경로는 작업 당시의 것이다. 정리는 구조 전환 묶음(T071~T087)과 데이터 레이어 묶음이 흡수했고, 남는 잔여물은 T098이 확인한다. 미착수로 사라진 T063(Fake 삭제)은 T087의 모듈 삭제에 흡수되어 기록 없이 지웠으며 번호는 다시 쓰지 않는다.

- [x] T001 [dropped] `settings.gradle.kts`에 `include(":feature:placedetail")`를 더한다 `settings.gradle.kts`
  - **폐기 사유**: 편입으로 진입형 모듈이 사라졌다([R-017](research.md#r-017-장소-상세를-featureroom에-편입하고-지도를-한-벌만-둔다))
  - **조치**: T087이 그 줄을 지웠다
- [x] T002 [dropped] `:feature:placedetail`의 빌드 스크립트를 쓴다 `feature/placedetail/build.gradle.kts`
  - **폐기 사유**: 같음
  - **조치**: T087이 파일을 지웠다
- [x] T003 [dropped] 매니페스트에 `PlaceDetailActivity`를 등록한다 `feature/placedetail/src/main/AndroidManifest.xml`
  - **폐기 사유**: Activity가 폐기됐다
  - **조치**: T087이 파일을 지웠다
- [x] T004 [dropped] `app/build.gradle.kts`에 `implementation(projects.feature.placedetail)`을 더한다 `app/build.gradle.kts`
  - **폐기 사유**: 편입으로 모듈이 사라졌다
  - **조치**: T087이 그 줄을 지웠다
- [x] T005 [dropped] `PlaceDetailLauncher`를 신설하고 `EXTRA_PLACE_DETAIL_PIN_ID`를 더한다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/PlaceDetailLauncher.kt` `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
  - **폐기 사유**: 탭 간 진입을 Route 인자로 나를 수 없어 요청 홀더로 바꿨다([R-018](research.md#r-018-탭-간-진입은-공유-요청-홀더로-배선하고-placedetaillauncher를-폐기한다))
  - **조치**: T072가 `PlaceDetailLauncher.kt`를 지우고 `ExtraTag.kt`에서 상수를 제거했다
- [x] T006 [dropped] `PlaceLabel` 4종 enum을 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/PlaceLabel.kt`
  - **폐기 사유**: spec이 장소 상세의 라벨 노출을 없앴다([R-021](research.md#r-021-장소분류-라벨을-걷어내고-헤더에-등록자-닉네임을-둔다))
  - **조치**: T088이 파일과 `PlaceDetail.label`을 삭제했다
- [x] T011 [dropped] `FakePlaceDetailData`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/fake/`
  - **폐기 사유**: 실 API로 연결했다([R-023](research.md#r-023-fake-repository를-걷어내고-coredata에-실구현을-둔다))
  - **조치**: 모듈 삭제(T087)로 함께 사라졌다. Preview가 쓰던 샘플은 T073~T076 이식 때 `placedetail/screen/` 프리뷰 안으로 옮기거나 `:feature:room`의 Preview 관례에 맞췄다
- [x] T012 [dropped] `FakePlaceRepository`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/fake/`
  - **폐기 사유**: 같음
  - **조치**: 모듈 삭제(T087)로 사라졌다
- [x] T013 [dropped] `FakePlaceCommentRepository`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/fake/`
  - **폐기 사유**: 같음
  - **조치**: 모듈 삭제(T087)로 사라졌다
- [x] T014 [dropped] `PlaceDetailFakeDataModule`을 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/fake/`
  - **폐기 사유**: 같음. 바인딩은 `:core:data`가 갖는다(T060)
  - **조치**: 모듈 삭제(T087)로 사라졌다
- [x] T015 [dropped] `PlaceDetailDestinations.kt`(`PlaceDetailMain(pinId)` Route)를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailDestinations.kt`
  - **폐기 사유**: 별도 Route가 아니라 `RoomMain`의 로컬 상태가 됐다([R-017](research.md#r-017-장소-상세를-featureroom에-편입하고-지도를-한-벌만-둔다))
  - **조치**: T087이 파일을 지웠다
- [x] T016 [dropped] `PlaceDetailActivity`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailActivity.kt`
  - **폐기 사유**: 진입형이 폐기됐다
  - **조치**: T087이 파일을 지웠다. 외부 지도·원문 실행부는 T085가 `MainActivity`로 이식했다
- [x] T017 [dropped] `PlaceDetailShell`을 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailShell.kt`
  - **폐기 사유**: 탭 셸(`MainShell`)이 대신한다
  - **조치**: T087이 파일을 지웠다
- [x] T018 [dropped] `PlaceDetailNavHost`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailNavHost.kt`
  - **폐기 사유**: 목적지가 없어졌다
  - **조치**: T087이 파일을 지웠다
- [x] T019 [dropped] `PlaceDetailLauncherImpl`·`PlaceDetailNavigationModule`을 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/di/`
  - **폐기 사유**: Launcher 계약이 폐기됐다([R-018](research.md#r-018-탭-간-진입은-공유-요청-홀더로-배선하고-placedetaillauncher를-폐기한다))
  - **조치**: T087이 파일을 지웠다
- [x] T025 [dropped] `PlaceDetailMap`(`MinoMap` + 선택 핀)을 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceDetailMap.kt`
  - **폐기 사유**: 지도를 `RoomListMap` 한 벌로 합쳤다([R-025](research.md#r-025-지도와-지도-위-컨트롤을-한-벌로-합친다))
  - **조치**: T074가 이식하지 않았고 모듈과 함께 지워졌다. 선택 핀은 T078이 `RoomListMap`에 흡수했다
- [x] T029 [dropped] `SavedRoomsButton`을 항상 비활성으로 그린다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/SavedRoomsButton.kt`
  - **폐기 사유**: 서버가 `matchedPinId`를 신설해 전환을 구현할 수 있게 됐다([R-020](research.md#r-020-저장된-방-전환fr-023fr-024fr-025을-matchedpinid로-구현한다))
  - **조치**: T074가 이식하지 않았고 모듈과 함께 지워졌다. 대체는 T093·T094
- [x] T030 [dropped] `PlaceDetailActivity`에 `Exit` SideEffect → `finish()`를 배선한다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/PlaceDetailActivity.kt`
  - **폐기 사유**: [나가기]가 화면 종료가 아니라 `selectedPinId = null`이 됐다
  - **조치**: Activity와 함께 지워졌다. 대체는 T081
- [x] T065 [dropped] `CurrentLocationButton`·`PlaceMapControls`를 만든다 `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/CurrentLocationButton.kt` `feature/placedetail/src/main/java/team/mino/feature/placedetail/main/component/PlaceMapControls.kt`
  - **폐기 사유**: `CurrentLocationButton`은 방 리스트·방 상세가 이미 각자 가져 중복이다([R-025](research.md#r-025-지도와-지도-위-컨트롤을-한-벌로-합친다))
  - **조치**: `CurrentLocationButton.kt`는 모듈과 함께 지워졌다. `PlaceMapControls.kt`는 T074가 이식하고 T086이 `RoomListViewModel`에 연결했다
- [x] T070 [dropped] `MainActivity`의 `onNavigateToPlaceDetail`을 `PlaceDetailLauncher` 호출로 바꾼다 `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`
  - **폐기 사유**: Launcher 계약이 폐기됐다([R-018](research.md#r-018-탭-간-진입은-공유-요청-홀더로-배선하고-placedetaillauncher를-폐기한다))
  - **조치**: T084가 `holder.request(pinId)` + 탭 전환으로 바꿨다

---

## 의존성과 실행 순서

- **기반 → 스토리 → 마무리**의 순서다. 셋업 작업(T001~T005)은 모두 폐기돼 셋업 단계가 없다. 기반은 도메인 → 디자인 시스템 → 데이터 레이어 → MVI 계약·화면 골격 순으로 읽는다. 데이터 레이어(T054~T061)는 도메인 계약만 읽어 화면 작업과 파일이 겹치지 않는다.
- **US1~US6**의 첫 작업들(UI 라운드)은 진입형 모듈 `:feature:placedetail`에서 만들어졌고, 마무리의 구조 전환(T071~T087)이 그 파일을 `:feature:room/placedetail/`로 옮긴다. 스토리 단계 안의 뒤쪽 작업 가운데 `:feature:room` 경로를 고치는 것 — US1의 T089, US4의 T100·T091, US6의 T062, US7 전체(T092~T095) — 은 그 이식(T074·T075)과 편입(T079·T086)이 끝난 뒤에 실행한다. 스토리의 작업을 한곳에 모으느라 문서 순서가 이 부분에서만 실행 순서와 어긋난다.
- US4의 시각 표기는 T090 → T099 → T100 → T091 순이다. US6의 T062는 데이터 레이어의 T061에, US7은 T062에 의존한다. US7은 다른 스토리와 독립이다.
- 구조 전환 안에서는 진입 계약(T071·T072) → 화면 이식(T073~T077) → 저장 탭 편입(T078~T083) → 셸·모듈 정리(T084~T087)이며, T087(모듈 삭제)은 반드시 마지막이다. 실기기 검수 반영(T101~T114)과 [SYS-003] 묶음(T115~T127)은 편입과 US7 이후이고, 각 실기기 확인은 바로 앞의 구현 작업에 의존한다.
- 같은 파일을 여러 작업이 이어서 고친다 — `RoomListRoute.kt`(T081→T082→T085→T095→T113), `RoomListViewModel`(T079→T082→T086→T111→T113), `PlaceDetailViewModel`(T075→T100→T062→T092→T117→T123), `PlaceMapControls.kt`(T074→T086→T094→T105), `PlaceDetailSheet.kt`(T074→T101→T107→T109). 이 사슬은 병렬로 나누지 않는다.
- quickstart 실행과 품질 게이트(T098·T053·T064·T096·T097)는 모든 작업 뒤에 한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
