---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 공동방 생성 및 편집 폼 (Group Room Form)

## 요약

생성 진입점 7개와 편집 진입점 1개가 하나의 폼을 함께 쓴다(FR-001). 폼은 방 이름·방 설명·대표 색상을 받고, 입력을 상단 미리보기 카드에 즉시 반영한다(FR-008·UX-007). 방 이름이 오류 없이 채워질 때만 CTA를 연다(FR-007). 생성은 저장 확인 모달을 거치고(FR-020), 이탈은 입력이나 변경이 있을 때만 확인 모달을 띄운다(FR-021·FR-024). 온보딩 진입은 뒤로가기를 막고 [건너뛰기]만 준다(FR-017·FR-022).

이 화면은 **진입형 feature 모듈 `:feature:roomform`** 이다([R-001](./research.md)). 다른 feature는 `:core:navigation`의 `RoomFormLauncher`로 폼을 연다. 진입 인자는 편집 대상 `roomId`와 온보딩 여부 둘뿐이다. **폼은 도착점을 모른다.** 무슨 일이 일어났는지(생성됨·편집됨·건너뜀·이탈)와 `roomId`만 Activity 결과로 돌려준다. 어디로 갈지와 완료 스낵바는 폼을 연 진입점 feature가 정한다([R-004](./research.md), [R-036](./research.md)). 데이터는 꾹 서버의 `POST /api/v1/rooms`·`PATCH /api/v1/rooms/{roomId}`·`GET /api/v1/rooms/{roomId}`를 부르고 로컬 캐시를 두지 않는다([R-024](./research.md)). 미선택 색을 회색으로 확정하는 것은 `CreateRoomUseCase`다([R-010](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(Adoptium, `gradle/libs.versions.toml`의 `jdk`·`build-logic/.../BuildJvm.kt`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5(type-safe Route), Hilt 2.59.2, Ktor 3.3.0(client·ContentNegotiation), kotlinx-serialization 1.9.0, Coroutines 1.10.2. `:feature:roomform`은 `mino.android.feature` 컨벤션 플러그인으로 구성하며, 이 플러그인이 `:core:navigation`·`:core:domain`·`:core:design-system`·`:core:common:ui`·`:core:error-handling` 등을 붙인다(`build-logic/convention/src/main/kotlin/AndroidFeatureConventionPlugin.kt`). `:core:data`는 의존하지 않는다. 새 외부 라이브러리는 없다
- **저장소**: 꾹 서버(`https://api.gguk.org`)뿐이다. DataStore·DB·인메모리 캐시를 두지 않는다. 폼은 열 때 한 번 읽고 저장할 때 한 번 쓴다. 응답 봉투 `MinoResponse<T>`는 `RoomApiService`가 벗긴다([ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md), [R-025](./research.md))
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트만 돌린다. Compose UI 테스트는 두지 않는다. `:feature:roomform`은 `testOptions.unitTests.isReturnDefaultValues = true`로 ViewModel을 생성하고(`SavedStateHandle.toRoute`가 `Bundle`을 거친다), `:core:data`의 원격 경로는 `ktor-client-mock`으로 검증한다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:roomform`은 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-002(한 글자도 뒤처지지 않는 반영)는 프레임 예산이 아니라 동기 상태 갱신으로 만족한다. 입력·판정·미리보기 반영 사이에 비동기 경계를 두지 않고, 방 설명 버퍼에서 ViewModel로 가는 경로에 지연 연산자(`debounce`·`sample` 등)를 끼우지 않는다. SC-003(상한 초과·허용 외 문자 저장 0건)은 상한을 판정이 아니라 입력 차단으로 거는 것으로 만족한다. 서버는 길이를 보지 않으므로 15자·30자 상한의 수문장은 클라이언트뿐이다([R-009](./research.md), [R-035](./research.md)). SC-005(중복 생성 0건)는 `isSubmitting` 가드로 만족한다([R-012](./research.md)). 오프라인 저장과 재시도 큐는 다루지 않는다(spec §4). 실기기 시나리오는 익명 세션과 유저 등록이 앞서 끝나 있어야 돈다([R-028](./research.md), [quickstart.md](./quickstart.md) §1)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약(모듈 골격, 전환, 에러 처리, 토큰 판정, 에셋 배치)은 링크로만 가리킨다. 값마다 정의하는 곳이 하나다. 색 식별자 13행 표는 `RoomMapper`만 갖고([R-018](./research.md)), 도메인 색과 팔레트의 대응은 `RoomColorUiModel.kt`의 `RoomColor.chip`만 갖는다. 결과 값 문자열은 `ExtraTag.kt`의 `ROOM_FORM_OUTCOME_*`가 폼과 호출자에게 함께 준다. 모달의 제목·버튼 라벨은 `RoomFormDialog`가 리소스로 든다. 방 이름 상한은 `RoomFormViewModel.NAME_MAX_LENGTH`, 방 설명 상한은 `MinoTextArea`의 `maxLength` 하나다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:roomform`은 `:core:domain`·`:core:design-system`·`:core:common:ui`·`:core:navigation`만 쓰고 `:core:data`와 다른 feature를 모른다. 진입점 feature(`:feature:onboarding`·`:feature:room`·`:feature:main`)는 `RoomFormLauncher` 계약으로만 폼을 열고 이 모듈을 의존하지 않는다. `:core:domain`의 `Room`·`RoomColor`·`RoomDraft`·`RoomNameValidation`은 순수 Kotlin이다. `:core:design-system`의 `MinoRoomColor`는 도메인을 모르고, 둘의 대응은 양쪽을 다 아는 feature가 맡는다([ADR 2026-08-14](../../adr/2026-08-14-room-color-palette-in-design-system.md)). 바인딩은 구현을 가진 모듈의 `di/`에 둔다(`RoomFormNavigationModule`, `RoomDataSourceModule`, `RoomRepositoryModule`) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-036에 있고, 뒤집힌 결정은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘는 결정은 ADR이 기록한다. 방 색상 팔레트 소유([ADR 2026-08-14](../../adr/2026-08-14-room-color-palette-in-design-system.md)), 래스터 이미지 배치([ADR 2026-08-19](../../adr/2026-08-19-raster-image-placement-and-format.md)), 글자 수 단위([ADR 2026-08-25](../../adr/2026-08-25-grapheme-count-for-text-input.md)), 응답 봉투 해제([ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md))다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 도착점 이동·완료 스낵바·[편집] 노출 제어·다른 화면 반영(FR-011·FR-012·FR-014·FR-015·FR-016·FR-019, UX-006)은 spec이 요구하지만 그 화면을 다른 spec이 소유한다. 이 설계는 결과 계약까지만 맡고 진입점 쪽 처리는 전제로만 적는다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(네트워크, HTTP, 인증)는 `MinoDomainException`으로 올라온다. 편집 진입 조회 실패는 주 데이터라 `RoomFormUiState.loadError`로 화면 전체를 바꾸고, 제출 실패는 일회성이라 `DomainErrorEmitter`로 스낵바에 보낸다. 소비는 `launchSafely`·`runCatchingDomain`·`onDomainFailure`만 쓴다. 문구 선택(`messageResOf`)은 `else` 없는 전수 `when`이다. 규약의 출처는 [error_handling.md](../../conventions/error_handling.md)다 |

## 구조

```text
core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
├── RoomFormLauncher.kt                # interface RoomFormLauncher : ActivityLauncher
└── ExtraTag.kt                        # EXTRA_ROOM_FORM_ROOM_ID·_ONBOARDING·_RESULT_OUTCOME·_RESULT_ROOM_ID,
                                       # ROOM_FORM_OUTCOME_CREATED·_UPDATED·_SKIPPED

feature/roomform/
├── build.gradle.kts                   # mino.android.feature + isReturnDefaultValues + coroutines-test
└── src/
    ├── main/
    │   ├── AndroidManifest.xml        # RoomFormActivity
    │   ├── java/team/mino/feature/roomform/
    │   │   ├── RoomFormActivity.kt
    │   │   ├── RoomFormShell.kt
    │   │   ├── RoomFormNavHost.kt
    │   │   ├── RoomFormDestinations.kt          # RoomForm(roomId: String?, isOnboarding: Boolean)
    │   │   ├── di/
    │   │   │   ├── RoomFormLauncherImpl.kt
    │   │   │   └── RoomFormNavigationModule.kt
    │   │   └── form/
    │   │       ├── component/RoomPreviewCard.kt
    │   │       ├── component/RoomColorPalette.kt
    │   │       ├── component/RoomFormConfirmDialog.kt
    │   │       ├── model/RoomFormMode.kt
    │   │       ├── model/RoomFormDialog.kt
    │   │       ├── model/RoomColorUiModel.kt    # RoomColor.chip
    │   │       ├── screen/RoomFormRoute.kt
    │   │       ├── screen/RoomFormScreen.kt
    │   │       ├── screen/RoomFormScreenPreview.kt
    │   │       └── vm/
    │   │           ├── RoomFormIntent.kt
    │   │           ├── RoomFormSideEffect.kt    # + RoomFormOutcome
    │   │           ├── RoomFormUiState.kt       # + RoomFormValues
    │   │           └── RoomFormViewModel.kt
    │   └── res/values/strings.xml
    └── test/java/team/mino/feature/roomform/
        ├── fake/FakeRoomRepository.kt
        └── form/vm/RoomFormViewModelTest.kt

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/Room.kt
│   ├── model/RoomColor.kt             # 12색 + GRAY, selectable
│   ├── model/RoomDraft.kt
│   ├── model/RoomNameValidation.kt
│   ├── repository/RoomRepository.kt   # 이 feature는 getRoom·createRoom·updateRoom만 쓴다
│   ├── usecase/ValidateRoomNameUseCase.kt
│   └── usecase/CreateRoomUseCase.kt
└── test/kotlin/team/mino/core/domain/
    ├── fake/FakeRoomRepository.kt
    ├── usecase/ValidateRoomNameUseCaseTest.kt
    └── usecase/CreateRoomUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── network/service/RoomApiService.kt         # room 리소스 엔드포인트의 단일 소유자
│   ├── network/dto/request/RoomRequest.kt        # 생성·편집 공용
│   ├── network/dto/response/RoomResponse.kt
│   ├── network/dto/response/MinoResponse.kt      # 봉투 ADR 소유
│   ├── datasource/RoomRemoteDataSource.kt(+Impl)
│   ├── datasource/di/RoomDataSourceModule.kt
│   ├── repository/RoomRepositoryImpl.kt
│   ├── repository/di/RoomRepositoryModule.kt
│   └── repository/mapper/RoomMapper.kt           # 색 식별자 13행 표
└── test/java/team/mino/core/data/
    ├── network/RoomApiServiceTest.kt
    ├── network/dto/RoomRequestSerializationTest.kt
    ├── datasource/FakeRoomRemoteDataSource.kt
    ├── repository/RoomRepositoryImplTest.kt
    └── repository/mapper/RoomMapperTest.kt

core/design-system/src/main/java/team/mino/core/designsystem/
├── component/topnavigation/           # MinoTopNavigation·Defaults·token
├── component/roomcolorchip/           # MinoRoomColor(12종)·MinoRoomColorChip·Defaults·token
├── component/textinput/               # MinoTextField·MinoTextArea·MaxGraphemeLengthTransformation
├── component/actionarea/              # MinoActionArea
└── util/text/GraphemeLength.kt

core/common/ui/src/main/
├── java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt
└── res/drawable-{mdpi,xhdpi,xxhdpi}/room_thumbnail_*.webp   # 12색 + gray

settings.gradle.kts · app/build.gradle.kts   # :feature:roomform 등록
```

**구조 결정**: 폼은 탭 셸에 들어가는 화면이 아니다. 온보딩·방 리스트·방 상세·장소 상세·홈이 Activity로 여는 독립 화면이고, 호출자에게 결과를 돌려줘야 한다(FR-011·FR-019). 그래서 **진입형 feature**로 두고 `RoomFormActivity`·`RoomFormShell`·`RoomFormNavHost`·`di/`(Launcher) 골격을 모두 갖는다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). 화면이 하나여도 NavHost를 둔다. 진입 인자 복원(`toRoute<RoomForm>`)과 화면 조회 로깅이 NavHost에 딸려 오기 때문이다. feature 사이의 전환은 [feature-navigation.md](../../architecture/feature-navigation.md)를 따른다. 데이터 계층은 리소스(`room`)를 단위로 묶는다. 방 엔드포인트는 기존 `RoomApiService` 하나가 맡고, DataSource도 `RoomRemoteDataSource` 하나다([R-031](./research.md), [R-032](./research.md), [core/data/README.md](../../../core/data/README.md)). UI 자산의 소속은 [component-asset-placement.md](../../conventions/component-asset-placement.md)가 정한다. 상단 내비게이션과 색 칩은 Figma 디자인 시스템 컴포넌트라 `:core:design-system`이 소유한다([R-007](./research.md), [ADR 2026-08-14](../../adr/2026-08-14-room-color-palette-in-design-system.md)). 확인 모달과 미리보기 카드는 컴포넌트셋이 아니라 이 feature가 갖는다([R-006](./research.md), [R-008](./research.md)). 방 썸네일 13장과 폴백 컴포넌트는 두 번째 사용처가 생겨 `:core:common:ui`로 올라가 있다([R-034](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `RoomFormLauncher` · `EXTRA_ROOM_FORM_*` · `ROOM_FORM_OUTCOME_*` | `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/RoomFormLauncher.kt` · `ExtraTag.kt` | 다른 feature가 폼을 여는 유일한 계약이다. 진입 인자는 `EXTRA_ROOM_FORM_ROOM_ID`(있으면 편집)와 `EXTRA_ROOM_FORM_ONBOARDING` 둘이다. 진입점을 식별하는 인자는 없다. 결과는 `RESULT_OK` + `EXTRA_ROOM_FORM_RESULT_OUTCOME`(`created`·`updated`·`skipped`)·`EXTRA_ROOM_FORM_RESULT_ROOM_ID`, 또는 extra 없는 `RESULT_CANCELED`(이탈)다([launcher 계약](./contracts/room-form-launcher.md)) | FR-001, FR-011, FR-013, FR-015, FR-017, FR-018, FR-019, FR-022 |
| `RoomFormLauncherImpl` · `RoomFormNavigationModule` | `feature/roomform/src/main/java/team/mino/feature/roomform/di/` | `RoomFormActivity`를 여는 Intent를 만든다. `ActivityRetainedComponent`에 `@Binds`로 바인딩한다([dependency-injection.md](../../conventions/dependency-injection.md)) | FR-001 |
| `RoomFormActivity` | `feature/roomform/src/main/java/team/mino/feature/roomform/RoomFormActivity.kt` | extra를 해석하지 않고 시작 라우트 `RoomForm(roomId, isOnboarding)`에 두 인자를 모두 명시해 싣는다. `RoomFormOutcome`을 결과 코드와 extra로 옮기는 `finishWith`가 `setResult`의 유일한 호출처다 | FR-011, FR-015, FR-017, FR-018, FR-019 |
| `RoomFormShell` · `RoomFormNavHost` · `RoomForm` | `feature/roomform/src/main/java/team/mino/feature/roomform/` | `MinoScaffold`를 열어 스낵바 호스트와 인셋을 맡고 `TrackScreenViews`로 화면 조회를 기록한다. 그래프는 `RoomForm` 화면 하나다. `RoomForm`의 두 인자는 테스트에서 ViewModel을 만들기 위해 기본값을 갖는다 | FR-001 |
| `RoomFormMode` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomFormMode.kt` | `Create` / `Edit(roomId)`. 타이틀·CTA 라벨·저장 확인 모달의 유무·이탈 모달의 종류가 이 값으로 갈린다 | FR-009, FR-013, FR-020, FR-025 |
| `RoomFormDialog` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/model/RoomFormDialog.kt` | `Save`·`ExitCreate`·`ExitEdit` 세 값이 각자 제목과 확인 라벨 리소스를 든다. 상태에는 한 슬롯(`dialog: RoomFormDialog?`)으로만 들어가 둘이 동시에 뜰 수 없다([R-011](./research.md)) | FR-020, FR-021, FR-024, UX-008 |
| `RoomFormUiState` · `RoomFormValues` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormUiState.kt` | 필드는 `mode`·`isOnboarding`·`values`·`initial`·`nameValidation`·`isLoading`·`isSubmitting`·`loadError`·`dialog`다. `values.color == null`은 "고르지 않음"이다. 판정은 파생 값으로 둔다. `canSubmit = Valid && !isSubmitting`, `isBlankForm`, `isChanged = initial != null && initial != values`, `needsExitConfirm`(생성은 `!isBlankForm`, 편집은 `isChanged`)이다([R-013](./research.md), [data-model.md](./data-model.md) §4) | FR-007, FR-021, FR-024, UX-001 |
| `RoomFormIntent` · `RoomFormSideEffect` · `RoomFormOutcome` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/` | 인텐트는 `NameChanged`·`DescriptionChanged`·`ColorSelected`·`SubmitClicked`·`SaveConfirmed`·`BackClicked`·`ExitConfirmed`·`DialogDismissed`·`SkipClicked`·`RetryLoad`다. 사이드 이펙트는 `Finish(outcome)` 하나이고, 결과는 `Created(roomId)`·`Updated(roomId)`·`Skipped`·`Cancelled`다. 스낵바와 화면 전환은 사이드 이펙트로 내지 않는다([screen 계약](./contracts/room-form-ui.md)) | FR-011, FR-017, FR-018, UX-009 |
| `RoomFormViewModel` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt` | ① 라우트에서 모드와 온보딩 여부를 복원하고, 편집이면 `getRoom`으로 `values`와 `initial`을 같은 값으로 채우며 이름 판정도 함께 받는다. 이미 채운 폼은 다시 불러오지 않는다([R-005](./research.md)). ② 방 이름은 `take(NAME_MAX_LENGTH = 15)`로 자른 값으로 판정한다([R-009](./research.md)). 방 설명은 받은 값을 그대로 반영한다. ③ 색은 교체만 하고 해제하지 않는다. ④ CTA는 생성이면 `Save` 모달을 띄우고 편집이면 곧바로 `updateRoom`을 부른다. 생성은 `SaveConfirmed`에서 모달을 닫으며 `isSubmitting`을 켜고 `CreateRoomUseCase`를 부른다. 두 경로 모두 `canSubmit`이 재진입을 막는다([R-012](./research.md)). ⑤ 뒤로가기는 `needsExitConfirm`이 거짓이면 곧바로 `Cancelled`로 끝내고, 참이면 모드에 맞는 이탈 모달을 띄운다. ⑥ `toDraft`가 이름의 앞뒤 공백을 떼고, 미선택 색은 `null` 그대로 넘긴다. ⑦ 제출 실패는 `emitDomainError`로 보내고 `isSubmitting`만 되돌린다 | FR-002, FR-003, FR-004, FR-006, FR-007, FR-010, FR-013, FR-015, FR-017, FR-018, FR-020, FR-021, FR-024, UX-001, UX-003, UX-004 |
| `RoomFormRoute` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormRoute.kt` | 상태를 구독하고 인텐트를 넘긴다. 방 설명의 `TextFieldState`를 소유하고 `snapshotFlow`로 변화를 지연 없이 `DescriptionChanged`에 옮긴다. 편집 조회값은 처음 한 번만 버퍼에 넣는다(`rememberSaveable` 표시)([R-019](./research.md)). `BackHandler`는 늘 켜 두고 모달이 있으면 `DialogDismissed`, 온보딩이면 삼키고, 그 밖이면 `BackClicked`로 보낸다. `Finish`를 받으면 `onFinish`를 부른다. 제출 실패는 `CollectDomainError`로 받아 셸의 스낵바에 띄운다 | FR-005, FR-013, FR-018, FR-022, UX-003, UX-007, UX-009 |
| `RoomFormScreen` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/screen/RoomFormScreen.kt` | 상단 내비게이션 아래에 폼·로딩·로드 실패 중 하나를 그린다. 온보딩이면 `onBackClick = null`과 [건너뛰기] 액션을, 그 밖이면 뒤로가기만 준다. 폼은 위에서 아래로 미리보기 카드, 방 이름(`MinoTextField`, `required`, 카운터 없음, helper 한 줄), 방 설명(`MinoTextArea`, `maxLength = 30`), 색 섹션이다. 입력 영역만 스크롤하고 `MinoActionArea`(`sticky`)는 하단에 겹쳐 고정하며, 그 높이만큼 스크롤 하단 여백을 되먹인다. 이름 판정은 `InvalidCharacter`만 `Negative`로 옮긴다([R-015](./research.md), [R-016](./research.md)) | FR-001, FR-002, FR-003, FR-004, FR-005, FR-009, FR-013, FR-017, FR-022, FR-025, UX-002, UX-004, UX-005 |
| `RoomPreviewCard` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomPreviewCard.kt` | 세 입력값만 받아 그린다. 판정 결과는 받지 않아 오류 상태의 이름도 그대로 보인다. 썸네일은 `RoomThumbnailFallback(color?.chip)`이고 `null`이면 회색 썸네일이다([R-008](./research.md), [R-017](./research.md)) | FR-008, FR-023, UX-007 |
| `RoomColorPalette` · `RoomColor.chip` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomColorPalette.kt` · `form/model/RoomColorUiModel.kt` | 12색 칩을 3행 × 4열에 놓고 `selectableGroup`으로 단일 선택을 알린다. 이미 고른 칩을 다시 눌러도 같은 색을 올려보낸다. `RoomColor.chip`은 도메인 색과 `MinoRoomColor`를 전수 `when`으로 대응시키고 `GRAY`는 `null`이다 | FR-006, FR-023 |
| `RoomFormConfirmDialog` | `feature/roomform/src/main/java/team/mino/feature/roomform/form/component/RoomFormConfirmDialog.kt` | 세 모달이 함께 쓰는 컴포저블이다. 제목 한 줄과 [취소]·확인 버튼 둘, 본문 없음. 자기 창에 딤을 깔아 뒤의 폼 입력을 막는다. 바깥 탭과 창 위의 뒤로가기는 `onDismiss`로 돌려준다([R-006](./research.md)) | FR-020, FR-021, FR-024, UX-008, UX-009 |
| 문자열 리소스 | `feature/roomform/src/main/res/values/strings.xml` | 타이틀 2종, [건너뛰기], 라벨, 플레이스홀더(`방 이름을 입력해 주세요.`·`어떤 장소들을 모으는 방인가요?`), helper `한글·영문·숫자만 입력 가능해요. (공백 포함 15자 이내)`, CTA 2종, 모달 제목 3종과 버튼, 저장 실패·재시도 문구 | FR-002, FR-004, FR-005, FR-009, FR-017, FR-020, FR-021, FR-024, FR-025 |
| `Room` · `RoomColor` · `RoomDraft` · `RoomNameValidation` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | 이 feature가 읽는 `Room` 필드는 `id`·`name`·`description`·`color`다. `RoomColor`는 12색과 `GRAY` 13항목이고 `selectable`은 `GRAY`를 뺀 12색이다. `RoomDraft(name, description, color: RoomColor?)`는 앞뒤 공백을 뗀 이름을 싣는다. `RoomNameValidation`은 `Valid`·`Blank`·`InvalidCharacter`이고 길이 초과는 없다([data-model.md](./data-model.md) §2) | FR-002, FR-004, FR-006, FR-010, FR-023 |
| `ValidateRoomNameUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateRoomNameUseCase.kt` | `invoke(rawName): RoomNameValidation`. 앞뒤 공백을 뗀 값이 비었으면 `Blank`, `[가-힣ㄱ-ㅣa-zA-Z0-9 ]+`에 맞으면 `Valid`, 아니면 `InvalidCharacter`다. 자모 단독을 허용한다([R-021](./research.md)). 길이는 판정하지 않는다 | FR-002, FR-004, FR-007 |
| `CreateRoomUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/CreateRoomUseCase.kt` | `invoke(draft): Room`. `draft.color`가 `null`이면 `GRAY`로 확정한 뒤 `createRoom`을 부른다. 실패는 잡지 않는다([R-010](./research.md), [repository 계약](./contracts/room-repository.md) §3) | FR-006, FR-010 |
| `RoomRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/RoomRepository.kt` | 이 feature가 쓰는 표면은 `getRoom(roomId): Room`·`createRoom(draft): Room`·`updateRoom(roomId, draft): Room` 셋이다. 실패는 `MinoDomainException`으로 던진다. 나머지 함수는 다른 feature의 것이다([repository 계약](./contracts/room-repository.md) §1) | FR-010, FR-013, FR-015, FR-016 |
| `RoomApiService` · `RoomRequest` · `RoomResponse` | `core/data/src/main/java/team/mino/core/data/network/service/RoomApiService.kt` · `network/dto/` | `getRoom`·`createRoom`·`updateRoom`이 각 엔드포인트를 부르고 `MinoResponse<RoomResponse>` 봉투를 여기서 벗긴다([R-025](./research.md)). `RoomRequest.description`은 기본값 없는 `String?`이라 빈 설명이 `null`로 본문에 실린다([R-027](./research.md)). 인증 헤더는 전역 플러그인이 싣는다([API 계약](./contracts/room-api.md)) | FR-010, FR-013, FR-015 |
| `RoomRemoteDataSource`(+`Impl`) · `RoomDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | `RoomApiService`에 위임만 하고 DTO를 그대로 돌려준다. 방 리소스의 DataSource는 이것 하나다([R-032](./research.md)) | FR-010, FR-013, FR-015 |
| `RoomMapper` | `core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt` | 색 식별자 13행 표(`GRAY ↔ "gray"`)를 행마다 적어 소유하고 이름에서 파생하지 않는다([R-018](./research.md), [R-030](./research.md)). 모르는 식별자는 `GRAY`로 읽는다. `RoomResponse → Room`에서 `description`의 `null`은 빈 문자열로, `RoomDraft → RoomRequest`에서 빈 설명은 `null`로 바꾼다 | FR-006, FR-010, FR-013 |
| `RoomRepositoryImpl` · `RoomRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | 원격이 유일한 원천이다. 로컬에 방을 남기지 않으므로 편집 결과를 다른 화면이 다시 조회하면 같은 값을 받는다. DTO는 이 클래스 밖으로 나가지 않는다 | FR-010, FR-013, FR-015, FR-016 |
| `MinoTopNavigation`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/` | `MinoTopNavigation(title, modifier, onBackClick: (() -> Unit)?, actionLabel: String?, onActionClick)`. `onBackClick == null`이면 뒤로가기를 그리지 않는다([design-system 계약](./contracts/design-system-additions.md) §1, [R-007](./research.md)) | FR-017, FR-022, FR-025 |
| `MinoRoomColor` · `MinoRoomColorChip`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/roomcolorchip/` | 팔레트 12색을 열거하고 칩 한 칸의 선택·미선택을 그린다. 도메인 규칙과 회색을 갖지 않는다([design-system 계약](./contracts/design-system-additions.md) §2) | FR-006 |
| `MinoTextField` · `MinoTextArea` · `MinoActionArea`(기존, 소비만) | `core/design-system/src/main/java/team/mino/core/designsystem/component/textinput/` · `actionarea/` | 방 이름 필드는 라벨의 필수 표시, helper 자리, `Negative` 상태를 준다. 방 설명 필드는 `MaxGraphemeLengthTransformation`으로 상한을 걸고 카운터를 grapheme 단위 `n/30`으로 센다([R-022](./research.md), [ADR 2026-08-25](../../adr/2026-08-25-grapheme-count-for-text-input.md)). 액션 영역은 `enabled = false`인 버튼에서 클릭을 내지 않는다. 표면은 바꾸지 않는다([design-system 계약](./contracts/design-system-additions.md) §3) | FR-002, FR-003, FR-004, FR-005, UX-002, UX-004, UX-005, UX-007 |
| `RoomThumbnailFallback` · `room_thumbnail_*.webp`(기존, 소비만) | `core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt` · `core/common/ui/src/main/res/drawable-{mdpi,xhdpi,xxhdpi}/` | `MinoRoomColor?`를 받아 색과 캐릭터가 합쳐진 썸네일을 그린다. `null`이면 회색(`my room`) 썸네일이다([R-034](./research.md)) | FR-008, FR-023 |
| 진입점 feature의 결과 처리(다른 spec 소유, 전제) | `feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt` · `feature/room/src/main/java/team/mino/feature/room/{main,detail,placedetail}/screen/` · `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` | 폼을 열고 결과 계약을 받아 도착점 이동, 완료 스낵바, [편집] 노출 제어, 바뀐 값의 재조회를 맡는다. 이 feature는 고치지 않는다. 각 진입점의 몫은 아래 목록이다 | FR-011, FR-012, FR-014, FR-015, FR-016, FR-017, FR-019, UX-006 |

이 설계는 진입점 feature가 결과 계약을 받아 다음 일을 한다는 것을 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다. 각 화면은 다른 spec이 소유한다.

- **온보딩**(`feature/onboarding/src/main/java/team/mino/feature/onboarding/OnboardingActivity.kt`, [onboarding-flow](../onboarding-flow/spec.md)): `EXTRA_ROOM_FORM_ONBOARDING = true`로 연다. `created`면 친구 초대 스텝, `skipped`면 공유 방법 튜토리얼 스텝으로 간다(FR-011·FR-017).
- **방 리스트·방 상세·장소 상세**(`feature/room/src/main/java/team/mino/feature/room/main/screen/RoomListRoute.kt`, `detail/screen/RoomDetailRoute.kt`, `placedetail/screen/PlaceDetailRoute.kt`, [room-list](../room-list/spec.md)·[room-detail](../room-detail/spec.md)·[place-detail](../place-detail/spec.md)): 생성 결과의 `roomId`로 방 상세로 가거나 복제 시트의 두 번째 칸에 놓는다(FR-011·FR-019). 방 상세는 방장에게만 [편집]을 노출하고 `roomId`를 실어 연다. `updated`를 받으면 다시 조회해 반영한다(FR-014·FR-015·FR-016).
- **홈**(`feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`의 `onNavigateToRoomForm`, [home-deck-exploration](../home-deck-exploration/spec.md)): 홈 방 시트 [방 만들기]의 `created` + `roomId`로 보는 방을 바꾸고, 홈 빈 상태 CTA는 방 상세로 보낸다(FR-011, [R-036](./research.md)).
- 도착 화면은 `방 생성 완료!`·`방 편집이 완료되었어요`를 화면 위에 얹어 띄운다(FR-012·FR-015·UX-006).

### 주요 흐름

**US1. 방 정보 입력**

1. 진입점 feature가 `roomFormLauncher.launch(activity, resultLauncher = …)`로 폼을 연다. 생성이면 `EXTRA_ROOM_FORM_ROOM_ID`를 싣지 않는다.
2. `RoomFormActivity`가 `RoomForm(roomId = null, isOnboarding)`를 시작 라우트로 `RoomFormShell` → `RoomFormNavHost` → `RoomFormRoute`를 띄운다. `RoomFormViewModel`은 `toRoute<RoomForm>()`로 `RoomFormMode.Create`를 복원한다.
3. `RoomFormScreen`이 타이틀 `공동방 만들기`, 빈 미리보기 카드(회색 썸네일), 비활성 CTA `방 생성하기`를 그린다.
4. 이름을 치면 `NameChanged`가 들어온다. `RoomFormViewModel`이 15자로 자르고 `ValidateRoomNameUseCase`로 판정해 `values.name`과 `nameValidation`을 같은 갱신에서 바꾼다. `RoomPreviewCard`와 `canSubmit`이 같은 프레임에 따라온다.
5. 설명을 치면 `MinoTextArea`가 30자에서 막고, `RoomFormRoute`의 `snapshotFlow`가 그 값을 `DescriptionChanged`로 옮긴다. 카운터와 카드가 함께 바뀐다.
6. 칩을 누르면 `ColorSelected`가 `values.color`를 교체하고, 카드의 썸네일이 `RoomColor.chip` → `RoomThumbnailFallback`으로 그 색의 캐릭터가 된다.

**US2. 방 이름 입력 오류**

1. 허용 외 문자가 들어오면 `ValidateRoomNameUseCase`가 `InvalidCharacter`를 낸다.
2. `RoomFormScreen`이 방 이름 필드를 `Negative` 상태로 바꿔 테두리와 helper 문구의 색만 전환한다. 배너나 토스트는 없다. 미리보기 카드는 오류 문자열까지 그대로 보여 준다.
3. `canSubmit`이 거짓이라 `MinoActionArea`가 CTA를 `enabled = false`로 그린다. 눌러도 인텐트가 생기지 않는다.
4. 문자를 지워 `Valid`가 되면 필드가 평상 상태로 돌아오고 CTA가 열린다. 이름을 모두 지운 `Blank`는 오류 표시 없이 CTA만 닫는다.

**US3. 공동방 생성 완료와 진입점별 후속 이동**

1. CTA를 누르면 `SubmitClicked`가 오고, `RoomFormViewModel`이 `canSubmit`을 확인한 뒤 `dialog = Save`로 바꾼다. `RoomFormConfirmDialog`가 `공동방을 저장하시겠어요?`를 띄운다.
2. [취소]·바깥 탭·뒤로가기는 `DialogDismissed`로 모달만 닫고 입력은 그대로 둔다.
3. [저장하기]는 `SaveConfirmed`로 온다. `RoomFormViewModel`이 모달을 닫으며 `isSubmitting = true`로 바꾸고 `CreateRoomUseCase(draft)`를 부른다. UseCase가 미선택 색을 `GRAY`로 확정하고 `RoomRepository.createRoom`을 호출한다.
4. `RoomRepositoryImpl` → `RoomRemoteDataSource` → `RoomApiService.createRoom`이 `POST /api/v1/rooms`를 보낸다. `RoomMapper`가 색을 식별자로, 빈 설명을 `null`로 바꾼다. 서버가 요청자를 방장으로 둔다.
5. 성공하면 `Finish(Created(roomId))`가 나가고 `RoomFormActivity.finishWith`가 `RESULT_OK` + `created` + `roomId`로 닫는다. 진입점 feature가 결과를 받아 도착점으로 옮기고 `방 생성 완료!`를 띄운다.
6. 실패하면 `emitDomainError` → `RoomFormRoute`의 `CollectDomainError`가 스낵바를 띄우고, `isSubmitting`만 거짓으로 돌아가 입력은 남는다. 요청 중의 재클릭은 `canSubmit`이 막는다.

**US4. 방장의 방 편집**

1. 방 상세가 방장에게만 [편집]을 노출하고, 누르면 `EXTRA_ROOM_FORM_ROOM_ID`를 실어 폼을 연다.
2. `RoomFormViewModel`이 `RoomFormMode.Edit(roomId)`를 복원하고 `isLoading = true`로 `RoomRepository.getRoom`(`GET /api/v1/rooms/{roomId}`)을 부른다. 화면은 로딩 표시만 그린다.
3. 성공하면 `values`와 `initial`을 같은 값으로, `nameValidation`을 그 이름의 판정으로 채운다. `RoomFormRoute`가 조회한 설명을 버퍼에 한 번 넣는다. 타이틀은 `방 편집`, CTA는 `방 편집 완료`다. 실패하면 `loadError`가 채워져 화면 전체가 재시도 화면이 되고, `RetryLoad`가 다시 조회한다.
4. 입력 규칙은 US1·US2와 같다. CTA를 누르면 모달 없이 `isSubmitting = true`로 `RoomRepository.updateRoom`(`PATCH /api/v1/rooms/{roomId}`)을 부른다. 지운 설명은 `null`로 실려 서버에서 지워진다.
5. 성공하면 `Finish(Updated(roomId))` → `RESULT_OK` + `updated`로 닫힌다. 방 상세가 다시 조회해 바뀐 값을 그리고 `방 편집이 완료되었어요`를 띄운다. 실패는 US3의 6단계와 같다.

**US5. 폼에서 빠져나가기 (건너뛰기·뒤로가기)**

1. 온보딩이 아닌 진입에서 상단 뒤로가기나 OS 뒤로 제스처가 오면 `BackClicked`가 들어온다. 모달이 떠 있으면 `RoomFormRoute`의 `BackHandler`가 먼저 `DialogDismissed`로 바꾼다.
2. `needsExitConfirm`이 거짓이면(생성은 세 입력이 모두 비었고, 편집은 진입 시점과 같다) `RoomFormViewModel`이 곧바로 `Finish(Cancelled)`를 낸다. `RoomFormActivity`가 `RESULT_CANCELED`로 닫고 입력은 버려진다.
3. 참이면 모드에 맞춰 `ExitCreate`(`공동방 만들기 화면에서 나가시겠어요?`) 또는 `ExitEdit`(`공동방 편집 화면에서 나가시겠어요?`)를 띄운다. [나가기]는 `ExitConfirmed`로 2단계와 같이 끝나고, [취소]·바깥 탭·뒤로가기는 모달만 닫는다. 고쳤다가 되돌린 편집 폼은 `initial == values`라 모달 없이 나간다.
4. 온보딩 진입에서는 `RoomFormScreen`이 뒤로가기를 그리지 않고 [건너뛰기]를 그린다. `BackHandler`는 OS 뒤로 제스처를 삼킨다. [건너뛰기]는 `SkipClicked` → `Finish(Skipped)` → `RESULT_OK` + `skipped`로 닫히고, 온보딩이 튜토리얼 스텝으로 넘어간다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T09:05:48.650Z(목록) · 2026-11-22T09:05:53.364Z(펼침) | 꾹(GGUK) API 1.0.0 | `POST /api/v1/rooms` RH_createRoom · `PATCH /api/v1/rooms/{roomId}` RH_updateRoom · `GET /api/v1/rooms/{roomId}` RH_getRoomDetail |

계약의 본문은 `contracts/`에 있다. 서버 엔드포인트는 [room-api.md](./contracts/room-api.md), 도메인 표면은 [room-repository.md](./contracts/room-repository.md), 화면 전환은 [room-form-launcher.md](./contracts/room-form-launcher.md), 화면의 상태와 이벤트는 [room-form-ui.md](./contracts/room-form-ui.md), 디자인 시스템 표면은 [design-system-additions.md](./contracts/design-system-additions.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
