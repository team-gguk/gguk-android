# 데이터 모델: 스플래시 화면

동작의 계약은 [contracts/](./contracts/)에 있고, 여기서는 타입과 저장하는 값을 정한다.

## 1. 도착지 (`:core:domain`)

`SplashEntry`는 봉인 타입이다.

| 리프 | 필드 | 뜻 |
|---|---|---|
| `Login` | `hasInvite: Boolean` | 로그인 화면. 초대로 온 사용자인지를 함께 알린다 |
| `Onboarding` | `fromInviteLink: Boolean` | 프로필 설정이나 멈춘 단계. 어느 쪽인지는 온보딩이 정한다. 값은 온보딩을 멈춘 회원이 초대 링크로 들어왔는지다 |
| `Main` | | 메인 탭 |
| `JoinInvitation` | `inviteCode: String` | 회원이 초대를 처리할 차례다. 참여는 아직 하지 않았다 |

실패는 리프로 두지 않고 예외로 던진다.

`InvitationAcceptance`는 참여의 결과다. `Joined(roomId: String)`와 `Unavailable`이 있다.

## 2. 온보딩 기록을 읽는 법

`OnboardingProgress`는 `onboarding-flow`가 소유한다. 이 설계는 `sessionId: String?`를 더해 읽는다([invitation-acceptance.md](./contracts/invitation-acceptance.md) §3).

| 이름 | 조건 |
|---|---|
| 마친 기록 | `isCompleted`이고 `sessionId`가 지금 `Active.id`와 같다 |
| 멈춘 온보딩 | `isCompleted`가 아니고, 다음 가운데 하나다. `sessionId`가 지금 `Active.id`와 같다. 또는 `sessionId`가 비어 있고 `lastStep`이 `PROFILE`이 아니다 |

`sessionId`가 비어 있는 것은 로그인 도입 전의 기록이거나 기록이 없는 것이다. 기록이 없을 때의 `lastStep`도 `PROFILE`이므로, `PROFILE`은 지금 세션의 기록일 때만 멈춘 것으로 본다([R-032](./research.md)). `isCompleted`가 `true`여도 서버의 답을 대신하지 못하고, 프로필을 한 번 확인하면 지금 ID로 다시 적힌다.

## 3. 화면 상태 (`:feature:splash`)

| `SplashUiState` | 타입 | 뜻 |
|---|---|---|
| `isSpinnerVisible` | `Boolean` | 3초가 지났고, 도착지가 정해지지 않았고, 확인창이 없다 |
| `joinFailure` | `JoinFailure?` | 참여하지 못했다는 확인창. `NETWORK`나 `TEMPORARY` |

| `SplashIntent` | 언제 |
|---|---|
| `Start(inviteCode: String?)` | 화면이 처음 열렸다 |
| `LoginFinished` | 로그인 화면이 닫혔다 |
| `JoinRetryClicked` | [다시 시도] |
| `JoinLaterClicked` | [나중에 하기], 뒤로가기 |

| `SplashSideEffect` | 뜻 |
|---|---|
| `OpenLogin(hasInvite)` | 로그인 화면을 연다 |
| `OpenOnboarding(fromInviteLink)` | 온보딩을 연다 |
| `OpenMain(startTab: String?)` | 메인을 연다. `null`이면 홈 |
| `OpenInvitedRoom(roomId)` | 초대받은 방 상세를 연다 |
| `OpenHomeWithUnavailableInvite(inviteCode)` | 홈을 열고 참여할 수 없다고 알린다 |

판정 실패의 안내는 사이드 이펙트가 아니라 도메인 에러 채널로 보낸다([error_handling.md](../../conventions/error_handling.md)).

```mermaid
stateDiagram-v2
    [*] --> 판정중
    판정중 --> 판정중: 실패, 3초 뒤 다시
    판정중 --> 로그인화면: Login
    로그인화면 --> 판정중: LoginFinished
    판정중 --> 전환: Onboarding, Main
    판정중 --> 전환: 3초, 마친 기록으로 Main
    판정중 --> 참여중: JoinInvitation
    참여중 --> 전환: Joined, Unavailable
    참여중 --> 로그인화면: 실패했고 세션이 None
    참여중 --> 확인창: 그 밖의 실패
    확인창 --> 참여중: JoinRetryClicked
    확인창 --> 전환: JoinLaterClicked
```

`로그인화면`, `전환`, `확인창`은 최소 노출 3초가 끝난 뒤에만 들어간다. 세션이 끝나 `SessionGuard`가 연 경우의 로그인 화면만 예외이며, 그 규칙은 [`anonymous-auth-session`](../anonymous-auth-session/blueprint.md)이 갖는다.

## 4. 기기에 저장하는 값

공유 `DataStore<Preferences>`에 둔다.

| 키 | 타입 | 없을 때 | 지우는 때 |
|---|---|---|---|
| `pending_invite_code` | `String` | 기억한 초대가 없다 | [invitation-acceptance.md](./contracts/invitation-acceptance.md) §1 |
| `onboarding_session_id` | `String` | 로그인 도입 전의 기록이다 | 온보딩 기록을 `reset()`할 때 |
| `main_last_tab` | `String` | 홈 | 지우지 않는다. 덮어쓴다 |

스플래시는 서버에서 받은 값을 저장하지 않는다.
