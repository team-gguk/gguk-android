package team.mino.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.ProfileSaveMode
import team.mino.core.domain.repository.ProfileRepository
import java.io.IOException
import java.text.Normalizer

class SaveProfileUseCaseTest {
    private val profileRepository = FakeProfileRepository()
    private val saveProfile =
        SaveProfileUseCase(
            profileRepository = profileRepository,
            validateNickname = ValidateNicknameUseCase(),
        )

    @Test
    fun `FR-007 Register는 프로필을 등록하고 수정은 부르지 않는다`() =
        runTest {
            saveProfile(rawNickname = "민호", avatar = ProfileAvatar.Person3, mode = ProfileSaveMode.Register)

            assertEquals(listOf(Profile("민호", ProfileAvatar.Person3)), profileRepository.registered)
            assertEquals(emptyList<Profile>(), profileRepository.updated)
        }

    @Test
    fun `FR-007 Update는 프로필을 수정하고 등록은 부르지 않는다`() =
        runTest {
            saveProfile(rawNickname = "민호짱", avatar = ProfileAvatar.Person3, mode = ProfileSaveMode.Update)

            assertEquals(listOf(Profile("민호짱", ProfileAvatar.Person3)), profileRepository.updated)
            assertEquals(emptyList<Profile>(), profileRepository.registered)
        }

    @Test
    fun `EC-008 앞뒤 공백을 빼고 저장한다`() =
        runTest {
            ProfileSaveMode.entries.forEach { mode ->
                saveProfile(rawNickname = "  민 호  ", avatar = ProfileAvatar.Person3, mode = mode)
            }

            assertEquals(listOf("민 호"), profileRepository.registered.map { it.nickname })
            assertEquals(listOf("민 호"), profileRepository.updated.map { it.nickname })
        }

    @Test
    fun `FR-007 분해형 한글은 완성형으로 저장한다`() =
        runTest {
            val decomposed = Normalizer.normalize("민호", Normalizer.Form.NFD)

            ProfileSaveMode.entries.forEach { mode ->
                saveProfile(rawNickname = decomposed, avatar = ProfileAvatar.Person3, mode = mode)
            }

            assertEquals(listOf("민호"), profileRepository.registered.map { it.nickname })
            assertEquals(listOf("민호"), profileRepository.updated.map { it.nickname })
        }

    @Test
    fun `TS-023 기본 아바타를 다른 아바타로 바꾸지 않고 저장한다`() =
        runTest {
            saveProfile(rawNickname = "민호", avatar = ProfileAvatar.Default, mode = ProfileSaveMode.Register)

            assertEquals(listOf(ProfileAvatar.Basic), profileRepository.registered.map { it.avatar })
        }

    @Test
    fun `FR-002 유효하지 않은 닉네임은 Repository를 부르지 않는다`() =
        runTest {
            ProfileSaveMode.entries.forEach { mode ->
                listOf("민", "민호!", "   ", "가".repeat(16)).forEach { nickname ->
                    val thrown =
                        runCatching {
                            saveProfile(rawNickname = nickname, avatar = ProfileAvatar.Person3, mode = mode)
                        }.exceptionOrNull()

                    assertTrue("$mode, '$nickname': $thrown", thrown is IllegalArgumentException)
                }
            }

            assertEquals(emptyList<Profile>(), profileRepository.registered)
            assertEquals(emptyList<Profile>(), profileRepository.updated)
        }

    @Test
    fun `FR-012 저장에 실패하면 예외를 그대로 던진다`() =
        runTest {
            val failure = IOException("저장 실패")
            profileRepository.failure = failure

            ProfileSaveMode.entries.forEach { mode ->
                val thrown =
                    runCatching {
                        saveProfile(rawNickname = "민호", avatar = ProfileAvatar.Person3, mode = mode)
                    }.exceptionOrNull()

                assertSame("$mode", failure, thrown)
            }
        }
}

/**
 * 함수마다 받은 프로필을 부른 순서대로 기록하는 [ProfileRepository] 테스트 더블. 실패하는 호출도 기록한다.
 *
 * [failure]가 `MinoDomainException`이 아닌 것은 의도한 것이다. UseCase가 예외의 타입과 관계없이 아무것도 잡지 않는지 본다.
 */
private class FakeProfileRepository : ProfileRepository {
    val registered = mutableListOf<Profile>()
    val updated = mutableListOf<Profile>()
    var failure: Throwable? = null

    override fun observeProfile(): Flow<Profile?> = error("not used in this test")

    override suspend fun refreshProfile() = error("not used in this test")

    override suspend fun registerProfile(profile: Profile) {
        registered += profile
        failure?.let { throw it }
    }

    override suspend fun updateProfile(profile: Profile) {
        updated += profile
        failure?.let { throw it }
    }

    override suspend fun currentUserId(): String? = error("not used in this test")
}
