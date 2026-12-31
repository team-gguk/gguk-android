package team.mino.core.domain.usecase

import team.mino.core.domain.model.toNormalizedNickname
import javax.inject.Inject

/**
 * 닉네임이 저장 가능한 값인지 판정한다(FR-002).
 *
 * [toNormalizedNickname]으로 맞춘 값이 한글, 한글 자모(`ㄱ`–`ㅎ`, `ㅏ`–`ㅣ`), 영문, 숫자, 내부 공백만으로 2~15자이면 유효하다.
 * 내부 공백은 연속해도 글자 수에 넣는다.
 *
 * 화면은 15자를 넘는 입력을 막거나 자르지 않으므로(FR-014) 길이의 상한도 여기서 판정한다.
 *
 * 화면의 실시간 판정과 저장 경로가 이 판정 하나를 공유한다.
 */
class ValidateNicknameUseCase @Inject constructor() {
    operator fun invoke(rawNickname: String): Boolean = rawNickname.toNormalizedNickname().matches(NICKNAME_PATTERN)

    private companion object {
        val NICKNAME_PATTERN = Regex("[가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9 ]{2,15}")
    }
}
