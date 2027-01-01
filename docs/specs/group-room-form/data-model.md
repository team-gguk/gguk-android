# 데이터 모델: 공동방 생성 및 편집 폼

[blueprint.md](./blueprint.md)에 딸린 문서다. 지금 상태만 담는다. 결정의 이유는 [research.md](./research.md)에 있다.

## 1. 도메인 모델 (`core/domain/src/main/kotlin/team/mino/core/domain/model/`)

### `Room`

이 feature가 읽는 필드만 적는다. 나머지는 다른 feature가 쓴다.

| 필드 | 타입 | 제약 |
|---|---|---|
| `id` | `String` | |
| `name` | `String` | 새 규칙으로 저장하면 2~15자다. 예전 방은 1자일 수 있다(EC-028) |
| `description` | `String` | 없으면 빈 문자열 |
| `color` | `RoomColor` | 예전 방과 개인방은 `GRAY`일 수 있다(EC-029) |

### `RoomColor`

`RED, RED_ORANGE, ORANGE, LIME, GREEN, CYAN, VIOLET, PINK, BLUE, BROWN, LIGHT_BLUE, PURPLE, GRAY`. 선언 순서가 색 칩의 배치 순서다.

| `companion object` | 값 | 근거 |
|---|---|---|
| `selectable: List<RoomColor>` | `entries - GRAY`. 고를 수 있는 12종 | FR-006 |
| `DEFAULT: RoomColor` | `RED`. 새 공동방의 처음 색 | FR-006, [R-039](./research.md) |

`GRAY`는 고를 수 없지만 방이 가질 수 있는 색이다.

### `RoomDraft`

저장할 값이다. 만들기와 편집이 함께 쓴다.

| 필드 | 타입 | 제약 | 근거 |
|---|---|---|---|
| `name` | `String` | 앞뒤 공백을 뺀 값 | FR-003 |
| `description` | `String` | 입력한 그대로. 비어 있을 수 있다 | FR-005 |
| `color` | `RoomColor` | nullable이 아니다 | FR-006 |

### `RoomNameValidation`

| 값 | 언제 | 화면 |
|---|---|---|
| `Valid` | 앞뒤 공백을 뺀 값이 2~15자이고 허용 글자만 있다 | 평소 상태 |
| `Blank` | 비었거나 공백만 있다 | 평소 상태. 버튼만 막는다(EC-001) |
| `Invalid` | 그 밖 | 오류 상태(FR-004) |

### `RoomDescriptionValidation`

| 값 | 언제 | 화면 |
|---|---|---|
| `Valid` | 0~30자 | 평소 상태 |
| `TooLong` | 30자 초과 | 오류 상태(FR-005) |

## 2. 검증 규칙

| 입력 | 규칙 | 판정하는 곳 | 근거 |
|---|---|---|---|
| 방 이름의 길이 | 앞뒤 공백을 빼고 내부 공백을 포함해 2~15자 | `ValidateRoomNameUseCase` | FR-003, FR-004 |
| 방 이름의 글자 | 완성형 한글, 한글 자모, 영문, 숫자, 내부 공백 | `ValidateRoomNameUseCase` | FR-004, EC-005, EC-025 |
| 방 이름의 중복 | 검사하지 않는다 | | FR-002, EC-003 |
| 방 설명의 길이 | 공백을 포함해 30자 이하. 사용자가 보는 글자 단위 | `ValidateRoomDescriptionUseCase` | FR-005 |
| 방 설명의 글자 | 제한하지 않는다 | | EC-006 |
| 대표 색상 | 언제나 하나. 다른 색으로 바꿀 뿐 해제하지 않는다 | `RoomFormViewModel` | FR-006 |

어느 입력도 길이를 넘었다고 막거나 자르지 않는다(EC-002). 서버는 길이를 검사하지 않으므로 상한을 지키는 곳은 이 판정뿐이다([room-api.md](./contracts/room-api.md)).

## 3. 화면 상태 (`:feature:roomform`)

### `RoomFormMode`

```kotlin
internal sealed interface RoomFormMode {
    val isOnboarding: Boolean

    data class Create(override val isOnboarding: Boolean) : RoomFormMode
    data class Edit(val roomId: String, override val isOnboarding: Boolean) : RoomFormMode
}
```

| | `Create(false)` | `Create(true)` | `Edit(_, false)` | `Edit(_, true)` |
|---|---|---|---|---|
| 들어온 곳 | 진입점 표 1~6 | 진입점 표 7 | 방 상세 [방 편집] | 친구 초대에서 뒤로 |
| 제목 | 공동방 만들기 | 공동방 만들기 | 공동방 편집 | 공동방 편집 |
| 버튼 | 방 생성하기 | 방 생성하기 | 방 편집 완료 | 방 편집 완료 |
| 상단 | 뒤로가기 | [건너뛰기] | 뒤로가기 | [건너뛰기] |
| 저장 확인창 | 있음 | 있음 | 없음 | 없음 |
| 고친 것이 없을 때의 버튼 | 해당 없음 | 해당 없음 | 비활성 | 활성 |
| 시스템 뒤로가기 | 이탈 판정 | 백그라운드로 | 이탈 판정 | 백그라운드로 |

