package team.mino.feature.roomform.form.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.component.roomcolorchip.MinoRoomColor
import team.mino.core.designsystem.component.roomcolorchip.MinoRoomColorChip
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.RoomColor
import team.mino.feature.roomform.form.model.chip

/** 방의 색을 고르는 칩 묶음. [selectedColor]가 고를 수 없는 색(회색)이면 아무 칩도 선택하지 않는다. */
@Composable
internal fun RoomColorPalette(
    selectedColor: RoomColor,
    onColorSelect: (RoomColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(RowSpacing),
    ) {
        ChipRows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                row.forEach { (color, chip) ->
                    MinoRoomColorChip(
                        color = chip,
                        selected = color == selectedColor,
                        onSelect = { onColorSelect(color) },
                        role = Role.RadioButton,
                    )
                }
            }
        }
    }
}

private const val COLUMN_COUNT = 4

// Figma md 변수 대응 — 토큰 미존재
private val RowSpacing = 12.dp

private val ChipRows: List<List<Pair<RoomColor, MinoRoomColor>>> =
    RoomColor.selectable.mapNotNull { color -> color.chip?.let { color to it } }.chunked(COLUMN_COUNT)

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun RoomColorPalettePreview() {
    MinoAndroidAppTheme {
        var selected by remember { mutableStateOf(RoomColor.DEFAULT) }
        RoomColorPalette(
            selectedColor = selected,
            onColorSelect = { selected = it },
            modifier = Modifier
                .background(MinoAndroidTheme.colors.backgroundNormalNormal)
                .padding(20.dp),
        )
    }
}
