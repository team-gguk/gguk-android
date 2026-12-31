# 계약: 초대의 기억과 참여

언제 기억하고 지우는지의 기준은 `onboarding-flow` spec FR-029와 FR-030이 정한다. 이 문서는 그 기준을 지키는 데 필요한 표면과, 스플래시에서 참여할 때의 결과를 정한다.

## 1. 기억한 초대

```kotlin
interface PendingInvitationRepository {
    suspend fun getInviteCode(): String?
    suspend fun remember(inviteCode: String)
    suspend fun forget(inviteCode: String)
    suspend fun clear()
}
```

| 함수 | 계약 |
|---|---|
| `remember` | 하나만 기억한다. 앞의 것을 덮어쓴다(TS-032) |
| `forget` | 저장된 값이 받은 값과 같을 때만 지운다. 참여하는 사이 다른 링크를 눌렀으면 새 초대를 남긴다 |
| `clear` | 값과 관계없이 지운다 |

로컬 저장소만 쓴다. 저장 실패는 도메인 예외가 아니다. 세션이 만료되어도 지우지 않는다.

**지우는 곳**

| 때 | 부르는 곳 |
|---|---|
| 스플래시에서 참여했다 | `SplashViewModel` |
| 스플래시에서 참여할 수 없다고 정해져 홈 위에 안내한다 | `:feature:main`. 확인창을 띄울 때 지운다([main-entry.md](./main-entry.md)) |
| 온보딩에서 참여했다, 참여할 수 없다고 안내했다 | `onboarding-flow` |
| 스플래시가 비회원을 메인 탭으로 보낸다 | `ResolveSplashEntryUseCase`, `SplashViewModel` |
| 비회원이 온보딩을 마치고 홈에 도착한다 | `onboarding-flow` |
| 회원이 로그아웃하거나 탈퇴한다 | `SessionManager`가 세션을 끝낼 때. 끝난 이유가 로그아웃이나 탈퇴일 때만 `clear()`를 부른다. 구현은 `onboarding-flow`(#341)가 맡는다([R-033](../research.md)) |

## 2. 참여

```kotlin
class AcceptInvitationUseCase {
    suspend operator fun invoke(inviteCode: String): InvitationAcceptance
}

sealed interface InvitationAcceptance {
    data class Joined(val roomId: String) : InvitationAcceptance
    data object Unavailable : InvitationAcceptance
}
```

`JoinRoomByInviteCodeUseCase`(미리보기 → 참여)를 부르고 결과를 가른다.

| 오퍼레이션 | 응답 | 결과 |
|---|---|---|
| `GET /api/v1/invitations/{code}` `jG_previewInvitation` | `200` | `room.id`로 참여를 부른다 |
| | `400` `VALIDATION_ERROR` · `403` `PERSONAL_ROOM_NOT_ALLOWED` · `404` `INVITATION_NOT_FOUND` | `Unavailable` |
| `POST /api/v1/rooms/{roomId}/members` `jG_joinRoom`, 본문 `inviteCode` | `200`. 이미 멤버여도 같다 | `Joined(roomId)` |
| | `400` `VALIDATION_ERROR` · `INVALID_INVITE_CODE`, `403` `SOCIAL_LOGIN_REQUIRED` · `PERSONAL_ROOM_NOT_ALLOWED`, `404` `INVITATION_NOT_FOUND` | `Unavailable` |
| 둘 다 | 연결 실패, `401`, 그 밖의 코드 | 받은 예외를 던진다. 초대를 남긴다 |

- 참여와 결과 분류만 한다. 온보딩 기록과 기억한 초대를 바꾸지 않는다([R-031](../research.md)).
- `SOCIAL_LOGIN_REQUIRED`는 비회원에게만 오는 응답이다. 회원일 때만 이 함수를 부르므로 따로 가르지 않는다.
- 응답만 잃은 뒤 다시 불러도 같은 결과다.

**결과를 받은 쪽이 하는 일**

기록을 먼저 하고 초대를 나중에 지운다. 그 사이에 앱이 꺼져도 초대가 남아 다시 처리된다.

| 부르는 쪽 | `Joined` | `Unavailable` |
|---|---|---|
| 스플래시 | `markCompleted()` → `forget()` → 그 방 상세 | `markCompleted()` → 초대 코드를 실어 홈. 초대는 메인이 안내할 때 지운다 |
| 온보딩 | [`onboarding-flow`의 계약](../../onboarding-flow/contracts/onboarding-flow-ui.md) §2가 정한다 | 같다 |

## 3. 온보딩 기록에 더하는 것

`OnboardingProgress`에 `sessionId: String?`를 더한다. `OnboardingProgressRepository`의 쓰기 함수(`setCurrentStep`, `setCreatedRoomId`, `setInvitedRoomId`, `markCompleted`)는 시그니처를 바꾸지 않고, 구현이 그때의 `SessionState.Active.id`를 한 번의 저장으로 함께 적는다. `reset()`은 이 값도 지운다.

세션이 `Active`가 아니면 쓰기 함수는 아무것도 적지 않는다. `sessionId` 없이 적으면 로그인 도입 전의 기록으로 읽히기 때문이다. `reset()`은 세션과 관계없이 지운다.

온보딩이 지켜야 하는 것은 다음과 같다. 스플래시가 멈춘 온보딩을 알아보는 데 필요하다([R-032](../research.md)).

- 프로필 설정을 열 때 `setCurrentStep(PROFILE)`을 부른다. 프로필이 서버에 저장된 뒤 다음 단계를 적기 전에 앱이 꺼져도 온보딩이 이어진다.
- 프로필 설정에서 로그인해 세션이 바뀌었고 그 계정에 프로필이 없다고 확인되면 `setCurrentStep(PROFILE)`을 다시 부른다. 확인하기 전에 적으면 프로필이 있는 계정에 온보딩이 다시 열릴 수 있다.
- 프로필을 저장한 직후, 참여나 다음 화면보다 먼저 다음 단계를 기록한다.
- 열렸을 때 기록이 `PROFILE`인데 프로필이 이미 있으면 다음 단계로 넘긴다.
- 열렸을 때 프로필이 있는 회원에게 기억한 초대가 있으면 먼저 참여하고 튜토리얼로 이어 간다. 스플래시가 초대 링크로 열었다고 알렸고 참여에 성공했을 때만 튜토리얼 없이 그 방 상세를 연다([R-036](../research.md)).
