package team.mino.core.data.auth

import com.google.firebase.auth.FirebaseAuth
import team.mino.core.data.auth.extension.awaitDomain
import team.mino.core.errorhandling.MinoDomainException
import javax.inject.Inject

internal class LegacyAuthProviderImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : LegacyAuthProvider {
    // currentUser는 SDK가 초기화 때 복원해 메모리에 들고 있는 값이라 조회에 네트워크 왕복이 없다.
    override fun hasSession(): Boolean = firebaseAuth.currentUser != null

    override suspend fun getIdToken(forceRefresh: Boolean): String {
        // hasSession() 확인 뒤에도 사용자가 사라질 수 있으므로 버그가 아니라 세션 없음으로 알린다.
        val user = firebaseAuth.currentUser ?: throw MinoDomainException.Auth(IllegalStateException("예전 세션이 없다"))
        // 성공한 발급에 토큰이 없는 것은 SDK 계약 위반이라 버그로 전파한다 — docs/conventions/error_handling.md §3
        return checkNotNull(user.getIdToken(forceRefresh).awaitDomain().token) {
            "ID 토큰 발급이 성공했으나 토큰이 없다"
        }
    }

    override fun signOut() = firebaseAuth.signOut()
}
