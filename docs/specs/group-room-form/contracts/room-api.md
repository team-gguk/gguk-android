# 계약: 서버 API

꾹(GGUK) API 1.0.0의 방 엔드포인트 가운데 이 feature가 쓰는 셋이다. 출처와 조회 시점은 [blueprint.md](../blueprint.md)의 「인터페이스 계약」에 있다. 레이어의 작성 규칙은 [core/data/README.md](../../../../core/data/README.md)를 따른다.

## 1. 엔드포인트

| 오퍼레이션 | 성공 | 실패 |
|---|---|---|
| `POST /api/v1/rooms` (W4_createRoom) | `201` `{ data: Room }` | `400` VALIDATION_ERROR · `401` UNAUTHORIZED, TOKEN_EXPIRED, USER_NOT_REGISTERED · `403` SOCIAL_LOGIN_REQUIRED |
| `GET /api/v1/rooms/{roomId}` (W4_getRoomDetail) | `200` `{ data: RoomDetail }` | `401` · `403` SOCIAL_LOGIN_REQUIRED, NOT_ROOM_MEMBER · `404` |
| `PATCH /api/v1/rooms/{roomId}` (W4_updateRoom) | `200` `{ data: Room }` | `401` · `403` SOCIAL_LOGIN_REQUIRED, NOT_ROOM_OWNER, PERSONAL_ROOM_NOT_ALLOWED · `404` ROOM_NOT_FOUND |

만든 사용자를 방장으로 두는 것(FR-010)과 방장이 아닌 사용자의 편집을 막는 것(FR-014)은 서버도 지킨다.

## 2. 요청 본문 (`RoomRequest`)

| 필드 | 서버 | 보내는 값 |
|---|---|---|
| `name` | `string`, `minLength: 1`, 완성형 한글·자모·영문·숫자·공백만. `POST`에서 필수 | 앞뒤 공백을 뺀 이름 |
| `description` | `string` 또는 `null` | 비어 있으면 `null`. 기본값을 두지 않아 언제나 본문에 실린다([R-027](../research.md)) |
| `color` | 13색. `POST`에서 빼면 `gray`가 된다 | 언제나 보낸다. 새 방의 기본은 `red`다 |

`PATCH`는 셋 가운데 하나만 보내도 되지만 언제나 셋을 모두 보낸다.

서버는 이름 2~15자와 설명 30자를 검사하지 않는다. 상한은 클라이언트의 판정만 지킨다.

## 3. 응답

`Room`은 `id`, `type`, `name`, `description`, `color`, `ownerId`, `createdAt`이고, `RoomDetail`은 여기에 `pinCount`, `memberCount`, `lastSavedAt`, `commentCount`를 더한다. 봉투 `{ data }`는 `RoomApiService`가 벗긴다([ADR 2026-08-27](../../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)). `description`의 `null`은 `RoomMapper`가 빈 문자열로 바꾼다.

## 4. 색 식별자

`RoomMapper`가 표로 갖고 이름에서 만들어 내지 않는다([R-018](../research.md)). 모르는 값은 `GRAY`로 읽는다.

| `RoomColor` | 식별자 | `RoomColor` | 식별자 |
|---|---|---|---|
| `RED` | `red` | `PINK` | `pink` |
| `RED_ORANGE` | `red_orange` | `BLUE` | `blue` |
| `ORANGE` | `orange` | `BROWN` | `brown` |
| `LIME` | `lime` | `LIGHT_BLUE` | `light_blue` |
| `GREEN` | `green` | `PURPLE` | `purple` |
| `CYAN` | `cyan` | `GRAY` | `gray` |
| `VIOLET` | `violet` | | |

## 5. 실패

비2xx는 `MinoDomainException.Http`, 연결 실패는 `Network`, 인증 실패는 `Auth`로 올라온다([error_handling.md](../../../conventions/error_handling.md)). 이 feature는 `errorCode`로 나누지 않는다.
