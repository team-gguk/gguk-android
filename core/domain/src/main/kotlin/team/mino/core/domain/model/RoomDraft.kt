package team.mino.core.domain.model

/**
 * 폼이 저장을 요청하는 방의 입력값. 아직 방이 아니므로 식별자와 소유자가 없다.
 *
 * [name]은 앞뒤 공백을 뺀 값이고, [description]은 설명이 없으면 빈 문자열이다.
 * 값이 저장할 수 있는지는 생성자가 강제하지 않는다. 판정은 `ValidateRoomNameUseCase`와
 * `ValidateRoomDescriptionUseCase`가 한다.
 */
data class RoomDraft(
    val name: String,
    val description: String,
    val color: RoomColor,
)
