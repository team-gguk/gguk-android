# 계약: 온보딩의 진입과 도착

작성 규칙은 [feature-navigation.md](../../../architecture/feature-navigation.md)가 정한다.

## 1. 온보딩을 여는 법

```kotlin
interface OnboardingLauncher : ActivityLauncher

onboardingLauncher.launch(
    activity,
    withFinish = true,
    intentBuilder = { putExtra(EXTRA_ONBOARDING_FROM_INVITE_LINK, fromInviteLink) },
)
```

| extra | 타입 | 기본값 | 뜻 |
|---|---|---|---|
| `EXTRA_ONBOARDING_FROM_INVITE_LINK` | `Boolean` | `false` | 온보딩을 멈춘 회원이 초대 링크를 눌러 열었다. 참여에 성공했을 때의 도착지만 가른다([onboarding-flow-ui.md](./onboarding-flow-ui.md) §2) |

- 어느 때 참을 싣는지는 [splash-entry-decision.md](../../splash-screen/contracts/splash-entry-decision.md) §1이 정한다.
- `OnboardingActivity`가 처음 만들어졌을 때만 읽는다. 시스템이 되살렸으면 거짓으로 다룬다. 앱을 다시 켠 경우의 규칙(FR-036)을 따르기 위해서다([R-043](../research.md)).
- 그 밖의 진입 인자는 없다. 시작할 단계는 온보딩 기록이, 초대는 `PendingInvitationRepository`가 정한다. `EXTRA_ONBOARDING_INVITE_CODE`를 지운다. 스플래시가 이 값을 싣지 않게 된 뒤에 지울 수 있다([R-029](../research.md)).
- 결과를 돌려주지 않는다. `OnboardingActivity`는 `exported = false`다.
- 세션이 `Active`일 때만 연다(spec §4).

## 2. 온보딩이 여는 화면

값의 뜻은 각 feature의 계약이 정한다. 여기서는 무엇을 싣고 어떤 인텐트로 옮기는지만 정한다. 인텐트는 [onboarding-flow-ui.md](./onboarding-flow-ui.md) §2에 있다.

| 화면 | 싣는 것 | 결과 | 인텐트 |
|---|---|---|---|
| 프로필 설정(`ProfileLauncher`) | `EXTRA_PROFILE_ENTRY_POINT = PROFILE_ENTRY_POINT_ONBOARDING` | `RESULT_OK` | `ProfileSaved` |
| | | `RESULT_OK` + `EXTRA_PROFILE_RESULT_SIGNED_IN = true` | `ProfileSignedIn` |
| | | 그 밖 | `ProfileCanceled` |
| 공동방 폼(`RoomFormLauncher`), 만들기 | `EXTRA_ROOM_FORM_ONBOARDING = true` | `created` + 방 ID | `RoomCreated(roomId)` |
| | | `skipped` | `RoomFormSkipped` |
| | | 그 밖 | `RoomFormCanceled` |
| 공동방 폼, 만든 방 고치기 | 위와 같고 `EXTRA_ROOM_FORM_ROOM_ID` | `updated` | `RoomUpdated` |
| | | `skipped` | `RoomFormSkipped` |
| | | 그 밖 | `RoomFormCanceled` |

프로필이 없는 계정으로 로그인하면 프로필 화면은 닫히지 않고 결과도 없다. 온보딩 기록은 `ConfirmLoginProfileUseCase`가 다시 적는다([onboarding-progress.md](./onboarding-progress.md) §3).

## 3. 도착지

모두 `mainLauncher.launch(activity, withFinish = true)`로 연다. extra의 뜻과 메인의 동작은 [main-entry.md](../../splash-screen/contracts/main-entry.md)가 정한다. `MainEntryGate`는 부르지 않는다([R-040](../research.md)).

| 도착지 | extra |
|---|---|
| 홈 | 없음 |
| 초대받은 방 상세 | `EXTRA_MAIN_ROOM_ID` |
| 홈과 참여할 수 없다는 안내. 프로필이 있는 계정으로 로그인한 직후 | `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE` = 초대 코드. 초대는 메인이 지운다 |
| 홈과 참여할 수 없다는 안내. 참여한 방이 튜토리얼 사이에 없어졌다 | `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE` = 빈 문자열. 지울 초대가 없다([R-034](../research.md)) |
