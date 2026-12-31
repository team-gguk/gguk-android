package team.mino.core.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.data.datasource.ProfileEntry
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.UserRemoteDataSource
import team.mino.core.data.network.dto.request.AvatarRequest
import team.mino.core.data.network.dto.request.ProfileRequest
import team.mino.core.data.network.dto.response.AvatarResponse
import team.mino.core.data.network.dto.response.ProfileResponse
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/**
 * 원격이 원천이고 로컬은 캐시인 저장소의 계약을 판정한다
 * (`docs/specs/profile/contracts/profile-repository-contract.md` 「저장의 불변식」·「테스트 계약」).
 *
 * 판정하는 것은 네 가지다.
 * ① 등록과 수정은 부른 함수가 정한다. 캐시에 프로필이 있는지는 보지 않는다(FR-007).
 * ② 등록이 만난 "이미 있음"은 실패가 아니다. 같은 값으로 수정해 저장을 마친다.
 * ③ 원격이 성공한 뒤에만, 보낸 값이 아니라 **응답의 값**을 캐시에 쓴다. 실패하면 캐시는 그대로다(FR-012).
 * ④ `refreshProfile()`의 미등록은 실패가 아니다. 캐시를 비우고 정상으로 끝난다.
 *
 * `409`를 "이미 있음"(`null`)으로 바꾸는 판정은 `UserRemoteDataSourceImplTest`가 본다. 여기서는 그 `null`에서 시작한다.
 */
class ProfileRepositoryImplTest {
    private val remoteDataSource = FakeUserRemoteDataSource()
    private val localDataSource = FakeProfileLocalDataSource()
    private val repository: ProfileRepository =
        ProfileRepositoryImpl(
            remoteDataSource = remoteDataSource,
            localDataSource = localDataSource,
        )

    // --- observeProfile: 캐시가 흘리는 것을 도메인으로 옮긴다 ---

    @Test
    fun `캐시가 비어 있으면 null을 흘린다`() =
        runTest {
            assertNull(repository.observeProfile().first())
        }

    @Test
    fun `캐시에 담긴 항목을 도메인 프로필로 옮겨 흘린다`() =
        runTest {
            localDataSource.storedEntry.value = ProfileEntry(nickname = "미노", avatarName = "Person3")

            assertEquals(Profile(nickname = "미노", avatar = ProfileAvatar.Person3), repository.observeProfile().first())
        }

    // --- ① 부른 함수가 엔드포인트를 정한다 (FR-007) ---

