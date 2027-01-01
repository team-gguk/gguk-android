# 계약: 온보딩 화면

`:feature:onboarding`이 갖는다. 상태의 필드는 [data-model.md](../data-model.md) §3, 문구는 spec이 정한다.

## 1. 그래프

| Route | 화면 |
|---|---|
| `OnboardingRelay` | 배경만 있는 시작 화면. 위임 화면이 열려 있거나 참여를 처리하는 동안 바탕이 된다 |
| `OnboardingInvite(roomId: String)` | 친구 초대 |
| `OnboardingTutorial` | 튜토리얼 |

- 셸은 `MinoScaffold`를 `bottomBar` 없이 연다(FR-005).
- 화면을 옮길 때는 앞 화면을 백스택에서 지운다. 친구 초대에서 공동방 폼을 열 때만 친구 초대를 남긴다.
- 그래프 이동과 사이드 이펙트의 수집은 셸 한 곳에서 한다.

## 2. 플로우

### 인텐트와 사이드 이펙트

```kotlin
sealed interface OnboardingFlowIntent : Intent {
    data class Start(val fromInviteLink: Boolean)
    data class DelegateOpened(val screen: DelegateScreen)
    data object ProfileSaved
    data object ProfileSignedIn
    data object ProfileCanceled
    data class RoomCreated(val roomId: String)
    data object RoomUpdated
    data object RoomFormSkipped
    data object RoomFormCanceled
    data object InviteClosed
    data object InviteBackClicked
    data object TutorialFinished
    data object InvitationRetryClicked
    data object InvitationLaterClicked
    data object InvitationUnavailableConfirmed
}

sealed interface OnboardingFlowSideEffect : SideEffect {
    data object LaunchProfile
    data class LaunchRoomForm(val roomId: String?)
    data class NavigateToInvite(val roomId: String)
    data object NavigateToTutorial
    data object NavigateToHome
    data class NavigateToHomeWithRoom(val roomId: String)
    data class NavigateToHomeWithUnavailableInvite(val inviteCode: String)
}
```

`DelegateOpened`는 Activity가 위임 화면을 실제로 연 뒤에 보낸다. 결과를 받은 인텐트를 처리하면 표시를 지운다.

### 시작

`Start`는 한 번만 처리한다. 위에서부터 처음 맞는 줄을 쓴다.

| # | 조건 | 하는 일 | 근거 |
|---|---|---|---|
| 1 | 결과를 기다리는 위임 화면이 있다 | 단계만 되살리고 결과를 기다린다. 판정 전에 온 결과는 이때 처리한다 | EC-019 |
| 2 | 마친 기록이 있다. 완료를 적은 뒤 메인을 열기 전에 꺼졌다가 되살아난 것이다 | 회원이고 기억한 초대가 있으면 `ProfileSignedIn`과 같이 참여한다. 없으면 아래 「마치기」의 도착지를 연다 | FR-021 |
| 3 | 멈춘 온보딩의 기록이 없다 | `reset()` → `setCurrentStep(PROFILE)` → `LaunchProfile` | FR-022 · FR-028 |
| 4 | 되살아났고 기록이 `PROFILE`이다 | `LaunchProfile` | EC-019 |
| 5 | 회원이고 기억한 초대가 있다 | `setCurrentStep(TUTORIAL)` → 참여. 도착지는 아래 「참여」가 `fromInviteLink`로 가른다 | FR-032 · FR-036 · FR-037 · EC-026 · EC-028 · EC-032 · EC-033 · EC-037 |
| 6 | 그 밖 | `ResolveOnboardingStepUseCase`가 정한 단계를 기록하고 연다 | FR-023 · EC-034 |

서버가 공동방을 만든 뒤 `RoomCreated`를 기록하기 전에 꺼졌으면 6번이 빈 폼을 다시 연다. 이 경우는 막지 않는다(EC-036, [R-041](../research.md)).

### 전이 표

기록이 끝난 뒤에 단계와 화면을 옮긴다. 지금 단계가 첫 칸과 같고 앞선 전이가 끝났을 때만 처리한다(UX-005).

