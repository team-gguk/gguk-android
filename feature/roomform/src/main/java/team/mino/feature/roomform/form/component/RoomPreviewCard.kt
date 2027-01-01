package team.mino.feature.roomform.form.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.RoomThumbnailFallback
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.surface.surface
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.RoomColor
import team.mino.feature.roomform.R
import team.mino.feature.roomform.form.model.chip

/** 입력한 값을 그대로 보이는 미리보기. 오류인지는 모르며, 비어 있는 값에는 입력칸과 같은 안내 문구를 보인다. */
@Composable
internal fun RoomPreviewCard(
    name: String,
    description: String,
    color: RoomColor,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .surface(
                shape = CardShape,
                containerColor = MinoAndroidTheme.colors.backgroundElevatedNormal,
                borderColor = MinoAndroidTheme.colors.lineSolidNormal,
                borderWidth = CardBorderWidth,
            ).padding(CardPadding),
        horizontalArrangement = Arrangement.spacedBy(ThumbnailSpacing),
    ) {
        RoomThumbnailFallback(
            color = color.chip,
            modifier = Modifier
                .size(ThumbnailSize)
                .clip(ThumbnailShape),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TextSpacing),
        ) {
            Text(
                text = name.ifEmpty { stringResource(R.string.roomform_name_placeholder) },
                style = MinoAndroidTheme.typography.body1NormalBold,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Text(
                text = description.ifEmpty { stringResource(R.string.roomform_description_placeholder) },
                style = MinoAndroidTheme.typography.caption2Medium,
                color = MinoAndroidTheme.colors.labelAlternative,
            )
        }
    }
}

// Figma Radius 변수 대응 — 토큰 미존재
private val CardShape = RoundedCornerShape(20.dp)

private val CardBorderWidth = 1.dp

// Figma md 변수 대응 — 토큰 미존재
private val CardPadding = 12.dp

// Figma md 변수 대응 — 토큰 미존재
private val ThumbnailSpacing = 12.dp

private val ThumbnailSize = 80.dp

private val ThumbnailShape = RoundedCornerShape(14.dp)

// Figma xs 변수 대응 — 토큰 미존재
private val TextSpacing = 4.dp

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun RoomPreviewCardPreview() {
    MinoAndroidAppTheme {
        Column(
            modifier = Modifier
                .background(MinoAndroidTheme.colors.backgroundNormalNormal)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            RoomPreviewCard(name = "", description = "", color = RoomColor.DEFAULT)
            RoomPreviewCard(name = "민호야 잘하자", description = "팀 회식 장소 모음", color = RoomColor.CYAN)
            RoomPreviewCard(name = "예전에 만든 방", description = "", color = RoomColor.GRAY)
        }
    }
}
