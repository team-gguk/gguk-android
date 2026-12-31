# 계약: 도메인

`:core:domain`이 이 feature에 여는 표면이다. 작성 규칙은 [core/domain/README.md](../../../../core/domain/README.md)를 따른다. 모델은 [data-model.md](../data-model.md) §1에 있다.

## 1. `RoomRepository`

이 feature는 세 함수만 쓴다. 시그니처는 바꾸지 않는다.

```kotlin
suspend fun getRoom(roomId: String): Room
suspend fun createRoom(draft: RoomDraft): Room
suspend fun updateRoom(roomId: String, draft: RoomDraft): Room
```

| 함수 | 서버 | 부르는 곳 | 근거 |
|---|---|---|---|
| `getRoom` | `GET /api/v1/rooms/{roomId}` | 편집 폼을 열 때, 다시 시도할 때 | FR-013, FR-031 |
| `createRoom` | `POST /api/v1/rooms` | 저장 확인창의 [저장하기] | FR-010 |
| `updateRoom` | `PATCH /api/v1/rooms/{roomId}` | [방 편집 완료]. 세 값을 모두 보낸다 | FR-015, FR-029 |

셋 다 `RoomFormViewModel`이 직접 부른다. 실패는 `MinoDomainException`으로 던진다. `CreateRoomUseCase`는 없앤다([R-039](../research.md)).

## 2. `ValidateRoomNameUseCase`

```kotlin
class ValidateRoomNameUseCase @Inject constructor() {
    operator fun invoke(rawName: String): RoomNameValidation
}
```

| 입력 | 결과 | 근거 |
|---|---|---|
| `""`, `"   "` | `Blank` | EC-001 |
| `"민"` | `Invalid` | TS-003 |
| `"민호"`, 15자 | `Valid` | TS-003 |
| 16자 | `Invalid` | TS-003, EC-002 |
| 앞뒤에 공백을 붙인 15자 | `Valid` | TS-047 |
| 앞뒤에 공백을 붙인 1자 | `Invalid` | FR-003 |
| `"민호야 잘하자"` | `Valid` | TS-002 |
| `"민호야 잘하자^^"`, `"팀🎉"` | `Invalid` | TS-008, EC-005 |
| `"ㄱㄱ"` | `Valid` | EC-025 |

글자 종류를 먼저 보고, 통과한 값의 길이를 잰다.

## 3. `ValidateRoomDescriptionUseCase`

```kotlin
class ValidateRoomDescriptionUseCase @Inject constructor() {
    operator fun invoke(description: String): RoomDescriptionValidation

    companion object { const val MAX_LENGTH = 30 }
}
```

| 입력 | 결과 | 근거 |
|---|---|---|
| `""`, 30자 | `Valid` | FR-005 |
| 31자. 공백만 31자인 경우를 포함한다 | `TooLong` | TS-004, TS-048 |
| `👨‍👩‍👧` 30개 | `Valid` | EC-006, spec 4장 「글자 수」 |

글자는 [`graphemeLength()`](./common-modules.md)로 센다. 화면의 `n/30`도 `MAX_LENGTH`를 쓴다.

두 UseCase는 `suspend`가 아니며 글자를 입력할 때마다 불린다.