| 단계 | 인텐트 | 기록 | 다음 |
|---|---|---|---|
| `PROFILE` | `ProfileSaved`, 회원이고 초대 있음 | `setCurrentStep(TUTORIAL)` | 참여 |
| `PROFILE` | `ProfileSaved`, 그 밖 | `ResolveOnboardingStepUseCase`가 정한 단계 | 회원은 `LaunchRoomForm(null)`, 비회원은 `NavigateToTutorial` |
| `PROFILE` | `ProfileSignedIn`, 초대 없음 | `markCompleted()` | `NavigateToHome` |
| `PROFILE` | `ProfileSignedIn`, 초대 있음 | 없음 | 참여 |
| `PROFILE` | `ProfileCanceled` | 없음 | `LaunchProfile` |
| `ROOM_FORM` | `RoomCreated(id)` | `setCreatedRoomId(id)` → `setCurrentStep(INVITE)` | `NavigateToInvite(id)` |
| `ROOM_FORM` | `RoomFormSkipped` | `setCurrentStep(TUTORIAL)` | `NavigateToTutorial`. 만든 방은 남는다 |
| `ROOM_FORM` | `RoomFormCanceled`, 만든 방 없음 | 없음 | `LaunchRoomForm(null)` |
| `ROOM_FORM` | `RoomUpdated`, 또는 `RoomFormCanceled`이고 만든 방 있음 | 없음 | 단계만 `INVITE`로. 남아 있던 친구 초대가 보인다 |
| `INVITE` | `InviteBackClicked` | 없음. 기록은 `INVITE`로 둔다(EC-023) | 단계만 `ROOM_FORM`으로 → `LaunchRoomForm(createdRoomId)` |
| `INVITE` | `InviteClosed` | `setCurrentStep(TUTORIAL)` | `NavigateToTutorial` |
| `TUTORIAL` | `TutorialFinished` | 아래 「마치기」 | |

### 참여

참여할 때마다 세션과 초대를 새로 읽는다. 결과의 분류는 [invitation-acceptance.md](../../splash-screen/contracts/invitation-acceptance.md) §2가 정한다. 참여하는 동안 `invitation`은 `InProgress`다.

| 결과 | 프로필을 막 저장했거나 이어 가는 중 | `ProfileSignedIn` 뒤 |
|---|---|---|
| `Joined(roomId)` | `setInvitedRoomId()` → `forget()` → `NavigateToTutorial` | `markCompleted()` → `forget()` → `NavigateToHomeWithRoom` |
| `Unavailable` | `Unavailable`을 보이며 `forget()`. [확인]이나 뒤로가기 → `NavigateToTutorial` | `markCompleted()` → `NavigateToHomeWithUnavailableInvite(code)`. 초대는 메인이 지운다 |
| 예외, 세션이 남아 있음 | `Failed`. [다시 시도] → 참여, [나중에 하기] → `NavigateToTutorial` | `Failed`. [다시 시도] → 참여, [나중에 하기] → `markCompleted()` → `NavigateToHome` |
| 예외, 세션이 끝남 | 확인창을 띄우지 않는다. 로그인 화면으로 보내는 것은 `anonymous-auth-session`이 맡는다 | 같다 |

- `Start`의 `fromInviteLink`가 참이면 가운데 열을 쓰되 `Joined`만 오른쪽 열과 같다. 성공하면 튜토리얼 없이 그 방으로 가고, 참여할 수 없거나 미루면 튜토리얼을 거친다(EC-028, EC-037, [R-043](../research.md)). [다시 시도]로 성공해도 같다.
- [나중에 하기]는 초대를 지우지 않는다(FR-034).
- 매핑되지 않은 예외도 `Failed`로 끝낸다. 진행 표시가 남아 화면이 멈추지 않게 한다. 그 뒤 예외를 다시 던져 [에러 처리](../../../conventions/error_handling.md) §4의 CEH에 닿게 한다. 취소는 그대로 전파한다.
- `isNetworkError`는 `MinoDomainException.Network`일 때만 `true`다.
- 참여하기 직전에 초대가 사라졌으면 참여 없이 [나중에 하기]와 같은 곳으로 간다.

