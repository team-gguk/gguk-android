---
version: 2.2.0
status: created
based_on:
  spec: { version: 2.2.0 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 설계: 공동방 생성 및 편집 폼 (Group Room Form)

## 요약

만들기 진입점 일곱 곳과 편집이 하나의 폼을 함께 쓴다(FR-001). 폼은 이름, 설명, 색을 받아 미리보기에 바로 보이고, 규칙에 어긋난 입력은 막지 않고 오류로 알린다(FR-004, FR-005). 만들기는 저장 확인창을 거치고(FR-020), 바뀐 내용을 두고 나가면 확인창을 띄운다(FR-021, FR-024). 비회원에게는 폼보다 로그인 시트를 먼저 연다(FR-026).

이 화면은 진입형 모듈 `:feature:roomform`이다([R-001](./research.md)). 다른 화면은 `RoomFormLauncher`로 열고, 폼은 무슨 일이 있었는지와 방의 ID만 돌려준다. 어디로 갈지와 완료 안내는 폼을 연 화면이 맡는다([R-004](./research.md), [R-050](./research.md)). 온보딩의 친구 초대에서 뒤로 온 경우는 편집과 온보딩의 진입 인자를 함께 실어 나타낸다([R-046](./research.md)).

입력 규칙은 도메인의 UseCase 둘이 판정하고, 이탈 확인과 편집 버튼의 활성은 "처음 값과 달라졌는가" 하나로 정한다([R-038](./research.md), [R-040](./research.md), [R-043](./research.md)). 확인창, 버튼의 진행 표시, 두 줄 스낵바는 공용 모듈에 더한다([R-037](./research.md), [R-041](./research.md), [R-048](./research.md)). 확인창과 스낵바는 스플래시와 온보딩도 쓰므로 폼보다 먼저 넣는다([R-051](./research.md)).

모듈 안의 화면 코드는 이 설계대로 새로 쓴다. 결과 계약과 서버 연결은 다른 화면이 함께 쓰므로 유지한다.

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(Temurin으로 고정, [ADR 2026-09-15](../../adr/2026-09-15-build-jvm-temurin-21-vendor-pinned.md))
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Ktor 3.3.0, Coroutines 1.10.2. 새 외부 라이브러리는 없다. `:feature:roomform`은 `mino.android.feature` 플러그인을 쓰고 `:core:data`를 의존하지 않는다
- **저장소**: 꾹 서버뿐이다. 로컬에 방이나 입력을 저장하지 않는다. 로그인 시트와 폼을 열었다는 사실만 `SavedStateHandle`에 남긴다
- **테스트**: JUnit 4.13.2와 kotlinx-coroutines-test의 JVM 단위 테스트. `:feature:roomform`은 `testOptions.unitTests.isReturnDefaultValues = true`를 쓴다. Compose UI 테스트는 없고 화면은 프리뷰와 [quickstart.md](./quickstart.md)로 확인한다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: 입력, 판정, 미리보기를 한 번의 상태 갱신으로 처리하고 사이에 지연을 두지 않는다(SC-002). 서버가 길이를 검사하지 않으므로 상한은 이 폼의 판정만 지킨다(SC-003). 요청은 `isSubmitting`이 하나로 막는다(SC-005)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 설명의 상한은 `ValidateRoomDescriptionUseCase.MAX_LENGTH` 하나를 판정과 화면이 함께 쓴다. 글자 세는 함수도 하나다. 새 방의 색은 `RoomColor.DEFAULT`, 색 식별자는 `RoomMapper`의 표만 갖는다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:roomform`은 다른 feature와 `:core:data`를 의존하지 않는다. 로그인은 `LoginLauncher` 계약으로 연다. 새로 생기는 의존은 `:core:design-system` → `:core:common:kotlin` 하나이고, Android 모듈이 Kotlin 모듈을 의존하는 방향이라 규칙에 맞는다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 뒤집힌 결정은 [research.md](./research.md)에 취소선으로 남기고 R-037~R-053을 더했다. 기존 ADR과 달라지는 네 곳은 아래 「구조 결정」에 적었고, 해당 코드를 바꾸는 변경에서 ADR을 함께 고친다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 요구사항에 이어진다. spec에 문구가 없는 불러오기 실패 안내만 spec 4장의 공통 틀을 따랐다([R-049](./research.md)) |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 실패는 [error_handling.md](../../conventions/error_handling.md)를 따른다. 불러오기 실패는 상태로, 저장 실패는 `DomainErrorEmitter`로 낸다. 스낵바는 셸만 그리고 화면은 자체 오버레이를 두지 않는다 |

## 구조

`새로 씀`은 이 설계대로 다시 쓰는 파일, `추가`는 없던 파일, `수정`은 표면이나 동작이 바뀌는 파일, `삭제`는 없애는 파일이다. 표시가 없으면 그대로 쓴다.

```text
feature/roomform/src/
├── main/
│   ├── AndroidManifest.xml                     # RoomFormActivity, Theme.Mino.Transparent
│   ├── java/team/mino/feature/roomform/
│   │   ├── RoomFormActivity.kt                 # 새로 씀
│   │   ├── RoomFormShell.kt                    # 새로 씀
│   │   ├── RoomFormNavHost.kt                  # 새로 씀
│   │   ├── RoomFormDestinations.kt             # RoomForm(roomId: String?, isOnboarding: Boolean)
│   │   ├── di/                                 # RoomFormLauncherImpl, RoomFormNavigationModule
│   │   ├── entry/
│   │   │   ├── model/LoginNotice.kt            # 새로 씀
│   │   │   └── vm/                             # 새로 씀. RoomFormEntryViewModel, UiState, Intent, SideEffect
│   │   └── form/
│   │       ├── component/RoomPreviewCard.kt    # 새로 씀
│   │       ├── component/RoomColorPalette.kt   # 새로 씀
│   │       ├── component/RoomFormConfirmDialog.kt  # 삭제. MinoConfirmDialog를 쓴다
│   │       ├── model/RoomFormMode.kt           # 새로 씀
│   │       ├── model/RoomFormDialog.kt         # 새로 씀
│   │       ├── model/RoomColorUiModel.kt       # RoomColor.chip: MinoRoomColor?
│   │       ├── screen/                         # 새로 씀. RoomFormRoute, RoomFormScreen, RoomFormScreenPreview
│   │       └── vm/                             # 새로 씀. RoomFormViewModel, UiState, Intent, SideEffect
│   └── res/values/strings.xml                  # 새로 씀
└── test/java/team/mino/feature/roomform/
    ├── fake/                                   # 새로 씀. FakeRoomRepository, FakeSessionRepository
    ├── entry/vm/RoomFormEntryViewModelTest.kt  # 새로 씀
    └── form/vm/RoomFormViewModelTest.kt        # 새로 씀

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/RoomColor.kt                      # 수정. DEFAULT
│   ├── model/RoomDraft.kt                      # 수정. color가 nullable이 아니다
│   ├── model/RoomNameValidation.kt             # 수정. Valid, Blank, Invalid
│   ├── model/RoomDescriptionValidation.kt      # 추가
│   ├── usecase/ValidateRoomNameUseCase.kt      # 수정. 길이도 판정
│   ├── usecase/ValidateRoomDescriptionUseCase.kt   # 추가
│   └── usecase/CreateRoomUseCase.kt            # 삭제
└── test/kotlin/team/mino/core/domain/usecase/
    ├── ValidateRoomNameUseCaseTest.kt          # 수정
    ├── ValidateRoomDescriptionUseCaseTest.kt   # 추가
    └── CreateRoomUseCaseTest.kt                # 삭제

core/common/kotlin/src/
├── main/kotlin/team/mino/core/common/kotlin/util/GraphemeLength.kt      # 추가
└── test/kotlin/team/mino/core/common/kotlin/util/GraphemeLengthTest.kt  # 추가

core/design-system/
├── build.gradle.kts                            # 수정. :core:common:kotlin 의존
└── src/main/java/team/mino/core/designsystem/
    ├── component/textinput/MinoTextArea.kt     # 수정. enforceMaxLength
    ├── component/button/MinoButton.kt          # 수정. loading
    ├── component/actionarea/MinoActionArea.kt  # 수정. ActionAreaAction.loading
    └── util/text/GraphemeLength.kt             # 삭제. 위로 옮긴다

core/common/ui/src/main/java/team/mino/core/common/ui/
├── component/dialog/MinoConfirmDialog.kt       # 추가. DialogFrame 포함
└── scaffold/
    ├── MinoScaffold.kt                         # 수정
    ├── MinoSnackbarVisuals.kt                  # 추가
    └── SnackbarAnchor.kt                       # 추가

feature/login/src/main/java/team/mino/feature/login/main/component/
└── LoginDialog.kt                              # 수정. 옮긴 MinoConfirmDialog, DialogFrame을 쓴다

feature/profile/src/main/java/team/mino/feature/profile/main/component/
└── ProfileLeaveDialog.kt                       # 수정. 옮긴 MinoConfirmDialog를 쓴다

core/data/src/test/.../mapper/RoomMapperTest.kt # 수정. nullable 색 초안을 쓰는 케이스
```

**구조 결정**: 폼은 여러 화면이 결과를 받으려고 여는 독립 화면이라 진입형 feature로 둔다([feature-module.md](../../architecture/feature-module.md)). 진입 판정과 폼을 `entry/`와 `form/`으로 나누는 것은 생애가 다르기 때문이다. 판정은 창이 투명한 동안 끝나고, 폼의 ViewModel은 폼이 열린 뒤에 만들어진다. `core/navigation`과 `core/data`의 본 코드는 바꾸지 않는다.

기존 ADR과 달라지는 곳은 넷이며 구현하면서 ADR을 고치거나 새로 쓴다.

- [방 색상 팔레트](../../adr/2026-08-14-room-color-palette-in-design-system.md): "고르지 않으면 회색"이 없어진다([R-039](./research.md)).
- [글자 수 단위](../../adr/2026-08-25-grapheme-count-for-text-input.md): 세는 함수의 자리와 구현이 바뀌고 차단이 선택이 된다([R-043](./research.md)). 모듈 의존이 하나 늘므로 [modularization.md](../../architecture/modularization.md)의 그래프도 고친다.
- [스낵바 호스트](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md): 하단 40dp에 예외가 생긴다([R-048](./research.md)).
- [에러 처리 2단 구조](../../adr/2026-07-25-error-handling-two-tier-convention.md): "화면 상태를 복구하지 않는다"에 예외가 생긴다([막은 입력 해제 ADR](../../adr/2027-01-01-release-blocked-input-on-uncaught-error.md), [R-052](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `RoomFormLauncher`와 상수 | `core/navigation`의 `activity/launcher/` | 폼을 여는 인자와 결과. 바꾸지 않는다([계약](./contracts/room-form-launcher.md)) | FR-001, FR-011, FR-013, FR-029 |
| `RoomFormActivity` | `feature/roomform` | 진입 판정이 끝날 때까지 그리지 않는다. 로그인 시트를 열고 결과를 `RoomFormEntryIntent`로 옮긴다. `RoomFormOutcome`을 결과로 옮겨 닫는 유일한 곳이고, `moveTaskToBack(true)`를 부른다 | FR-011, FR-018, FR-022, FR-026, FR-027 |
| `RoomFormEntryViewModel` | `feature/roomform/entry/vm` | `SessionRepository.currentState()`로 폼, 로그인 시트, 건너뛰기 가운데 하나를 정한다. 시트와 폼을 연 사실을 `SavedStateHandle`에 남긴다([화면 계약](./contracts/room-form-ui.md) §1) | FR-026, FR-027 |
| `RoomFormShell` · `RoomFormNavHost` | `feature/roomform` | `MinoScaffold`와 화면 조회 기록. 로그인 안내 스낵바를 한 번 띄운다. 시스템 바의 여백을 폼에 알린다. 그래프는 `RoomForm` 하나다 | FR-001, FR-027, UX-012 |
| `RoomFormMode` | `feature/roomform/form/model` | 만들기와 편집, 온보딩 여부. 제목, 버튼, 상단, 확인창이 이 값으로 갈린다([data-model.md](./data-model.md) §3의 표) | FR-009, FR-017, FR-020, FR-022, FR-025, FR-029 |
| `RoomFormUiState` | `feature/roomform/form/vm` | 입력, 처음 값, 판정, 처리 중, 확인창. `isSubmitEnabled`와 `needsExitConfirm`은 파생 값이다 | FR-007, FR-021, FR-024, FR-028, FR-029, FR-030, UX-008 |
| `RoomFormViewModel` | `feature/roomform/form/vm` | 이벤트를 처리한다([화면 계약](./contracts/room-form-ui.md) §2). 편집할 값을 불러와 `initial`과 `values`를 채우고 두 판정을 돌린다. `RoomRepository`를 직접 불러 만들거나 고친다. 요청과 함께 `isSubmitting`을, 1초 뒤 `isProgressVisible`을 켠다. 실패하면 둘을 내리고 확인창을 닫으며 입력을 남긴다. 도메인 예외가 아닌 오류도 같게 풀고 예외를 다시 던진다 | FR-002, FR-003, FR-006, FR-007, FR-010, FR-013, FR-015, FR-018, FR-020~FR-022, FR-024, FR-028~FR-031, UX-001, UX-003, UX-004, UX-009, UX-010 |
| `RoomFormRoute` | `feature/roomform/form/screen` | 상태를 구독하고 설명의 `TextFieldState`를 갖는다. `BackHandler`를 `BackClicked`로 보낸다. 실패의 문구를 골라 스낵바로 띄운다 | FR-005, FR-022, UX-003, UX-011 |
| `RoomFormScreen` | `feature/roomform/form/screen` | 상단, 불러오는 중, 불러오기 실패, 폼, 하단 버튼, 확인창을 그린다. 입력 영역만 스크롤하고, 키보드가 올라오면 입력 중인 칸을 아래 문구까지 보이게 한다. 처리 중에는 화면 전체의 누르기를 막는다 | FR-001~FR-009, FR-017, FR-022, FR-025, FR-031, UX-002, UX-004, UX-005, UX-007, UX-008, UX-010, UX-012 |
| `RoomPreviewCard` | `feature/roomform/form/component` | 이름, 설명, 색을 받아 그대로 보인다. 판정은 모른다. 썸네일은 `RoomThumbnailFallback`이 그린다 | FR-008, FR-023, UX-007 |
| `RoomColorPalette` · `RoomColor.chip` | `feature/roomform/form/component` · `form/model` | `RoomColor.selectable`을 4열 3행으로 놓는다. `chip`은 도메인 색을 `MinoRoomColor`로 옮기고 `GRAY`는 `null`이다 | FR-006, FR-023 |
| `RoomColor` · `RoomDraft` · 판정 타입 둘 | `core/domain/model` | [data-model.md](./data-model.md) §1 | FR-003, FR-005, FR-006 |
| `ValidateRoomNameUseCase` | `core/domain/usecase` | 앞뒤 공백을 뺀 이름의 글자와 길이를 판정한다([도메인 계약](./contracts/room-repository.md) §2) | FR-002, FR-003, FR-004 |
| `ValidateRoomDescriptionUseCase` | `core/domain/usecase` | 설명이 30자를 넘는지 판정한다(같은 문서 §3) | FR-005 |
| `RoomRepository`와 그 구현 | `core/domain/repository` · `core/data` | `getRoom`, `createRoom`, `updateRoom`. 바꾸지 않는다([API 계약](./contracts/room-api.md)) | FR-010, FR-013, FR-015, FR-016 |
| `graphemeLength()` | `core/common/kotlin/util` | 사용자가 보는 글자 수. 카운터와 판정이 함께 쓴다([공용 모듈 계약](./contracts/common-modules.md) §3) | FR-005 |
| `MinoTextArea.enforceMaxLength` · `MinoButton.loading` · `ActionAreaAction.loading` | `core/design-system` | 막지 않는 상한, 버튼의 스피너([디자인 시스템 계약](./contracts/design-system-additions.md)) | FR-005, UX-010 |
| `MinoConfirmDialog` · `DialogFrame` | `core/common/ui/component/dialog` | 이 폼의 세 확인창. 로그인, 프로필, 스플래시, 온보딩, 메인의 확인창도 이것을 쓴다([공용 모듈 계약](./contracts/common-modules.md) §1) | FR-020, FR-021, FR-024, UX-008, UX-009, UX-010 |
| `MinoSnackbarVisuals` · `snackbarAnchor()` | `core/common/ui/scaffold` | 두 줄 안내, 아이콘, 3초, 버튼 위 위치(같은 문서 §2) | UX-006, UX-011 |
| 여는 화면의 결과 처리 (전제) | `feature/onboarding` · `feature/room` · `feature/home` · `feature/main` | 도착지, 완료 안내, 다시 불러오기, [방 편집]의 노출. 다른 spec이 맡으며 이 feature는 고치지 않는다([launcher 계약](./contracts/room-form-launcher.md) §3) | FR-011, FR-012, FR-014, FR-015, FR-016, FR-017, FR-019, FR-028, FR-029, UX-006 |

전제 가운데 지금 코드가 채우지 못하는 것은 둘이다. 이 둘이 없어도 폼은 동작하지만 해당 시나리오는 끝까지 확인할 수 없다. 온보딩은 이 폼의 뒤로가기(FR-022)와 재편집(FR-029)을 쓰므로 이 feature가 `develop`에 들어간 뒤에 구현한다.

- **온보딩**: `OnboardingActivity`가 `updated`를 받으면 폼을 다시 열고, 친구 초대에서 뒤로 갈 때 방의 ID를 실어 폼을 여는 길이 없다. [onboarding-flow](../onboarding-flow/blueprint.md)의 설계는 이 길을 정했고 구현이 남았다. FR-029와 TS-060은 그 뒤에 확인한다.
- **홈**: `MainActivity`가 받은 결과를 임시 화면에만 넘겨 홈의 보는 방이 바뀌지 않는다. TS-027과 TS-033은 [home-deck-exploration](../home-deck-exploration/spec.md)의 개정이 필요하다.

### 주요 흐름

**US1. 방 정보 입력**

1. `RoomFormViewModel`이 라우트에서 `Create`를 정하고 빈 이름, 빈 설명, `RoomColor.DEFAULT`로 `initial`과 `values`를 채운다.
2. 글자를 넣으면 `NameChanged`나 `DescriptionChanged`가 값과 판정을 한 번에 바꾼다. 미리보기, 카운터, 버튼이 같은 상태를 읽는다.
3. 색 칩을 누르면 `ColorSelected`가 색을 바꾸고 미리보기의 색과 캐릭터가 함께 바뀐다.

**US2. 입력 오류 고치기**

1. 이름의 판정이 `Invalid`이면 이름 칸이, 설명의 판정이 `TooLong`이면 설명 칸이 오류 상태와 오류 문구로 바뀐다. 넘친 글자는 그대로 둔다.
2. 둘 가운데 하나라도 `Valid`가 아니면 `isSubmitEnabled`가 거짓이라 버튼이 비활성이다. 고치면 같은 갱신에서 풀린다.
3. 키보드가 올라오면 입력 영역만 줄고, 입력 중인 칸이 아래 문구까지 보이게 스크롤된다. 버튼은 키보드 뒤에 남는다([R-053](./research.md)).

**US3. 공동방 만들기**

1. `SubmitClicked`가 `dialog = Save`로 바꾼다. 아직 요청하지 않는다.
2. `SaveConfirmed`가 `isSubmitting`을 켜고 `createRoom(values.toDraft())`를 부른다. 1초가 지나면 [저장하기]에 스피너가 보인다. 그동안의 누름과 뒤로가기는 무시한다.
3. 성공하면 `Finish(Created(roomId))`를 내고 `RoomFormActivity`가 결과를 실어 닫는다. 폼이 닫혔으므로 뒤로 가도 돌아오지 않는다. 연 화면이 도착지로 간다.
4. 실패하면 확인창을 닫고 버튼 위에 실패 스낵바를 띄운다. 입력은 그대로이고 다시 누를 수 있다.
5. 도메인 예외가 아닌 오류가 나면 막은 조작과 확인창을 풀고 예외를 다시 던진다. 안내는 셸의 공통 안내가 맡는다([R-052](./research.md)).

**US4. 방 편집**

1. 방 상세가 방의 ID를 실어 연다. 진입 판정은 편집이므로 바로 폼을 연다.
2. `getRoom`이 끝날 때까지 불러오는 중을, 실패하면 안내와 [다시 시도]를 보인다. 폼은 값이 있을 때만 그린다. 예전 규칙의 1자 이름은 열자마자 오류로 보인다(EC-028).
3. 고친 것이 없으면 버튼이 비활성이다. 고쳐서 누르면 확인창 없이 `updateRoom`을 부르고, 1초가 지나면 폼의 버튼에 스피너가 보인다.
4. 성공하면 `Finish(Updated(roomId))`를 낸다. 방 상세가 다시 불러오고 완료를 안내한다. 실패는 US3과 같고 문구만 다르다.
5. 친구 초대에서 뒤로 온 경우는 제목과 버튼이 같고 상단에 [건너뛰기]가 있다. 고친 것이 없어도 버튼이 활성이며, 누르면 요청 없이 `Finish(Updated(roomId))`를 낸다.

**US5. 나가기**

1. `BackClicked`가 확인창 닫기, 온보딩의 백그라운드 전환, 이탈 확인창, 바로 닫기를 이 순서로 판정한다([R-047](./research.md)).
2. [나가기]와 바로 닫기는 `Finish(Cancelled)`다. 입력은 ViewModel과 함께 사라진다.
3. 온보딩에서 앱을 백그라운드로 보내도 Activity는 남아 있어 돌아오면 폼이 그대로다. 앱을 껐다 켜면 남긴 값이 없으므로 처음 상태로 열린다.
4. [건너뛰기]는 확인창 없이 `Finish(Skipped)`다.

**US6. 비회원의 만들기**

1. `RoomFormEntryViewModel`이 비회원임을 확인하고 `OpenLogin`을 낸다. 폼은 그리지 않아 연 화면 위에 시트만 보인다.
2. 로그인하면 `LoggedIn`으로 폼을 열고 로그인 안내를 띄운다. 이미 공동방이 있는 계정이어도 폼을 연다(EC-030).
3. 닫으면 `RESULT_CANCELED`로 끝난다. 연 화면은 처음부터 같은 Activity이므로 만든 뒤의 도착지도 회원일 때와 같다(TS-057).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-30T08:21:34.998Z | 꾹(GGUK) API 1.0.0 | `POST /api/v1/rooms` W4_createRoom · `GET /api/v1/rooms/{roomId}` W4_getRoomDetail · `PATCH /api/v1/rooms/{roomId}` W4_updateRoom |

spec과 어긋나는 API는 없다. 서버가 검사하지 않는 길이 상한은 [room-api.md](./contracts/room-api.md) §2에 적었다.

| 계약 | 다루는 것 |
|---|---|
| [room-form-launcher.md](./contracts/room-form-launcher.md) | 폼을 여는 인자, 결과, 여는 쪽이 할 일 |
| [room-form-ui.md](./contracts/room-form-ui.md) | 진입 판정, 폼의 이벤트와 부수 효과, 화면 구성, 스낵바 |
| [room-repository.md](./contracts/room-repository.md) | 저장소와 두 판정 UseCase |
| [room-api.md](./contracts/room-api.md) | 서버 엔드포인트와 색 식별자 |
| [design-system-additions.md](./contracts/design-system-additions.md) | 디자인 시스템에 더하는 파라미터 |
| [common-modules.md](./contracts/common-modules.md) | 확인창, 스낵바, 글자 수 |

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
