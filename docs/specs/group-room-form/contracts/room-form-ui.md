# 계약: 화면의 상태와 이벤트

`:feature:roomform`의 화면 계약이다. 상태의 필드와 파생 값은 [data-model.md](../data-model.md) §3이 정한다. Route와 Screen의 분리는 [feature-module.md](../../../architecture/feature-module.md)를, MVI 타입은 [core/common/android/README.md](../../../../core/common/android/README.md)를 따른다.

## 1. 진입 판정 (`entry/`)

`RoomFormActivity`는 `RoomFormEntryUiState.isFormVisible`이 참이 될 때까지 아무것도 그리지 않는다. 창이 투명해 폼을 연 화면이 그대로 보인다.

| `RoomFormEntryIntent` | 언제 | 결과 |
|---|---|---|
| `LoginOpened` | 로그인 시트를 열었다 | 연 사실을 `SavedStateHandle`에 남긴다 |
| `LoggedIn(notice: LoginNotice?)` | 시트가 `RESULT_OK`로 닫혔다 | 폼을 연다. 수단이 없으면 `notice`가 `null`이다 |
| `LoginCanceled` | 시트가 `RESULT_CANCELED`로 닫혔다 | `Finish(Cancelled)` |

| `RoomFormEntrySideEffect` | Activity가 할 일 |
|---|---|
| `OpenLogin` | `LoginLauncher`를 연다 |
| `Finish(outcome)` | 결과를 싣고 닫는다 |

처음 들어왔을 때의 판정은 위에서부터 처음 맞는 줄을 따른다.

| 조건 | 결과 |
|---|---|
| 편집이거나 이미 폼을 열었다 | 폼을 연다 |
| 로그인 시트를 이미 열었다 | 결과를 기다린다 |
| 회원이다 | 폼을 연다(TS-059) |
| 온보딩이다 | `Finish(Skipped)` |
| 비회원이다 | `OpenLogin`(FR-026) |

회원은 `SessionRepository.currentState()`가 `SessionState.Active`이고 종류가 `SessionType.MEMBER`인 경우다.

## 2. 폼의 이벤트

| `RoomFormIntent` | 언제 | ViewModel이 하는 일 | 근거 |
|---|---|---|---|
| `NameChanged(value)` | 방 이름 입력 | 자르지 않고 `values.name`에 넣고 다시 판정한다 | FR-003, FR-004 |
| `DescriptionChanged(value)` | 방 설명 입력 | 자르지 않고 `values.description`에 넣고 다시 판정한다 | FR-005 |
| `ColorSelected(color)` | 색 칩 | 색을 바꾼다. 같은 칩을 눌러도 해제하지 않는다 | FR-006 |
| `SubmitClicked` | 폼의 버튼 | `isSubmitEnabled`가 거짓이면 무시한다. 만들기는 `dialog = Save`. 편집은 고친 것이 있으면 저장하고, 온보딩의 재편집에서 고친 것이 없으면 요청 없이 `Finish(Updated)` | FR-015, FR-020, FR-029, UX-004 |
| `SaveConfirmed` | 저장 확인창의 [저장하기] | 방을 만든다. 확인창은 끝날 때까지 둔다 | FR-010, UX-010 |
| `DialogDismissed` | 확인창의 [취소], 바깥 누르기, 뒤로가기 | 확인창을 닫는다 | UX-009 |
| `ExitConfirmed` | 취소 확인창의 [나가기] | `Finish(Cancelled)` | FR-018 |
| `BackClicked` | 화면의 뒤로가기, 시스템 뒤로가기 | 확인창이 있으면 닫는다. 온보딩이면 `MoveToBackground`. `needsExitConfirm`이면 이탈 확인창. 아니면 `Finish(Cancelled)` | FR-021, FR-022, FR-024, EC-015, EC-022 |
| `SkipClicked` | [건너뛰기] | `Finish(Skipped)` | FR-017 |
| `RetryLoadClicked` | 불러오기 실패 화면의 [다시 시도] | 다시 불러온다 | FR-031 |

`isSubmitting`인 동안에는 어떤 이벤트도 처리하지 않는다(UX-001, UX-010).

| `RoomFormSideEffect` | 하는 일 |
|---|---|
| `Finish(outcome: RoomFormOutcome)` | Activity가 결과를 싣고 닫는다 |
| `MoveToBackground` | Activity가 `moveTaskToBack(true)`를 부른다 |

`RoomFormOutcome`은 `Created(roomId)`, `Updated(roomId)`, `Skipped`, `Cancelled`다. Intent로 옮기는 모양은 [room-form-launcher.md](./room-form-launcher.md) §2에 있고, 옮기는 곳은 `RoomFormActivity` 하나다.

저장 실패는 부수 효과가 아니라 `DomainErrorEmitter`로 낸다. 이때 `isSubmitting`과 `isProgressVisible`을 내리고 `dialog`를 닫으며 `values`는 건드리지 않는다(UX-003, EC-009, EC-014).