이미 `invitedRoomId`가 있는데 새로 처리한 초대가 `Unavailable`이거나 미뤄졌으면 `invitedRoomId`를 그대로 두어 그 방으로 간다(EC-035, [R-042](../research.md)).

### 마치기

| 조건 | 하는 일 | 근거 |
|---|---|---|
| 비회원 | `markCompleted()` → 기억한 초대를 `clear()` → `NavigateToHome` | FR-030 |
| 회원, `invitedRoomId` 없음 | `markCompleted()` → `NavigateToHome`. 미뤄 둔 초대는 남긴다 | FR-019 · FR-034 |
| 회원, `invitedRoomId`의 방이 `Http(403)`이나 `Http(404)` | `markCompleted()` → `NavigateToHomeWithUnavailableInvite("")` | EC-025 |
| 회원, 방이 있거나 다른 이유로 확인하지 못함 | `markCompleted()` → `NavigateToHomeWithRoom` | FR-031 |

방은 `RoomRepository.getRoom()`으로 확인하고, 그동안 `invitation`을 `InProgress`로 둔다([R-034](../research.md)). 매핑되지 않은 예외는 방을 연 뒤 다시 던진다.

### 결과가 나온 뒤 기기에 적지 못했을 때

참여나 방 확인의 결과가 나온 뒤의 기록(`setInvitedRoomId`, `markCompleted`)과 초대 삭제(`forget`)가 실패해도 위 두 표의 다음 화면으로 간다. `invitation`을 `InProgress`에 남기지 않는다.

- 표의 순서에서 실패한 것 뒤에 남은 기록과 삭제는 하지 않는다. 방이나 완료를 적지 못했으면 초대가 남아, 앱을 다시 켰을 때 다시 참여한다.
- 참여한 방은 적지 못했어도 상태의 `invitedRoomId`에 둔다. 앱을 끄지 않고 튜토리얼을 마치면 그 방으로 간다.
- `ProfileSignedIn` 뒤 [나중에 하기]를 눌렀거나 참여할 초대가 없을 때의 `markCompleted()`도 같다.
- `Unavailable`을 보인 뒤 초대를 지우지 못해도 확인창은 그대로 둔다. [확인]이 다음 화면으로 간다.
- 방을 확인하지 않고 튜토리얼을 마치는 경우(비회원, 참여한 방이 없는 회원)는 이 규칙에 들지 않는다. 입력이 막히지 않아 다시 누를 수 있다.
- 화면을 옮긴 뒤 예외를 다시 던진다. 방을 확인하다 난 매핑되지 않은 예외도 있으면 그것을 던지고, 기록의 예외를 거기에 붙인다. 근거는 [막은 입력 해제 ADR](../../../adr/2027-01-01-release-blocked-input-on-uncaught-error.md)이다.

### 진행 상태에서 세션이나 초대를 읽지 못했을 때

`InProgress`인 동안 세션(`currentState`)이나 기억한 초대(`getInviteCode`)를 읽다 실패하면 `Failed`로 바꿔 [다시 시도]와 [나중에 하기]를 보인다. 초대와 기록은 그대로 둔다.

| 읽는 때 | 다음 |
|---|---|
| [다시 시도]를 누른 직후의 세션이나 초대 | `Failed`. 참여하지 않는다 |
| 참여가 예외로 끝난 뒤, 확인창을 띄울지 가르는 세션 | 세션이 끝났는지 알 수 없으므로 남아 있는 것으로 보고 `Failed`. `isNetworkError`는 참여의 예외로 정한다 |

- 확인창을 띄운 뒤 읽기의 예외를 다시 던진다. 참여가 매핑되지 않은 예외로 끝났으면 그것을 던지고, 읽기의 예외를 거기에 붙인다.
- 막지 않은 상태에서 읽다 실패한 것은 이 규칙에 들지 않는다.

### 겹쳐 그리는 것

셸이 그래프 위에 그린다([R-033](../research.md)).

