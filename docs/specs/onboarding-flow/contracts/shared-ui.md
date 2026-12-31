# 계약: 공용 UI와 그림

소속은 [component-asset-placement.md](../../../conventions/component-asset-placement.md)를 따른다.

이 feature는 공용 모듈에 컴포넌트를 더하지 않는다.

## 1. `group-room-form`이 만드는 것 (`:core:common:ui`)

시그니처와 동작은 [공용 모듈 계약](../../group-room-form/contracts/common-modules.md)이 정한다([R-044](../research.md)).

| 표면 | 쓰는 곳 | 여기서 쓰는 법 |
|---|---|---|
| `MinoSnackbarVisuals` | 친구 초대의 안내 | 문구와 아이콘은 [onboarding-flow-ui.md](./onboarding-flow-ui.md) §4 |
| `Modifier.snackbarAnchor()` | 친구 초대의 아래쪽 버튼 영역 | 버튼 위 12dp에 뜬다(UX-003) |
| `MinoConfirmDialog` | 참여의 두 확인창 | `dismissOnClickOutside = false` |

## 2. 이미 있는 것

| 표면 | 모듈 | 쓰는 곳 |
|---|---|---|
| `MinoTopNavigation`(뒤로가기와 아이콘 액션, 텍스트 액션) | `:core:design-system` | 친구 초대, 튜토리얼 |
| `MinoTooltip` | `:core:design-system` | 튜토리얼 |
| `MinoPaginationDots` | `:core:design-system` | 튜토리얼 |
| `MinoActionArea` | `:core:design-system` | 친구 초대, 튜토리얼 |

## 3. 그림

튜토리얼과 친구 초대의 그림은 `:feature:onboarding`이 갖는다. 형식과 밀도는 [ADR 2026-08-19](../../../adr/2026-08-19-raster-image-placement-and-format.md)를 따른다. 튜토리얼 3·4단계의 Android 그림은 디자인이 확정되면 바꾼다([열린 항목 I](../research.md#열린-항목)).
