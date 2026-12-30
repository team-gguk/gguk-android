# 계약: `LoginLauncher`

`:core:navigation`이 갖는다. `resultLauncher`로 열고 `withFinish`를 쓰지 않는다. 회원일 때 열지 않는다.

## 1. 진입 인자

| extra | 값 | 뜻 |
|---|---|---|
| `EXTRA_LOGIN_ENTRY` | `start` | 앱 시작의 로그인 화면. 기본값 |
| | `legacy_room` | 예전 공동방에서 연 로그인 화면. 둘러보기 대신 X |
| | `create_room` · `my_page` · `onboarding` | 로그인 시트. 문구는 spec US3의 표 |
| `EXTRA_LOGIN_HAS_INVITE` | `Boolean`, 기본 `false` | 초대로 들어왔다. `start`에서만 읽는다 |

## 2. 결과

| 코드 | 뜻 |
|---|---|
| `RESULT_OK` | 쓸 수 있는 세션이 있다. `start`에서는 둘러보기를 고른 비회원일 수 있다 |
| `RESULT_CANCELED` | 로그인하지 않았다 |

로그인해서 닫힌 `RESULT_OK`에는 다음을 싣는다. 둘러보기면 싣지 않는다.

| extra | 값 |
|---|---|
| `EXTRA_LOGIN_RESULT_PROVIDER` | `kakao` · `google` |
| `EXTRA_LOGIN_RESULT_HAS_PROFILE` | `Boolean` |
| `EXTRA_LOGIN_RESULT_ACCOUNT_KIND` | `new` · `existing` · `unknown` |

열렸을 때 이미 회원이면 수단은 비어 있을 수 있다. 호출자는 수단이 없으면 완료 안내를 띄우지 않는다.

## 3. 프로필 화면의 결과

온보딩의 프로필 화면에서 프로필이 있는 계정으로 로그인하면, `ProfileActivity`가 `RESULT_OK`에 `EXTRA_PROFILE_RESULT_SIGNED_IN = true`를 실어 닫는다. 값이 없으면 지금처럼 저장을 마친 것이다.
