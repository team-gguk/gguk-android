package team.mino.core.domain.usecase

import team.mino.core.domain.model.RoomNameValidation
import javax.inject.Inject

/**
 * 방 이름을 저장할 수 있는지 판정한다. 앞뒤 공백을 뺀 값의 글자 종류와 길이를 함께 본다.
 *
 * 자모 단독(`ㄱ`, `ㅏ`)은 한글을 조합하는 도중에 반드시 지나가는 상태라 허용한다.
 * 글자를 입력할 때마다 불리므로 `suspend`가 아니다.
 */
class ValidateRoomNameUseCase @Inject constructor() {
    operator fun invoke(rawName: String): RoomNameValidation {
        val name = rawName.trim()
        return when {
            name.isEmpty() -> RoomNameValidation.Blank
            // 허용하는 글자는 모두 코드 유닛 하나라, 글자 종류를 통과한 값은 length가 보이는 글자 수와 같다.
            name.matches(ALLOWED_CHARACTERS) && name.length in LENGTH_RANGE -> RoomNameValidation.Valid
            else -> RoomNameValidation.Invalid
        }
    }

    private companion object {
        /** `ㄱ`–`ㅣ`은 Hangul Compatibility Jamo의 자음과 모음을 함께 덮는다. */
        val ALLOWED_CHARACTERS = Regex("[가-힣ㄱ-ㅣa-zA-Z0-9 ]+")

        val LENGTH_RANGE = 2..15
    }
}
