package team.mino.feature.login

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.navigation.entry.SessionFreeActivity

/**
 * 첫 로그인 화면의 진입 Activity.
 *
 * 온보딩의 관문이 아니라 독립 화면이다 — 최초 실행(스플래시) 말고도 세션을 더 갱신할 수 없을 때(SYS-013 D),
 * 업데이트 뒤 예전 공동방을 누를 때(SYS-016 B), 마이페이지 권유(SYS-012 D)에서도 열린다. 그래서 다음
 * 행선지를 직접 열지 않고 세션 확보만 `RESULT_OK`로 알린다. 뒤로가기는 기본 동작대로 `RESULT_CANCELED`다.
 */
@AndroidEntryPoint
class LoginActivity :
    ComponentActivity(),
    SessionFreeActivity {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                LoginShell(
                    onFinish = {
                        setResult(RESULT_OK)
                        finish()
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
