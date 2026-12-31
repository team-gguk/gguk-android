package team.mino.core.domain.model

/** 방 설명이 저장할 수 있는 값인지에 대한 판정. */
sealed interface RoomDescriptionValidation {
    /** 비어 있거나 상한을 넘지 않았다. */
    data object Valid : RoomDescriptionValidation

    /** 상한을 넘었다. 저장을 막고 오류로 보인다. */
    data object TooLong : RoomDescriptionValidation
}
