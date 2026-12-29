# 계약: 서버 인증 API

모두 `@SessionlessClient`로 부른다. 응답의 성공 봉투는 `{ data }`, 실패 본문은 `{ errorCode, message }`다. 조회한 OpenAPI의 출처와 시점은 [blueprint.md](../blueprint.md) 「인터페이스 계약」에 있다.

토큰 쌍 `AuthTokenResponse`: `accessToken`, `refreshToken`, `accessExpiresAt`, `refreshExpiresAt`. 네 필드 모두 필수이며 앱은 앞의 둘만 쓴다.

| 호출 | Bearer | 요청 본문 | 성공 | 문서에 적힌 실패 |
|---|---|---|---|---|
| `POST /api/v1/auth/guest` `OG_guest` | 없음, 또는 예전 세션의 Firebase ID 토큰 | 없음 | 200 토큰 쌍 | 401 `UNAUTHORIZED`·`TOKEN_EXPIRED` |
| `POST /api/v1/auth/login` `OG_login` | 비회원 세션이 있으면 그 access 토큰 | `provider`(`google`·`kakao`), `idToken` | 200 토큰 쌍 | 400 · 401 `INVALID_SOCIAL_TOKEN`·`UNAUTHORIZED`·`TOKEN_EXPIRED` · 500 · 502 `PROVIDER_UNAVAILABLE` |
| `POST /api/v1/auth/refresh` `OG_refresh` | 없음 | `refreshToken` | 200 토큰 쌍 | 400 · 401 `INVALID_REFRESH_TOKEN` |
| `POST /api/v1/auth/logout` `OG_logout` | access 토큰 | 없음 | 200 | 401 `UNAUTHORIZED`·`TOKEN_EXPIRED` |
| `DELETE /api/v1/users/me` `EG_withdraw` | access 토큰 | 없음 | 200 | 401 · 403 `GGUK_SESSION_REQUIRED` · 502 |

## 실패의 해석

| 호출 | 응답 | 처리 |
|---|---|---|
| refresh | 401 `INVALID_REFRESH_TOKEN` | **최종 거부.** 세션을 끝낸다 |
| refresh | 연결 문제 | 같은 토큰으로 즉시 한 번 더. 그래도 실패하면 세션을 유지하고 `Network` |
| refresh | 그 밖 | 세션을 유지하고 던진다 |
| guest (예전 세션) | 401 | Firebase ID 토큰을 새로 받아 한 번 더. 다시 `UNAUTHORIZED`면 최종 거부, 그 밖은 예전 세션을 유지하고 던진다 |
| login | 401 `UNAUTHORIZED`·`TOKEN_EXPIRED` | 비회원 세션을 갱신하고 한 번 더 |
| login | 401 `INVALID_SOCIAL_TOKEN`, 그 밖 | 비회원 세션을 유지하고 던진다 |
| logout · withdraw | 401 `UNAUTHORIZED`·`TOKEN_EXPIRED` | 갱신하고 한 번 더. 갱신이 최종 거부되면 logout은 `LOGGED_OUT`으로 마치고, withdraw는 `MEMBER_EXPIRED`로 끝내며 `Auth`를 던진다 |

`errorCode`는 이 표를 판정하는 `SessionManager`와 첨부 플러그인만 읽는다. 본문을 읽지 못하면 최종 거부로 보지 않는다. `errorCode`를 도메인 리프로 만들지 않는다([ADR](../../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)).
