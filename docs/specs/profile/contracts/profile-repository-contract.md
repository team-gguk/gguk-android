# 계약: 프로필 도메인 (`:core:domain` ↔ `:core:data`)

프로필을 읽고 쓰는 도메인 표면이다. 모델과 캐시의 형태는 [data-model.md](../data-model.md)가, 서버 표현은 [API 계약](profile-api-contract.md)이 정한다.

## Repository (`core:domain/repository/ProfileRepository.kt`)

```kotlin
interface ProfileRepository {
    fun observeProfile(): Flow<Profile?>
    suspend fun refreshProfile()
    suspend fun registerProfile(profile: Profile)
    suspend fun updateProfile(profile: Profile)
    suspend fun currentUserId(): String?          // 다른 feature의 표면. 바꾸지 않는다
}
```

| 함수 | 성공 | 실패 |
|---|---|---|
| `observeProfile()` | 캐시의 프로필을 흘린다. 없으면 `null`. 바뀔 때마다 새 값을 흘린다 | 도메인 실패가 없다 |
| `refreshProfile()` | 서버의 값을 캐시에 쓴다. 서버에 프로필이 없으면 캐시를 비우고 정상으로 끝난다 | `MinoDomainException`. 캐시는 그대로다 |
| `registerProfile()` | 프로필을 처음 만들고 캐시에 쓴다. 이미 있으면 같은 값으로 수정한다 | `MinoDomainException`. 캐시는 그대로다 |
| `updateProfile()` | 프로필을 수정하고 캐시에 쓴다 | `MinoDomainException`. 캐시는 그대로다 |

`saveProfile()`은 없앤다. 등록과 수정 가운데 무엇을 부를지는 캐시가 아니라 화면을 연 경로가 정한다([R-057](../research.md)).

### 저장의 불변식

1. 서버가 성공을 답한 뒤에만 캐시를 쓴다. 실패하면 캐시와 서버의 값이 어긋나지 않는다(FR-012).
2. 캐시에는 보낸 값이 아니라 응답의 값을 쓴다.
3. 닉네임과 아바타는 한 번에 쓴다. 하나만 바뀐 상태는 관측되지 않는다.
4. `registerProfile()`이 만난 "이미 있음"은 실패가 아니다. 응답을 받지 못한 등록을 다시 시도하는 정상 경로다([R-058](../research.md)).

## UseCase (`core:domain/usecase/`)

```kotlin
enum class ProfileSaveMode { Register, Update }   // core:domain/model/

class ValidateNicknameUseCase {
    operator fun invoke(rawNickname: String): Boolean
}

class SaveProfileUseCase(profileRepository: ProfileRepository, validateNickname: ValidateNicknameUseCase) {
    suspend operator fun invoke(rawNickname: String, avatar: ProfileAvatar, mode: ProfileSaveMode)
}
```

- `ValidateNicknameUseCase`는 [data-model.md](../data-model.md) §2의 규칙 전체(길이 포함)를 판정한다. 화면의 실시간 판정과 저장이 같은 판정을 쓴다.
- `SaveProfileUseCase`는 판정을 `require`로 확인하고, 정규화한 닉네임으로 `mode`에 맞는 Repository 함수를 부른다. 저장 실패는 잡지 않는다.
- 유효하지 않은 닉네임이 여기까지 오는 것은 버그다. 도메인 예외로 바꾸지 않는다([error_handling.md](../../../conventions/error_handling.md) §1).

## 테스트 계약

| 대상 | 확인할 것 |
|---|---|
| `ValidateNicknameUseCase` | `민` 거절, `민호` 허용, `ㄱㄱ`·`abc1`·`12`·`민 호` 허용, `민호!`와 이모지 거절, 15자 허용과 16자 거절, `  민호  ` 허용, 공백만 거절, 분해형(NFD) 한글을 완성형과 같게 판정 |
| `SaveProfileUseCase` | 정규화한 값이 나간다. `mode`마다 맞는 함수를 부른다. 유효하지 않으면 Repository를 부르지 않는다. 실패를 그대로 던진다 |
| `UserRemoteDataSourceImpl` | `register()`의 `409`는 `null`, `400`과 `401`은 그대로 던진다 |
| `ProfileRepositoryImpl` | 캐시 유무와 관계없이 `registerProfile()`은 `POST`, `updateProfile()`은 `PATCH`를 부른다. `409` 뒤에 같은 값으로 `PATCH`를 부르고 그 응답을 캐시에 쓴다. 실패하면 캐시가 그대로다 |
| `ProfileMapper` | 13행의 왕복. 모르는 색과 `null`은 기본 아바타 |

`ProfileRepository`를 구현하는 다른 모듈의 테스트 fake도 새 표면에 맞춘다.
