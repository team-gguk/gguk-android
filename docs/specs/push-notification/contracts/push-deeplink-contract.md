# 계약: 알림 탭 딥링크

**대상**: FR-009·FR-010·FR-012·FR-013·FR-022 — 시스템 알림을 눌렀을 때 도착지로 이동한다.

`MainActivity`를 겨냥하고 게이트 통과 여부를 탭 시점에 수신자가 판정한다([research.md](../research.md) R-013~R-016). 로그인이나 온보딩으로 빠지면 도착지를 버린다(R-021).

이 계약은 세 구간을 잇는다 — (A) `:core:notification`이 알림을 만들 때 `PendingIntent`에 도착지를 싣는다, (B) 프로세스가 죽어 있던 경우에만 `MainActivity`가 값을 `SplashActivity`로 넘기고 스플래시가 세션 확보 뒤 다시 `MainActivity`로 돌려준다, (C) `MainActivity`가 값을 소비해 탭·화면을 연다.

```
알림 탭
  → MainActivity (R-013·R-014 — 항상 이 Activity를 겨냥, singleTask)
    ├─ 앱 실행 중(Main 살아 있음): 기존 인스턴스의 onNewIntent → (C)                   [스플래시 없음, 상태 보존]
    ├─ 프로세스 있음·Main 없음(뒤로가기로 종료): onCreate, 게이트 통과 상태 → 우회 없이 (C) startTab
    └─ 프로세스 없음: onCreate, setContent 전에 MainEntryGate 미통과 + 푸시 extra 있음
         → SplashActivity (extra 그대로 전달, CLEAR_TOP — R-013·R-016)                    [FR-010 — 시작 경로 그대로]
           ├─ 스플래시가 이미 진행 중이면 그 인스턴스가 onNewIntent로 extra를 이어받는다(singleTop, R-016)
           ├─ 세션이 없거나 온보딩이 남았으면 extra를 버리고 MainEntryGate.reset() → 로그인·온보딩   [R-021]
           → 세션 확인과 진입 판정(기존 경로) → MainEntryGate.markPassed()
           → MainActivity 신규 생성 (extra 그대로) → onCreate → (C)
(C) 소비:
  → PlaceDetailRequestHolder.request(pinId, NOTIFICATION) + 저장 탭            [PushDestination.PlaceDetail]
  → RoomDetailRequestHolder.request(roomId) + 저장 탭                          [PushDestination.RoomDetail]
  → 알림 탭 + 저장 오류 안내 화면                                                [PushDestination.SaveErrorGuide]
  → 알림 탭                                                                   [PushDestination.NotificationTab]
  탭 전환: 콜드는 startTab(R-009), 웜은 pendingTab + navigateToTab(R-015)
```

---

## 1. Intent extra 키 (`:core:navigation` — `activity/launcher/ExtraTag.kt`에 추가)

```kotlin
const val EXTRA_PUSH_DESTINATION_TYPE = "push_destination_type"
const val EXTRA_PUSH_DESTINATION_ID = "push_destination_id"

// EXTRA_PUSH_DESTINATION_TYPE에 실리는 값
const val PUSH_DESTINATION_TYPE_PLACE = "place"
const val PUSH_DESTINATION_TYPE_ROOM = "room"
const val PUSH_DESTINATION_TYPE_SAVE_ERROR_GUIDE = "save_error_guide"
const val PUSH_DESTINATION_TYPE_NOTIFICATION_TAB = "notification_tab"
```

기존 명명 규칙(`EXTRA_<대상 feature>_<이름>`)과 달리 대상 feature 접두어를 붙이지 않는다 — 이 extra는 `SplashActivity`와 `MainActivity` 둘 다 읽고 그대로 전달하는 값이라 특정 feature 하나에 속하지 않는다. `PushDestination`(sealed) 자체를 직렬화해 싣지 않고 문자열 타입 + id 두 값으로 푸는 이유는 Intent extra가 primitive를 선호하는 기존 관례(`docs/architecture/feature-navigation.md` 1장)를 따르기 위해서다.

**만드는 쪽**: `:core:notification`의 `MinoFirebaseMessagingService`가 `PushDestination`을 이 두 extra로 인코딩해 (A) 구간의 `Intent`에 싣는다.

**읽는 쪽**: `MainActivity`가 `onCreate`(콜드) 또는 `onNewIntent`(웜)에서 읽어 (C)에서 소비한 뒤 지운다(재사용 방지 — 회전 등 재생성 시 같은 요청이 중복 소비되지 않도록 `intent.removeExtra`로 소비 표시). 콜드 우회 구간(B)에서는 `MainActivity`가 읽지 않고 그대로 `SplashActivity`에 실어 보내고, `SplashActivity`도 읽지 않고 그대로 다시 `MainActivity`에 싣는다 — 값을 해석하는 곳은 (C) 하나다.

