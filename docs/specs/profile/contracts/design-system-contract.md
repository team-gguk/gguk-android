# 계약: 디자인 시스템 표면 (`:core:design-system`)

이 feature가 쓰는 공개 API 가운데 바뀌거나 이 feature가 소유한 것만 적는다. 값(색, 두께, 크기)은 구현 단계에서 [figma-design-fidelity.md](../../../conventions/figma-design-fidelity.md)의 절차로 정한다.

## 1. 프로필 아바타 (`component/profileavatar/`)

```kotlin
@Composable
fun MinoProfileAvatarImage(
    avatar: MinoProfileAvatar?,              // null이면 기본 아바타를 그린다
    modifier: Modifier = Modifier,
    size: MinoProfileAvatarSize = MinoProfileAvatarSize.Grid,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
)
```

- 시그니처는 그대로다. **`selected`의 뜻이 바뀐다.** 지금까지는 보조 수단에만 알렸고, 이제 선택 테두리도 그린다(FR-003).
- 선택 테두리의 색과 두께는 `token/ProfileAvatarTokens`에 더한다. 원본은 [프로필 수정](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-495116)이다. 선택해도 칸의 크기와 배치가 움직이지 않는다.
- 선택 상태를 보조 수단에 전하는 시맨틱은 유지한다(TS-019).
- 화면은 테두리를 덧그리지 않는다. 에셋의 소유는 [ADR 2026-08-25](../../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)를 따른다.

## 2. 상단 내비게이션 (`component/topnavigation/`)

`MinoTopNavigation(title, modifier, onBackClick: (() -> Unit)?)`. `onBackClick`이 `null`이면 버튼을 그리지 않는다. 바뀌는 것이 없다.

## 3. 버튼의 진행 표시 (`component/button/`, `component/actionarea/`)

```kotlin
fun MinoButton(/* 기존 인자 */, loading: Boolean = false)

data class ActionAreaAction(/* 기존 인자 */, val loading: Boolean = false)
```

- `loading`이면 글자 자리에 진행 표시를 그린다. 버튼의 크기와 색은 그대로이고 누름을 받지 않는다(UX-003).
- 보조 수단에는 버튼의 글자와 진행 중임을 함께 전한다.
- `MinoActionArea`는 `mainAction`의 값을 `MinoButton`에 넘긴다. 기본값이 있어 기존 호출부는 바뀌지 않는다.
- Figma의 버튼 컴포넌트에 있는 `Loading` 속성을 옮기는 것이다. 언제 보일지(1초)는 화면이 정한다.

## 4. 바꾸지 않고 쓰는 것

`MinoTextField`(라벨, 필수 표시, 안내, 아래 문구, `Negative` 상태), `MinoDialog`(취소 확인창), `MinoTextButton`(로그인 버튼).
