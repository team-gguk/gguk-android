# 계약: `LoginLauncher`에 더하는 맥락

기존 인자와 결과는 [login-launcher.md](../../login/contracts/login-launcher.md)를 따른다. `add_method`는 **회원일 때만** 연다.

| extra | 값 | 뜻 |
|---|---|---|
| `EXTRA_LOGIN_ENTRY` | `add_method` | 로그인 수단 추가 시트 |
| `EXTRA_LOGIN_PROVIDERS` | `kakao` · `google`의 문자열 목록 | 시트에 보일 수단. `add_method`에서만 읽는다. 비어 있으면 바로 `RESULT_CANCELED`로 닫는다 |

| 결과 | 뜻 |
|---|---|
| `RESULT_OK` + `EXTRA_LOGIN_RESULT_PROVIDER` | 그 수단을 연결했다 |
| `RESULT_OK`, 수단 없음 | 이미 연결돼 있었다. 완료를 알리지 않고 목록만 다시 읽는다 |
| `RESULT_CANCELED` | 연결하지 않았다 |
