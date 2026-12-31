package team.mino.core.designsystem.component.profileavatar

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import team.mino.core.designsystem.component.profileavatar.token.ProfileAvatarTokens
import team.mino.core.designsystem.foundation.color.token.value
import team.mino.core.designsystem.util.modifier.selectable.rippleSingleSelectable

/**
 * 번들 아바타 한 종을 원형으로 그리는 컴포넌트.
 *
 * 그림에는 배경 원과 캐릭터가 함께 굽혀 있고 원 밖은 비어 있어, 배경색을 따로 깔지 않고
 * 테두리만 얹는다. 아바타 여러 개를 늘어놓는 **배치는 화면이 소유한다** — 이 컴포넌트는
 * 자기 한 칸만 안다.
 *
 * @param avatar 그릴 아바타. `null`은 아직 고르지 않은 상태이며 기본 아바타를 그린다 — 기본 아바타는
 *   팔레트 12종에 끼지 않는 별개의 그림이라 [MinoProfileAvatar] 항목이 아니다.
 * @param size 아바타가 놓이는 자리([MinoProfileAvatarSize]). 지름과 테두리 두께가 함께 정해진다.
 * @param selected 선택 여부. 참이면 아바타 바깥에 선택 테두리를 두른다. 테두리는 레이아웃 크기에
 *   들어가지 않아 선택이 바뀌어도 배치가 움직이지 않는 대신, 바깥으로 번질 여백은 배치하는 쪽이
 *   남겨 둔다. 스크린 리더가 읽는 선택 시맨틱은 선택을 바꿀 수 있을 때만 뜻이 있으므로
 *   [onClick]이 있을 때만 노출된다.
 * @param onClick 누를 수 있는 아바타로 만든다. null이면 클릭도 선택 시맨틱도 받지 않는다.
 *   디자인의 인터랙션 영역은 아바타 바깥까지 번지지만 Compose는 리플을 바운즈 밖으로 그리지 못해
 *   리플이 원 안에 머문다.
 * @param contentDescription 접근성 설명.
 */
@Composable
fun MinoProfileAvatarImage(
    avatar: MinoProfileAvatar?,
    modifier: Modifier = Modifier,
    size: MinoProfileAvatarSize = MinoProfileAvatarSize.Grid,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val selectableModifier = if (onClick != null) {
        Modifier.rippleSingleSelectable(selected = selected, onClick = onClick)
    } else {
        Modifier
    }

    val selectedBorderModifier = if (selected) {
        Modifier.outerCircleBorder(
            width = ProfileAvatarTokens.SelectedBorderWidth,
            color = ProfileAvatarTokens.SelectedBorderColor.value,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size.diameter)
            // 자기 바운즈 밖에 그리므로 원형 clip보다 앞에 둔다.
            .then(selectedBorderModifier)
            .clip(CircleShape)
            .then(selectableModifier)
            .border(
                width = size.borderWidth,
                color = MinoProfileAvatarDefaults.borderColor,
                shape = CircleShape,
            ),
    ) {
        ProfileAvatarPainting(avatar = avatar, contentDescription = contentDescription)
    }
}

/** `Modifier.border`는 바운즈 안쪽에 그려 그림을 덮으므로, 원의 바깥 가장자리에 맞닿는 고리를 직접 그린다. */
private fun Modifier.outerCircleBorder(
    width: Dp,
    color: Color,
): Modifier =
    drawBehind {
        val strokeWidth = width.toPx()
        drawCircle(
            color = color,
            radius = (size.minDimension + strokeWidth) / 2f,
            style = Stroke(width = strokeWidth),
        )
    }
