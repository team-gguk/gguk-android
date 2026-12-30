# 계약: 프로필 서버 API (`:core:data` ↔ 꾹 서버)

이 feature가 쓰는 엔드포인트와 값의 대응을 정한다. 도메인 표면은 [repository 계약](profile-repository-contract.md)이, 레이어 작성 규칙은 [`core/data/README.md`](../../../../core/data/README.md)가 정한다.

> **출처**: `gguk` — `https://api.gguk.org/api-docs-json` (꾹(GGUK) API 1.0.0) · **조회 시점**: 2026-12-30T07:52:12.250Z · 오퍼레이션 `J4_register`, `J4_getMe`, `J4_updateMe`
>
> `sdd-android openapi show`는 `minLength`와 `PATCH`의 `anyOf`를 펼치지 않는다. 두 값은 같은 날 원문 JSON에서 확인했다.

## 1. 쓰는 엔드포인트

| 메서드 · 경로 | 쓰는 때 | 관련 요구사항 |
|---|---|---|
| `POST /api/v1/users` | 온보딩에서 저장할 때. 개인방이 같은 요청에서 생긴다 | FR-007, FR-008 |
| `PATCH /api/v1/users/me` | 마이페이지에서 저장할 때. `POST`가 `409`일 때도 이어서 부른다 | FR-007, FR-009 |
| `GET /api/v1/users/me` | 캐시를 서버 값에 맞출 때 | FR-006 |

셋 다 `security: bearer`다. 토큰은 [신원 증명 첨부 계약](../../anonymous-auth-session/contracts/identity-proof-attachment.md)이 붙이므로 이 feature는 헤더를 다루지 않는다.

### 요청 본문

`POST`와 `PATCH`의 속성은 같다.

| 필드 | 타입 | 제약 |
|---|---|---|
| `nickname` | string | `minLength 2`, `maxLength 15`, `pattern ^[\uAC00-\uD7A3A-Za-z]+$` |
| `avatar.color` | string enum | `red` `red_orange` `orange` `lime` `green` `cyan` `violet` `pink` `blue` `brown` `light_blue` `purple` `gray` |

- `POST`는 두 필드가 모두 필수다. `PATCH`는 둘 중 하나만 있어도 된다(`anyOf`).
- 앱은 언제나 두 값을 함께 보낸다. 한 폼의 값을 통째로 저장하는 화면이라 나눠 보낼 이유가 없다.

### 성공 응답

`POST`는 `201`, 나머지는 `200`이다. 본문은 모두 같고 `data`로 감싼다.

| 필드 | 타입 | 이 feature의 사용 |
|---|---|---|
| `id` | uuid | 쓰지 않는다. 다른 feature의 `currentUserId()`가 쓴다 |
| `nickname` | string | 쓴다 |
| `avatar` | `{ color }`, nullable | 쓴다 |
| `createdAt` | date-time | 쓰지 않는다 |
| `identities` | `[{ provider, linkedAt }]` | 쓰지 않는다. 회원 여부는 세션이 안다 |

### 실패 응답

본문은 `{ errorCode, message }`이고 봉투가 없다.

| 상태 | `errorCode` | 오퍼레이션 | 처리 |
|---|---|---|---|
| `400` | `VALIDATION_ERROR` | `POST`, `PATCH` | 저장 실패(EC-014) |
| `401` | `USER_NOT_REGISTERED` | `GET` | 프로필이 없다는 정상 답. `null` |
| `401` | `USER_NOT_REGISTERED` | `PATCH` | 저장 실패. 마이페이지는 프로필이 있어야 열리므로 정상 흐름에서는 생기지 않는다 |
| `401` | `UNAUTHORIZED`, `TOKEN_EXPIRED` | 셋 다 | 세션 계층이 갱신하거나 끝낸다([`Auth` 계약](../../anonymous-auth-session/contracts/domain-exception-auth-leaf.md)) |
| `409` | `USER_ALREADY_REGISTERED` | `POST` | 실패가 아니다. 같은 값으로 `PATCH`를 부른다([R-058](../research.md)) |

## 2. spec과 어긋나는 지점

