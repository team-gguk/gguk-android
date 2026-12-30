# 계약: 프로필 화면 전환 (`:core:navigation` ↔ `:feature:profile`)

다른 feature가 프로필 설정 화면을 여는 유일한 표면이다. 형식은 [feature-navigation.md](../../../architecture/feature-navigation.md) 1장을 따른다.

## 계약 (`:core:navigation`)

```kotlin
interface ProfileLauncher : ActivityLauncher

const val PROFILE_ENTRY_POINT_ONBOARDING = "onboarding"
const val PROFILE_ENTRY_POINT_EDIT = "edit"

const val EXTRA_PROFILE_ENTRY_POINT = "profile_entry_point"
const val EXTRA_PROFILE_RESULT_SIGNED_IN = "profile_result_signed_in"
```

## 호출 방법

두 경로 모두 `resultLauncher`로 열고 `withFinish`를 쓰지 않는다.

| `EXTRA_PROFILE_ENTRY_POINT` | 여는 곳 | 여는 조건 |
|---|---|---|
| `onboarding` | `:feature:onboarding` | 세션이 있고 그 계정에 프로필이 없다(FR-021). 판정은 스플래시, 로그인, 온보딩이 이미 마쳤다 |
| `edit` | `:feature:mypage` | 프로필이 있는 사용자가 마이페이지를 보고 있다 |

값이 없거나 모르는 값이면 `edit`로 읽는다. 뒤로 나갈 수 있는 쪽이라 화면에 갇히지 않는다.

## 결과

| 코드 | extra | 뜻 | 호출자가 할 일 |
|---|---|---|---|
| `RESULT_OK` | 없음 | 저장했다 | 온보딩은 저장한 뒤의 사용자와 초대 정보로 다음 단계를 고른다(FR-008). 마이페이지는 완료를 안내한다(UX-009) |
| `RESULT_OK` | `EXTRA_PROFILE_RESULT_SIGNED_IN = true` | 저장하지 않았고, 프로필이 있는 계정으로 로그인했다. `onboarding`에서만 나온다 | 온보딩을 끝내고 홈이나 초대받은 방으로 보낸다(FR-018) |
| `RESULT_CANCELED` | 없음 | 저장하지 않고 닫았다. `edit`에서만 나온다 | 아무것도 하지 않는다 |

- 프로필의 값은 결과에 싣지 않는다. 값은 `ProfileRepository.observeProfile()`로 읽는다.
- 저장한 사용자가 회원인지 비회원인지도 싣지 않는다. 이 화면에 머무는 동안 바뀔 수 있으므로 호출자가 결과를 받은 뒤 세션에서 읽는다.
- 로그인 결과를 이 화면의 결과로 옮기는 규칙은 [login-launcher.md](../../login/contracts/login-launcher.md) §3과 같다.