도메인 예외가 아닌 오류가 나도 같은 셋을 먼저 풀고, 예외는 다시 던진다. 안내는 셸의 공통 안내가 맡는다([error_handling.md](../../../conventions/error_handling.md) §6).

## 3. 화면 구성

```text
RoomFormActivity
└── RoomFormShell(startDestination, loginNotice, onFinish, onMoveToBackground)   MinoScaffold
    └── RoomFormNavHost
        └── RoomFormRoute        상태 구독, 부수 효과, 실패 스낵바, 설명 버퍼, BackHandler
            └── RoomFormScreen
                ├── MinoTopNavigation     제목, 뒤로가기 또는 [건너뛰기]
                ├── 불러오는 중 / 불러오기 실패 / 폼 가운데 하나
                │   └── 폼: RoomPreviewCard → MinoTextField → MinoTextArea → RoomColorPalette
                ├── MinoActionArea        폼일 때만. 하단 고정
                └── MinoConfirmDialog     dialog가 있을 때
```

```kotlin
@Composable
internal fun RoomFormScreen(
    state: RoomFormUiState,
    descriptionState: TextFieldState,
    onIntent: (RoomFormIntent) -> Unit,
    modifier: Modifier = Modifier,
)
```

| 영역 | 규칙 | 근거 |
|---|---|---|
| 방 이름 | `label = 방 이름`, `required = true`, `showClearButton = false`. `Invalid`이면 오류 상태와 오류 문구, 아니면 평소 문구. 글자 수는 보이지 않는다 | FR-002~FR-004, UX-002, UX-007 |
| 방 설명 | `maxLength = 30`, `enforceMaxLength = false`. `TooLong`이면 오류 상태와 오류 문구, 아니면 아래 문구가 없다 | FR-005, UX-002, UX-007 |
| 색 칩 | 4열 3행. 색이 `GRAY`이면 아무 칩도 선택하지 않는다 | FR-006, EC-029 |
| 미리보기 | 판정과 상관없이 입력한 값을 그대로 보인다. 비면 안내 문구를 보인다. 색이 `GRAY`이면 회색 썸네일이다 | FR-008, FR-023, UX-007, EC-007 |
| 버튼 | `enabled = isSubmitEnabled`. 편집에서 `isProgressVisible`이면 스피너 | FR-007, FR-009, UX-005, UX-010 |
| 스낵바의 기준 | 버튼의 위 끝에서 12dp 위. `snackbarAnchor()`는 `MinoActionArea`가 아니라 위 끝이 버튼과 같은 빈 요소에 붙인다([common-modules.md](./common-modules.md) §2) | UX-011, Figma `6909:54985` |
| 불러오기 실패 | 첫째 줄은 "불러오지 못했어요", 둘째 줄은 `Network`이면 "인터넷 연결을 확인해 주세요", 아니면 "잠시 후 다시 시도해 주세요". 아래에 [다시 시도] | FR-031, [R-049](../research.md) |
| 확인창 | `Save`에서 `isProgressVisible`이면 [저장하기]에 스피너 | UX-008, UX-010 |
| 키보드 | 키보드가 올라오면 입력 중인 칸을 라벨부터 아래 문구까지 키보드 위로 스크롤한다. 오류 문구가 나타나거나 칸의 높이가 바뀌어도 같다. 하단 버튼은 키보드를 따라 올라오지 않고 가려진 채 둔다 | UX-002, UX-012 |
| 처리 중 | `isSubmitting`이면 화면 전체를 덮는 투명한 층이 누르기를 받아 버리고, 입력칸의 포커스를 푼다 | UX-010 |

`RoomFormRoute`는 폼을 처음 그릴 때 `values.description`으로 `TextFieldState`를 만들고, 바뀔 때마다 지연 없이 `DescriptionChanged`를 보낸다([R-042](../research.md)). `BackHandler`는 언제나 켜 두고 `BackClicked`만 보낸다.

## 4. 스낵바

모두 `MinoSnackbarVisuals`로 띄운다([common-modules.md](./common-modules.md) §2). 새 안내를 띄울 때 떠 있던 것을 먼저 닫는다.

| 언제 | 첫째 줄 | 둘째 줄 | 아이콘 |
|---|---|---|---|
| 만들기 실패 | 저장하지 못했어요 | 잠시 후 다시 시도해 주세요 | `Error` |
| 편집 실패 | 수정하지 못했어요 | 잠시 후 다시 시도해 주세요 | `Error` |
| 인터넷이 끊겨 실패 | 인터넷 연결을 확인해 주세요 | 없음 | `Error` |
| 로그인하고 폼이 열림 | {수단} 계정으로 로그인되었어요 | `NEW`는 "만들기를 이어갈게요", `EXISTING`은 "저장한 장소도 모두 옮겼어요", `UNKNOWN`은 없음 | `None` |

실패는 `RoomFormRoute`가 `CollectDomainError`로 받아 고른다. 로그인 안내는 `RoomFormShell`이 한 번만 띄운다. 문구는 `login` spec의 UX-005를 따른다.