### `RoomFormValues`

| 필드 | 타입 | 기본값 |
|---|---|---|
| `name` | `String` | `""` |
| `description` | `String` | `""` |
| `color` | `RoomColor` | `RoomColor.DEFAULT` |

`fun toDraft(): RoomDraft`가 이름의 앞뒤 공백을 뺀다.

### `RoomFormUiState`

| 필드 | 타입 | 기본값 | 뜻 |
|---|---|---|---|
| `mode` | `RoomFormMode` | 라우트에서 정한다 | |
| `values` | `RoomFormValues` | 기본값 | 지금 입력값 |
| `initial` | `RoomFormValues` | 기본값 | 처음 값. 편집은 불러온 값이다 |
| `nameValidation` | `RoomNameValidation` | `Blank` | |
| `descriptionValidation` | `RoomDescriptionValidation` | `Valid` | |
| `isLoading` | `Boolean` | 편집이면 `true` | 편집할 값을 불러오는 중 |
| `loadError` | `MinoDomainException?` | `null` | 불러오기 실패(FR-031) |
| `isSubmitting` | `Boolean` | `false` | 요청을 처리하는 중. 모든 조작을 막는다(UX-001, UX-010) |
| `isProgressVisible` | `Boolean` | `false` | 처리가 1초를 넘었다(UX-010) |
| `dialog` | `RoomFormDialog?` | `null` | 떠 있는 확인창. 한 번에 하나다(UX-008) |

파생 값은 필드로 두지 않는다.

| 이름 | 식 | 근거 |
|---|---|---|
| `isFormReady` | `!isLoading && loadError == null`. 거짓이면 폼을 그리지 않는다 | FR-031, [R-042](./research.md) |
| `isValid` | 이름과 설명의 판정이 모두 `Valid` | FR-007 |
| `isChanged` | `initial.toDraft() != values.toDraft()` | FR-021, FR-024, [R-040](./research.md) |
| `isSubmitEnabled` | `isValid`이고, `Edit(_, false)`이면 `isChanged`도 참 | FR-007, FR-029, FR-030 |
| `needsExitConfirm` | `!mode.isOnboarding && isChanged` | FR-021, FR-022, FR-024 |

`isSubmitEnabled`에 `isSubmitting`을 넣지 않는다. 처리 중에도 버튼의 색은 활성 그대로이고, 누름은 ViewModel이 무시한다([R-041](./research.md)).

### `RoomFormDialog`

`Save`, `ExitCreate`, `ExitEdit`. 문구는 UX-008의 표를 따른다.

### `RoomFormEntryUiState`

| 필드 | 타입 | 뜻 |
|---|---|---|
| `isFormVisible` | `Boolean` | 폼을 열어도 된다. 거짓이면 아무것도 그리지 않는다 |
| `loginNotice` | `LoginNotice?` | 로그인을 거쳐 왔을 때의 안내. `LoginNotice(provider: SocialProvider, accountKind: LoginAccountKind)` |

## 4. 상태 전이

```mermaid
stateDiagram-v2
    [*] --> Entry
    Entry --> Editing: 만들기, 회원이거나 로그인을 마침
    Entry --> Loading: 편집
    Entry --> Finished: 로그인하지 않음 / 온보딩의 비회원
    Loading --> Editing: 불러옴
    Loading --> LoadFailed: 실패
    LoadFailed --> Loading: 다시 시도
    Editing --> SaveDialog: 버튼 (만들기)
    SaveDialog --> Editing: 취소
    SaveDialog --> Submitting: 저장하기
    Editing --> Submitting: 버튼 (편집, 고친 것이 있음)
    Editing --> Finished: 버튼 (온보딩 재편집, 고친 것이 없음)
    Submitting --> Finished: 성공
    Submitting --> Editing: 실패. 확인창을 닫고 입력을 남긴다
    Editing --> ExitDialog: 뒤로가기, needsExitConfirm
    ExitDialog --> Editing: 취소
    ExitDialog --> Finished: 나가기
    Editing --> Finished: 뒤로가기, 바뀐 것이 없음 / 건너뛰기
    Finished --> [*]
```

- 온보딩에서 시스템 뒤로가기는 상태를 바꾸지 않고 앱을 백그라운드로 보낸다.
- `Loading`과 `LoadFailed`에서 뒤로 가면 확인창 없이 끝난다. 온보딩이면 백그라운드로 보내고, [건너뛰기]는 언제나 쓸 수 있다.
- 입력과 상태는 저장하지 않는다. 프로세스가 죽었다 살아나면 만들기는 처음 상태로, 편집은 다시 불러와서 연다(FR-028, [R-042](./research.md)).

## 5. DTO (`:core:data`)

서버 스키마와 변환은 [room-api.md](./contracts/room-api.md)가 정한다. 이 개정으로 바뀌는 것은 `RoomDraft.color`가 nullable이 아니게 된 것뿐이며 DTO의 필드는 그대로다.
