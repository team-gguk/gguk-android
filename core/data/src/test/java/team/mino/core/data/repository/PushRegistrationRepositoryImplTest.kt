package team.mino.core.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.data.datasource.ProfileEntry
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.PushTokenState
import team.mino.core.data.datasource.PushTokenStateLocalDataSource
import team.mino.core.data.datasource.UserRemoteDataSource
import team.mino.core.data.network.FakeSessionTokenProvider
import team.mino.core.data.network.dto.request.ProfileRequest
import team.mino.core.data.network.dto.response.ProfileResponse
import team.mino.core.data.push.AppVersionProvider
import team.mino.core.data.push.PushTokenProvider
import team.mino.core.data.session.SessionToken
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/**
 * 푸시 토큰의 등록 조건, 함께 보내는 값, 토큰 상태의 전이, 실패의 처리를 판정한다
 * (`docs/specs/push-notification/contracts/push-token-api.md` §2, `data-model.md` §5,
 * `research.md` R-018·R-019·R-024·R-025).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PushRegistrationRepositoryImplTest {
    /** 상태 기록, 토큰 삭제, 서버 등록이 불린 순서. */
    private val events = mutableListOf<String>()
    private val sessionTokenProvider =
        FakeSessionTokenProvider(SessionToken(sessionId = "session-1", accessToken = "access-token"))
    private val profileLocalDataSource = FakePushProfileLocalDataSource()
    private val userRemoteDataSource = FakePushUserRemoteDataSource(events)
    private val pushTokenProvider = FakePushTokenProvider(events)
    private val pushTokenStateLocalDataSource = FakePushTokenStateLocalDataSource(events)
    private var appVersion: String? = "1.1.0"

    private val repository =
        PushRegistrationRepositoryImpl(
            pushTokenProvider = pushTokenProvider,
            userRemoteDataSource = userRemoteDataSource,
            sessionTokenProvider = sessionTokenProvider,
            profileLocalDataSource = profileLocalDataSource,
            pushTokenStateLocalDataSource = pushTokenStateLocalDataSource,
            appVersionProvider = AppVersionProvider { appVersion },
        )

    // --- 등록 조건 (FR-001) ---

    @Test
    fun `EC-003 세션이 없으면 토큰을 조회하지 않고 아무 요청도 보내지 않는다`() =
        runTest {
            sessionTokenProvider.token = null
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            userRemoteDataSource.registered = true

            repository.registerCurrentToken()

            assertEquals(0, pushTokenProvider.lookupCount)
            assertEquals(0, userRemoteDataSource.registeredCheckCount)
            assertTrue(userRemoteDataSource.pushTokenRequests.isEmpty())
        }

    @Test
    fun `FR-001 프로필 캐시가 있으면 원격 확인 없이 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE

            repository.registerCurrentToken()

            assertEquals(0, userRemoteDataSource.registeredCheckCount)
            assertEquals(1, userRemoteDataSource.pushTokenRequests.size)
        }

    @Test
    fun `TS-020 캐시가 없고 원격이 미등록이면 토큰을 조회하지도 등록하지도 않는다`() =
        runTest {
            userRemoteDataSource.registered = false

            repository.registerCurrentToken()

            assertEquals(0, pushTokenProvider.lookupCount)
            assertTrue(userRemoteDataSource.pushTokenRequests.isEmpty())
        }

    @Test
    fun `FR-001 캐시가 없어도 원격이 등록이면 등록한다`() =
        runTest {
            userRemoteDataSource.registered = true

            repository.registerCurrentToken()

            assertEquals(1, userRemoteDataSource.pushTokenRequests.size)
        }

    // --- 함께 보내는 값 (FR-002 · FR-003 · FR-017) ---

    @Test
    fun `TS-021 토큰을 플랫폼과 앱 버전과 함께 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE

            repository.registerCurrentToken()

            assertEquals(
                PushTokenCall(token = "fcm-token", platform = "android", appVersion = "1.1.0"),
                userRemoteDataSource.pushTokenRequests.single(),
            )
        }

    @Test
    fun `TS-002 토큰이 갱신된 뒤에는 새 토큰을 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            repository.registerCurrentToken()
            pushTokenProvider.token = "renewed-fcm-token"

            repository.registerCurrentToken()

            assertEquals(
                listOf("fcm-token", "renewed-fcm-token"),
                userRemoteDataSource.pushTokenRequests.map { it.token },
            )
        }

    @Test
    fun `FR-017 앱 버전은 앞에서부터 32자까지만 보낸다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            val longestAllowed = "1.1.0-" + "a".repeat(26)
            appVersion = longestAllowed + "b"

            repository.registerCurrentToken()

            assertEquals(longestAllowed, userRemoteDataSource.pushTokenRequests.single().appVersion)
        }

    @Test
    fun `FR-017 앱 버전을 알 수 없어도 버전 없이 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            appVersion = null

            repository.registerCurrentToken()

            assertEquals(
                PushTokenCall(token = "fcm-token", platform = "android", appVersion = null),
                userRemoteDataSource.pushTokenRequests.single(),
            )
        }

    // --- 실패는 삼킨다 (FR-004) ---

    @Test
    fun `EC-001 토큰 조회의 실패를 삼키고 등록을 건너뛴다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenProvider.error = networkError()

            repository.registerCurrentToken()

            assertEquals(1, pushTokenProvider.lookupCount)
            assertTrue(userRemoteDataSource.pushTokenRequests.isEmpty())
        }

    @Test
    fun `FR-004 프로필 확인의 실패를 삼키고 등록을 건너뛴다`() =
        runTest {
            userRemoteDataSource.registeredError = networkError()

            repository.registerCurrentToken()

            assertEquals(1, userRemoteDataSource.registeredCheckCount)
            assertEquals(0, pushTokenProvider.lookupCount)
            assertTrue(userRemoteDataSource.pushTokenRequests.isEmpty())
        }

    @Test
    fun `EC-002 서버 등록의 실패를 삼키고 바로 재시도하지 않는다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            userRemoteDataSource.putError = networkError()

            repository.registerCurrentToken()

            assertEquals(1, userRemoteDataSource.pushTokenRequests.size)
        }

    @Test
    fun `FR-004 프로필 캐시를 읽다가 난 IOException을 삼키고 등록을 건너뛴다`() =
        runTest {
            profileLocalDataSource.readError = IOException("disk")
            userRemoteDataSource.registered = true

            repository.registerCurrentToken()

            assertEquals(1, profileLocalDataSource.readCount)
            assertEquals(0, pushTokenProvider.lookupCount)
            assertTrue(userRemoteDataSource.pushTokenRequests.isEmpty())
        }

    // --- 세션이 끝나면 토큰을 버린다 (FR-020 · R-019) ---

    @Test
    fun `FR-020 쓰던 토큰은 버릴 것으로 적은 뒤 지우고 꾹 서버에는 요청하지 않는다`() =
        runTest {
            pushTokenStateLocalDataSource.state = PushTokenState.IN_USE

            repository.discardToken()

            assertEquals(listOf("set:DISCARD_PENDING", "delete", "set:CLEAN"), events)
        }

    @Test
    fun `FR-020 이미 버린 토큰은 다시 버리지 않는다`() =
        runTest {
            pushTokenStateLocalDataSource.state = PushTokenState.CLEAN

            repository.discardToken()

            assertTrue(events.isEmpty())
            assertEquals(PushTokenState.CLEAN, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `FR-020 토큰을 지우지 못하면 실패를 삼키고 버릴 것으로 남긴다`() =
        runTest {
            pushTokenStateLocalDataSource.state = PushTokenState.IN_USE
            pushTokenProvider.deleteError = networkError()

            repository.discardToken()

            assertEquals(listOf("set:DISCARD_PENDING", "delete"), events)
            assertEquals(PushTokenState.DISCARD_PENDING, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `FR-020 버리지 못한 토큰은 다시 버리면 지워진다`() =
        runTest {
            pushTokenStateLocalDataSource.state = PushTokenState.DISCARD_PENDING

            repository.discardToken()

            assertEquals(1, events.count { it == "delete" })
            assertEquals(PushTokenState.CLEAN, pushTokenStateLocalDataSource.state)
        }

    // --- 토큰의 상태에 따른 등록 (FR-018 · FR-020 · R-019) ---

    @Test
    fun `EC-021 버릴 토큰이 남아 있으면 버린 뒤 새 토큰으로 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.state = PushTokenState.DISCARD_PENDING

            repository.registerCurrentToken()

            assertEquals(listOf("delete", "put"), events.filter { it == "delete" || it == "put" })
            assertEquals("reissued-fcm-token", userRemoteDataSource.pushTokenRequests.single().token)
            assertEquals(PushTokenState.IN_USE, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `EC-021 버릴 토큰을 버리지 못하면 등록하지 않는다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.state = PushTokenState.DISCARD_PENDING
            pushTokenProvider.deleteError = networkError()

            repository.registerCurrentToken()

            assertEquals(listOf("delete"), events)
            assertEquals(PushTokenState.DISCARD_PENDING, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `FR-018 쓰던 토큰은 버리지 않고 그대로 다시 등록한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.state = PushTokenState.IN_USE

            repository.registerCurrentToken()

            assertTrue("delete" !in events)
            assertEquals("fcm-token", userRemoteDataSource.pushTokenRequests.single().token)
            assertEquals(PushTokenState.IN_USE, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `FR-020 버린 뒤의 등록은 서버에 보내기 전에 쓰는 중으로 적는다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.state = PushTokenState.CLEAN

            repository.registerCurrentToken()

            assertEquals(listOf("set:IN_USE", "put"), events)
        }

    @Test
    fun `EC-023 등록 중에 부른 버리기는 등록이 끝난 뒤에 돈다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.state = PushTokenState.CLEAN
            val putGate = CompletableDeferred<Unit>()
            userRemoteDataSource.putGate = putGate

            launch { repository.registerCurrentToken() }
            runCurrent()
            launch { repository.discardToken() }
            runCurrent()
            assertEquals(listOf("set:IN_USE", "put"), events)

            putGate.complete(Unit)
            runCurrent()
            assertEquals(
                listOf("set:IN_USE", "put", "set:DISCARD_PENDING", "delete", "set:CLEAN"),
                events,
            )
        }

    // --- 토큰의 상태를 읽고 쓰는 실패도 삼킨다 (R-025) ---

    @Test
    fun `FR-004 등록 중 토큰의 상태를 읽다가 난 IOException을 삼키고 등록을 건너뛴다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.readError = IOException("disk")

            repository.registerCurrentToken()

            assertEquals(1, pushTokenStateLocalDataSource.readCount)
            assertTrue(events.isEmpty())
        }

    @Test
    fun `FR-004 등록 중 토큰의 상태를 쓰다가 난 IOException을 삼키고 등록을 건너뛴다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            pushTokenStateLocalDataSource.writeError = IOException("disk")

            repository.registerCurrentToken()

            assertEquals(listOf("set:IN_USE"), events)
        }

    @Test
    fun `R-025 버리는 중 토큰의 상태를 읽다가 난 IOException을 삼킨다`() =
        runTest {
            pushTokenStateLocalDataSource.readError = IOException("disk")

            repository.discardToken()

            assertEquals(1, pushTokenStateLocalDataSource.readCount)
            assertTrue(events.isEmpty())
        }

    @Test
    fun `R-025 버리는 중 토큰의 상태를 쓰다가 난 IOException을 삼킨다`() =
        runTest {
            pushTokenStateLocalDataSource.writeError = IOException("disk")

            repository.discardToken()

            assertEquals(listOf("set:DISCARD_PENDING"), events)
        }

    // --- 취소는 삼키지 않는다 ---

    @Test
    fun `토큰을 버리는 중의 취소는 전파하고 버릴 것으로 남긴다`() =
        runTest {
            val cancellation = CancellationException("cancelled")
            pushTokenProvider.deleteError = cancellation

            val result = runCatching { repository.discardToken() }

            assertSame(cancellation, result.exceptionOrNull())
            assertEquals(PushTokenState.DISCARD_PENDING, pushTokenStateLocalDataSource.state)
        }

    @Test
    fun `토큰 조회 중의 취소는 전파한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            val cancellation = CancellationException("cancelled")
            pushTokenProvider.error = cancellation

            val result = runCatching { repository.registerCurrentToken() }

            assertSame(cancellation, result.exceptionOrNull())
        }

    @Test
    fun `프로필 확인 중의 취소는 전파한다`() =
        runTest {
            val cancellation = CancellationException("cancelled")
            userRemoteDataSource.registeredError = cancellation

            val result = runCatching { repository.registerCurrentToken() }

            assertSame(cancellation, result.exceptionOrNull())
        }

    @Test
    fun `서버 등록 중의 취소는 전파한다`() =
        runTest {
            profileLocalDataSource.storedEntry.value = CACHED_PROFILE
            val cancellation = CancellationException("cancelled")
            userRemoteDataSource.putError = cancellation

            val result = runCatching { repository.registerCurrentToken() }

            assertSame(cancellation, result.exceptionOrNull())
        }

    private fun networkError() = MinoDomainException.Network(IOException("offline"))

    private companion object {
        val CACHED_PROFILE = ProfileEntry(nickname = "미노", avatarName = "Person3")
    }
}

private data class PushTokenCall(
    val token: String,
    val platform: String,
    val appVersion: String?,
)

private class FakePushTokenProvider(
    private val events: MutableList<String>,
) : PushTokenProvider {
    var token = "fcm-token"
    var error: Throwable? = null
    var deleteError: Throwable? = null
    var lookupCount = 0

    override suspend fun currentToken(): String {
        lookupCount++
        error?.let { throw it }
        return token
    }

    override suspend fun deleteToken() {
        events += "delete"
        deleteError?.let { throw it }
        token = "reissued-fcm-token"
    }
}

private class FakePushTokenStateLocalDataSource(
    private val events: MutableList<String>,
) : PushTokenStateLocalDataSource {
    var state = PushTokenState.IN_USE
    var readError: Throwable? = null
    var writeError: Throwable? = null
    var readCount = 0

    override suspend fun get(): PushTokenState {
        readCount++
        readError?.let { throw it }
        return state
    }

    override suspend fun set(state: PushTokenState) {
        events += "set:$state"
        writeError?.let { throw it }
        this.state = state
    }
}

private class FakePushUserRemoteDataSource(
    private val events: MutableList<String>,
) : UserRemoteDataSource {
    var registered = false
    var registeredError: Throwable? = null
    var putError: Throwable? = null
    var putGate: CompletableDeferred<Unit>? = null
    var registeredCheckCount = 0
    val pushTokenRequests = mutableListOf<PushTokenCall>()

    override suspend fun isRegistered(): Boolean {
        registeredCheckCount++
        registeredError?.let { throw it }
        return registered
    }

    override suspend fun putPushToken(
        token: String,
        platform: String,
        appVersion: String?,
    ) {
        pushTokenRequests += PushTokenCall(token, platform, appVersion)
        events += "put"
        putGate?.await()
        putError?.let { throw it }
    }

    override suspend fun getMe(): ProfileResponse? = error("프로필의 유무는 isRegistered()로 확인한다")

    override suspend fun register(request: ProfileRequest): ProfileResponse = error("이 저장소는 프로필을 저장하지 않는다")

    override suspend fun updateMe(request: ProfileRequest): ProfileResponse = error("이 저장소는 프로필을 저장하지 않는다")
}

/** 등록 여부를 확인하는 사이 온보딩이 저장한 캐시를 지우지 않도록, 쓰기를 부르면 실패시킨다(R-018). */
private class FakePushProfileLocalDataSource : ProfileLocalDataSource {
    val storedEntry = MutableStateFlow<ProfileEntry?>(null)
    var readError: Throwable? = null
    var readCount = 0

    override fun observeProfile(): Flow<ProfileEntry?> =
        flow {
            readCount++
            readError?.let { throw it }
            emitAll(storedEntry)
        }

    override suspend fun saveProfile(entry: ProfileEntry) = error("이 저장소는 프로필 캐시를 쓰지 않는다")

    override suspend fun clearProfile() = error("이 저장소는 프로필 캐시를 지우지 않는다")
}
