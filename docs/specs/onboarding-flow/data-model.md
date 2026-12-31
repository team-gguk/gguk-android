# 데이터 모델: 앱 온보딩 플로우

[blueprint.md](./blueprint.md)에 속한다. 함수의 계약은 [contracts/](./contracts/)가 정한다.

## 1. 온보딩 기록 (`:core:domain`)

### `OnboardingStep`

| 값 | 단계 | 그리는 곳 |
|---|---|---|
| `PROFILE` | 프로필 설정 | `:feature:profile` |
| `ROOM_FORM` | 첫 공동방 생성 | `:feature:roomform` |
| `INVITE` | 친구 초대 | `:feature:onboarding` |
| `TUTORIAL` | 튜토리얼 | `:feature:onboarding` |

완료는 단계가 아니라 `isCompleted`가 든다. 튜토리얼 안의 1~5단계는 기록하지 않는다(FR-023).

### `OnboardingProgress`

이 기기에 하나만 있다.

| 필드 | 타입 | 기본값 | 뜻 | 근거 |
|---|---|---|---|---|
| `lastStep` | `OnboardingStep` | `PROFILE` | 마지막으로 연 단계 | FR-023 · FR-024 |
| `createdRoomId` | `String?` | `null` | 온보딩에서 만든 공동방 | FR-008 · FR-026 · UX-001 |
| `invitedRoomId` | `String?` | `null` | 초대로 참여한 방. 튜토리얼을 마친 뒤의 도착지다 | FR-031 |
| `isCompleted` | `Boolean` | `false` | 홈이나 초대받은 방에 도착했다 | FR-021 · FR-024 |
| `sessionId` | `String?` | `null` | 기록한 세션. `splash-screen`이 더한다([invitation-acceptance.md](../splash-screen/contracts/invitation-acceptance.md) §3) | FR-028 |

"마친 기록"과 "멈춘 온보딩"의 조건은 [splash-screen data-model.md](../splash-screen/data-model.md) §2가 정한다. 이 문서들에서 "지금 온보딩의 기록"은 그 "멈춘 온보딩"을 뜻한다.

### 저장

공유 `DataStore<Preferences>`에 둔다([R-007](./research.md)).

| 키 | 필드 | 값이 없을 때 |
|---|---|---|
| `onboarding_last_step` | `lastStep`. enum 이름으로 담는다 | `PROFILE`. 모르는 이름도 같다 |
| `onboarding_created_room_id` | `createdRoomId` | `null` |
| `onboarding_invited_room_id` | `invitedRoomId` | `null` |
| `onboarding_completed` | `isCompleted` | `false` |

`sessionId`의 키는 `splash-screen`의 data-model이 정한다.

## 2. 기억한 초대

온보딩은 `PendingInvitationRepository`로 읽고 지우기만 한다. 저장하는 값과 자리는 `splash-screen`의 data-model이 정한다. 온보딩의 상태에 초대 코드를 담아 두지 않는다. 초대 링크로 열렸는지는 ViewModel이 들고 있고 저장하지 않는다([R-043](./research.md)).

## 3. 화면 상태 (`:feature:onboarding`)

### `OnboardingFlowUiState`

| 필드 | 타입 | 초기값 | 뜻 |
|---|---|---|---|
| `isLoading` | `Boolean` | `true` | 시작할 단계를 정하는 중 |
| `step` | `OnboardingStep` | `PROFILE` | 지금 단계 |
| `createdRoomId` | `String?` | `null` | 온보딩에서 만든 공동방 |
| `invitedRoomId` | `String?` | `null` | 초대로 참여한 방 |
| `invitation` | `InvitationStatus` | `Idle` | 참여의 진행과 결과 |

### `InvitationStatus`

| 값 | 필드 | 화면 |
|---|---|---|
| `Idle` | | 아무것도 겹치지 않는다 |
| `InProgress` | `isProgressVisible: Boolean` | 입력을 막는다. 1초가 지나면 진행 표시를 보인다(UX-007) |
| `Unavailable` | | UX-008의 확인창 |
| `Failed` | `isNetworkError: Boolean` | UX-009의 확인창 |

### 되살아날 때 필요한 값

`SavedStateHandle`에 둔다. 앱을 새로 켜면 비어 있다([R-030](./research.md)).

| 값 | 뜻 |
|---|---|
| 시작했는지 | 스플래시가 연 것인지 시스템이 되살린 것인지를 가른다 |
| `openedDelegate: DelegateScreen?` | 결과를 기다리는 위임 화면. `PROFILE`, `ROOM_CREATE`, `ROOM_EDIT` |

### `InviteUiState`

`isLoading: Boolean`(초깃값 `true`)과 `inviteLink: String?`(초깃값 `null`)를 든다. 버튼의 활성 여부는 두지 않는다(UX-002).

### `TutorialStep`

`STEP_1`~`STEP_5`. 값마다 안내 문구, 그림, 캐릭터, `tooltip: TutorialTooltip?`을 함께 든다. 번호는 선언 순서에서 나온다. 문구의 원본은 spec FR-014와 FR-027이다.

`TutorialTooltip`은 문구, 방향(`position`), 말풍선에서 화살표가 붙는 자리(`align`), 화살표가 가리키는 지점을 든다. 지점은 그림의 폭과 높이에 대한 0~1의 비율이다. `STEP_5`만 `null`이다([R-037](./research.md)).

## 4. 지켜야 하는 조합

| 규칙 | 지키는 곳 | 근거 |
|---|---|---|
| `INVITE`이면 `createdRoomId`가 있다 | `ResolveOnboardingStepUseCase`가 없으면 `TUTORIAL`로 바꾼다 | FR-004 |
| `createdRoomId`가 있으면 새 방을 만드는 폼을 열지 않는다 | 같은 UseCase와 전이 표 | UX-001 |
| 비회원의 단계는 `PROFILE`과 `TUTORIAL`뿐이다 | 같은 UseCase | FR-001 · EC-021 |
| 다른 계정의 기록에 이어 적지 않는다 | 새로 시작할 때와 `ConfirmLoginProfileUseCase`가 `reset()`을 먼저 부른다 | FR-028 |
