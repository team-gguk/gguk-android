# 계약: 디자인 시스템

이 feature가 `:core:design-system`에 더하는 것과 그대로 쓰는 것이다. 더하는 파라미터는 모두 기본값이 있어 기존 호출부의 동작이 바뀌지 않는다. 구현 규칙은 [core/design-system/README.md](../../../../core/design-system/README.md)를, 치수와 색의 판정은 [figma-design-fidelity.md](../../../conventions/figma-design-fidelity.md)를 따른다.

## 1. 더하는 것

| 컴포넌트 | 더하는 표면 | 동작 | 근거 |
|---|---|---|---|
| `MinoTextArea` | `enforceMaxLength: Boolean = true` | `false`면 `maxLength`를 넘는 입력을 막지 않는다. 카운터는 `31/30`처럼 넘은 수를 그대로 보인다. 접근성의 최대 길이도 알리지 않는다 | FR-005, TS-004, Figma `6909:462344`, [R-043](../research.md) |
| `MinoButton` | `loading: Boolean = false` | `true`면 색과 크기를 그대로 두고 글자와 아이콘 대신 스피너를 그리며 누르기를 받지 않는다. 버튼의 글자는 접근성 이름으로 남긴다 | UX-010, Figma `6909:48852` |
| `ActionAreaAction` | `loading: Boolean = false` | `MinoButton`에 넘긴다 | UX-010 |

`MinoTextArea`의 카운터는 `:core:common:kotlin`의 `graphemeLength()`로 센다. 이 모듈의 `util/text/GraphemeLength.kt`는 지우고 `build.gradle.kts`에 `implementation(project(":core:common:kotlin"))`을 더한다. `MaxGraphemeLengthTransformation`은 남는다.

## 2. 그대로 쓰는 것

| 컴포넌트 | 쓰는 방식 |
|---|---|
| `MinoTopNavigation` | `onBackClick = null`이면 뒤로가기를, `actionLabel = null`이면 [건너뛰기]를 그리지 않는다 |
| `MinoTextField` | `label`, `required`, `placeholder`, `helperText`, `status`. `showClearButton = false` |
| `MinoActionArea` | `sticky = true`. 메인 버튼 하나 |
| `MinoRoomColorChip` · `MinoRoomColor` | 칩 한 칸. 배치와 단일 선택은 폼이 맡는다 |
| `MinoSnackbar` | 셸이 그린다([common-modules.md](./common-modules.md) §2) |

## 3. 여기에 두지 않는 것

확인창은 `:core:common:ui`([common-modules.md](./common-modules.md) §1), 미리보기 카드와 색 칩의 배치는 `:feature:roomform`, 방 썸네일은 `:core:common:ui`의 `RoomThumbnailFallback`이 갖는다.
