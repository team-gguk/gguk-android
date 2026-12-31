# 계약: 도착지 판정

`:core:domain`이 갖는다. 어떤 경우에 온보딩을 여는지는 `onboarding-flow` spec이 정하고, 여기서는 그 기준을 판정표로 옮긴다([ADR 2026-08-29](../../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)). 타입의 필드는 [data-model.md](../data-model.md) §1이 정한다. 판정표는 이 문서에만 두고, `onboarding-flow`의 계약은 이 문서를 링크로 가리킨다.

```kotlin
class ResolveSplashEntryUseCase {
    suspend operator fun invoke(isInviteLinkEntry: Boolean): SplashEntry
}

class ResolveLocalSplashEntryUseCase {
    suspend operator fun invoke(isInviteLinkEntry: Boolean): SplashEntry.Main?
}
```

`isInviteLinkEntry`는 이번 실행이 초대 링크로 시작됐고 아직 로그인 화면을 거치지 않았을 때만 `true`다.

## 1. 판정표

위에서부터 처음 맞는 줄을 쓴다. "멈춘 온보딩"과 "마친 기록"의 뜻은 [data-model.md](../data-model.md) §2가 정한다.

| # | 조건 | 결과 | 함께 하는 일 | 근거 |
|---|---|---|---|---|
| 1 | 세션이 `None` | `Login(hasInvite = 기억한 초대가 있다)` | | FR-012 · FR-014 · FR-016 |
| 2 | 비회원, 초대 링크로 들어옴 | `Login(hasInvite = true)` | | FR-016 |
| 3 | 프로필이 없다 | `Onboarding(fromInviteLink = false)` | 온보딩 기록을 `reset()`한다. 기억한 초대는 둔다 | FR-003 · FR-017 |
| 4 | 멈춘 온보딩이 있다 | `Onboarding(fromInviteLink = 회원이고 초대 링크로 들어옴)` | | FR-013 · FR-022 · EC-010 · EC-011 |
| 5 | 회원, 기억한 초대가 있다 | `JoinInvitation(code)` | | FR-018 · FR-021 |
| 6 | 그 밖 | `Main` | `markCompleted()`. 비회원이면 기억한 초대를 지운다 | FR-004 · EC-013 |

초대 링크는 판정하기 전에 저장하므로 링크로 들어온 회원도 5번에 걸린다. 4번에서는 스플래시가 참여하지 않고 온보딩이 참여한다. 참여하지 못했을 때 튜토리얼로 이어 가야 하기 때문이다([R-036](../research.md)).

6번의 두 가지 일은 `onboarding-flow` spec FR-024(홈에 도착하면 마친 것으로 기록)와 FR-030(비회원으로 홈에 도착하면 초대를 지움)에서 온다.

## 2. 순서

1. `SessionRepository.currentState()`를 읽는다. `LegacyPending`이면 `resumeLegacySession()`을 부르고 다시 읽는다. 이어받기가 끝나기 전에는 아래로 가지 않는다(FR-015).
2. 1번과 2번 줄은 서버에 묻지 않고 정한다.
3. `ProfileRegistrationRepository.isRegistered()`를 온보딩 기록에 따른 분기보다 먼저 부른다. 이유는 위 ADR §결정 3항이 갖는다.
4. 3번 줄부터 판정한다.

## 3. 실패

| 상황 | 동작 | 근거 |
|---|---|---|
| 이어받기나 프로필 조회가 도메인 예외로 실패했다 | 세션 상태를 다시 읽는다. `None`이면 `Login`이다 | FR-014 · TS-020 |
| 프로필 조회가 실패했고 세션은 남아 있으며 마친 기록이 있다 | 프로필이 있는 것으로 보고 4번 줄부터 판정한다 | FR-011 · TS-029 |
| 그 밖 | 받은 예외를 그대로 던진다. 프로필이 없는 것으로 바꾸지 않는다 | FR-010 · EC-004 |

- 세션을 만드는 함수를 부르지 않는다(SC-007).
- 몇 번을 다시 불러도 안전하다. 초대에 참여하지 않는다.

## 4. 서버의 답 없이 정하는 도착지

`ResolveLocalSplashEntryUseCase`는 로컬 값만 읽는다. 아래가 모두 맞으면 `Main`, 아니면 `null`이다. 최소 노출이 끝났는데 §1의 판정이 끝나지 않았을 때만 쓴다.

- 세션이 `Active`이고 마친 기록이 있다.
- 초대 링크로 들어온 실행이 아니다.
- 회원이면 기억한 초대가 없다.

비회원이면 §1의 6번과 같이 기억한 초대를 지운다. 이 정리는 `Main`을 실제로 쓸 때 일어나야 하므로 이 함수가 아니라 호출자가 한다.
