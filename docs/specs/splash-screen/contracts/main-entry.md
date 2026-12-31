# 계약: 스플래시에서 메인으로

`:core:navigation`의 `MainLauncher`에 싣는 값이다. 모두 `withFinish = true`로 연다. 스플래시는 열기 직전에 `MainEntryGate.markPassed()`를 부른다. 온보딩도 같은 extra로 메인을 열 수 있고, 그때는 게이트를 켜지 않는다.

| 도착지 | extra | 메인의 동작 | 근거 |
|---|---|---|---|
| 앱을 끄기 전에 보던 탭 | `EXTRA_MAIN_START_TAB: String` | 그 탭에서 시작한다. 없거나 모르는 값이면 홈 | FR-004 · EC-001 |
| 초대받은 방 상세 | `EXTRA_MAIN_ROOM_ID: String` (기존) | 저장 탭의 방 상세에서 시작한다 | FR-018 |
| 홈, 참여할 수 없다는 안내 | `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE: String` | 홈 위에 UX-009의 확인창을 띄우고, 띄울 때 `PendingInvitationRepository.forget(code)`를 부른다 | FR-019 |
| 홈 | 없음 | 홈에서 시작한다 | FR-020 |

- 시작 탭의 우선순위는 `EXTRA_MAIN_ROOM_ID`, 푸시 도착지, `EXTRA_MAIN_START_TAB`, 홈 순이다. 푸시 extra는 [push-deeplink-contract.md](../../push-notification/contracts/push-deeplink-contract.md)가 정한다.
- 확인창은 [확인]이나 뒤로가기로 닫는다. 닫으면 extra를 지워 화면이 다시 만들어져도 뜨지 않는다. 닫기 전에 다시 만들어지면 그대로 보인다.
- 안내를 띄울지는 `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE`가 있는지로 정한다. 값이 빈 문자열이면 안내만 띄우고 초대를 지우지 않는다. 온보딩에서 이미 참여한 방이 튜토리얼 사이에 없어져 실을 코드가 없는 경우다(`onboarding-flow` spec EC-025).
- 메인이 뜨기 전에 앱이 꺼지면 초대가 남아 다음 실행에서 다시 안내한다. 안내하지 않은 채 초대만 사라지지 않는다.

## 마지막 탭

```kotlin
interface LastMainTabRepository {
    suspend fun getLastTab(): String?
    suspend fun setLastTab(tab: String)
}
```

값은 `:feature:main`의 `MainTab.name`이다. 다른 모듈은 뜻을 해석하지 않고 넘기기만 한다. `MainShell`이 지금 탭이 바뀔 때마다 적는다. 방 상세나 장소 상세를 보고 있으면 그 화면이 속한 탭이다.
