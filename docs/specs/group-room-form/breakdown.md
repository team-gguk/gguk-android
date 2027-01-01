---
version: 2.2.0
status: created
based_on:
  blueprint: { version: 2.2.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 작업 목록: 공동방 생성 및 편집 폼 (Group Room Form)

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

**목적**: 진입형 feature 모듈 `:feature:roomform`을 빌드 그래프에 올린다. 구조의 근거는 [blueprint.md](./blueprint.md) 「구조」, [R-001](research.md#r-001-폼을-어떤-종류의-feature로-두는가).

- [x] T001 `include(":feature:roomform")`을 더한다 `settings.gradle.kts`
- [x] T002 `:feature:roomform`의 빌드 스크립트를 만든다 — `alias(libs.plugins.mino.android.feature)` · `namespace = "team.mino.feature.roomform"` · `testImplementation(libs.kotlinx.coroutines.test)` · `testOptions.unitTests.isReturnDefaultValues = true`(ViewModel이 `SavedStateHandle.toRoute`로 진입 인자를 복원하므로 Bundle 스텁이 필요하다). 구성은 `feature/profile/build.gradle.kts`와 같다 `feature/roomform/build.gradle.kts`
- [x] T003 앱의 진입형 feature 블록에 `implementation(project(":feature:roomform"))`를 더한다 `app/build.gradle.kts`

---

## 2단계: 기반

**목적**: 여섯 스토리가 함께 쓰는 진입 계약, 데이터 레이어, 공용 모듈, 도메인, 폼의 골격. 묶음마다 어느 스토리가 쓰는지 제목에 적는다.

### 진입 계약 (`:core:navigation`) — 모든 스토리

- [x] T004 [P] 진입 인자 2개(`EXTRA_ROOM_FORM_ROOM_ID` · `EXTRA_ROOM_FORM_ONBOARDING`)와 결과 상수 5개(`EXTRA_ROOM_FORM_RESULT_OUTCOME` · `EXTRA_ROOM_FORM_RESULT_ROOM_ID` · `ROOM_FORM_OUTCOME_CREATED` · `ROOM_FORM_OUTCOME_UPDATED` · `ROOM_FORM_OUTCOME_SKIPPED`)를 더한다. 값의 소유자는 [contracts/room-form-launcher.md](./contracts/room-form-launcher.md) §1·§2의 표다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T005 [P] `interface RoomFormLauncher : ActivityLauncher`를 만든다 — US1~US5 전체가 쓴다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomFormLauncher.kt`

### 데이터 레이어 (`:core:data`) — US3, US4

mock 구간에 세운 뒤 실서버로 전환하고([R-024](research.md#r-024-실서버가-붙었다--mock-데이터-레이어를-걷어낸다)) 방 리소스의 DataSource를 합쳤다([R-032](research.md#r-032-방-리소스의-두-datasource를-하나로-합친다)).

- [x] T013 [P] 응답 DTO와 요청 DTO를 만든다. 생성·편집이 요청 타입 하나를 공유한다. 필드는 [contracts/room-api.md](./contracts/room-api.md) §2·§3 `core/data/src/main/java/team/mino/core/data/network/dto/response/RoomResponse.kt` `core/data/src/main/java/team/mino/core/data/network/dto/request/RoomRequest.kt`
- [x] T074 [P] [until:T068] `RoomRequestSerializationTest`를 쓴다 — `NetworkModule`과 같은 `Json` 설정으로 `RoomRequest`를 직렬화해, 설명이 없을 때 `"description": null`이 본문에 실리는지 검증한다(T068의 회귀 방지). mock 구간에는 직렬화가 없어 이 결함이 드러날 수 없었다([R-027](research.md#r-027-patch에서-지운-설명이-서버에-전달되는가) · [blueprint.md](./blueprint.md) §기술 컨텍스트) `core/data/src/test/java/team/mino/core/data/network/dto/RoomRequestSerializationTest.kt`
- [x] T068 `RoomRequest.description`의 기본값 `= null`을 제거한다. `encodeDefaults`가 `false`라 기본값을 두면 설명이 없을 때 필드째 빠지고, PATCH에서 그것은 "건드리지 않았다"로 읽혀 편집에서 지운 설명이 사라진다([R-027](research.md#r-027-patch에서-지운-설명이-서버에-전달되는가) · [contracts/room-api.md](./contracts/room-api.md) §2) `core/data/src/main/java/team/mino/core/data/network/dto/request/RoomRequest.kt`
- [x] T079 [P] [until:T014] `RoomMapperTest`를 쓴다 — `RoomDraft.toRequest()`가 13색을 서버 `enum`과 같은 식별자로 옮기는지, 미선택(`null`)이 `"gray"`로 확정되는지, `RoomResponse.toDomain()`이 모르는 식별자를 `GRAY`로 읽는지 검증한다. `enum` 밖의 값은 서버가 거절하므로 표가 어긋나면 런타임 실패다. 표는 [contracts/room-api.md](./contracts/room-api.md) §4 `core/data/src/test/java/team/mino/core/data/repository/mapper/RoomMapperTest.kt`
- [x] T014 DTO ↔ 도메인 매퍼를 만든다. 색 식별자 표는 [contracts/room-api.md](./contracts/room-api.md) §4가 소유하며, 서버 표현이 바뀌면 고칠 곳은 이 파일 하나다. `description`의 `null`은 `.orEmpty()`로 흡수한다. 이 표는 2026-08-28 배포된 서버 `enum` 13색과 그대로 일치했다([R-030](research.md#r-030-서버-enum-배포로-색-어휘가-확정됐다--grey-판정을-되돌린다)) `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt`
- [x] T016 `internal` 인터페이스 `RoomRemoteDataSource`를 만든다. 실서버 전환에도 바뀌지 않는다. 같은 작업이 함께 낸 `RoomMockRemoteDataSourceImpl.kt`는 폐기됐고 T073이 걷어낸다(「폐기된 작업」의 T015 참고) `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSource.kt`
- [x] T017 `@Binds @Singleton`으로 구현을 인터페이스에 바인딩한다 `core/data/src/main/java/team/mino/core/data/datasource/di/RoomDataSourceModule.kt`
- [x] T018 `RoomRepositoryImpl`을 만든다 — DataSource 호출 + Mapper 변환. DTO가 이 경계를 넘지 않는다. 실서버 전환에도 바뀌지 않는다 `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`
- [x] T019 Repository `@Binds`를 만든다. 바인딩은 구현 소유 모듈이 갖는다([dependency-injection.md](../../conventions/dependency-injection.md)) `core/data/src/main/java/team/mino/core/data/repository/di/RoomRepositoryModule.kt`
- [x] T081 `RoomRemoteDataSource`에 `suspend fun listRooms(): List<RoomSummaryResponse>`를 더한다. 시그니처를 바꾸지 않고 `RoomListRemoteDataSource`에서 그대로 옮겨 온다 — 반환 타입·실패 계약의 소유자는 여전히 `docs/specs/shared-link-receiver/contracts/room-list-api.md` §6이고, 이 작업이 정하는 것은 어느 인터페이스에 놓이는가뿐이다([R-032](research.md#r-032-방-리소스의-두-datasource를-하나로-합친다)) `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSource.kt`
- [x] T070 `MinoResponse.kt`와 [응답 봉투 ADR](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)이 `develop`에 들어왔는지 확인한다 — `feature/158-instagram-share-receive`가 소유하며 이 feature는 만들지 않는다. 2026-08-28 확인 완료: 둘 다 `develop`에 있고 기존 `RoomApiService.listRooms()`가 이미 이 봉투를 벗긴다([R-025](research.md#r-025--data--봉투를-어느-레이어가-벗기는가) · [R-031](research.md#r-031-roomapiservice가-이미-develop에-있다--신규가-아니라-확장이다)) `core/data/src/main/java/team/mino/core/data/network/dto/response/MinoResponse.kt`
- [x] T080 [P] [until:T071] `RoomApiServiceTest`를 확장한다 — 이 파일은 이미 존재하며(경로에 `service/`가 없다) `listRooms()`의 봉투 해제를 덮고 있다. 기존 케이스를 고치지 않고(T084의 판정 근거) Ktor `MockEngine`으로 세 함수의 경로와 봉투 해제를 검증하는 케이스를 더한다 — `{ "data": { … } }`가 `RoomResponse`로 나오는지, `POST`가 `api/v1/rooms`·`PATCH`·`GET`이 `api/v1/rooms/{id}`로 나가는지. `MinoResponse<T>`가 제네릭 `@Serializable`이라 직렬화기 해석은 컴파일에서 드러나지 않는다 `core/data/src/test/java/team/mino/core/data/network/RoomApiServiceTest.kt`
- [x] T071 `RoomApiService`를 확장한다 — 이미 존재하며 `listRooms()`를 갖고 있다(`shared-link-receiver`가 세웠다). `listRooms()`를 지우거나 파일을 새로 쓰지 않는다 — 방 선택 시트(`:feature:sharereceiver`)의 유일한 데이터 경로다([R-031](research.md#r-031-roomapiservice가-이미-develop에-있다--신규가-아니라-확장이다)). `getRoom`·`createRoom`·`updateRoom`을 더하고 기존 형태(`api/v1/rooms` 상대 경로 · `body<MinoResponse<RoomResponse>>().data` 봉투 해제 · 예외를 잡지 않음)를 잇는다. 반환 타입에 `MinoResponse`가 드러나면 안 되고([core/data/README.md](../../../core/data/README.md) §4), `Authorization` 헤더는 `minoIdentityProofPlugin`이 싣는다 `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt`
- [x] T072 `internal` `RoomRemoteDataSourceImpl`을 만든다 — `RoomApiService`를 주입받아 위임만 하고 변환·비즈니스 로직을 두지 않는다([core/data/README.md](../../../core/data/README.md) §5). T081이 더한 `listRooms()`까지 네 함수를 구현한다 `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSourceImpl.kt`
- [x] T073 `@Binds` 대상을 `RoomRemoteDataSourceImpl`로 바꾸고 `RoomMockRemoteDataSourceImpl.kt`와 `mock/RoomMockStore.kt`를 `mock/` 디렉터리째 지운다. 남겨 두는 스위치를 만들지 않는다([R-024](research.md#r-024-실서버가-붙었다--mock-데이터-레이어를-걷어낸다)). `RoomList*` 3파일 삭제는 T082가 한다(사유가 다르다) `core/data/src/main/java/team/mino/core/data/datasource/di/RoomDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/datasource/RoomMockRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/mock/`
- [x] T082 `RoomList*` 3파일을 지운다 — 둘로 갈라 놓았던 유일한 근거("그쪽은 mock, 이쪽은 실서버")가 T073으로 사라졌다([R-032](research.md#r-032-방-리소스의-두-datasource를-하나로-합친다)). `RoomSummaryResponse` · `RoomSummaryMapper` · `RoomSummary` · `RoomType` · `RoomRepository.getRooms()`는 지우지 않는다 — 방 목록의 계약은 `shared-link-receiver`가 소유한 채로 남는다 `core/data/src/main/java/team/mino/core/data/datasource/RoomListRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/RoomListRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/RoomListDataSourceModule.kt`
- [x] T083 `RoomRepositoryImpl`의 생성자 인자를 2개에서 1개로 줄인다(`listRemoteDataSource` 제거). `getRooms()`가 무는 대상만 `remoteDataSource`로 바뀌고 네 함수의 본문과 Mapper 호출은 그대로다. KDoc의 "출처가 함수마다 갈리는 과도기" 문단을 지운다([R-032](research.md#r-032-방-리소스의-두-datasource를-하나로-합친다)) `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt`

### 글자 수와 디자인 시스템 (`:core:common:kotlin`, `:core:design-system`) — US1의 폼, US2의 설명 판정, US3·US4의 진행 표시, US5의 [건너뛰기]

- [x] T020 [P] `MinoTopNavigation`에 우측 텍스트 액션 축을 더한다 — 이미 존재하는 컴포넌트(좌측 뒤로가기 + 중앙 타이틀)이며 [contracts/design-system-additions.md](./contracts/design-system-additions.md) §2의 축 중 우측 슬롯만 비어 있다. 기존 `title`·`modifier`·`onBackClick`을 그대로 두고 우측 액션도 `on<대상>Click` 관례로 더하며, `colors` 파라미터를 열지 않고 `MinoTopNavigationDefaults`를 직접 읽는다. 우측도 `null`이면 그리지 않는다. 프리뷰에 액션 케이스를, 필요한 토큰은 `token/TopNavigationTokens.kt`에 더한다. 노드는 `2314-95336`·`2542-125957` `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/`
- [x] T021 [P] `MinoRoomColor` 12항목 enum을 만든다. 회색·표시 이름·서버 식별자·그리드 배치를 넣지 않는다([방 색상 팔레트 ADR](../../adr/2026-08-14-room-color-palette-in-design-system.md)) `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcolorchip/MinoRoomColor.kt`
- [x] T022 `MinoRoomColorChip.kt`·`MinoRoomColorChipDefaults.kt`·`RoomColorChipPreview.kt`·`token/RoomColorChipTokens.kt`를 만든다 — 칩 한 칸(70×70)만 안다. 채움·테두리는 `AtomicColorToken`의 `<색>60`·`<색>40`을 참조하되 brown 2색만 실측 raw, 선택 상태는 `Modifier.rippleSingleSelectable`로 노출한다. `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcolorchip/`
- [x] T085 [P] [until:T086] `graphemeLength()`의 테스트를 쓴다. 예는 [common-modules.md](./contracts/common-modules.md) §3 `core/common/kotlin/src/test/kotlin/team/mino/core/common/kotlin/util/GraphemeLengthTest.kt`
- [x] T086 `graphemeLength()`를 만든다([common-modules.md](./contracts/common-modules.md) §3, [R-043](research.md)) `core/common/kotlin/src/main/kotlin/team/mino/core/common/kotlin/util/GraphemeLength.kt`
- [x] T087 디자인 시스템이 옮긴 `graphemeLength()`를 쓰게 한다. `:core:common:kotlin` 의존을 더하고 자기 것은 지운다([design-system-additions.md](./contracts/design-system-additions.md) §1) `core/design-system/build.gradle.kts` `core/design-system/src/main/java/team/mino/core/designsystem/util/text/GraphemeLength.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/MaxGraphemeLengthTransformation.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/MinoTextArea.kt`
- [x] T088 `MinoTextArea`에 `enforceMaxLength`를 더하고 상한을 넘긴 프리뷰를 둔다([design-system-additions.md](./contracts/design-system-additions.md) §1) `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/MinoTextArea.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/TextAreaPreview.kt`
- [x] T089 글자 수 ADR에 함수의 자리와 구현, 선택이 된 차단을 반영하고, 모듈 그래프에 `:core:design-system` → `:core:common:kotlin`을 더한다. ADR을 고칠지 새로 쓸지는 [adr/README.md](../../adr/README.md)를 따른다 `docs/adr/` `docs/architecture/modularization.md`
- [x] T090 `MinoButton`과 `ActionAreaAction`에 `loading`을 더하고 프리뷰를 둔다([design-system-additions.md](./contracts/design-system-additions.md) §1) `core/design-system/src/main/java/team/mino/core/designsystem/component/button/MinoButton.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/button/ButtonPreview.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/actionarea/MinoActionArea.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/actionarea/ActionAreaPreview.kt`

### 공용 UI (`:core:common:ui`) — US3·US5의 확인창, US3·US4의 실패 안내, US6의 로그인 안내

- [x] T091 로그인의 private `ConfirmDialog`와 `DialogFrame`을 옮겨 `MinoConfirmDialog`와 `DialogFrame`으로 공개하고 `confirmLoading`과 `dismissOnClickOutside`를 더한다. 로그인과 프로필은 옮긴 것을 쓰며 모양과 동작이 그대로다([common-modules.md](./contracts/common-modules.md) §1, [R-037](research.md), [R-051](research.md)) `core/common/ui/src/main/java/team/mino/core/common/ui/component/dialog/` `feature/login/src/main/java/team/mino/feature/login/main/component/LoginDialog.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileLeaveDialog.kt`
- [x] T092 `MinoSnackbarVisuals`와 `snackbarAnchor()`를 만들고 `MinoScaffold`가 두 줄, 아이콘, 3초, 버튼 위 위치를 지원하게 한다. 다른 스낵바는 그대로다. README의 토스트 표출 규칙을 맞춘다([common-modules.md](./contracts/common-modules.md) §2, [R-048](research.md)) `core/common/ui/src/main/java/team/mino/core/common/ui/scaffold/` `core/common/ui/README.md`
- [x] T093 스낵바 호스트 ADR의 표출 위치에 예외가 생긴 결정을 ADR로 남긴다([R-048](research.md)) `docs/adr/`

### 도메인 (`:core:domain`) — US1·US2의 판정, US3·US4의 저장값

- [x] T006 [P] `RoomColor` enum(12색 + `GRAY`)을 만든다. 선언 순서는 Figma 칩 그리드 순서, `companion object`에 `selectable`([data-model.md](./data-model.md) §1) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomColor.kt`
- [x] T007 [P] `Room` 모델(`id`·`name`·`description`·`color`·`ownerId`)을 만든다. `type`·`inviteCode`·`createdAt`은 두지 않는다([data-model.md](./data-model.md) §1) `core/domain/src/main/kotlin/team/mino/core/domain/model/Room.kt`
- [x] T010 `RoomRepository`(`getRoom`·`createRoom`·`updateRoom` 세 `suspend` 함수)를 만든다. `Result`·`Flow`를 반환하지 않고 실패는 throw다([contracts/room-repository.md](./contracts/room-repository.md) §1) `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt`
- [x] T094 [P] `RoomColor.DEFAULT`를 더하고 "미선택은 회색"이라는 설명을 고친다([data-model.md](./data-model.md) §1) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomColor.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/Room.kt`
- [x] T095 [P] [until:T096] `ValidateRoomNameUseCaseTest`를 새 판정 표로 고친다([room-repository.md](./contracts/room-repository.md) §2) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateRoomNameUseCaseTest.kt`
- [x] T096 이름의 판정에 길이를 더하고 결과를 `Valid`·`Blank`·`Invalid`로 바꾼다([room-repository.md](./contracts/room-repository.md) §2, [R-038](research.md)) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomNameValidation.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateRoomNameUseCase.kt`
- [x] T097 [P] [until:T098] `ValidateRoomDescriptionUseCaseTest`를 쓴다([room-repository.md](./contracts/room-repository.md) §3) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateRoomDescriptionUseCaseTest.kt`
- [x] T098 `RoomDescriptionValidation`과 `ValidateRoomDescriptionUseCase`를 만든다([room-repository.md](./contracts/room-repository.md) §3) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomDescriptionValidation.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateRoomDescriptionUseCase.kt`
- [x] T099 `RoomDraft.color`를 nullable이 아니게 바꾸고 `CreateRoomUseCase`와 그 테스트를 지운다. 지운 UseCase를 가리키는 KDoc과 색이 없는 초안을 쓰던 매퍼 테스트를 맞춘다([R-039](research.md)) `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomDraft.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/CreateRoomUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/CreateRoomUseCaseTest.kt` `core/domain/src/test/kotlin/team/mino/core/domain/fake/FakeRoomRepository.kt` `core/data/src/test/java/team/mino/core/data/repository/mapper/RoomMapperTest.kt`
- [x] T100 방 색상 팔레트 ADR의 "고르지 않으면 회색"이 없어진 결정을 ADR에 반영한다([R-039](research.md)) `docs/adr/`

### feature 골격 (`:feature:roomform`) — 모든 스토리

- [x] T023 [P] 방 썸네일 13종을 WebP로 export한다 — 원본은 디자인 시스템 라이브러리 파일 `hkSOCt4kOfyaVWdxybTicF`의 컴포넌트셋 `16765-22588`(`Room Thumbnail_Empty`), variant 12색 + `my room`(= 회색). 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) §1.3, 포맷·밀도는 [component-asset-placement.md](../../conventions/component-asset-placement.md) §1.1. 이후 에셋은 `:core:common:ui`로 승격됐다(커밋 `2e4c5a2`). 다시 export하지 않는다([R-034](research.md#r-034-방-썸네일-13종과-폴백-컴포넌트가-corecommonui로-올라갔다)) `feature/roomform/src/main/res/drawable-mdpi/` `feature/roomform/src/main/res/drawable-xhdpi/` `feature/roomform/src/main/res/drawable-xxhdpi/`
- [x] T024 `@Serializable internal data class RoomForm(roomId: String?, isOnboarding: Boolean) : Route`를 만든다 `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormDestinations.kt`
- [x] T028 `RoomFormLauncherImpl`과 `RoomFormNavigationModule`을 만든다 — `createIntent`가 `RoomFormActivity`만 지목하고, `@Binds`는 `ActivityRetainedComponent` + `@ActivityRetainedScoped`([contracts/room-form-launcher.md](./contracts/room-form-launcher.md) §4) `feature/roomform/src/main/java/team/mino/feature/roomform/di/RoomFormLauncherImpl.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/di/RoomFormNavigationModule.kt`
- [x] T101 폼을 새로 쓰기 시작한다. 이전 폼의 화면, ViewModel, 확인창, 테스트를 지우고 [data-model.md](./data-model.md) §3의 상태 타입과 [room-form-ui.md](./contracts/room-form-ui.md) §2의 이벤트를 만든다. ViewModel은 라우트에서 모드와 처음 값을 정하는 데까지, Route와 Screen은 제목과 빈 본문을 그리는 데까지 만들어 모듈이 컴파일되게 한다. 문구는 [spec.md](./spec.md)의 UX 규칙과 [room-form-ui.md](./contracts/room-form-ui.md) §4로 새로 채우고 로그인 안내 문구는 둔다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormNavHost.kt` `feature/roomform/src/test/java/team/mino/feature/roomform/form/` `feature/roomform/src/main/res/values/strings.xml`
- [x] T102 Activity, 셸, 그래프를 새로 쓴다. `RoomFormOutcome`을 결과로 옮기는 곳은 Activity 하나이고, `MoveToBackground`를 `moveTaskToBack(true)`로 잇는다. 로그인 판정은 지금의 것을 이어 두고 US6에서 바꾼다([room-form-launcher.md](./contracts/room-form-launcher.md) §2, [room-form-ui.md](./contracts/room-form-ui.md) §3) `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormActivity.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormShell.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormNavHost.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`

---

## 3단계: US1 - 방 정보 입력

**목표**: 이름, 설명, 색을 입력하면 미리보기가 따라오고 이름만 올바르면 버튼이 켜진다. (FR-001~FR-003, FR-005~FR-009, FR-023, FR-025, UX-004, UX-005, UX-007)

**독립 검증**: [quickstart.md](./quickstart.md) S-1과 `RoomFormViewModelTest`의 입력 케이스.

- [x] T038 [P] [US1] `RoomColor` ↔ `MinoRoomColor` ↔ 썸네일 drawable 매핑을 만든다. 도메인 값과 UI 에셋을 잇는 자리는 feature다([방 색상 팔레트 ADR](../../adr/2026-08-14-room-color-palette-in-design-system.md) §결과). `GRAY`는 `my room` 에셋에 대응한다(FR-023·TS-029) `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomColorUiModel.kt`
- [x] T103 [P] [US1] 저장소의 Fake를 새로 쓴다. 조회, 생성, 편집의 성공과 실패, 끝나는 시점을 테스트가 정한다 `feature/roomform/src/test/java/team/mino/feature/roomform/fake/FakeRoomRepository.kt`
- [x] T104 [US1] [until:T105] ViewModel의 입력 테스트를 쓴다. 처음 상태와 빨강, 버튼의 활성, 자르지 않는 입력, 색의 교체를 본다(TS-001~TS-003, TS-005~TS-007, TS-037, TS-044) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [x] T105 [US1] ViewModel이 입력 세 가지를 처리하고 이름을 판정하게 한다([room-form-ui.md](./contracts/room-form-ui.md) §2) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [x] T106 [P] [US1] 미리보기 카드를 새로 쓴다. 입력한 값을 그대로 보이고 비면 안내 문구를 보인다([room-form-ui.md](./contracts/room-form-ui.md) §3) [공동방 만들기](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-460961) [입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-461207) `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomPreviewCard.kt`
- [x] T107 [P] [US1] 색 칩 묶음을 새로 쓴다. 회색이면 아무 칩도 선택하지 않는다([room-form-ui.md](./contracts/room-form-ui.md) §3) [공동방 만들기](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-460961) `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomColorPalette.kt`
- [x] T108 [US1] 폼의 본문과 하단 버튼을 만든다. 입력 영역만 스크롤하고 버튼 영역에 `snackbarAnchor()`를 붙인다([room-form-ui.md](./contracts/room-form-ui.md) §3) [공동방 만들기](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-460961) [입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-461207) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
- [x] T109 [US1] Route가 설명의 `TextFieldState`를 갖고 바뀔 때마다 ViewModel에 보내게 한다([room-form-ui.md](./contracts/room-form-ui.md) §3, [R-042](research.md)) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
- [x] T110 [US1] 처음 상태와 입력을 마친 상태의 프리뷰를 둔다 [공동방 만들기](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-460961) [입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-461207) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`

---

## 4단계: US2 - 입력 오류 고치기

**목표**: 규칙에 어긋난 이름과 설명을 그 칸에서만 알리고, 고칠 때까지 버튼을 막는다. (FR-004, FR-005, FR-007, UX-002)

**독립 검증**: [quickstart.md](./quickstart.md) S-2와 `RoomFormViewModelTest`의 오류 케이스.

- [x] T111 [US2] [until:T112] 오류 테스트를 더한다. 이름이 오류이면 다른 입력을 채워도 버튼이 꺼져 있고, 설명은 31자에서 꺼지고 30자에서 켜진다(TS-004, TS-008~TS-010, TS-048, EC-001) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [x] T112 [US2] ViewModel이 설명을 판정하고 버튼의 활성에 반영하게 한다([data-model.md](./data-model.md) §3) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [x] T113 [US2] 두 칸의 오류 상태와 문구를 그리고 프리뷰를 둔다([room-form-ui.md](./contracts/room-form-ui.md) §3) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`
- [ ] T133 [US2] 키보드가 올라오면 입력 중인 칸과 그 아래 문구가 키보드 위로 보이게 스크롤한다([room-form-ui.md](./contracts/room-form-ui.md) §3) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormShell.kt` `feature/roomform/src/main/AndroidManifest.xml`

---

## 5단계: US3 - 공동방 만들고 다음 화면으로 가기

**목표**: 저장 확인을 거쳐 방을 하나만 만들고 결과를 돌려준다. (FR-010, FR-011, FR-020, UX-001, UX-003, UX-008~UX-011)

**독립 검증**: [quickstart.md](./quickstart.md) S-3과 `RoomFormViewModelTest`의 만들기 케이스. 도착지와 완료 안내는 연 화면의 몫이다([room-form-launcher.md](./contracts/room-form-launcher.md) §3).

- [x] T114 [US3] [until:T115] 만들기 테스트를 더한다. 확인 전에는 요청하지 않음, 앞뒤 공백을 뺀 이름, 연타에도 요청 하나, 1초 전후의 진행 표시, 처리 중의 뒤로가기와 취소 무시, 실패하면 확인창을 닫고 입력을 남김을 본다(TS-012, TS-030, TS-031, TS-047, TS-049, EC-008, EC-009) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [x] T115 [US3] ViewModel이 저장 확인창을 띄우고 닫으며 방을 만들게 한다([room-form-ui.md](./contracts/room-form-ui.md) §2, [R-041](research.md)). 실패 처리는 [error_handling.md](../../conventions/error_handling.md)를 따른다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [x] T116 [US3] 저장 확인창과 진행 표시, 처리 중에 누르기를 막는 층을 그리고 프리뷰를 둔다([room-form-ui.md](./contracts/room-form-ui.md) §3) [저장 확인창](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-462674) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`
- [x] T117 [US3] Route가 실패를 받아 맥락에 맞는 스낵바를 띄우게 한다. 편집의 문구도 함께 고른다([room-form-ui.md](./contracts/room-form-ui.md) §4, [R-049](research.md)) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
- [ ] T134 [US3] [until:T135] 도메인 예외가 아닌 오류의 테스트를 더한다. 만들기와 편집에서 처리 중 상태와 확인창이 풀리고, 입력이 남고, 예외가 공통 오류 통로로 가는 것을 본다([room-form-ui.md](./contracts/room-form-ui.md) §2) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt` `feature/roomform/src/test/java/team/mino/feature/roomform/fake/FakeRoomRepository.kt`
- [ ] T135 [US3] 도메인 예외가 아닌 오류가 나면 ViewModel이 처리 중 상태와 확인창을 풀고 예외를 다시 던지게 한다([error_handling.md](../../conventions/error_handling.md) §6) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`

---

## 6단계: US4 - 방장의 방 편집

**목표**: 지금 값이 채워진 폼에서 고치면 확인창 없이 저장한다. 친구 초대에서 뒤로 온 편집도 같다. (FR-013, FR-015, FR-029~FR-031)

**독립 검증**: [quickstart.md](./quickstart.md) S-4와 `RoomFormViewModelTest`의 편집 케이스. 친구 초대에서 여는 길은 onboarding-flow가 만든 뒤에 기기로 볼 수 있다.

- [x] T118 [US4] [until:T120] 편집 테스트를 더한다. 불러온 값, 실패와 다시 시도, 바뀐 것이 없을 때의 버튼(방 상세와 온보딩), 요청 없이 끝나는 온보딩 재편집, 실패 뒤의 입력, 1자 이름과 회색 방을 본다(TS-018~TS-020, TS-050~TS-052, TS-060, EC-011, EC-014, EC-028, EC-029) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [x] T119 [US4] ViewModel이 편집할 방을 불러와 처음 값을 채우고, 실패하면 다시 시도할 수 있게 한다(FR-013, FR-031) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [x] T120 [US4] ViewModel이 편집을 저장하게 한다. 온보딩의 재편집에서 바뀐 것이 없으면 요청하지 않는다([room-form-ui.md](./contracts/room-form-ui.md) §2, [R-046](research.md)) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [x] T121 [US4] 불러오는 중, 불러오기 실패, 편집의 제목과 버튼, 버튼의 진행 표시를 그리고 프리뷰를 둔다([room-form-ui.md](./contracts/room-form-ui.md) §3) [방 편집](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-463945) [수정 중](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-464807) [수정 실패](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-54985) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`

---

## 7단계: US5 - 만들거나 고치지 않고 나가기

**목표**: 바뀐 내용이 있을 때만 확인하고, 온보딩에서는 [건너뛰기]로만 나간다. (FR-017, FR-018, FR-021, FR-022, FR-024, FR-028, UX-009)

**독립 검증**: [quickstart.md](./quickstart.md) S-5와 S-6의 1~4번, `RoomFormViewModelTest`의 나가기 케이스.

- [ ] T122 [US5] [until:T123] 나가기 테스트를 더한다. 뒤로가기의 판정 순서, 색만 바꾼 경우와 되돌린 경우, 온보딩의 백그라운드 전환, 건너뛰기를 본다(TS-024~TS-026, TS-028, TS-034, TS-035, TS-039~TS-043, TS-053, EC-017, EC-020~EC-024) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [ ] T123 [US5] ViewModel이 뒤로가기, 취소 확인창, 나가기, 건너뛰기를 처리하게 한다([room-form-ui.md](./contracts/room-form-ui.md) §2, [R-047](research.md)) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
- [ ] T124 [US5] Route의 `BackHandler`가 언제나 `BackClicked`를 보내게 한다(EC-015) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
- [ ] T125 [US5] 온보딩의 상단과 취소 확인창 두 가지를 그리고 프리뷰를 둔다([room-form-ui.md](./contracts/room-form-ui.md) §3) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`

---

## 8단계: US6 - 비회원이 공동방 만들기를 누르기

**목표**: 비회원에게는 폼보다 로그인 시트를 먼저 열고, 로그인하면 폼으로 잇는다. (FR-026, FR-027)

**독립 검증**: [quickstart.md](./quickstart.md) S-7과 `RoomFormEntryViewModelTest`.

- [ ] T126 [US6] [until:T127] 진입 판정의 테스트와 세션 Fake를 새로 쓴다. [room-form-ui.md](./contracts/room-form-ui.md) §1의 표와 되살아났을 때 시트를 다시 열지 않는 것을 본다(TS-055, TS-056, TS-058, TS-059, EC-030) `feature/roomform/src/test/java/team/mino/feature/roomform/entry/` `feature/roomform/src/test/java/team/mino/feature/roomform/fake/FakeSessionRepository.kt`
- [ ] T127 [US6] 진입 판정을 새로 쓰고 Activity가 로그인 시트와 결과를 잇게 한다([room-form-ui.md](./contracts/room-form-ui.md) §1, [R-045](research.md)) `feature/roomform/src/main/java/team/mino/feature/roomform/entry/` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormActivity.kt`
- [ ] T128 [US6] 셸이 로그인 안내를 버튼 위에 한 번 띄우게 하고 프리뷰를 둔다([room-form-ui.md](./contracts/room-form-ui.md) §4) [로그인 뒤 폼 - 처음 쓰는 계정](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6904-8941) [로그인 뒤 폼 - 이미 쓰던 계정](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6904-9428) `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormShell.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormNavHost.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업과 확인.

- [x] T078 살아남는 파일 5곳의 KDoc이 가리키는 삭제된 계약 문서(`contracts/room-api-mock.md`와 그 시드)를 [contracts/room-api.md](./contracts/room-api.md) §3·§4로 바꾼다 — T073이 끝나면 그 문서가 없어 링크로 소유자를 지목한다는 규칙이 끊긴다([헌법 원칙 I](../../constitution.md)). `RoomDataSourceModule`의 KDoc은 mock 전제라 문장째 바꾼다. `RoomRepositoryImpl`의 "과도기" 문단은 T083이 지운다(T083 → T078) `core/data/src/main/java/team/mino/core/data/datasource/RoomRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/repository/RoomRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/RoomDataSourceModule.kt` `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
- [x] T067 [P] ADR 승격을 제안한다 — R-006(디자인 시스템 컴포넌트 판정) · R-022(DS 컴포넌트의 글자 수 단위)([blueprint.md](./blueprint.md) §헌법 준수 확인). R-002(mock 데이터 레이어 전략)는 전제("서버가 없다")가 사라져 후보에서 내려갔고([R-024](research.md#r-024-실서버가-붙었다--mock-데이터-레이어를-걷어낸다)), 봉투(R-025)는 승격 대상이 아니라 기존 ADR 준수다 `docs/adr/`
- [x] T084 [quickstart.md](./quickstart.md) §3의 S-10(합병 회귀)을 확인한다 — T081~T083이 합친 경로를 무는 것은 이 폼이 아니라 `:feature:sharereceiver`의 방 선택 시트다. 시트를 열어 ① 방 목록이 그대로 그려지는지 ② 개인방이 최상단인지 ③ S-1로 만든 새 방이 목록에 나타나는지를 본다. 세션 배선 전이면 셋 다 401로 막히므로, 그때는 기존 `RoomApiServiceTest` 케이스가 무수정으로 통과하는지로 대신한다([R-032](research.md#r-032-방-리소스의-두-datasource를-하나로-합친다)) `docs/specs/group-room-form/quickstart.md`
- [ ] T129 쓰지 않게 된 문구와 KDoc을 정리하고 경계를 확인한다. 다른 feature 의존이 없고 `setResult`는 한 곳이며 자체 스낵바 오버레이가 없다 `feature/roomform/`
- [ ] T130 [quickstart.md](./quickstart.md) §2의 명령을 모두 통과시킨다 `docs/specs/group-room-form/quickstart.md`
- [ ] T131 spec의 Figma 노드와 구현을 대조한다. 절차와 제출 형식은 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)를 따른다 `feature/roomform/` `core/common/ui/` `core/design-system/`
- [ ] T132 [quickstart.md](./quickstart.md) §3의 S-1~S-8을 기기로 확인한다. onboarding-flow와 home-deck-exploration의 개정을 기다리는 항목은 미검증으로 보고한다 `docs/specs/group-room-form/quickstart.md`

---

## 폐기된 작업

설계를 다시 쓰면서 폐기한 작업이다. T015만 실서버 전환 때 폐기했다. 코드는 아래의 새 작업이 대신하거나 걷어낸다.

- [x] T015 [dropped] 인메모리 저장소 + 시드(`야호`)를 만든다 `core/data/src/main/java/team/mino/core/data/datasource/mock/RoomMockStore.kt`
  - **폐기 사유**: 서버가 배포되어 인메모리 저장소를 둘 이유가 사라졌다. 같은 이유로 T016이 함께 낸 `RoomMockRemoteDataSourceImpl.kt`도 `RoomRemoteDataSourceImpl`(T072)로 대체됐다. T016 자체는 폐기가 아니다 — 주 산출물인 `RoomRemoteDataSource` 인터페이스는 무변경으로 살아 있다
  - **조치**: T073이 `RoomMockStore.kt`와 `RoomMockRemoteDataSourceImpl.kt`를 지우고 `mock/` 디렉터리를 제거한다. 시드가 사라진 임시 진입점의 편집 조작은 T075가 고친다
- [x] T008 [P] [dropped] `RoomDraft`(`name`·`description`·`color: RoomColor?`, `null` = 미선택)를 만든다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomDraft.kt`
  - **폐기 사유**: 색을 고르지 않은 초안이 없어졌다(R-039)
  - **조치**: T099 작업이 대신한다
- [x] T009 [P] [dropped] `RoomNameValidation` sealed interface(`Valid`·`Blank`·`InvalidCharacter`)를 만든다. 길이 초과는 이 타입에 없다 `core/domain/src/main/kotlin/team/mino/core/domain/model/RoomNameValidation.kt`
  - **폐기 사유**: 이름의 판정이 길이까지 맡고 결과가 바뀌었다(R-038)
  - **조치**: T096 작업이 대신한다
- [x] T012 [P] [until:T011] [dropped] `ValidateRoomNameUseCaseTest`를 쓴다 — [contracts/room-repository.md](./contracts/room-repository.md) §2 표의 다섯 줄 + 숫자만·영문만·경계값(1자·15자) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateRoomNameUseCaseTest.kt`
  - **폐기 사유**: 이름의 판정이 길이까지 맡고 결과가 바뀌었다(R-038)
  - **조치**: T095 작업이 대신한다
- [x] T011 [dropped] `ValidateRoomNameUseCase`를 만든다 — 앞뒤 공백 제거 후 판정, 허용 문자는 한글(완성형·자모)·영문·숫자·공백. 길이를 판정하지 않고 `suspend`가 아니다([contracts/room-repository.md](./contracts/room-repository.md) §2) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateRoomNameUseCase.kt`
  - **폐기 사유**: 이름의 판정이 길이까지 맡고 결과가 바뀌었다(R-038)
  - **조치**: T096 작업이 대신한다
- [x] T025 [dropped] `RoomFormActivity`와 Manifest를 만든다 — extra 2개를 복원해 시작 라우트에 싣고, `onFinish(outcome)`을 [contracts/room-form-launcher.md](./contracts/room-form-launcher.md) §3의 네 갈래 결과로 한 곳에서 매핑해 `setResult` 후 `finish()`한다. Manifest는 `android:exported="false"` `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormActivity.kt` `feature/roomform/src/main/AndroidManifest.xml`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T102 작업이 대신한다
- [x] T026 [dropped] `RoomFormShell`(`MinoScaffold` + `rememberNavController` + `TrackScreenViews`)을 만든다. `startDestination`과 `onFinish`를 그대로 흘려보낸다([feature-module.md](../../architecture/feature-module.md) 4장) `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormShell.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T102 작업이 대신한다
- [x] T027 [dropped] `RoomFormNavHost`(`screen<RoomForm> { RoomFormRoute(onFinish) }`)를 만든다 `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormNavHost.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T102 작업이 대신한다
- [x] T029 [P] [dropped] `RoomFormMode`(`Create`/`Edit(roomId)`)와 `RoomFormDialog`(모달 3종) sealed interface를 만든다([data-model.md](./data-model.md) §4) `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomFormMode.kt` `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomFormDialog.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T030 [dropped] `RoomFormValues`와 `RoomFormUiState`(9개 필드 + 파생 프로퍼티 `canSubmit`·`isBlankForm`·`isChanged`·`needsExitConfirm`)를 만든다. 파생값을 필드로 두지 않는다([data-model.md](./data-model.md) §4) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormUiState.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T031 [P] [dropped] [contracts/room-form-ui.md](./contracts/room-form-ui.md) §2 표의 Intent 10종을 만든다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormIntent.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T032 [P] [dropped] `Finish(outcome)` 하나와 `RoomFormOutcome` 네 갈래를 만든다([contracts/room-form-ui.md](./contracts/room-form-ui.md) §3). 스낵바·화면 전환 SideEffect를 두지 않는다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormSideEffect.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T033 [dropped] `RoomFormViewModel` 골격을 만든다 — `@HiltViewModel` + `MviContainer` + `DomainErrorEmitter` 위임, `init`에서 `savedStateHandle.toRoute<RoomForm>()`로 `mode`·`isOnboarding` 복원, `processIntent`의 `when` 뼈대. 각 분기의 본문은 US1·US3·US4·US5가 채운다([contracts/room-form-ui.md](./contracts/room-form-ui.md) §5) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T034 [P] [dropped] 문자열 리소스를 만든다 — 타이틀 2종(FR-025) · CTA 2종(FR-009) · 모달 3종의 제목과 버튼(FR-020·FR-021·FR-024) · 필드 라벨·placeholder·helper(FR-002·FR-004·FR-005) · `건너뛰기`(FR-017) · 에러 문구. 문구의 소유자는 [spec.md](./spec.md)이며 여기 옮겨 적는 것은 리소스 값뿐이다 `feature/roomform/src/main/res/values/strings.xml`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T101 작업이 대신한다
- [x] T035 [dropped] 폼 진입·결과 수신 배선을 더한다 — `MainActivity`가 `RoomFormLauncher`와 결과 `registerForActivityResult`를 갖고, `MainShell.kt`·`MainNavHost.kt`가 콜백을 관통시키며, placeholder 화면이 생성·온보딩 생성·시드 방 편집 세 버튼과 결과 표시를 노출한다. 기존 Sample 배선과 같은 모양이며 실제 진입점 feature가 생기면 걷어낸다([R-014](research.md#r-014-임시-검증-진입점을-어디에-두는가-재검토됨2026-12-30)) `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/MainShell.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt` `feature/main/src/main/java/team/mino/feature/main/placeholder/screen/MainTabPlaceholderScreen.kt`
  - **폐기 사유**: 임시 진입점은 설계에서 빠졌고 실제 진입점으로 확인한다(R-050)
  - **조치**: 이 feature는 고치지 않는다. 임시 배선은 홈의 결과 처리를 고치는 home-deck-exploration에서 걷어낸다
- [x] T075 [dropped] 편집 조작의 대상을 바꾼다 — mock 시드가 사라져 고정 `roomId`가 없으므로, `SEED_ROOM_ID = "room-1"` 상수와 `onEditSeedRoom` 호출부를 지우고 직전에 생성한 방의 `roomId`로 여는 조작으로 고치며, 방을 한 번도 만들지 않았으면 비활성으로 둔다. 임시 배선이라 계약 문서를 두지 않고, 세션·유저 등록을 여기에 붙이지 않는다([R-014](research.md#r-014-임시-검증-진입점을-어디에-두는가-재검토됨2026-12-30) · [R-028](research.md#r-028-세션유저-등록-선행-조건을-이-feature가-떠안는가-일부-재검토됨2026-12-30)) `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/placeholder/RoomFormEntryPoint.kt` `feature/main/src/main/java/team/mino/feature/main/placeholder/screen/RoomFormEntryPlaceholderScreen.kt`
  - **폐기 사유**: 임시 진입점은 설계에서 빠졌고 실제 진입점으로 확인한다(R-050)
  - **조치**: 이 feature는 고치지 않는다. 임시 배선은 홈의 결과 처리를 고치는 home-deck-exploration에서 걷어낸다
- [x] T036 [P] [US1] [dropped] `RoomRepository`의 Fake를 만든다. 조회·생성·편집의 성공/실패를 테스트가 지정할 수 있게 하고, `FakeProfileRepository`와 같은 자리·같은 모양으로 둔다 `feature/roomform/src/test/java/team/mino/feature/roomform/fake/FakeRoomRepository.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T103 작업이 대신한다
- [x] T037 [US1] [until:T043] [dropped] `RoomFormViewModelTest`를 쓴다 — 빈 폼 CTA 비활성(TS-001) · 이름만 입력해도 활성(TS-002) · 15자 상한에서 16번째 글자가 반영되지 않음(TS-003·EC-002) · 진입 맥락에 따른 타이틀·CTA 라벨 분기(TS-044·TS-037) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T104 작업이 대신한다
- [x] T039 [P] [US1] [dropped] `RoomPreviewCard`(썸네일 + 이름·설명)를 만든다. 값이 비면 안내 문구를 대신 그리고(TS-005), 방 이름이 오류 상태여도 현재 입력값을 그대로 반영한다(EC-007) `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomPreviewCard.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T106 작업이 대신한다
- [x] T040 [US1] [dropped] `RoomColorPalette`를 만든다 — `RoomColor.selectable`을 4열×3행으로 배치하고 단일 선택 규칙(재선택으로 해제되지 않음)을 갖는다. 칩 자체는 배치를 모른다(FR-006·TS-006) `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomColorPalette.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T107 작업이 대신한다
- [x] T041 [US1] [dropped] `RoomFormScreen`을 만든다 — `MinoTopNavigation` · 세로 스크롤 입력 영역(`RoomPreviewCard` → 방 이름 `MinoTextField`(`showClearButton = false`, 카운터 없음) → 방 설명 `MinoTextArea`(`maxLength = 30`, `showCounter = true`) → `RoomColorPalette`) · 하단 고정 `MinoActionArea` CTA. `Scaffold`를 열지 않는다. 구성은 [contracts/room-form-ui.md](./contracts/room-form-ui.md) §1, 스크롤·고정은 UX-005·EC-004 `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T108 작업이 대신한다
- [x] T042 [US1] [dropped] `RoomFormRoute`를 만든다 — state 구독 · 방 설명 `TextFieldState` 소유와 `DescriptionChanged` 전달(지연 연산자를 붙이지 않는다) · `CollectSideEffect`로 `Finish` 수집 후 `onFinish` 호출 · `CollectDomainError` → `LocalSnackbarHostState` · `messageResOf`. 책임 표는 [contracts/room-form-ui.md](./contracts/room-form-ui.md) §4 `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T109 작업이 대신한다
- [x] T043 [US1] [dropped] ViewModel에 입력 처리를 더한다 — `NameChanged`(15자로 자른 뒤 `ValidateRoomNameUseCase` 재실행) · `DescriptionChanged`(그대로 반영) · `ColorSelected`(교체만). 방 이름은 ViewModel이, 방 설명은 `MinoTextArea`가 자른다([contracts/room-form-ui.md](./contracts/room-form-ui.md) §1). 갱신에 비동기 경계를 두지 않는다(SC-002) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T105 작업이 대신한다
- [x] T044 [P] [US1] [dropped] 빈 폼·입력 완료·편집 진입 세 케이스의 프리뷰를 만든다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreenPreview.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T110 작업이 대신한다
- [x] T045 [US2] [until:T046] [dropped] `RoomFormViewModelTest`에 오류 케이스를 더한다 — 오류 상태에서 설명·색상을 채워도 CTA 비활성(TS-009) · 오류 문자를 지우면 CTA 복구(TS-010). 문자 판정 자체는 T012가 소유하므로 여기서는 CTA와의 연결만 검증한다 `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T111 작업이 대신한다
- [x] T046 [US2] [dropped] 방 이름 필드에 오류 표시를 연결한다 — `nameValidation`을 `MinoTextFieldStatus`에 매핑한다. `InvalidCharacter`만 `Negative`이고 `Blank`는 오류로 그리지 않는다([data-model.md](./data-model.md) §2 · TS-001 vs TS-008). helper 문구는 상태에 따라 색만 바뀌고 문자열은 그대로다(UX-002·TS-011) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T113 작업이 대신한다
- [x] T047 [P] [US3] [until:T049] [dropped] `CreateRoomUseCaseTest`를 쓴다 — `color`가 `null`이면 `GRAY`로 확정해 Repository에 넘기고, 값이 있으면 그대로 넘긴다(FR-006·TS-007) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/CreateRoomUseCaseTest.kt`
  - **폐기 사유**: 회색 기본값이 없어져 UseCase를 둘 이유가 사라졌다(R-039)
  - **조치**: T099 작업이 지운다
- [x] T048 [US3] [until:T051] [dropped] `RoomFormViewModelTest`에 생성 케이스를 더한다 — CTA가 방을 만들지 않고 모달만 띄움(TS-030) · 모달 [취소]가 입력값을 유지(TS-031·TS-034) · 입력값 그대로 생성되고 `Finish(Created)` 방출(TS-012) · 제출 중 재클릭이 요청을 늘리지 않음(UX-001·SC-005·EC-008) · 실패 시 입력값 유지 + 도메인 에러 방출, 모달을 다시 열지 않음(UX-003·EC-009) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T114 작업이 대신한다
- [x] T049 [P] [US3] [dropped] `CreateRoomUseCase`를 만든다 — `draft.color`가 `null`이면 `RoomColor.GRAY`로 확정한 뒤 `createRoom` 호출. 회색 기본값은 도메인 규칙이라 ViewModel·Mapper가 아니라 여기 있다([contracts/room-repository.md](./contracts/room-repository.md) §3) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/CreateRoomUseCase.kt`
  - **폐기 사유**: 회색 기본값이 없어져 UseCase를 둘 이유가 사라졌다(R-039)
  - **조치**: T099 작업이 지운다
- [x] T050 [US3] [dropped] 모달 3종 공통 `RoomFormConfirmDialog`를 만든다 — 본문 없이 제목 한 줄 + 버튼 2개이고, 어느 모달인지 모른 채 제목과 라벨만 받는다. 딤 레이어가 하위 터치를 소비하고 바깥 탭·뒤로가기는 `DialogDismissed`로 올라온다(UX-008·UX-009·EC-018) `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomFormConfirmDialog.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T091 작업의 공용 확인창이 대신하고 T101 작업이 지운다
- [x] T051 [US3] [dropped] ViewModel에 생성 제출을 더한다 — `SubmitClicked`(생성이면 `dialog = Save`, `!canSubmit`이면 무시) · `SaveConfirmed`(모달을 닫고 `CreateRoomUseCase` 실행) · `isSubmitting` 게이트 · 성공 시 `Finish(Created(roomId))`. 실패는 `DomainErrorEmitter`로 나가고 코루틴 시작·소비는 [error_handling.md](../../conventions/error_handling.md) §5·§7을 따른다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T115 작업이 대신한다
- [x] T052 [US3] [dropped] `state.dialog != null`일 때의 모달 오버레이를 연결한다 — 저장 확인 모달의 제목·버튼을 T034의 문자열로 채운다. 둘 이상이 동시에 뜨지 않는 것은 단일 슬롯이 보장한다(UX-008) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T116 작업이 대신한다
- [x] T053 [US4] [until:T057] [dropped] `RoomFormViewModelTest`에 편집 케이스를 더한다 — 조회 성공 시 `values`·`initial`이 방의 현재 값으로 채워짐(TS-018) · 이름을 모두 지우면 CTA 비활성(TS-020) · 모달 없이 곧바로 제출되고 `Finish(Updated)` 방출(TS-019) · 아무것도 고치지 않아도 완료 처리(EC-011) · 실패 시 고친 값 유지 + 도메인 에러 방출(EC-014) `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T118 작업이 대신한다
- [x] T054 [US4] [dropped] ViewModel에 편집 진입 로드를 더한다 — `mode`가 `Edit`이면 `getRoom` 실행, `isLoading` 토글, 성공 시 `values`와 `initial`을 함께 채우고, 실패는 State의 `loadError`로 둔다(주 데이터 로드이므로 스낵바가 아니다 — [error_handling.md](../../conventions/error_handling.md) §5). `RetryLoad`로 재시도한다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T119 작업이 대신한다
- [x] T055 [US4] [dropped] Route에 편집 초기값 주입을 더한다 — `initial`이 `null`에서 처음 non-null이 될 때만 `TextFieldState`에 넣는다. 재시도로 다시 채워져도 재주입하지 않고, 프로세스 사망 복원 시에는 `TextFieldState`가 복원한 값이 이긴다([contracts/room-form-ui.md](./contracts/room-form-ui.md) §4) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T109 작업이 대신한다
- [x] T056 [US4] [dropped] 화면에 로딩·로드 실패 표시를 더한다 — `isLoading`이면 로딩, `loadError`가 있으면 에러 화면 + 재시도 버튼(`RetryLoad`) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T121 작업이 대신한다
- [x] T057 [US4] [dropped] ViewModel에 편집 제출을 더한다 — 편집 경로의 `SubmitClicked`는 모달을 거치지 않고 `roomRepository.updateRoom`을 직접 호출한다(전용 UseCase를 두지 않는 근거는 [contracts/room-repository.md](./contracts/room-repository.md) §3). `isSubmitting` 게이트는 생성과 같고, 성공 시 `Finish(Updated(roomId))` `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T120 작업이 대신한다
- [x] T058 [US5] [until:T059] [dropped] `RoomFormViewModelTest`에 이탈 케이스를 더한다 — 빈 생성 폼은 모달 없이 즉시 종료(TS-028·EC-021) · 색상만 골라도 모달(EC-020) · 편집에서 값이 같으면 모달 없음(TS-042·TS-043) · 색상만 바뀌어도 모달(EC-023) · CTA 비활성이어도 값이 다르면 모달(EC-024) · `ExitConfirmed`가 `Finish(Cancelled)`, `SkipClicked`가 `Finish(Skipped)` `feature/roomform/src/test/java/team/mino/feature/roomform/form/vm/RoomFormViewModelTest.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T122 작업이 대신한다
- [x] T059 [US5] [dropped] ViewModel에 이탈·건너뛰기 처리를 더한다 — `BackClicked`(`needsExitConfirm`이면 `dialog = ExitCreate`/`ExitEdit`, 아니면 즉시 `Finish(Cancelled)`) · `ExitConfirmed` · `DialogDismissed`(다른 상태를 건드리지 않는다) · `SkipClicked`(확인 없이 `Finish(Skipped)`). 생성이냐 편집이냐로 모달 종류가 갈린다(FR-021 vs FR-024) `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T123 작업이 대신한다
- [x] T060 [US5] [dropped] Route에 `BackHandler`를 더한다 — 모달이 떠 있으면 `DialogDismissed`가 `BackClicked`보다 먼저다(EC-017). 온보딩이면 항상 켠 채 아무 일도 하지 않아 제스처를 삼킨다(FR-022·TS-026·EC-015) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T124 작업이 대신한다
- [x] T061 [US5] [dropped] 온보딩 chrome을 분기한다 — `isOnboarding`이면 `MinoTopNavigation`의 좌측 뒤로가기를 비우고 우측에 [건너뛰기]를 노출하며, 그 밖의 진입점은 반대다(FR-017·FR-022·TS-023). T020이 더한 우측 액션 축을 쓴다 `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T125 작업이 대신한다
- [x] T062 [US5] [dropped] 모달 오버레이에 이탈 2종 문구를 연결한다 — `ExitCreate`·`ExitEdit`가 서로 다른 제목을 쓰고 확인 버튼이 [나가기]다. 생성용 문구가 편집에서 쓰이지 않는다(TS-039) `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt`
  - **폐기 사유**: 폼을 새로 쓴다
  - **조치**: T125 작업이 대신한다
- [x] T063 [dropped] `./gradlew :app:assembleQaDebug`와 `./gradlew :core:domain:test :feature:roomform:testQaDebugUnitTest`를 실행해 전부 통과시킨다([quickstart.md](./quickstart.md) §2). 로컬 `lintDebug` 데몬 사망은 코드 문제가 아니지만 검증이 수행된 것도 아니다 `docs/specs/group-room-form/quickstart.md`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T130 작업이 다시 확인한다
- [x] T064 [dropped] [quickstart.md](./quickstart.md) §3의 S-1~S-8을 임시 진입점으로 직접 눌러 확인한다 `docs/specs/group-room-form/quickstart.md`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T132 작업이 다시 확인한다
- [x] T065 [dropped] Figma 노드 대조 결과를 `<노드 ID> | 대조: <변수명>=<값> … | <불일치>` 형식으로 제출한다 — 대상은 `2314-95301`·`2314-95339`·`2314-95377`·`2542-125922`·`3798-167701`·`3798-167946`·`3832-213717`. 빌드·테스트 통과를 디자인 일치의 근거로 삼지 않는다([figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) §6) `feature/roomform/`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T131 작업이 다시 확인한다
- [x] T066 [dropped] [contracts/room-form-launcher.md](./contracts/room-form-launcher.md) §5의 세 확인을 수행한다 — `feature/roomform/build.gradle.kts`에 다른 `:feature:*`가 없고, `:feature:roomform` 어디에도 다른 feature의 Launcher 주입이 없으며, `setResult` 호출 지점이 한 곳뿐이다 `feature/roomform/`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T129 작업이 다시 확인한다
- [x] T076 [dropped] `./gradlew :app:assembleQaDebug`와 `./gradlew :core:domain:test :core:data:testQaDebugUnitTest :feature:roomform:testQaDebugUnitTest`를 실행해 전부 통과시킨다 — T063과 같은 확인을 실서버 전환 후에 다시 하는 것이며 `:core:data` 테스트가 새로 들어간다([quickstart.md](./quickstart.md) §2) `docs/specs/group-room-form/quickstart.md`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T130 작업이 다시 확인한다
- [x] T077 [dropped] [quickstart.md](./quickstart.md) §3의 S-1~S-9를 임시 진입점으로 눌러 확인한다 — S-3은 S-1이 만든 방으로 진입하고, S-9는 다섯 항목이 전부 통과해야 하는 확인이다([R-035](research.md#r-035-어긋남이-0건이-됐다--서버가-descriptionname의-상한을-걷어냈다)). 세션·유저 등록이 배선되기 전이면 전부 401로 막히며, 그때는 통과가 아니라 "미검증"으로 기록한다([quickstart.md](./quickstart.md) §1·§4 · [R-028](research.md#r-028-세션유저-등록-선행-조건을-이-feature가-떠안는가-일부-재검토됨2026-12-30)) `docs/specs/group-room-form/quickstart.md`
  - **폐기 사유**: 확인하던 화면과 절차가 바뀌었다
  - **조치**: 조치 불필요. T132 작업이 다시 확인한다

---

## 의존성과 실행 순서

- 셋업 → 기반 → 스토리 → 마무리의 순서다. 셋업, 진입 계약, 데이터 레이어는 이미 끝났고 남은 일은 T085부터다.
- 기반 안에서 글자 수(T086)가 디자인 시스템(T087, T088)과 설명 판정(T098)보다 먼저다. 버튼의 진행 표시(T090)와 공용 UI(T091, T092)는 글자 수와 무관하다.
- 도메인을 바꾸는 T096과 T099부터 골격을 새로 쓰는 T101까지는 `:feature:roomform`과 `:app`이 컴파일되지 않는다. 이 구간을 나눠 병합하지 않는다.
- 공용 확인창과 스낵바(T091~T093)는 스플래시와 온보딩도 기다리므로 맨 먼저 별도의 PR로 `develop`에 넣는다([R-051](research.md)). `ProfileLeaveDialog.kt`는 `develop`에만 있으니 시작하기 전에 `develop`을 이 브랜치에 병합한다.
- ADR을 고치는 T089, T093, T100은 바로 앞의 코드 변경과 같은 변경에 담는다.
- US1이 폼의 화면을 만들고 나머지가 그 위에 얹힌다. US2는 US1에, US3은 US1에, US4는 US3의 저장 처리에, US5는 US3의 확인창에 기댄다. US6은 기반만 있으면 시작할 수 있으나 안내를 확인하려면 US1이 있어야 한다.
- US1~US5는 `RoomFormViewModel.kt`, `RoomFormScreen.kt`, `RoomFormViewModelTest.kt`를 차례로 넓히므로 나란히 진행하지 않는다.
- T133~T135는 US2와 US3을 구현한 뒤에 더했다. US5가 시스템 뒤로가기까지 막으므로(T124) T135를 그 전에 끝낸다. T133과 T128은 `RoomFormShell.kt`를 함께 고치므로 나란히 진행하지 않는다.
- 친구 초대에서 폼을 다시 여는 길(FR-029)과 홈의 보는 방 전환(FR-011)은 onboarding-flow와 home-deck-exploration이 만든다. 이 목록의 작업은 그것을 기다리지 않고 끝낼 수 있고, 기기 확인만 남는다. 온보딩은 반대로 이 목록의 뒤로가기(FR-022)와 재편집(FR-029)이 `develop`에 들어간 뒤에 구현한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
