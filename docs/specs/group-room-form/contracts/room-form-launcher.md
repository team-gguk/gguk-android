# 계약: 폼 열기와 결과 (`RoomFormLauncher`)

폼을 여는 화면과 폼 사이의 유일한 계약이다. `:core:navigation`의 `activity/launcher/`에 있고 구현은 `:feature:roomform`이 갖는다. 작성 규칙은 [feature-navigation.md](../../../architecture/feature-navigation.md)를 따른다.

```kotlin
interface RoomFormLauncher : ActivityLauncher
```

`resultLauncher`로 열고 `withFinish`를 쓰지 않는다. 회원인지 확인하지 않고 열어도 된다. 판정은 폼이 한다(FR-026).

## 1. 진입 인자

| 상수 | 값 | 타입 | 뜻 |
|---|---|---|---|
| `EXTRA_ROOM_FORM_ROOM_ID` | `"room_form_room_id"` | `String?` | 있으면 그 방을 편집한다 |
| `EXTRA_ROOM_FORM_ONBOARDING` | `"room_form_onboarding"` | `Boolean`, 기본 `false` | 온보딩에서 열었다 |

| `ROOM_ID` | `ONBOARDING` | 여는 곳 | 근거 |
|---|---|---|---|
| 없음 | `false` | 진입점 표 1~6 | FR-001 |
| 없음 | `true` | 온보딩의 첫 공동방 생성 단계 | FR-017, FR-022 |
| 있음 | `false` | 방 상세의 [방 편집]. 방장에게만 연다 | FR-013, FR-014 |
| 있음 | `true` | 온보딩의 친구 초대 단계에서 뒤로 | FR-029 |

진입점을 구분하는 인자는 없다. 도착지는 여는 쪽이 정한다([R-004](../research.md)).

## 2. 결과

| 코드 | `EXTRA_ROOM_FORM_RESULT_OUTCOME` | `EXTRA_ROOM_FORM_RESULT_ROOM_ID` | 언제 |
|---|---|---|---|
| `RESULT_OK` | `ROOM_FORM_OUTCOME_CREATED` | 새 방 | 방을 만들었다 |
| `RESULT_OK` | `ROOM_FORM_OUTCOME_UPDATED` | 편집한 방 | 편집을 마쳤다. 온보딩의 재편집은 고친 것이 없어도 이 값이다 |
| `RESULT_OK` | `ROOM_FORM_OUTCOME_SKIPPED` | 없음 | [건너뛰기]를 눌렀거나, 온보딩에 비회원이 들어왔다 |
| `RESULT_CANCELED` | 없음 | 없음 | 만들거나 고치지 않고 나갔거나, 로그인하지 않았다 |

| 상수 | 값 |
|---|---|
| `EXTRA_ROOM_FORM_RESULT_OUTCOME` | `"room_form_result_outcome"` |
| `EXTRA_ROOM_FORM_RESULT_ROOM_ID` | `"room_form_result_room_id"` |
| `ROOM_FORM_OUTCOME_CREATED` | `"created"` |
| `ROOM_FORM_OUTCOME_UPDATED` | `"updated"` |
| `ROOM_FORM_OUTCOME_SKIPPED` | `"skipped"` |

## 3. 여는 쪽이 할 일

| 여는 곳 | 결과 | 할 일 | 근거 |
|---|---|---|---|
| 저장 탭(1~3) | `created` | 방 리스트를 다시 불러와 "내 장소" 바로 아래에 새 방을 보이고 "공동방이 생성되었어요"를 띄운다 | FR-011, FR-012, UX-006 |
| 홈(4, 5) | `created` | 보는 방을 새 방으로 바꾸고 그 덱을 연다 | FR-011, EC-026 |
| 다른 방에 공유 시트(6) | `created` | 개인방 바로 아래에 새 방을 보인다. 고르거나 담지 않는다 | FR-011, FR-019 |
| 온보딩(7) | `created`·`updated` | 그 방의 친구 초대 단계로 간다. 완료 안내는 없다 | FR-011, FR-029 |
| 온보딩(7) | `skipped` | 공유 방법 튜토리얼로 간다. 이미 만든 방은 둔다 | FR-017 |
| 방 상세 | `updated` | 다시 불러와 보이고 "방 편집이 완료되었어요"를 띄운다 | FR-015, FR-016, UX-006 |
| 온보딩 밖의 모든 곳 | `RESULT_CANCELED` | 그대로 머문다. 그 사이 로그인했을 수 있다(EC-031) | FR-018, FR-026 |
| 온보딩(7) | `RESULT_CANCELED` | 정상 경로에서는 오지 않는다. 받았을 때의 처리는 [onboarding-flow-ui.md](../../onboarding-flow/contracts/onboarding-flow-ui.md) §2가 정한다 | FR-022 |

## 4. 배선

`RoomFormLauncherImpl`을 `:feature:roomform`의 `di/RoomFormNavigationModule.kt`가 `ActivityRetainedComponent`에 `@Binds`로 묶는다. 규칙은 [dependency-injection.md](../../../conventions/dependency-injection.md)에 있다.

로그인 시트는 폼이 [`LoginLauncher`](../../login/contracts/login-launcher.md)를 `EXTRA_LOGIN_ENTRY = create_room`으로 열어 띄운다.
