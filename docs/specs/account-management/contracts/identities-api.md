# 계약: 로그인 수단 API의 해석

`Authorization`은 신원 증명 플러그인이 싣는다. 401 `UNAUTHORIZED`·`TOKEN_EXPIRED`의 갱신도 플러그인이 한다.

| 요청 | 쓰는 값 |
|---|---|
| `GET /api/v1/users/me` | `data.identities[]`의 `provider`, `linkedAt` |
| `POST /api/v1/users/me/identities` | 본문 `{ provider, idToken }`. `google`·`kakao`만 보낸다. 201의 본문은 쓰지 않는다 |
| `DELETE /api/v1/users/me/identities/{provider}` | 200의 본문은 쓰지 않는다 |

| 응답 | 해석 |
|---|---|
| 추가 409 `IDENTITY_ALREADY_LINKED` | `USED_BY_OTHER_ACCOUNT` |
| 추가 409 `PROVIDER_ALREADY_LINKED` | `ALREADY_LINKED` |
| 해제 404 `IDENTITY_NOT_FOUND` | 성공 |
| 해제 409 `LAST_IDENTITY` | `Http(409)`로 던진다 |
| 조회 401 `USER_NOT_REGISTERED` | 빈 목록 |
| 추가 401 `INVALID_SOCIAL_TOKEN`, 502 `PROVIDER_UNAVAILABLE`, 그 밖 | 그대로 던진다 |
