package team.mino.core.domain.model

import java.text.Normalizer

/**
 * 닉네임을 판정, 비교, 저장에 쓰는 값으로 맞춘다. 입력 중인 값의 표시에는 쓰지 않는다 —
 * `docs/specs/profile/data-model.md` §2.
 *
 * NFC로 모으는 이유는 분해형 한글이 한 글자에 코드 유닛 2~3개를 쓰기 때문이다. 모은 뒤에는 허용 문자의 `length`가 글자 수와 같다.
 */
fun String.toNormalizedNickname(): String = Normalizer.normalize(this, Normalizer.Form.NFC).trim()
