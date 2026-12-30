# 데이터 모델: 프로필 설정 및 수정

지금의 설계 상태만 담는다. 결정의 이유는 [research.md](./research.md)에 있다.

## 1. 도메인 모델 (`core:domain/model/`)

### `Profile`

| 필드 | 타입 | 규칙 |
|---|---|---|
| `nickname` | `String` | §2로 정규화한 값 |
| `avatar` | `ProfileAvatar` | 항상 값이 있다. 고르지 않았으면 `Default` |

계정마다 하나다. 프로필이 없는 상태는 `null`로 나타낸다.

### `ProfileAvatar`

`Person1`~`Person12`와 `Basic`의 13항목이다.

| 멤버 | 값 | 쓰는 곳 |
|---|---|---|
| `Default` | `Basic` | 고르지 않은 상태, 고르지 않은 저장, 읽을 수 없는 서버 값 |
| `selectable` | `Basic`을 뺀 12항목, 디자인 목록의 순서 | 아바타 목록 |

"고르지 않음"과 "기본 아바타로 저장됨"은 같은 상태다(FR-006, FR-015). 그래서 화면도 `null`을 쓰지 않고 `Default`를 쓴다. 서버의 색과의 대응은 [API 계약](./contracts/profile-api-contract.md)의 아바타 값 표가 정한다.

### `ProfileSaveMode`

`Register`(온보딩), `Update`(마이페이지).

## 2. 닉네임 규칙

정규화와 판정은 `:core:domain`이 갖고 화면, 비교, 저장이 함께 쓴다.

```kotlin
// model/Nickname.kt
fun String.toNormalizedNickname(): String
```

| 순서 | 규칙 | 근거 |
|---|---|---|
| 정규화 1 | 유니코드 NFC로 맞춘다. 분해된 한글이 한 글자로 세어진다 | spec 4장 「한글 한 글자는 획이나 낱자 수와 관계없이 1자」 |
| 정규화 2 | 앞뒤 공백을 뺀다. 내부 공백은 그대로 둔다 | FR-002, EC-008 |
| 문자 | `가-힣`, `ㄱ-ㅎ`, `ㅏ-ㅣ`, `A-Z`, `a-z`, `0-9`, 일반 공백(U+0020) | FR-002, TS-013, TS-024 |
| 길이 | 2~15자 | FR-002, TS-012, TS-017 |

허용하는 문자는 NFC에서 모두 코드 유닛 하나라 `String.length`가 화면의 글자 수와 같다. 입력하는 값은 정규화하거나 자르지 않고 그대로 보인다(FR-014).

## 3. 저장 계층 (`core:data`)

원본은 서버이고 기기의 값은 마지막 응답의 캐시다.

| 항목 | 내용 |
|---|---|
| 저장소 | 앱이 함께 쓰는 `DataStore<Preferences>` |
| 키 | `profile_nickname`, `profile_avatar`(도메인 항목의 이름) |
| 읽기 | 두 키가 모두 있을 때만 `ProfileEntry`, 아니면 `null`. 모르는 아바타 이름은 `Default` |
| 쓰기 | 한 트랜잭션에서 두 키를 함께 쓰고 함께 지운다 |
| 비우는 때 | 서버에 프로필이 없다고 확인했을 때, 세션이 끝나거나 바뀌었을 때(세션 계층이 비운다) |

캐시는 표시와 채우기에만 쓴다. 등록할지 수정할지를 캐시로 판단하지 않는다. 입력 중인 값은 캐시에도 `SavedStateHandle`에도 저장하지 않는다(FR-019).

## 4. 화면 상태 (`:feature:profile`)

### `ProfileUiState`

| 필드 | 타입 | 처음 값 |
|---|---|---|
| `entryPoint` | `ProfileEntryPoint` | 라우트 인자 |
| `nickname` | `String` | `""` |
| `avatar` | `ProfileAvatar` | `Default` |
| `isNicknameValid` | `Boolean` | `false` |
| `isNicknameTouched` | `Boolean` | `false` |
| `savedProfile` | `Profile?` | `null`. 마이페이지에서만 채운다 |
| `isGuest` | `Boolean` | `false`. 세션을 읽기 전에 회원에게 로그인 버튼이 비치지 않는다 |
| `isSaving` | `Boolean` | `false` |
| `isSaveProgressVisible` | `Boolean` | `false` |
| `isLeaveDialogVisible` | `Boolean` | `false` |

| 파생 값 | 식 | 관련 요구사항 |
|---|---|---|
| `isUnedited` | 정규화한 닉네임과 아바타가 `savedProfile`과 같다. `savedProfile`이 없으면 빈 닉네임, `Default`와 비교한다 | FR-013 |
| `hasChanges` | `savedProfile != null && !isUnedited` | FR-004, FR-013 |
| `isSaveEnabled` | `isNicknameValid && (entryPoint == Onboarding \|\| hasChanges)` | FR-004 |
| `isClearEnabled` | `nickname.isNotEmpty() \|\| avatar != Default` | FR-005 |
| `isNicknameErrorVisible` | `isNicknameTouched && !isNicknameValid` | FR-011, EC-010 |
| `isBackVisible` | `entryPoint == MyPage` | FR-010 |
| `isLoginVisible` | `entryPoint == Onboarding && isGuest` | FR-016 |

### 상태 전이

| 사건 | 닉네임과 아바타 | `isNicknameTouched` | 그 밖 |
|---|---|---|---|
| 온보딩 진입 | 빈 값, `Default` | 거짓 | |
| 저장된 값 도착, 고치지 않았다 | 저장된 값 | 거짓 | `savedProfile` 갱신, 닉네임 판정 |
| 저장된 값 도착, 고쳤다 | 그대로 | 그대로 | `savedProfile`만 갱신 |
| 닉네임 입력 | 입력한 그대로 | 참 | 닉네임 판정 |
| 아바타 선택 | 고른 아바타 | 그대로 | |
| `지우기` | 빈 값, `Default` | 거짓 | `isNicknameValid`는 거짓 |
| 로그인해 회원이 됨, 프로필 없음 | 그대로 | 그대로 | `isGuest`가 거짓 |
| 저장 시작 | 그대로 | 그대로 | `isSaving` 켬, 1초 뒤 진행 표시 |
| 저장 실패 | 그대로 | 그대로 | `isSaving`과 진행 표시 끔 |

## 5. 아바타 그림

`ProfileAvatar.image: MinoProfileAvatar?`를 `:feature:profile`이 항목마다 적은 `when`으로 갖는다. `Basic`은 `null`이고, `MinoProfileAvatarImage`가 `null`을 기본 아바타로 그린다. 반대 방향의 대응은 두지 않는다. 목록이 `ProfileAvatar.selectable`을 돌기 때문이다.
