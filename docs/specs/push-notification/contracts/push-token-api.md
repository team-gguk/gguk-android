# 계약: 푸시 토큰 등록 API

**대상**: FR-001·FR-002·FR-003·FR-015·FR-017

**근거**: OpenAPI `https://api.gguk.org/api-docs-json`, 조회 2026-12-30.

---

## 1. 엔드포인트

```
PUT /api/v1/users/me/push-token
```

설명: "FCM 등록 토큰. 로그인한 기기마다 하나씩 등록된다. 다른 계정이 등록한 토큰이면 현재 계정으로 옮긴다."

태그는 `user`이고 소유자는 `UserApiService`다([ADR 2026-08-28](../../../adr/2026-08-28-api-service-owned-per-server-tag.md)). `Authorization: Bearer`는 `minoIdentityProofPlugin`이 붙이고, 만료되면 갱신해 다시 보낸다.

**요청 본문**

```json
{ "token": "<FCM 등록 토큰>", "platform": "android", "appVersion": "1.1.0" }
```

| 필드 | 타입 | 제약 | 채우는 값 |
|---|---|---|---|
| `token` | string | 필수 | `PushTokenProvider.currentToken()` |
| `platform` | `"ios"` \| `"android"` | 선택 | 언제나 `"android"` |
| `appVersion` | string | 선택, 최대 32자 | 설치된 패키지의 `versionName`. 없으면 보내지 않는다([R-024](../research.md)) |

구버전(1.0.0, 1.0.1)은 `appVersion`을 보내지 않는다. 서버가 이것으로 업데이트 안내 대상을 가르는지는 서버의 확인이 필요하다(spec 4장).

**응답 (200)**: `{ "data": { "ok": true } }`. 본문은 쓰지 않고 2xx 여부만 본다.

**실패**

| 상태 | `errorCode` | 처리 |
|---|---|---|
| 400 | `VALIDATION_ERROR` | 삼킨다 |
| 401 | `UNAUTHORIZED` · `TOKEN_EXPIRED` | 첨부 플러그인이 갱신한다. 최종 거부되면 세션이 끝나고, 이 요청의 실패는 삼킨다 |
| 401 | `USER_NOT_REGISTERED` | 프로필 등록 전이다. 앱이 먼저 확인하므로([R-018](../research.md)) 정상 흐름에서는 오지 않는다. 오면 삼킨다 |

---

## 2. 데이터 흐름

```
registerCurrentToken()                       # Mutex로 discardToken()과 겹치지 않는다
  1. 세션이 없으면 끝
  2. 프로필 캐시가 없고 UserRemoteDataSource.isRegistered()도 false면 끝
  3. 토큰 상태가 DISCARD_PENDING이면 PushTokenProvider.deleteToken(). 실패하면 끝
  4. 상태를 IN_USE로 적는다
  5. PushTokenProvider.currentToken() → UserRemoteDataSource.putPushToken(token, platform, appVersion)

discardToken()
  상태가 CLEAN이면 끝. 아니면 DISCARD_PENDING을 적고 → PushTokenProvider.deleteToken() → CLEAN
```

어느 단계든 `MinoDomainException`과 기기 저장소의 `IOException`은 삼키고([R-025](../research.md)) `CancellationException`은 그대로 전파한다. 토큰 상태는 [data-model.md §5](../data-model.md)가 정한다.

---

## 3. 등록이 풀리는 때

앱은 등록 해제를 따로 요청하지 않는다(FR-015). `POST /api/v1/auth/logout`이 "이 세션이 등록한 푸시 토큰을 해제한다." 로그아웃과 탈퇴의 요청은 `account-management`가 보낸다.