---

## 2. Intent 팩토리 둘 (`:core:navigation` — `deeplink/`)

```kotlin
// core:navigation — deeplink/MainDeepLinkIntentFactory.kt
interface MainDeepLinkIntentFactory {
    /** [MainActivity]를 대상으로 하는 Intent를 만든다. Activity 없이 Context만으로 호출 가능해야 한다. */
    fun create(context: Context): Intent
}

// core:navigation — deeplink/SplashDeepLinkIntentFactory.kt
interface SplashDeepLinkIntentFactory {
    /** [SplashActivity]를 대상으로 하는 Intent를 만든다. Activity 없이 Context만으로 호출 가능해야 한다. */
    fun create(context: Context): Intent
}
```

`ActivityLauncher`(`fun launch(activity: Activity, ...)`)를 재사용하지 않는 이유: 호출부 중 하나(`:core:notification`의 `FirebaseMessagingService`)는 `Activity`가 아니라 `Service` Context만 가진다. 기존 `XLauncher` 계약은 살아 있는 Activity에서 즉시 `startActivity`하는 형태라 이 상황에 맞지 않는다.

| 팩토리 | 구현·바인딩 | 소비자 | 플래그 |
|---|---|---|---|
| `MainDeepLinkIntentFactory` | `:feature:main/di/MainDeepLinkIntentFactoryImpl.kt` + `MainDeepLinkModule.kt`, `SingletonComponent` | `:core:notification` (A) | `FLAG_ACTIVITY_NEW_TASK` (R-014 — `CLEAR_TOP` 없음) |
| `SplashDeepLinkIntentFactory` | `:feature:splash/di/SplashDeepLinkIntentFactoryImpl.kt` + `SplashDeepLinkModule.kt`, `SingletonComponent` | `:feature:main` (B, 콜드 우회) | `FLAG_ACTIVITY_CLEAR_TOP` ([R-016](../research.md#r-016-스플래시가-진행-중일-때의-알림-탭은-그-스플래시가-이어받는다) — 진행 중인 Splash가 있으면 위의 우회용 Main을 정리하고 그 Splash가 `onNewIntent`로 받는다. `NEW_TASK`는 불필요, Activity 안에서 부른다) |

두 모듈이 `SingletonComponent`인 이유는 Service에서 쓰이거나 Activity 생애주기 밖에서 만들어지기 때문이다(`ActivityRetainedComponent`가 아니다). feature 간 직접 의존은 생기지 않는다 — 인터페이스는 `:core:navigation`, 구현은 각 대상 feature가 갖는다([DI 규칙](../../../conventions/dependency-injection.md), 기존 `XLauncherImpl` 패턴과 같은 자리).

**호출** (`:core:notification`, (A) 구간):

```kotlin
val intent = mainDeepLinkIntentFactory.create(context).apply {
    putExtra(EXTRA_PUSH_DESTINATION_TYPE, type)
    putExtra(EXTRA_PUSH_DESTINATION_ID, id)  // SaveErrorGuide·NotificationTab이면 생략
}
val pendingIntent = PendingIntent.getActivity(
    context, requestCode, intent,
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)
```

`requestCode`는 알림마다 달라야 서로 다른 도착지의 `PendingIntent`가 캐시로 뭉개지지 않는다 — `targetId`(없으면 `type`)의 해시를 쓴다(EC-011: 여러 알림이 각각 별개로 쌓여야 한다).

---

## 3. `MainEntryGate` (`:core:navigation` — `entry/`)

```kotlin
// core:navigation — entry/MainEntryGate.kt
@Singleton
class MainEntryGate @Inject constructor() {
    /** 스플래시가 지금 세션의 Main 진입을 확정했는가. 프로세스가 죽으면 함께 사라진다. */
    val isPassed: Boolean
    fun markPassed()
    /** 로그인이나 온보딩으로 보낸다. 다시 확정될 때까지 알림 탭은 스플래시를 지난다. */
    fun reset()
}
```

- **켜는 쪽**: `SplashActivity`가 `onNavigateToMain`에서 `mainLauncher.launch(...)` 직전에 `markPassed()`한다. 온보딩을 마친 `OnboardingActivity`는 스플래시를 지나지 않고 Main을 열므로 켜지 않는다. 그 뒤 Main이 살아 있는 동안은 게이트를 보지 않는 `onNewIntent`로 받고, Main이 없으면 스플래시를 한 번 더 지난다.
- **끄는 쪽**: `SplashActivity`가 로그인 화면이나 온보딩을 열기 직전에 `reset()`한다. 세션이 끝난 앱은 `SessionGuard`가 반드시 스플래시로 보내므로 다른 곳에서 끄지 않는다([R-021](../research.md)).
- **읽는 쪽**: `MainActivity.onCreate`만 읽는다(§4). 온보딩·프로필 판정을 담지 않는다 — 스플래시가 이미 내린 결론을 기억할 뿐이다([R-013](../research.md#r-013-알림-탭은-mainactivity를-겨냥하고-게이트-통과-여부는-탭-시점에-수신자가-판정한다), [ADR 2026-08-29](../../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)).
- 배치 기준은 [core/navigation README §2.3](../../../../core/navigation/README.md) — 홀더들과 같은 "두 축 밖 공유 상태"다. 스코프만 `ActivityRetained`가 아니라 `Singleton`이다(Activity 하나가 아니라 프로세스의 사실).

`SplashActivity`는 `feature/splash/src/main/AndroidManifest.xml`에서 `android:launchMode="singleTop"`이다(R-016). 푸시 extra를 받아 `MainLauncher`로 그대로 실어 넘기는 역할(1.0.x 계약 §3)은 유지하고, 진행 중에 우회 Intent가 오면 `onNewIntent`로 extra를 갱신한다:

```kotlin
// 필드로 보관한다 — onNewIntent가 갱신할 수 있어야 한다(R-016)
private var pushDestinationType: String? = null
private var pushDestinationId: String? = null

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // 로그인 화면을 연 뒤 프로세스가 죽었다 살아나면 시스템이 처음의 Intent를 다시 준다(R-021)
    if (!clearTaskOnExit) readPushDestination(intent)
    ...
    onNavigateToLogin = { dropPushDestination(); mainEntryGate.reset(); clearTaskOnExit = true; ... }
    onNavigateToOnboarding = {
        // 푸시로 열렸으면 멈춘 온보딩 위에 하나 더 쌓이지 않도록 태스크를 비운다
        val clearsTask = clearTaskOnExit || pushDestinationType != null
        dropPushDestination(); mainEntryGate.reset(); ...
    }
    onNavigateToMain = {
        mainEntryGate.markPassed()
        mainLauncher.launch(this, withFinish = true) {
            pushDestinationType?.let { putExtra(EXTRA_PUSH_DESTINATION_TYPE, it) }
            pushDestinationId?.let { putExtra(EXTRA_PUSH_DESTINATION_ID, it) }
        }
    }
}

/** 스플래시가 진행 중에 콜드 우회(§4)가 도착한 경우. 진행 중인 진입 판정은 그대로 두고 도착지만 바꾼다. */
override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    readPushDestination(intent)
}

private fun readPushDestination(intent: Intent) {
    intent.getStringExtra(EXTRA_PUSH_DESTINATION_TYPE)?.let {
        pushDestinationType = it
        pushDestinationId = intent.getStringExtra(EXTRA_PUSH_DESTINATION_ID)
    }
}
```

`onNewIntent`는 `SplashViewModel`을 건드리지 않는다 — 세션 확보·최소 노출·재시도는 이미 돌고 있고, 바뀌는 것은 전환 시점에 실을 extra뿐이다(R-016). 알림 없이 켜진 스플래시에 우회가 도착하면 extra가 새로 생기고, 알림으로 켜진 스플래시에 다른 알림의 우회가 도착하면 나중 것이 이긴다.

로그인 화면이나 온보딩으로 갈라지면 extra를 버린다. 로그인하거나 온보딩을 마친 뒤에도 그 도착지를 다시 열지 않는다(FR-010·EC-018, spec 4장 가정).

---

## 4. `MainActivity` — extra를 소비해 요청 홀더·도착지 탭을 정한다

```kotlin
@Inject lateinit var placeDetailRequestHolder: PlaceDetailRequestHolder
@Inject lateinit var roomDetailRequestHolder: RoomDetailRequestHolder   // R-008
@Inject lateinit var mainEntryGate: MainEntryGate                        // §3
@Inject lateinit var splashDeepLinkIntentFactory: SplashDeepLinkIntentFactory  // §2, 콜드 우회

/** 웜 경로(onNewIntent)가 남기는 대기 중인 탭. MainShell이 소비한다(§5). */
private var pendingTab by mutableStateOf<MainTab?>(null)

/** 저장 오류 안내 화면을 열 차례다. 콜드와 웜이 함께 쓰고 MainShell이 소비한다(§5, R-022). */
private var pendingSaveErrorGuide by mutableStateOf(false)

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // (B) 콜드 우회 — 반드시 setContent 전에. 푸시 extra가 있을 때만 판정한다(R-013 범위).
    val pushType = intent.getStringExtra(EXTRA_PUSH_DESTINATION_TYPE)
    if (pushType != null && !mainEntryGate.isPassed) {
        // 팩토리가 CLEAR_TOP을 걸어 두었다(§2 표, R-016) — 진행 중인 스플래시가 있으면 그쪽이 onNewIntent로 받는다
        startActivity(splashDeepLinkIntentFactory.create(this).apply {
            putExtra(EXTRA_PUSH_DESTINATION_TYPE, pushType)
            intent.getStringExtra(EXTRA_PUSH_DESTINATION_ID)?.let { putExtra(EXTRA_PUSH_DESTINATION_ID, it) }
        })
        finish()
        return
    }
    enableEdgeToEdge()
    val startTab = resolvePendingPushDestination() ?: MainTab.HOME   // 콜드 (C), R-009
    setContent {
        MinoAndroidAppTheme {
            MainShell(
                startTab = startTab,
                pendingTab = pendingTab,
                onPendingTabConsumed = { pendingTab = null },
                pendingSaveErrorGuide = pendingSaveErrorGuide,
                onPendingSaveErrorGuideConsumed = { pendingSaveErrorGuide = false },
                ...,
            )
        }
    }
}

override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    resolvePendingPushDestination()?.let { pendingTab = it }        // 웜 (C), R-015
}

/** extra를 읽고 지운 뒤, 홀더에 요청을 남기고 갈 탭을 돌려준다. extra가 없으면 null. */
private fun resolvePendingPushDestination(): MainTab? {
    val type = intent.getStringExtra(EXTRA_PUSH_DESTINATION_TYPE) ?: return null
    val id = intent.getStringExtra(EXTRA_PUSH_DESTINATION_ID)
    intent.removeExtra(EXTRA_PUSH_DESTINATION_TYPE)
    intent.removeExtra(EXTRA_PUSH_DESTINATION_ID)
    return when (type) {
        PUSH_DESTINATION_TYPE_PLACE -> id?.let {
            placeDetailRequestHolder.request(it, PlaceDetailEntryOrigin.NOTIFICATION)
            MainTab.SAVED
        } ?: MainTab.NOTIFICATION
        PUSH_DESTINATION_TYPE_ROOM -> id?.let {
            roomDetailRequestHolder.request(it)
            MainTab.SAVED
        } ?: MainTab.NOTIFICATION
        PUSH_DESTINATION_TYPE_SAVE_ERROR_GUIDE -> {
            pendingSaveErrorGuide = true
            MainTab.NOTIFICATION
        }
        else -> MainTab.NOTIFICATION  // PUSH_DESTINATION_TYPE_NOTIFICATION_TAB·모르는 값 공통 낙하
    }
}
```

- 콜드 우회 분기는 **`setContent` 전**에 있어야 한다. 그 뒤로 미루면 ViewModel이 만들어지고 시작 경로를 지나기 전에 서버 요청이 나간다(R-013의 안전 조건).
- 분기 조건에 `pushType != null`(TYPE extra 존재)이 들어가는 이유는 범위를 푸시 탭으로 한정하기 위해서다. 넘기는 extra도 TYPE·ID 둘뿐이다. 프로세스 종료 후 최근 앱에서 복원되는 `MainActivity`는 extra가 없어 이 분기를 지나지 않는다. 세션이 없으면 `SessionGuard`가 스플래시로 보낸다.
- `PlaceDetailEntryOrigin.NOTIFICATION`은 이미 `core/navigation/entry/PlaceDetailRequestHolder.kt`에 예약돼 있던 값이다 — 이번 구현이 그 값을 처음 실사용한다.
- `id == null`인데 `type`은 `PLACE`/`ROOM`인 경우(EC-009)도 `NotificationTab` 낙하로 흡수한다. `MinoFirebaseMessagingService`가 [`PushDestination`](../data-model.md#3-pushdestination) 해석 시점에 이미 걸러내므로 방어적 이중 처리다.
- `onNewIntent`는 `singleTask`(R-014)여야 온다. `standard`면 새 인스턴스가 `onCreate`로 뜬다.

---

## 5. `MainShell`/`MainNavHost` — 시작 탭 파라미터와 대기 탭 소비

```kotlin
// feature:main — MainShell.kt
internal fun MainShell(
    startTab: MainTab = MainTab.HOME,          // 콜드 (R-009)
    pendingTab: MainTab? = null,               // 웜 (R-015)
    onPendingTabConsumed: () -> Unit = {},
    pendingSaveErrorGuide: Boolean = false,    // 콜드·웜 공통 (R-022)
    onPendingSaveErrorGuideConsumed: () -> Unit = {},
    onRequestPlaceDetail: (pinId: String, origin: PlaceDetailEntryOrigin) -> Unit,
    ...
) {
    val navController = rememberNavController()
    LaunchedEffect(pendingTab, pendingSaveErrorGuide) {
        if (pendingTab == null && !pendingSaveErrorGuide) return@LaunchedEffect
        navController.currentBackStackEntryFlow.first()   // 콜드에서는 그래프가 아직 없을 수 있다
        pendingTab?.let { navController.navigateToTab(it) }
        if (pendingSaveErrorGuide) navController.navigateToSaveErrorGuide()
        // 소비 표시는 이동을 모두 마친 뒤에 한다. 키가 바뀌면 이 효과가 취소된다
        onPendingTabConsumed(); onPendingSaveErrorGuideConsumed()
    }
    ... MainNavHost(navController, startTab = startTab, ...) ...
}

// feature:main — MainNavHost.kt
internal fun MainNavHost(navController: NavHostController, startTab: MainTab = MainTab.HOME, ...) {
    MinoNavHost(navController = navController, startDestination = startTab.route, ...) { ... }
}
```

```kotlin
// feature:notifications — NotificationNavigation.kt. 알림 행을 눌렀을 때와 같은 함수다
fun NavHostController.navigateToSaveErrorGuide()   // 이미 안내 화면이면 아무것도 하지 않는다
```

콜드에서 `startDestination`을 쓰는 이유는 [R-009](../research.md#r-009-알림-탭-목록-도착지는-maintabnotification을-그대로-쓴다-부분-재검토됨2026-09-04), 웜에서 명령형을 쓰는 이유는 [R-015](../research.md#r-015-웜-경로의-탭-전환은-명령형이고-대기-중인-도착지-탭을-mainactivity가-상태로-든다)가 소유한다. 홀더 `request()`는 두 경로 모두 탭 전환 **전에** 끝나 있어야 저장 탭이 들어오면서 요청을 본다 — §4의 소비 함수가 그 순서를 보장한다.

---

## 6. 저장 탭의 소비 (`:feature:room` — `RoomListViewModel`)

| 홀더 | 소비 | 도착 |
|---|---|---|
| `RoomDetailRequestHolder` | `observeRoomDetailRequests()`가 `consume()` 뒤 `openRoom(roomId)` | 방 상세 |
| `PlaceDetailRequestHolder` | `observePlaceDetailRequests()`가 `consume()` 뒤 `getPlaceDetail(pinId)` → `openRoom(detail.roomId)` | 장소 상세 |

알림 탭의 행도 같은 홀더를 지난다. 그래서 아래 규칙은 앱 안과 밖에 똑같이 적용된다(SC-005).

**비회원과 예전 공동방(FR-022, [R-023](../research.md))**

| 요청 | 로그인이 필요하다고 보는 조건 | 로그인한 뒤 | 닫은 뒤 |
|---|---|---|---|
| 방 | 비회원이고 개인방으로 확인되지 않은 방(기존 `requiresLogin`) | 방 목록을 다시 받아 그 방을 연다(기존) | 알림 탭 |
| 장소, `NOTIFICATION` | 비회원이고 `getPlaceDetail`이 `Http(403)` | 같은 `pinId`를 다시 연다 | 알림 탭 |

- 로그인 화면은 `LOGIN_ENTRY_LEGACY_ROOM`으로 연다. 화면의 모양과 결과는 [`login`의 계약](../../login/contracts/login-launcher.md)이 정한다.
- 알림 탭으로 보내는 신호는 `RoomListSideEffect.NavigateToNotifications`이고, `roomGraph(onNavigateToNotifications)`를 지나 셸이 `navigateToTab(MainTab.NOTIFICATION)`을 부른다.
- 방 카드를 눌러 연 로그인은 지금처럼 저장 탭에 남는다. 홀더를 지나지 않은 요청이기 때문이다.
- 기다리는 대상과 알림에서 왔는지는 `SavedStateHandle`에 남겨 로그인하는 사이 프로세스가 죽어도 잇는다.

**대상이 없어졌거나 접근할 수 없을 때(EC-010)**: 확인창과 그 뒤의 화면은 `notifications` spec FR-023이 정한다. 그 확인은 홀더를 소비하는 이 자리에 있어야 푸시에도 적용된다. 이 계약은 화면을 정하지 않는다.
