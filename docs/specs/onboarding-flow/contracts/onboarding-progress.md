# 계약: 온보딩 기록과 이어 갈 단계

`:core:domain`이 갖는다. 필드와 키는 [data-model.md](../data-model.md) §1이 정한다.

## 1. `OnboardingProgressRepository`

```kotlin
interface OnboardingProgressRepository {
    suspend fun getProgress(): OnboardingProgress
    suspend fun setCurrentStep(step: OnboardingStep)
    suspend fun setCreatedRoomId(roomId: String)
    suspend fun setInvitedRoomId(roomId: String)
    suspend fun markCompleted()
    suspend fun reset()
}
```

- 쓰기 함수가 세션 ID를 함께 적는 규칙은 [invitation-acceptance.md](../../splash-screen/contracts/invitation-acceptance.md) §3이 정한다.
- 서버에 묻지 않는다. 진행 상태는 이 기기에만 있다(FR-024).
- 저장 실패는 도메인 예외가 아니라 버그다. 잡지 않는다([error_handling.md](../../../conventions/error_handling.md) §3).

**쓰는 때**

| 때 | 부르는 것 | 부르는 곳 |
|---|---|---|
| 온보딩을 처음부터 시작한다 | `reset()` → `setCurrentStep(PROFILE)` | `OnboardingFlowViewModel` |
| 로그인한 계정에 프로필이 없다고 확인됐다 | `reset()` → `setCurrentStep(PROFILE)` | `ConfirmLoginProfileUseCase` |
| 로그인한 계정에 프로필이 있다고 확인됐다 | `reset()` → `markCompleted()` | `ConfirmLoginProfileUseCase` |
| 단계를 옮긴다 | [onboarding-flow-ui.md](./onboarding-flow-ui.md) §2의 전이 표 | `OnboardingFlowViewModel` |

스플래시가 쓰는 때는 [splash-entry-decision.md](../../splash-screen/contracts/splash-entry-decision.md)가 정한다.

## 2. `ResolveOnboardingStepUseCase`

```kotlin
class ResolveOnboardingStepUseCase {
    operator fun invoke(progress: OnboardingProgress, session: SessionState.Active): OnboardingStep
}
```

조회하지 않는 순수 함수다. 프로필이 이미 있는 사용자가 다음에 볼 단계를 돌려준다. 앱을 다시 켰을 때와 프로필을 막 저장했을 때 같은 표를 쓴다. 기억한 초대는 다루지 않는다. 초대가 있으면 이 함수를 부르기 전에 참여로 간다.

| `lastStep` | `createdRoomId` | 회원 | 비회원 |
|---|---|---|---|
| `PROFILE` | 무관 | `ROOM_FORM` | `TUTORIAL` |
| `ROOM_FORM` | 없음 | `ROOM_FORM` | `TUTORIAL` |
| `ROOM_FORM` | 있음 | `INVITE` | `TUTORIAL` |
| `INVITE` | 있음 | `INVITE` | `TUTORIAL` |
| `INVITE` | 없음 | `TUTORIAL` | `TUTORIAL` |
| `TUTORIAL` | 무관 | `TUTORIAL` | `TUTORIAL` |

근거는 FR-001, FR-004, FR-023, EC-021, EC-023, EC-034다.

## 3. `ConfirmLoginProfileUseCase`에 더하는 것

시그니처는 그대로다. 프로필이 있는지 확인하면 먼저 `reset()`을 부른다. 이어서 프로필이 없으면 `setCurrentStep(PROFILE)`을, 있으면 `markCompleted()`를 부른다. 확인하지 못해 예외가 나면 아무것도 적지 않는다([R-031](../research.md)).

## 4. 진입 판정

온보딩을 여는 기준은 spec FR-021, FR-022, FR-028이 정한다. 판정표는 [splash-entry-decision.md](../../splash-screen/contracts/splash-entry-decision.md)에만 둔다.
