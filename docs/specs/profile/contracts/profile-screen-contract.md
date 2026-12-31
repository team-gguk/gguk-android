# 계약: 프로필 설정 화면 (`:feature:profile`)

온보딩과 마이페이지가 함께 쓰는 화면의 이벤트와 처리를 정한다. 상태의 필드와 파생 값은 [data-model.md](../data-model.md) §4가 정한다.

## 1. Route

```kotlin
@Serializable
internal data class ProfileMain(val entryPoint: String) : Route
```

`ProfileActivity`가 extra의 문자열을 해석하지 않고 싣는다. `ProfileViewModel`은 `SavedStateHandle`에서 프로퍼티 이름 `entryPoint`로 읽어 `ProfileEntryPoint`로 바꾼다([R-065](../research.md)).

## 2. Intent

```kotlin
internal sealed interface ProfileIntent : Intent {
    data class NicknameChanged(val value: String) : ProfileIntent
    data class AvatarSelected(val avatar: ProfileAvatar) : ProfileIntent
    data object ClearClicked : ProfileIntent
    data object SaveClicked : ProfileIntent
    data object LoginClicked : ProfileIntent
    data object BackClicked : ProfileIntent
    data object LeaveConfirmed : ProfileIntent
    data object LeaveDismissed : ProfileIntent
}
```

| Intent | 처리 | 저장 중일 때 | 관련 요구사항 |
|---|---|---|---|
| `NicknameChanged` | 값을 자르지 않고 그대로 담고, 다시 판정하고, 손댄 것으로 표시한다 | 처리한다 | FR-002, FR-011, FR-014, UX-002 |
| `AvatarSelected` | 아바타를 바꾼다 | 처리한다 | FR-003, UX-005 |
| `ClearClicked` | 닉네임을 비우고 아바타를 `Default`로, 손댄 표시를 거짓으로 되돌린다 | 무시 | FR-005, FR-011, UX-003 |
| `SaveClicked` | `isSaveEnabled`일 때만 §4의 저장을 시작한다 | 무시 | FR-004, FR-007, UX-003, UX-004 |
| `LoginClicked` | `OpenLogin`을 보낸다 | 무시 | FR-017, UX-003 |
| `BackClicked` | 온보딩이면 `MoveToBackground`를 보낸다. 마이페이지면 바꾼 내용이 없을 때 `Close`를 보내고, 있을 때 취소 확인창을 연다 | 온보딩은 처리한다. 마이페이지는 무시한다([R-062](../research.md)) | FR-013, FR-020, UX-003 |
| `LeaveConfirmed` | 확인창을 닫고 `Close`를 보낸다 | — | FR-013 |
| `LeaveDismissed` | 확인창만 닫는다 | — | FR-013 |

화면의 뒤로가기 버튼과 시스템 뒤로가기는 같은 `BackClicked`를 보낸다. 확인창이 떠 있을 때의 시스템 뒤로가기는 확인창이 받아 `LeaveDismissed`가 된다.

## 3. SideEffect

```kotlin
internal sealed interface ProfileSideEffect : SideEffect {
    data object SaveCompleted : ProfileSideEffect
    data object OpenLogin : ProfileSideEffect
    data object Close : ProfileSideEffect
    data object MoveToBackground : ProfileSideEffect
}
```

`ProfileActivity`가 실행한다.

| SideEffect | 실행 |
|---|---|
| `SaveCompleted` | `RESULT_OK`로 닫는다 |
| `OpenLogin` | `LoginLauncher`를 `LOGIN_ENTRY_ONBOARDING`으로 연다 |
| `Close` | `RESULT_CANCELED`로 닫는다 |
| `MoveToBackground` | `moveTaskToBack(true)`. 화면과 입력이 그대로 남는다(EC-001) |

로그인 시트의 결과는 Activity가 받는다. `RESULT_OK`이고 `EXTRA_LOGIN_RESULT_HAS_PROFILE`이 참이면 `EXTRA_PROFILE_RESULT_SIGNED_IN`을 실어 닫는다. 나머지는 아무것도 하지 않으므로 입력이 남는다(FR-018).

## 4. 저장