| # | 서버 문서 | spec | 처리 |
|---|---|---|---|
| 1 | 닉네임은 완성형 한글과 영문만 받는다. `PATCH`의 설명도 "공백·숫자 불가"다 | FR-002는 한글 자모, 숫자, 내부 공백도 허용한다 | **앱은 spec을 따른다.** 서버가 배포 전에 규칙을 넓힌다는 것이 spec 4장의 가정이다. 넓히기 전에는 해당 닉네임의 저장이 `400`으로 실패한다(EC-014). SC-004를 만족하려면 서버의 변경이 필요하다 |
| 2 | 프로필 없음이 인증 실패와 같은 `401`이다 | — | `errorCode`로 가른다. 읽는 곳은 `UserApiService`의 판정 하나다([ADR 2026-08-28](../../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)) |
| 3 | 응답의 `avatar`가 `null`일 수 있다. 언제 그런지는 문서에 없다 | FR-015는 고르지 않은 프로필도 기본 아바타를 갖는다 | `null`을 기본 아바타로 읽는다 |

서버에 요청할 닉네임 규칙은 `POST`와 `PATCH` 모두 `^[가-힣ㄱ-ㅎㅏ-ㅣA-Za-z0-9 ]+$`에 2~15자다. 앱은 앞뒤 공백을 빼고 NFC로 맞춘 값을 보낸다.

대응하는 API가 없는 요구사항은 없다. SC-003의 다른 표시(코멘트 작성자, 방 멤버, 장소 등록자)는 해당 조회 응답이 작성자의 `nickname`과 `avatar`를 함께 준다.

### 아바타 값 표

| `ProfileAvatar` | `avatar.color` | | `ProfileAvatar` | `avatar.color` |
|---|---|---|---|---|
| `Person1` | `red` | | `Person7` | `cyan` |
| `Person2` | `red_orange` | | `Person8` | `pink` |
| `Person3` | `orange` | | `Person9` | `blue` |
| `Person4` | `green` | | `Person10` | `brown` |
| `Person5` | `purple` | | `Person11` | `light_blue` |
| `Person6` | `lime` | | `Person12` | `violet` |
| | | | `Basic`(기본 아바타) | `gray` |

- 코드에서는 `ProfileMapper` 하나가 이 표를 갖는다. 선언 순서에서 끌어내지 않고 행마다 적는다([R-044](../research.md)).
- 모르는 문자열과 `null`은 기본 아바타로 읽는다. 서버가 색을 늘려도 조회는 실패하지 않는다.

## 3. 레이어 구성

세 오퍼레이션은 `user` 태그이고, 그 태그의 소유자는 `UserApiService` 하나다([ADR 2026-08-28](../../../adr/2026-08-28-api-service-owned-per-server-tag.md)).

```kotlin
// network/service/UserApiService.kt — 이 feature가 쓰는 함수
suspend fun getMe(): ProfileResponse?                              // USER_NOT_REGISTERED면 null
suspend fun register(request: ProfileRequest): ProfileResponse
suspend fun updateMe(request: ProfileRequest): ProfileResponse

// datasource/UserRemoteDataSource.kt — 이 feature가 쓰는 함수
suspend fun getMe(): ProfileResponse?
suspend fun register(request: ProfileRequest): ProfileResponse?    // 409면 null
suspend fun updateMe(request: ProfileRequest): ProfileResponse
```

- 봉투는 `UserApiService`가 벗긴다([ADR 2026-08-27](../../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)).
- `409`는 상태 코드만으로 뜻이 정해지므로 본문을 읽지 않고 `UserRemoteDataSourceImpl`에서 `null`로 바꾼다. 그 밖의 실패는 그대로 던진다.
- 같은 인터페이스의 `isRegistered()`, 푸시 토큰, 로그인 수단 함수는 다른 feature의 것이며 바꾸지 않는다.

## 4. 서버가 바뀌면 고칠 곳

| 바뀌는 것 | 고칠 곳 |
|---|---|
| 닉네임 규칙이 FR-002만큼 넓어진다 | 코드 변경 없음. 이 문서의 §2에서 1번을 지운다 |
| 아바타 색 | `ProfileMapper`의 표 |
| 프로필 없음의 신호가 `404`로 바뀐다 | `UserApiService`의 판정 하나 |
