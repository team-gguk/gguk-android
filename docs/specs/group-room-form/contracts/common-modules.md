# 계약: 공용 모듈

이 feature가 `:core:common:ui`와 `:core:common:kotlin`에 더하는 표면이다. §1과 §2는 [`splash-screen`](../../splash-screen/blueprint.md)과 [`onboarding-flow`](../../onboarding-flow/blueprint.md)도 쓴다. 두 feature는 이 문서를 링크로 가리키고 같은 것을 따로 만들지 않는다([R-051](../research.md)).

## 1. `MinoConfirmDialog` (`:core:common:ui`, `component/dialog/`)

```kotlin
@Composable
fun MinoConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    cancelLabel: String? = null,
    onCancel: () -> Unit = onDismiss,
    confirmLoading: Boolean = false,
    dismissOnClickOutside: Boolean = true,
)

@Composable
fun DialogFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnClickOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
)
```

- `:feature:login`의 `LoginDialog.kt`에 있는 private `ConfirmDialog`와 `DialogFrame`을 옮긴 것이다. 로그인과 `:feature:profile`의 `ProfileLeaveDialog`가 옮긴 것을 쓰고, 두 화면의 모양과 동작은 바뀌지 않는다([R-037](../research.md), [R-051](../research.md)).
- `cancelLabel`이 `null`이면 버튼은 확인 하나다.
- `dismissOnClickOutside`가 거짓이면 바깥을 눌러도 닫히지 않는다. 뒤로가기는 그대로 `onDismiss`다.
- 자기 창에 딤을 깔아 뒤의 화면이 반응하지 않는다(UX-008). 기본값에서 바깥 누르기와 뒤로가기는 `onDismiss`다(UX-009).
- `confirmLoading`이면 확인 버튼의 글자 대신 스피너를 그리고, 두 버튼과 `onDismiss`를 모두 막는다(UX-010).

## 2. 스낵바 (`:core:common:ui`, `scaffold/`)

```kotlin
class MinoSnackbarVisuals(
    override val message: String,
    val description: String? = null,
    val icon: MinoSnackbarIcon = MinoSnackbarIcon.Check,
) : SnackbarVisuals

enum class MinoSnackbarIcon { None, Check, Error }

fun Modifier.snackbarAnchor(): Modifier
```

- 화면은 `LocalSnackbarHostState.current.showSnackbar(visuals)`로 띄운다. 액션과 닫기 버튼은 없다.
- `MinoScaffold`는 이 타입이면 설명 줄과 아이콘을 그리고 화면에 뜬 뒤 3초에 닫는다. 화면은 시간을 재지 않는다. `Error`는 `MinoIcons.CircleExclamationFill`이다. 다른 `SnackbarVisuals`는 지금처럼 그린다.
- `snackbarAnchor()`는 하단에 고정된 영역에 붙인다. 붙은 영역이 있으면 셸이 그 위 12dp에 스낵바를 놓고, 없으면 지금의 위치에 놓는다. 영역이 사라지면 원래 위치로 돌아간다. 한 화면에 하나만 붙인다.
- 근거: UX-006, UX-011, spec 4장 「스낵바는 3초」, Figma `6909:54985`, [R-048](../research.md)

## 3. `graphemeLength()` (`:core:common:kotlin`, `util/`)

```kotlin
fun CharSequence.graphemeLength(): Int
```

- 사용자가 보는 글자 수다. `java.text.BreakIterator`로 센다. 빈 문자열은 0이다.
- `BreakIterator`는 스레드 안전하지 않으므로 스레드마다 하나를 다시 쓴다.
- JVM 단위 테스트로 검증한다. `팀 회식 🍺🍻`는 7, `👨‍👩‍👧` 셋은 3, `🇰🇷`은 1, `👍🏻`은 1이다([R-043](../research.md)).