1. `isSaving`을 켜고, 누른 순간의 닉네임과 아바타로 `SaveProfileUseCase`를 부른다. `mode`는 온보딩이면 `Register`, 마이페이지면 `Update`다.
2. 1초가 지나도 끝나지 않으면 `isSaveProgressVisible`을 켠다.
3. 성공하면 `SaveCompleted`를 보낸다. `isSaving`은 켜 둔다. 화면이 닫히는 동안 다시 저장되지 않는다.
4. 실패하면 두 값을 끄고 `DomainErrorEmitter`로 알린다. 입력은 건드리지 않는다.

실패 안내는 `ProfileRoute`가 고른다.

| 리프 | 안내 |
|---|---|
| `Network`, `Http` | 스낵바 "프로필을 저장하지 못했어요 / 잠시 후 다시 시도해 주세요"(UX-008) |
| `Auth` | 안내하지 않는다. 세션이 끝났으므로 로그인 화면으로의 이동은 `SessionGuard`가 맡는다(EC-016) |

## 5. 저장된 값 채우기

마이페이지에서만 한다. 온보딩은 `observeProfile()`을 읽지 않는다.

1. `observeProfile()`을 구독한다. 값이 오면 `savedProfile`을 그 값으로 바꾼다.
2. 바뀌기 전의 기준과 입력이 같았으면 입력도 새 값으로 바꾼다. 사용자가 고친 뒤면 입력은 두고 기준만 바꾼다.
3. 첫 값이 `null`이면 `refreshProfile()`을 한 번 부른다. 성공하면 구독이 값을 흘린다. 실패하면 `저장`이 비활성인 채로 남고 뒤로 나갈 수 있다. 이 실패는 안내하지 않는다. 이 화면의 오류 안내는 저장 실패의 문구 하나라서(§4), 알리면 누르지 않은 저장이 실패한 것으로 보인다. 결과는 빈 `onDomainFailure`로 소비한다.
4. 그 뒤의 `null`은 무시한다. 세션이 끝나며 비워진 것이고 이동은 `SessionGuard`가 맡는다.

## 6. 화면 구성

상단 바와 하단 버튼은 고정하고 본문만 스크롤한다([R-032](../research.md)).

| 자리 | 구성 | 내용 |
|---|---|---|
| 상단 바 | `MinoTopNavigation` | `프로필 설정`. 뒤로가기는 마이페이지에서만 |
| 안내 | 텍스트 | `친구들에게 어떻게 보일까요?` |
| 썸네일 | `MinoProfileAvatarImage(Thumbnail)` | 지금 고른 아바타. 고르지 않았으면 기본 아바타 |
| 닉네임 | `MinoTextField` | 라벨 `이름 또는 닉네임`, 필수 표시, 칸 안과 아래의 문구는 UX-001. 카운터 없음 |
| 아바타 목록 | `ProfileAvatarGrid` | 제목 `프로필 이미지를 꾸며보세요.`, 4열 3행. 고른 칸에 선택 테두리 |
| 로그인 | `MinoTextButton` | `이미 계정이 있어요? 로그인`. 온보딩의 비회원에게만 |
| 하단 | `MinoActionArea(Neutral)` | `지우기`, `저장`. 비활성이면 `enabled = false`, 진행 표시는 `loading` |
| 확인창 | `ProfileLeaveDialog`(이 feature의 컴포넌트) | UX-010의 문구. 모양은 [취소 확인창 시안](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-495934)을 따른다. [취소]는 `LeaveDismissed`, [나가기]는 `LeaveConfirmed` |

저장 중이라는 이유로 버튼의 모양을 비활성으로 바꾸지 않는다. 입력을 무시하는 것은 ViewModel이 맡고, 1초가 지나면 진행 표시가 보인다.

## 7. 테스트 계약

`ProfileViewModelTest`가 `SavedStateHandle(mapOf("entryPoint" to …))`로 두 경로를 나눠 확인한다.

| 묶음 | 시나리오 |
|---|---|
| 온보딩의 활성 조건과 저장 | TS-001, TS-002, TS-006, TS-015, TS-016, TS-023, TS-028, EC-004 |
| 마이페이지의 채우기, 비교, 뒤로가기 | TS-008, TS-009, TS-030, TS-031, EC-007, EC-017, EC-020 |
| 닉네임 오류 표시 | TS-012, TS-014, TS-017, TS-020, EC-010 |
| 회원과 비회원 | TS-032, TS-033, TS-036 |
| 진행 표시와 실패 | UX-003의 1초, EC-016의 무안내 |
| 구독 | 고친 뒤 새 값이 와도 입력이 남는다. 첫 값이 `null`이면 한 번만 갱신한다 |