| 상태 | 표시 |
|---|---|
| `InProgress` | 터치를 막는다. 1초 뒤부터 진행 표시를 보인다 |
| `Unavailable` | UX-008의 문구와 [확인]. 뒤로가기는 [확인]과 같다 |
| `Failed` | UX-009의 문구와 [나중에 하기], [다시 시도]. 뒤로가기는 [나중에 하기]와 같다 |

두 확인창은 바깥을 눌러도 닫히지 않는다. `MinoConfirmDialog`를 쓴다([shared-ui.md](./shared-ui.md) §1).

## 3. 뒤로가기

| 자리 | 동작 | 맡는 곳 |
|---|---|---|
| 친구 초대의 화면 뒤로가기와 시스템 뒤로가기 | `InviteBackClicked` | `InviteRoute` |
| 확인창이 떠 있음 | §2 「겹쳐 그리는 것」 | 셸 |
| 릴레이, 튜토리얼의 모든 단계 | 앱을 백그라운드로 보낸다. 기록과 단계를 바꾸지 않는다 | 셸 |
| 프로필 설정 | 앱을 백그라운드로 보낸다 | `:feature:profile` |
| 공동방 폼 | 앱을 백그라운드로 보낸다 | `:feature:roomform`(`group-room-form` spec FR-022) |

## 4. 친구 초대

`InviteIntent`는 `Load`, `ShareLink`, `CopyLink`다. `InviteSideEffect`는 `ShareInviteLink(link)`, `CopyInviteLink(link)`다. X와 뒤로가기는 단계를 옮기는 조작이라 콜백으로 올린다.

| 요소 | 규칙 | 근거 |
|---|---|---|
| 상단 바 | 왼쪽 뒤로가기, 오른쪽 X. 제목은 없다 | FR-006 · FR-013 |
| 제목, 그림, 본문 | FR-009의 문구 | FR-009 |
| 버튼 | [친구 초대하기], [초대 링크 복사]. 언제나 누를 수 있다 | FR-011 · FR-012 · UX-002 |
| 두지 않는 것 | 참여자 목록, 진행률 | FR-010 · UX-006 |

**안내**

| 상황 | 첫 줄 | 둘째 줄 | 아이콘 |
|---|---|---|---|
| 복사했다 | 클립보드에 복사되었어요. | 없음 | 체크 |
| 링크가 없는데 버튼을 눌렀다 | 초대 링크를 만들지 못했어요 | 잠시 후 다시 시도해 주세요 | 없음 |

- 아래쪽 버튼 영역에 `Modifier.snackbarAnchor()`를 붙여 그 위에 띄운다([shared-ui.md](./shared-ui.md) §1).
- 3초 뒤 거두는 것은 셸이 한다. 새 안내가 앞의 것을 바꾼다(EC-009).
- 링크를 만들지 못한 것은 버튼을 눌렀을 때 알리고, 그때 다시 만든다([R-012](../research.md)). 만들지 못한 링크로 공유 시트를 열거나 복사하지 않는다(EC-008).
- 공유 시트의 결과는 읽지 않는다.

## 5. 튜토리얼

| 요소 | 1~4단계 | 5단계 | 근거 |
|---|---|---|---|
| 상단 바 | "튜토리얼", [건너뛰기] | "튜토리얼" | FR-017 · FR-018 |
| 번호, 문구, 그림 | 단계의 것 | 단계의 것 | FR-014 |
| 툴팁 | 그림 위. 그 단계에 있는 동안 계속 보인다 | 없음 | FR-027 |
| 점 | 5개, 지금 단계만 선택 | 같다 | FR-015 |
| 아래쪽 버튼 | 없음 | "꾹 시작하기" | FR-018 |

- 모든 요소를 지금 페이지 하나에서 정한다(UX-004).
- 점을 누르거나 좌우로 넘겨 옮긴다. 페이지 위치는 저장하지 않는다.
- 그림과 툴팁은 눌러도 반응하지 않는다. 이 화면은 Repository나 UseCase를 쓰지 않는다(FR-020).
- [건너뛰기]와 "꾹 시작하기"는 같은 콜백을 부른다(FR-019).
