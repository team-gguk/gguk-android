package team.mino.core.data.datasource

/** 마지막에 보던 메인 탭의 로컬 저장소. 탭 이름의 뜻은 해석하지 않는다. */
internal interface LastMainTabLocalDataSource {
    /** 마지막에 보던 탭. 저장한 적이 없으면 `null`이다. */
    suspend fun getLastTab(): String?

    suspend fun setLastTab(tab: String)
}
