package team.mino.core.data.push

internal fun interface AppVersionProvider {
    /** 설치된 이 앱의 `versionName`. 패키지에 값이 없으면 `null`이다. */
    fun versionName(): String?
}