    @Test
    fun `캐시가 비어 있을 때 registerProfile은 등록으로 나간다`() =
        runTest {
            repository.registerProfile(PROFILE)

            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.registerRequests)
            assertTrue(remoteDataSource.updateRequests.isEmpty())
        }

    @Test
    fun `캐시에 프로필이 있어도 registerProfile은 등록으로 나간다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY

            repository.registerProfile(PROFILE)

            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.registerRequests)
            assertTrue(remoteDataSource.updateRequests.isEmpty())
        }

    @Test
    fun `캐시에 프로필이 있을 때 updateProfile은 수정으로 나간다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY

            repository.updateProfile(PROFILE)

            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.updateRequests)
            assertTrue(remoteDataSource.registerRequests.isEmpty())
        }

    @Test
    fun `캐시가 비어 있어도 updateProfile은 수정으로 나간다`() =
        runTest {
            repository.updateProfile(PROFILE)

            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.updateRequests)
            assertTrue(remoteDataSource.registerRequests.isEmpty())
        }

    // --- ② 이미 있으면 같은 값으로 수정한다 (불변식 4) ---

    @Test
    fun `이미 등록되어 있으면 같은 값으로 수정해 저장을 마친다`() =
        runTest {
            remoteDataSource.registerResponse = null

            repository.registerProfile(PROFILE)

            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.registerRequests)
            assertEquals(listOf(PROFILE_REQUEST), remoteDataSource.updateRequests)
        }

    @Test
    fun `이미 등록되어 있으면 이어서 보낸 수정의 응답을 캐시에 쓴다`() =
        runTest {
            remoteDataSource.registerResponse = null
            remoteDataSource.updateResponse = profileResponse(nickname = "수정응답", color = "brown")

            repository.registerProfile(PROFILE)

            assertEquals(
                listOf(ProfileEntry(nickname = "수정응답", avatarName = "Person10")),
                localDataSource.savedEntries,
            )
        }

    @Test
    fun `이미 등록되어 이어서 보낸 수정이 실패하면 그대로 던지고 캐시를 건드리지 않는다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY
            val origin = MinoDomainException.Network(IOException("no connection"))
            remoteDataSource.registerResponse = null
            remoteDataSource.updateError = origin

            val result = runCatching { repository.registerProfile(PROFILE) }

            assertSame(origin, result.exceptionOrNull())
            assertCacheUntouched()
        }

    // --- ③ 성공한 응답만 캐시에 쓴다 (불변식 1~3 · FR-012) ---

    @Test
    fun `등록에 성공하면 응답의 닉네임과 아바타를 한 번에 캐시에 쓴다`() =
        runTest {
            remoteDataSource.registerResponse = profileResponse(nickname = "등록응답", color = "blue")

            repository.registerProfile(PROFILE)

            assertEquals(
                "보낸 값이 아니라 서버가 답한 값이 캐시에 남아야 한다",
                listOf(ProfileEntry(nickname = "등록응답", avatarName = "Person9")),
                localDataSource.savedEntries,
            )
        }

    @Test
    fun `수정에 성공하면 응답의 닉네임과 아바타를 한 번에 캐시에 쓴다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY
            remoteDataSource.updateResponse = profileResponse(nickname = "수정응답", color = "brown")

            repository.updateProfile(PROFILE)

            assertEquals(
                "보낸 값이 아니라 서버가 답한 값이 캐시에 남아야 한다",
                listOf(ProfileEntry(nickname = "수정응답", avatarName = "Person10")),
                localDataSource.savedEntries,
            )
        }

    @Test
    fun `등록이 실패하면 그대로 던지고 수정으로 넘어가지도 캐시를 건드리지도 않는다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY
            val origin = MinoDomainException.Http(code = 500, cause = IOException("boom"))
            remoteDataSource.registerError = origin

            val result = runCatching { repository.registerProfile(PROFILE) }

            assertSame(origin, result.exceptionOrNull())
            assertTrue(
                "수정으로 이어 가는 것은 이미 있다는 답을 받았을 때뿐이다",
                remoteDataSource.updateRequests.isEmpty(),
            )
            assertCacheUntouched()
        }

    @Test
    fun `수정이 실패하면 그대로 던지고 캐시를 건드리지 않는다`() =
        runTest {
            localDataSource.storedEntry.value = CACHED_ENTRY
            val origin = MinoDomainException.Http(code = 500, cause = IOException("boom"))
            remoteDataSource.updateError = origin

            val result = runCatching { repository.updateProfile(PROFILE) }

            assertSame(origin, result.exceptionOrNull())
            assertCacheUntouched()
        }

    // --- ④ refreshProfile: 미등록은 실패가 아니다 ---

    @Test
    fun `미등록이면 캐시를 비운다`() =
        runTest {
            localDataSource.storedEntry.value = ProfileEntry(nickname = "미노", avatarName = "Person1")
            remoteDataSource.profileOnServer = null

            repository.refreshProfile()

            assertEquals(1, localDataSource.clearCount)
            assertNull(repository.observeProfile().first())
        }

    @Test
    fun `미등록이어도 예외를 던지지 않는다`() =
        runTest {
            remoteDataSource.profileOnServer = null

            val result = runCatching { repository.refreshProfile() }

            assertNull(
                "온보딩 진입에서 미등록은 정상 상태다 — 던지면 처음 들어온 사용자가 오류를 본다",
                result.exceptionOrNull(),
            )
        }

    @Test
    fun `서버에 프로필이 있으면 캐시에 옮겨 담는다`() =
        runTest {
            remoteDataSource.profileOnServer = profileResponse(nickname = "미노", color = "orange")

            repository.refreshProfile()

            assertEquals(0, localDataSource.clearCount)
            assertEquals(
                Profile(nickname = "미노", avatar = ProfileAvatar.Person3),
                repository.observeProfile().first(),
            )
        }

    @Test
    fun `조회 실패는 그대로 전파하고 캐시를 비우지 않는다`() =
        runTest {
            val cached = ProfileEntry(nickname = "미노", avatarName = "Person1")
            localDataSource.storedEntry.value = cached
            val origin = MinoDomainException.Network(IOException("no connection"))
            remoteDataSource.getError = origin

            val result = runCatching { repository.refreshProfile() }

            assertSame(origin, result.exceptionOrNull())
            assertEquals(
                "미등록만 캐시를 비운다 — 네트워크가 끊겼다고 캐시를 지우면 오프라인에서 프리필이 사라진다",
                0,
                localDataSource.clearCount,
            )
        }

    /** [CACHED_ENTRY]를 담아 둔 캐시가 쓰이지도 비워지지도 않았는지 본다. */
    private fun assertCacheUntouched() {
        assertTrue(
            "실패한 저장의 값이 캐시에 남으면 다시 열었을 때 저장되지 않은 값이 채워진다",
            localDataSource.savedEntries.isEmpty(),
        )
        assertEquals(0, localDataSource.clearCount)
        assertEquals(CACHED_ENTRY, localDataSource.storedEntry.value)
    }
}

private val PROFILE = Profile(nickname = "미노", avatar = ProfileAvatar.Person3)

/** [PROFILE]을 옮긴 요청. 닉네임과 아바타는 언제나 함께 나간다. */
private val PROFILE_REQUEST = ProfileRequest(nickname = "미노", avatar = AvatarRequest(color = "orange"))

private val CACHED_ENTRY = ProfileEntry(nickname = "이전", avatarName = "Person1")

private fun profileResponse(
    nickname: String,
    color: String,
): ProfileResponse =
    ProfileResponse(
        id = "user-1",
        nickname = nickname,
        avatar = AvatarResponse(color = color),
        createdAt = "2026-08-28T00:00:00Z",
    )

/**
 * 서버의 답을 값으로 들고, 나간 요청을 붙잡는 더블.
 *
 * 등록과 수정의 응답은 요청을 되비추지 않는 고정값이다. 캐시에 쓰인 값이 보낸 값인지 응답인지 가려야 하기 때문이다.
 */
private class FakeUserRemoteDataSource : UserRemoteDataSource {
    var profileOnServer: ProfileResponse? = null

    /** `null`은 서버가 `409`로 "이미 있다"고 답한 것이다. */
    var registerResponse: ProfileResponse? = profileResponse(nickname = "등록응답", color = "blue")
    var updateResponse: ProfileResponse = profileResponse(nickname = "수정응답", color = "brown")

    var getError: Throwable? = null
    var registerError: Throwable? = null
    var updateError: Throwable? = null

    val registerRequests = mutableListOf<ProfileRequest>()
    val updateRequests = mutableListOf<ProfileRequest>()

    /** 등록과 수정은 부른 함수가 정하므로 저장소가 등록 여부를 물으면 계약 위반이다. */
    override suspend fun isRegistered(): Boolean = error("ProfileRepositoryImpl은 isRegistered()를 쓰지 않는다")

    override suspend fun getMe(): ProfileResponse? {
        getError?.let { throw it }
        return profileOnServer
    }

    override suspend fun register(request: ProfileRequest): ProfileResponse? {
        registerRequests += request
        registerError?.let { throw it }
        return registerResponse
    }

    override suspend fun updateMe(request: ProfileRequest): ProfileResponse {
        updateRequests += request
        updateError?.let { throw it }
        return updateResponse
    }

    /** 푸시 토큰 등록은 `PushRegistrationRepositoryImpl`의 몫이다 — 프로필 저장소가 부르면 계약 위반이다. */
    override suspend fun putPushToken(
        token: String,
        platform: String,
    ) = error("ProfileRepositoryImpl은 putPushToken()을 쓰지 않는다 — 푸시 토큰은 PushRegistrationRepositoryImpl이 다룬다")
}

private class FakeProfileLocalDataSource : ProfileLocalDataSource {
    val storedEntry = MutableStateFlow<ProfileEntry?>(null)
    val savedEntries = mutableListOf<ProfileEntry>()
    var clearCount = 0

    override fun observeProfile(): Flow<ProfileEntry?> = storedEntry

    override suspend fun saveProfile(entry: ProfileEntry) {
        savedEntries += entry
        storedEntry.value = entry
    }

    override suspend fun clearProfile() {
        clearCount++
        storedEntry.value = null
    }
}
