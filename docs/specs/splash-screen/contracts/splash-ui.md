# 계약: 스플래시 화면

`:feature:splash`가 갖는다. 밖에 드러나는 것은 `SplashActivity`와 `SplashDeepLinkIntentFactory`의 구현뿐이다. 상태의 필드와 전이는 [data-model.md](../data-model.md) §3이 정한다.

## 1. 진입

| 인텐트 | 다루는 법 |
|---|---|
| `MAIN` / `LAUNCHER` | 앱 아이콘 실행 |
| `VIEW` `https://gguk.org/r/{code}` | 초대 링크 실행. `{code}`가 비어 있으면 앱 아이콘 실행과 같다 |
| 위와 같으나 `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`가 있다 | 최근 앱에서 다시 연 것이다. 링크를 쓰지 않는다 |

- 초대 링크를 받았는데 태스크의 첫 Activity가 아니거나 `onNewIntent`로 받았으면, 같은 링크를 실어 자기를 `NEW_TASK | CLEAR_TASK`로 다시 연다([R-029](../research.md)).
- 푸시 도착지 extra가 있는 인텐트는 알림에서 온 것이다. 초대 링크가 함께 있어도 새로 받은 링크로 다루지 않고 도착지만 갱신한다([R-035](../research.md)).
- 화면이 다시 만들어지면 링크를 새로 받은 것으로 다루지 않는다. 링크를 이미 썼는지와 로그인 화면이 떠 있는지는 `SavedStateHandle`에 둔다. 로그인 화면이 떠 있던 상태로 되살아나면 결과를 받은 뒤에 판정한다.

## 2. 화면

| 요소 | 규칙 | 근거 |
|---|---|---|
| 워드마크, 소개 문구, 마스코트 | 언제나 보인다 | FR-001 · UX-004 |
| 스피너 | 소개 문구 아래, 가로 중앙, 28dp. `isSpinnerVisible`일 때만 | FR-006 |
| 스낵바 | 셸의 호스트로 올린다. 위치와 3초 뒤 거두는 것은 셸이 맡는다([공용 모듈 계약](../../group-room-form/contracts/common-modules.md) §2). 버튼과 닫기가 없다 | UX-003 · UX-008 |
| 확인창 | `joinFailure`가 있을 때. `MinoConfirmDialog`를 쓴다(같은 문서 §1). 바깥을 눌러도 닫히지 않는다 | UX-010 · FR-005 |

브랜드 화면은 터치와 제스처를 받지 않는다(FR-005).

**문구**

| 상황 | 첫 줄 | 둘째 줄 |
|---|---|---|
| 판정 실패, `Network` | 인터넷 연결을 확인해 주세요 | 없음 |
| 판정 실패, 그 밖 | 시작하지 못했어요 | 다시 시도하고 있어요 |
| 참여 실패, `Network` | 방에 참여하지 못했어요 | 인터넷 연결을 확인해 주세요 |
| 참여 실패, 그 밖 | 방에 참여하지 못했어요 | 잠시 후 다시 시도해 주세요 |

확인창의 버튼은 [나중에 하기]와 [다시 시도]다. 뒤로가기는 [나중에 하기]와 같다(EC-014).

## 3. 시간

| 규칙 | 값 | 근거 |
|---|---|---|
| 최소 노출. 스피너, 스낵바, 확인창은 그 뒤에만 | 3초 | FR-001 · UX-002 · UX-005 |
| 판정이 실패한 뒤 다시 시도하기까지 | 3초, 횟수 상한 없음 | FR-010 |
| 직전 스낵바가 뜬 때부터 다음 스낵바까지 | 10초 이상 | UX-006 |

- 3초가 되기 전에 실패했으면 기억해 두고, 3초에도 정해지지 않았으면 그때 알린다(EC-008).
- 재시도는 도메인 예외를 받는 것에만 묶지 않는다([R-013](../research.md)).
- 참여는 자동으로 다시 시도하지 않는다. 매핑되지 않은 실패로 끝나도 "그 밖"의 확인창을 띄워 화면이 멈춘 채 남지 않게 한다. 확인창을 띄운 뒤 예외를 다시 던진다.

## 4. 전환

| 도착지 | 수단 |
|---|---|
| 로그인 | `LoginLauncher`를 `start`와 `EXTRA_LOGIN_HAS_INVITE`로 연다. 결과를 받아야 하므로 스플래시를 끝내지 않는다([login-launcher 계약](../../login/contracts/login-launcher.md)) |
| 온보딩 | `OnboardingLauncher`, `withFinish = true`. 판정의 `fromInviteLink`를 `EXTRA_ONBOARDING_FROM_INVITE_LINK`로 싣는다([onboarding-launcher 계약](../../onboarding-flow/contracts/onboarding-launcher.md) §1). 단계도 초대 코드도 싣지 않는다 |
| 메인 | [main-entry.md](./main-entry.md) |

로그인에서 돌아오면 `isInviteLinkEntry = false`로 다시 판정한다. 회원이 되었으면 기억한 초대로 참여하고(TS-027), 둘러보기를 골랐으면 US1의 표를 따른다. 이때의 메인은 직전 탭이 아니라 홈이다([R-030](../research.md)).
