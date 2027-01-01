# 계약: 첫 공동방의 초대 링크

친구 초대가 내보낼 링크를 준비하는 길이다(FR-008). 받은 초대에 참여하는 길은 [invitation-acceptance.md](../../splash-screen/contracts/invitation-acceptance.md)가 정한다.

## 1. 서버

`POST /api/v1/rooms/{roomId}/invitations` `jG_createInvitation`. 경로 파라미터 `roomId`만 받고 본문이 없다. 멤버당 초대는 하나다. 이미 발급했으면 같은 코드를 돌려주고 만료가 없다.

| 응답 | 내용 | 처리 |
|---|---|---|
| `200` | `data.code`: 영문 대문자와 숫자 6자 | 링크를 만든다 |
| `400` | `VALIDATION_ERROR` | `Http` |
| `401` | `UNAUTHORIZED` · `TOKEN_EXPIRED` · `USER_NOT_REGISTERED` | `Auth` |
| `403` | `SOCIAL_LOGIN_REQUIRED` · `NOT_ROOM_MEMBER` · `PERSONAL_ROOM_NOT_ALLOWED` | `Http` |
| `404` | `ROOM_NOT_FOUND` | `Http` |

`403`은 온보딩의 정상 경로에서 오지 않는다. 회원이 방금 만든 공동방에만 부르기 때문이다. 화면은 실패를 코드로 가르지 않는다.

## 2. 도메인 표면

```kotlin
interface RoomInvitationRepository {
    suspend fun issueInviteCode(roomId: String): String
}

interface InviteLinkBuilder {
    fun build(inviteCode: String): String
}

class GetInviteLinkUseCase {
    suspend operator fun invoke(roomId: String): String
}
```

`RoomInvitationRepository`에서 이 계약이 쓰는 함수만 적었다.

- 실패는 `MinoDomainException`으로 던진다. 빈 링크로 바꾸지 않는다(EC-008).
- 코드와 링크를 저장하지 않는다. 다시 불러도 같은 코드가 온다(TS-043).
- 링크는 `https://gguk.org/r/{code}`다. 이 형식은 `:core:data`의 구현 한 곳만 안다([ADR 2026-08-24](../../../adr/2026-08-24-invite-link-assembly-domain-interface.md), [R-028](../research.md)).

## 3. 화면에서의 실패

[onboarding-flow-ui.md](./onboarding-flow-ui.md) §4가 정한다.
