package team.mino.core.common.kotlin.util

import java.text.BreakIterator

// 입력할 때마다 부르므로 다시 쓴다. BreakIterator는 스레드 안전하지 않아 스레드마다 하나를 둔다.
private val characterIterator = ThreadLocal.withInitial { BreakIterator.getCharacterInstance() }

/**
 * 사용자가 화면에서 세는 글자 수. 서로게이트 쌍·ZWJ 시퀀스·결합 문자를 각각 한 글자로 센다.
 *
 * `length`는 UTF-16 코드 유닛이라 이모지를 2 이상으로 세고, 코드포인트로 세도 ZWJ 시퀀스를
 * 놓친다. 화면과 맞추려면 UAX #29 grapheme cluster여야 한다.
 *
 * JVM에서는 JDK 20부터 이 단위로 센다. 그보다 낮은 JDK로 테스트를 돌리면 이모지 묶음을 나눠 센다.
 */
fun CharSequence.graphemeLength(): Int {
    if (isEmpty()) return 0
    val iterator = characterIterator.get()
    iterator.setText(toString())
    var count = 0
    while (iterator.next() != BreakIterator.DONE) {
        count++
    }
    return count
}
