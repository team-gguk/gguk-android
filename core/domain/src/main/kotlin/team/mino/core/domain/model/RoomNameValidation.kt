package team.mino.core.domain.model

/** 방 이름이 저장할 수 있는 값인지에 대한 판정. 앞뒤 공백을 뺀 값을 본다. */
sealed interface RoomNameValidation {
    /** 2~15자이고 허용하는 글자(한글, 한글 자모, 영문, 숫자, 공백)만 있다. */
    data object Valid : RoomNameValidation

    /** 비었거나 공백뿐이다. 저장은 막지만 오류로 보이지 않는다. */
    data object Blank : RoomNameValidation

    /** 허용하지 않는 글자가 있거나 길이가 맞지 않는다. 저장을 막고 오류로 보인다. */
    data object Invalid : RoomNameValidation
}
