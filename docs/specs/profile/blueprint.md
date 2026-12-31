---
version: 2.0.1
status: created
based_on:
  spec: { version: 2.1.1 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2026-12-30
---
# 설계: 프로필 설정 및 수정 (Profile Setup & Edit)

## 요약

온보딩과 마이페이지가 진입형 feature `:feature:profile`의 화면 하나를 함께 쓴다. 여는 쪽은 `ProfileLauncher`로 경로만 알리고, 화면은 저장했는지, 프로필이 있는 계정으로 로그인했는지, 그냥 닫았는지를 결과로 돌려준다. 다음에 어디로 갈지는 여는 쪽이 정한다.

프로필의 원본은 서버다. 온보딩은 `POST /api/v1/users`로 등록하고 마이페이지는 `PATCH /api/v1/users/me`로 수정한다. 어느 쪽인지는 기기의 캐시가 아니라 화면을 연 경로로 정한다([R-057](./research.md)). 등록 응답을 받지 못한 뒤 다시 저장하면 서버가 "이미 있다"고 답하므로, 이때는 같은 값으로 수정해 저장을 마친다([R-058](./research.md)).

닉네임의 규칙은 길이까지 `:core:domain` 한 곳에 두고 실시간 판정, 바꾼 내용의 비교, 저장이 함께 쓴다([R-060](./research.md)). 서버는 아직 한글 자모, 숫자, 공백을 받지 않는다. 앱은 spec을 따르고, 서버의 변경은 배포 전 조건으로 남는다.

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Ktor 3.3.0, Coroutines 1.10.2. 새로 더하는 라이브러리는 없다
- **저장소**: 서버가 원본이다. 마지막 응답을 공유 `DataStore<Preferences>`(1.2.1)에 캐시한다([data-model.md](./data-model.md) §3)
- **테스트**: JUnit 4, `kotlinx-coroutines-test`, `ktor-client-mock`. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다. Compose UI 테스트는 두지 않고 프리뷰와 기기로 확인한다([quickstart.md](./quickstart.md))
- **대상 플랫폼**: minSdk 29, targetSdk 36
- **성능 목표와 제약**: 저장이 1초를 넘으면 진행 중임을 보인다(UX-003). 아바타를 누르면 추가 조작 없이 썸네일이 바뀐다(SC-005). SC-001과 SC-002의 비율과 시간은 spec이 계측을 요구하지 않아 측정 장치를 두지 않는다
- **배포 조건**: 서버의 닉네임 규칙이 FR-002만큼 넓어져야 SC-004를 만족한다([API 계약](./contracts/profile-api-contract.md) §2)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약과 다른 feature의 규칙은 링크로 가리킨다. 닉네임 규칙은 `:core:domain`, 아바타와 서버 색의 대응은 `ProfileMapper`, 버튼의 활성 조건은 `ProfileUiState`에 하나씩만 있다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:profile`은 `:core:data`와 다른 feature를 모른다. 온보딩, 마이페이지, 로그인과는 `:core:navigation`의 계약으로만 이어진다. `:core:design-system`은 도메인을 모르고, 둘의 대응은 feature가 갖는다. 바인딩은 구현이 있는 모듈에 둔다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 바뀐 결정은 [research.md](./research.md)의 옛 항목에 재검토 표시를 하고 R-056~R-066으로 더했다. 모듈 경계나 라이브러리를 바꾸는 결정이 없어 새 ADR은 필요 없다. 선택 테두리는 [ADR 2026-08-25](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)가 "디자인이 생기면 컴포넌트에서 그린다"고 정한 대로다 |
| [P-004] 명세가 구현에 선행한다(Spec-First) | 지킴 | 구성 요소마다 spec의 요구사항이 있다. 서버가 spec과 다른 곳은 spec을 따르고 차이를 적었다. 설계하면서 정한 저장 중 뒤로가기는 spec의 UX-003에 먼저 반영했다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상되는 실패는 `MinoDomainException`으로 받아 `runCatchingDomain`과 `DomainErrorEmitter`로 소비한다. 유효하지 않은 닉네임이 저장까지 오는 것은 버그라 `require`로 드러낸다([error_handling.md](../../conventions/error_handling.md)) |

## 구조

```text
core/domain/src/main/kotlin/team/mino/core/domain/
├── model/{Profile,ProfileAvatar,ProfileSaveMode,Nickname}.kt
├── repository/ProfileRepository.kt
└── usecase/{ValidateNicknameUseCase,SaveProfileUseCase}.kt

core/data/src/main/java/team/mino/core/data/
├── network/service/UserApiService.kt
├── network/dto/request/ProfileRequest.kt
├── network/dto/response/{ProfileResponse,ErrorResponse}.kt
├── datasource/{UserRemoteDataSource,UserRemoteDataSourceImpl}.kt
├── datasource/{ProfileLocalDataSource,ProfileLocalDataSourceImpl,ProfileEntry}.kt
└── repository/{ProfileRepositoryImpl.kt,mapper/ProfileMapper.kt}

core/design-system/src/main/java/team/mino/core/designsystem/component/
├── profileavatar/                     선택 테두리
├── button/MinoButton.kt               진행 표시
└── actionarea/MinoActionArea.kt       진행 표시 전달

core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
└── {ProfileLauncher,ExtraTag}.kt

feature/profile/src/main/
├── java/team/mino/feature/profile/
│   ├── {ProfileActivity,ProfileShell,ProfileNavHost,ProfileDestinations}.kt
│   ├── di/{ProfileLauncherImpl,ProfileNavigationModule}.kt
│   └── main/
│       ├── component/ProfileAvatarGrid.kt
│       ├── model/{ProfileEntryPoint,ProfileAvatarMapping}.kt
│       ├── screen/{ProfileRoute,ProfileScreen,ProfileScreenPreview}.kt
│       └── vm/{ProfileIntent,ProfileSideEffect,ProfileUiState,ProfileViewModel}.kt
└── res/values/strings.xml

feature/mypage/src/main/java/team/mino/feature/mypage/
├── MyPageNavigation.kt
└── main/{screen/MyPageRoute,vm/MyPageViewModel,vm/MyPageIntent,vm/MyPageSideEffect}.kt

feature/main/src/main/java/team/mino/feature/main/
└── {MainActivity,MainShell,MainNavHost}.kt      프로필을 여는 콜백 제거
```

**구조 결정**: 두 feature가 같은 화면을 쓰고(FR-001) 하단 탭이 없으므로(UX-006) 탭 셸 밖의 진입형 feature로 둔다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). 마이페이지 쪽은 완료 스낵바를 띄우려면 결과를 받아야 한다. 로그인 시트를 이미 `MyPageRoute`가 직접 열고 결과를 받으므로 프로필도 같은 방식으로 맞추고, `MainActivity`를 거치던 콜백은 없앤다([R-064](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `ProfileLauncher`와 extra | `core/navigation` | 여는 경로와 세 가지 결과의 계약([launcher 계약](./contracts/profile-launcher-contract.md)) | FR-001, FR-008, FR-009, FR-018, FR-021 |
| `ProfileActivity` | `feature/profile` | 경로를 라우트에 싣는다. 화면의 신호를 닫기, 백그라운드 전환, 로그인 시트 열기로 실행한다. 로그인 결과에 프로필이 있으면 그 사실을 실어 닫고, 아니면 그대로 둔다 | FR-008, FR-017, FR-018, FR-020, UX-006 |
| `ProfileShell`, `ProfileNavHost` | `feature/profile` | `MinoScaffold`로 스낵바와 인셋을 맡고 화면 하나짜리 그래프를 연다 | FR-001, UX-006 |
| `ProfileEntryPoint` | `feature/profile/main/model` | `Onboarding`, `MyPage`. 경로마다 다른 저장 방식(`ProfileSaveMode`)을 안다 | FR-004, FR-010 |
| `ProfileUiState` | `feature/profile/main/vm` | 입력, 저장된 값, 진행 상태를 갖고 버튼의 활성, 오류 표시, 로그인 버튼과 뒤로가기의 노출을 계산한다([data-model.md](./data-model.md) §4) | FR-004, FR-005, FR-010, FR-011, FR-013, FR-016 |
| `ProfileViewModel` | `feature/profile/main/vm` | [화면 계약](./contracts/profile-screen-contract.md) §2~§5. 입력을 자르지 않고 판정하며, 저장 중에는 저장, 지우기, 로그인, 마이페이지의 뒤로가기를 무시한다. 마이페이지에서는 저장된 값을 구독해 채운다. 입력은 어디에도 저장하지 않는다 | FR-002 ~ FR-007, FR-011 ~ FR-016, FR-019, UX-002, UX-003 |
| `ProfileRoute` | `feature/profile/main/screen` | 상태와 신호를 잇는다. 시스템 뒤로가기를 `BackClicked`로 보낸다. 저장 실패의 문구를 고르고, `Auth`는 안내하지 않는다 | FR-012, FR-020, UX-008 |
| `ProfileScreen` | `feature/profile/main/screen` | 화면 계약 §6의 구성을 그린다. 오류 문구는 평상시 문구의 자리를 대신한다. 취소 확인창을 띄운다 | FR-001, FR-010, FR-011, FR-013, FR-016, UX-001, UX-004, UX-005, UX-007, UX-010, UX-011 |
| `ProfileAvatarGrid` | `feature/profile/main/component` | `ProfileAvatar.selectable`을 4열로 놓고 고른 하나를 `selected`로 넘긴다 | FR-003, FR-006 |
| `ProfileAvatar.image` | `feature/profile/main/model` | 도메인 아바타를 디자인 시스템의 그림에 잇는다. `Basic`은 `null` | FR-003, FR-015 |
| `Profile`, `ProfileAvatar`, `ProfileSaveMode` | `core/domain/model` | 프로필의 값과 저장 방식([data-model.md](./data-model.md) §1) | FR-003, FR-007, FR-015 |
| `toNormalizedNickname()` | `core/domain/model/Nickname.kt` | NFC로 맞추고 앞뒤 공백을 뺀다. 판정, 비교, 저장이 같은 값을 본다 | FR-002, FR-007 |
| `ValidateNicknameUseCase` | `core/domain/usecase` | `operator fun invoke(rawNickname: String): Boolean`. 문자와 2~15자를 함께 판정한다 | FR-002, FR-014 |
| `SaveProfileUseCase` | `core/domain/usecase` | 판정을 확인하고 정규화한 값으로 등록이나 수정을 부른다 | FR-007 |
| `ProfileRepository`와 구현 | `core/domain/repository`, `core/data/repository` | `registerProfile`과 `updateProfile`을 나눠 갖는다. 서버가 성공한 뒤에만 캐시를 쓴다. 등록이 "이미 있음"이면 수정으로 잇는다([repository 계약](./contracts/profile-repository-contract.md)) | FR-006 ~ FR-009, FR-012 |
| `UserApiService`, `UserRemoteDataSource` | `core/data` | 세 엔드포인트를 부른다. 봉투를 벗기고, 프로필 없음과 이미 있음을 `null`로 바꾼다([API 계약](./contracts/profile-api-contract.md) §3) | FR-006 ~ FR-009 |
| `ProfileLocalDataSource`, `ProfileMapper` | `core/data` | 캐시의 두 키를 한 번에 읽고 쓴다. 도메인, 서버, 캐시의 표현을 서로 바꾼다 | FR-006, FR-007, FR-015 |
| `MinoProfileAvatarImage` | `core/design-system` | 고른 칸에 테두리를 그리고 보조 수단에도 알린다([디자인 시스템 계약](./contracts/design-system-contract.md) §1) | FR-003 |
| `MinoButton`, `ActionAreaAction`의 `loading` | `core/design-system` | 글자 자리에 진행 표시를 그린다([디자인 시스템 계약](./contracts/design-system-contract.md) §3) | UX-003 |
| `MyPageRoute`, `MyPageViewModel` | `feature/mypage` | `ProfileLauncher`를 `edit`로 열고, 저장했다는 결과를 받으면 "프로필을 저장했어요"를 한 번 띄운다. 프로필은 이미 `observeProfile()`로 그린다 | FR-009, UX-009 |

다른 feature가 이미 갖고 있거나 앞으로 정하는 것은 이렇게 나뉜다. 이 설계는 이것들을 고치지 않는다.

| 맡는 곳 | 이 화면이 기대는 것 |
|---|---|
| `onboarding-flow` | 저장했다는 결과를 받으면 세션과 기억한 초대 정보로 US1의 도착지를 고르고 참여를 처리한다(FR-008, EC-015). 프로필 설정으로 되돌아오지 않게 한다(TS-018) |
| `splash-screen`, `onboarding-flow` | 세션이 있고 프로필이 없을 때만 온보딩 경로로 연다(FR-021) |
| `login` | 시트를 닫는 방법, 실패 안내, 로그인한 계정의 프로필 확인(FR-018). 확인하지 못하면 시트가 닫히지 않으므로, 프로필이 있는지 모르는 계정으로 이 화면에 돌아오지 않는다(EC-018) |
| 세션 계층과 `SessionGuard` | 세션이 끝나면 캐시를 비우고 로그인 화면으로 보낸다(EC-016) |
| 코멘트, 방 멤버, 장소 상세 | 서버 응답에 든 작성자의 프로필을 그린다. 화면을 다시 열면 바뀐 값을 받는다(TS-011, SC-003) |

### 주요 흐름

**US1. 온보딩에서 프로필을 처음 만든다**

1. 온보딩이 `onboarding`으로 화면을 연다. 닉네임은 비어 있고 썸네일은 기본 아바타이며 두 버튼은 비활성이다. 캐시는 읽지 않는다.
2. 입력마다 `ValidateNicknameUseCase`가 판정하고, `ProfileUiState`가 버튼과 오류 표시를 다시 계산한다.
3. `저장`을 누르면 `SaveProfileUseCase`가 `Register`로 부른다. 서버는 프로필과 개인방을 함께 만들고, 응답이 캐시에 들어간다.
4. `ProfileActivity`가 `RESULT_OK`로 닫힌다. 온보딩이 다음 단계를 고른다.
5. 실패하면 스낵바만 띄우고 입력을 남긴다. 다시 저장했는데 서버에 이미 프로필이 있으면 지금 입력한 값으로 수정하고 4로 간다.
6. 시스템 뒤로가기는 앱을 백그라운드로 보낸다.

**US2. 마이페이지에서 프로필을 수정한다**

1. `MyPageRoute`가 `edit`로 화면을 연다. 캐시의 값이 닉네임, 아바타, 비교 기준에 들어간다. 저장된 아바타가 `Basic`이면 목록에는 아무것도 선택되지 않는다.
2. 보고 있는 동안 캐시가 새 값으로 바뀌면, 고치지 않았을 때는 입력도 따라 바뀌고 고쳤으면 비교 기준만 바뀐다.
3. 닉네임이 유효하고 바꾼 내용이 있을 때만 `저장`이 활성이다. 저장은 `Update`로 부른다.
4. 저장하면 캐시가 바뀌어 마이페이지가 새 값을 그리고, `RESULT_OK`를 받은 `MyPageRoute`가 완료를 안내한다.
5. 뒤로가기는 바꾼 내용이 없으면 바로 닫고, 있으면 확인창을 띄운다. 저장 중에는 처리하지 않는다(EC-020).

**US3. 닉네임 입력 오류를 고치고 입력을 초기화한다**

1. 입력한 값은 길이와 관계없이 그대로 담긴다. 유효하지 않으면 칸이 오류 상태가 되고 아래 문구가 오류 문구로 바뀐다.
2. 직접 모두 지우면 손댄 상태라 오류로 보인다. `지우기`는 손댄 표시까지 되돌리므로 오류로 보이지 않는다.
3. `지우기`는 닉네임이나 아바타 가운데 하나라도 있으면 활성이다. 마이페이지에서 지우면 저장된 값과 달라지므로 뒤로 갈 때 확인창이 뜬다.

**US4. 온보딩 중인 비회원이 로그인한다**

1. `SessionRepository.observeState()`가 비회원이면 로그인 버튼이 보인다.
2. 버튼을 누르면 투명한 `LoginActivity`가 시트로 뜬다. 이 화면은 뒤에 그대로 남는다. 시트가 열려 있을 때의 시스템 뒤로가기는 시트가 받는다.
3. 프로필이 없는 계정으로 로그인하면 세션이 회원으로 바뀌어 버튼이 사라진다. 입력은 그대로이고, 저장하면 온보딩이 회원의 순서로 잇는다.
4. 프로필이 있는 계정으로 로그인하면 저장하지 않고 `EXTRA_PROFILE_RESULT_SIGNED_IN`을 실어 닫힌다. 입력은 화면과 함께 사라진다.
5. 닫거나 실패하면 아무것도 바뀌지 않는다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-30T07:51:54.234Z(목록), 2026-12-30T07:52:12.250Z(펼침) | 꾹(GGUK) API 1.0.0 | `POST /api/v1/users` J4_register, `GET /api/v1/users/me` J4_getMe, `PATCH /api/v1/users/me` J4_updateMe |

spec과 어긋나는 것은 닉네임의 허용 문자다. 서버는 완성형 한글과 영문만 받는다. 처리와 서버에 요청할 규칙은 [API 계약](./contracts/profile-api-contract.md) §2에 있다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 도메인 모델, 닉네임 규칙, 캐시, 화면 상태
- [contracts/](./contracts/): 서버 API, 도메인, 화면 전환, 화면, 디자인 시스템의 계약
- [quickstart.md](./quickstart.md): 테스트 명령과 기기 확인 순서

## 미정 항목

**확정된 항목**

- Q: 마이페이지에서 저장하는 동안 뒤로가기를 누르면 어떻게 하는가? → A: 저장 결과가 나올 때까지 처리하지 않는다(UX-003, EC-020).
- Q: 마이페이지로 돌아온 뒤의 완료 스낵바는 어느 feature의 설계가 맡는가? → A: 이 설계가 `:feature:mypage`의 수신과 스낵바까지 맡는다. `mypage-settings` spec의 UX-005와 같은 내용이므로 그 설계는 이 배선을 다시 만들지 않고 이 문서를 가리킨다.
