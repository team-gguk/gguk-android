package team.mino.core.domain.usecase

import team.mino.core.common.kotlin.util.graphemeLength
import team.mino.core.domain.model.RoomDescriptionValidation
import javax.inject.Inject

/**
 * 방 설명이 [MAX_LENGTH]자를 넘는지 판정한다. 공백도 글자로 센다.
 *
 * 화면의 글자 수와 어긋나지 않도록 같은 [graphemeLength]로 센다.
 * 글자를 입력할 때마다 불리므로 `suspend`가 아니다.
 */
class ValidateRoomDescriptionUseCase @Inject constructor() {
    operator fun invoke(description: String): RoomDescriptionValidation =
        if (description.graphemeLength() <= MAX_LENGTH) {
            RoomDescriptionValidation.Valid
        } else {
            RoomDescriptionValidation.TooLong
        }

    companion object {
        const val MAX_LENGTH = 30
    }
}
