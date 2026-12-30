# 리서치 기록: 푸시 알림 (Push Notification)

이 feature의 설계에서 내린 결정과 기각한 대안을 쌓는다. 기존 항목을 덮어쓰거나 지우지 않는다. 뒤집힌 결정은 제목에 취소선을 긋고 `재검토됨(날짜)`를 붙인 뒤, 새 결정을 새 항목으로 더한다.

각 결정은 이 feature 안에서만 유효한 선택이다. 다른 feature에도 구속력을 갖는 결정은 완료 보고에서 ADR 승격을 제안한다.

## R-001 FCM 메시지는 data-only 페이로드를 전제한다

- **결정**: 서버가 보내는 FCM 메시지는 `notification` 필드 없이 `data`만 싣는 data 메시지다. 앱은 `RemoteMessage.notification`을 읽지 않고 `RemoteMessage.data`만 파싱한다.
- **근거**: 사용자가 첨부한 실제 payload 예시(Raw FCM Payload · SDK 추출본)가 `"notification": null`이고 `data` 객체에 `type`·`title`·`body`가 실려 있다. FCM은 `notification` 페이로드가 있으면 앱이 background일 때 시스템이 알림을 자동으로 그려 `onMessageReceived`를 우회한다 — 그러면 FR-011(foreground·background 동일 처리)과 FR-007(유형별 문구를 앱이 직접 구성)이 성립하지 않는다. data-only 메시지여야 `onMessageReceived`가 상태와 무관하게 항상 불려, 앱이 직접 시스템 알림을 그릴 수 있다.
- **검토한 대안**: notification+data 혼합 페이로드 — background 자동 표시에 기댈 수 있지만 FR-011 위반이라 기각.
- **결정한 날**: 2026-09-04

## R-002 장소 대상 알림의 도착지 방은 payload의 `pinId`로 정한다

- **결정**: `PIN_DUPLICATED`·`TOP_COMMENTED_PLACE`·`NEARBY_PLACE` 세 유형은 payload의 `pinId`를 그대로 장소 상세 진입 키로 쓴다. `placeId`는 저장하되 도착지 판정에 쓰지 않는다.
- **근거**: (사용자 결정, 2026-09-03) 실제 payload는 `placeId`와 `pinId`를 함께 싣는데, 코드베이스에는 이미 탭 간 장소 상세 진입 인프라(`PlaceDetailRequestHolder` + `PlaceRepository.getPlaceDetail(pinId)`, `docs/specs/place-detail/contracts/place-detail-entry.md`)가 있고 `PlaceDetailEntryOrigin.NOTIFICATION`이 이 용도로 이미 예약돼 있다(`core/navigation/entry/PlaceDetailRequestHolder.kt`). `pinId`를 그대로 쓰면 이 인프라를 온전히 재사용해 별도 방 조회를 만들 필요가 없다.
- **spec.md와의 괴리 (해소됨)**: 이 결정을 내릴 때 FR-013은 "장소 식별자 하나만 싣고, 방은 앱이 [SYS-004] 표시 기준 방을 읽어 정한다"였고 `pinId`는 TBD 답변에서 명시적으로 기각된 후보였다(spec §5 Q4). 그러나 [SYS-004] 표시 기준 방을 `placeId`만으로 조회하는 API·UseCase가 코드베이스에도 서버에도 없었다. **spec 1.0.2가 FR-013을 이 결정에 맞춰 재확정해 괴리가 닫혔고**, 2026-09-04에는 [SCR-007] 알림함마저 5.0.0에서 같은 규칙으로 옮겨 왔다 — REST 알림 응답에도 `pinId`가 실리는 것이 확인됐기 때문이다. 이 결정이 감수했던 "앱 안·밖 도착지가 갈린다"는 대가는 남지 않는다(spec §5 Q4의 1.0.4 기록).
- **검토한 대안**: `placeId` + 신규 "표시 기준 방 조회" API를 서버에 요청 — 서버 개발 범위가 늘고, 이미 동작하는 `pinId` 경로를 두고 별도 경로를 유지해야 해 기각.
- **결정한 날**: 2026-09-04

## R-003 알림 채널은 지연 생성한다

- **결정**: 단일 채널(FR-008)을 앱 시작 시점이 아니라 `MinoFirebaseMessagingService.onMessageReceived`에서 알림을 만들기 직전 `NotificationManagerCompat.createNotificationChannel`로 멱등 생성한다.
- **근거**: `createNotificationChannel`은 이미 존재하는 채널에 다시 호출해도 안전하다(Android 표준 계약). 별도의 Application 초기화 훅을 추가하지 않아도 되고, 알림을 한 번도 받지 않은 설치는 채널도 만들지 않는다.
- **검토한 대안**: `MinoApplication.onCreate`에서 미리 생성 — 동작은 같지만 앱 전역 초기화 목록에 푸시 전용 항목이 하나 늘어 근거 없이 결합도만 높인다.
- **결정한 날**: 2026-09-04

## R-004 FCM SDK 통합은 새 모듈 `:core:notification`에 둔다

- **결정**: `FirebaseMessagingService` 구현체, 알림 채널·빌더, payload → `PushMessage` 파싱 호출, 딥링크 `PendingIntent` 조립을 새 Android 모듈 `:core:notification`(Hilt, non-Compose)에 둔다.
- **근거**: `docs/architecture/modularization.md`의 기존 `core:*` 모듈 중 이 책임에 맞는 곳이 없다 — `core:data`는 "Repository 구현·DataSource·DTO 매핑"으로 범위가 명시돼 있어 `NotificationManager`·`PendingIntent` 조립 같은 시스템 UI 통합은 그 경계 밖이고, `core:common:android`는 "공용 유틸리티"로 범위가 넓어 FCM 전용 서비스를 얹으면 범용 모듈이 특정 기능에 종속된다. `core:map`·`core:analytics`가 이미 "SDK 하나를 감싸는 전용 core 모듈"의 선례다 — 같은 형태를 따른다.
- **주의**: `docs/architecture/modularization.md`는 원칙 I(SSOT)에 따라 모듈 목록의 단일 출처이지만 `/mino-plan`의 범위 가드가 규약 문서 편집을 금지한다. **완료 보고에서 `:core:notification` 항목을 그 문서에 추가하는 후속 작업을 제안한다.**
- **검토한 대안**: `core:data`에 얹기 — Firebase Auth SDK를 감싼 선례(`AnonymousAuthProviderImpl`)와 겹쳐 보이지만, 그쪽은 순수 데이터 조회·인증이고 이쪽은 `Service` 컴포넌트·알림 UI 조립이라 책임이 다르다. 토큰 등록(R-005)만 `core:data`로 가고 알림 표시·딥링크는 분리한 이유다.
- **결정한 날**: 2026-09-04

## R-005 토큰 조회·등록은 `core:data`에 기존 인증 제공자 패턴을 그대로 재사용한다

> 호출 지점은 [R-017](#r-017-세션과-프로필의-변화는-프로세스에-하나인-감시자가-푸시에-옮긴다)이 늘리고, 등록 조건은 [R-018](#r-018-등록-조건은-repository-한-곳이-확인한다)이 더한다. 앱 시작의 호출은 이제 `EnsureAnonymousSessionUseCase`가 아니라 스플래시의 세션 확인 뒤다. 구조와 태그 소유자는 그대로다.

- **결정**: `FirebaseMessaging.getInstance().token` 조회와 `PUT /api/v1/users/me/push-token` 호출을 묶는 `PushRegistrationRepositoryImpl`을 `core:data`에 둔다. `AnonymousAuthProviderImpl`·`IdTokenProviderImpl`(`core/data/auth/`)이 `Task<T>` → suspend 변환과 SDK 예외 매핑을 한 지점에 모은 것과 같은 구조를, `core/data/push/`에 새로 만든다(`PushTokenProvider`/`Impl`, 전용 `Task.awaitDomain()` 매핑).
- **서버 등록의 소유자 (1.0.1 보정)**: `PUT /api/v1/users/me/push-token`은 OpenAPI `user` 태그(`uH_updatePushToken`)다. [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)은 `ApiService`·`DataSource`의 단위를 태그로 두고 "그 태그의 소유자가 이미 있으면 그것을 넓힌다"고 정하므로, 새 `PushApiService`·`PushRemoteDataSource`를 만들지 않고 **`UserApiService.updatePushToken(PushTokenRequest)`·`UserRemoteDataSource.registerPushToken(token)`을 더한다.** 1.0.0이 이를 신설로 적은 것은 ADR 대조 누락이었다. 도메인 `PushRegistrationRepository`는 ADR이 명시한 대로 관심사 단위라 그대로 둔다 — 같은 `UserRemoteDataSource`를 `ProfileRepository`·`ProfileRegistrationRepository`·`PushRegistrationRepository` 셋이 쓰는 것이 정상 상태다. 대가는 ADR §결과가 적은 회귀 범위다: `UserApiService`를 쓰는 splash·profile의 테스트가 회귀 대상이 된다.
- **등록은 앱 시작마다 한 번, 값과 무관하게 시도한다** — spec §4 가정("값이 이전과 같으면 서버가 같은 값을 다시 받아도 무해하다")과 FR-004(실패를 노출하지 않는다)를 그대로 따라, `registerCurrentToken()`은 실패를 삼키고 `Unit`을 반환한다(`PlaceRepository.recordAccess`와 같은 형태). 별도 재시도 큐·로컬 저장을 두지 않는다.
- **호출 지점은 둘, UseCase는 하나**: 앱 시작(`EnsureAnonymousSessionUseCase` 성공 직후, Splash)과 `onNewToken` 콜백(`:core:notification`) 모두 같은 `RegisterPushTokenUseCase`(무인자)를 호출한다. `onNewToken`이 새 토큰 값을 인자로 주더라도 그 값을 쓰지 않고 다시 조회한다 — 호출 지점을 하나로 유지해 "토큰을 어디서 얻어 어디로 보내는지"의 매핑 지점이 갈라지지 않게 한다.
- **근거**: 기존 코드베이스가 이미 이 패턴(Firebase SDK를 감싼 Provider + Repository, `core:data`가 소유)을 두 번 반복했다(인증 제공자용) — 세 번째 반복은 새 관례를 만드는 대신 그대로 잇는다.
- **검토한 대안**: `onNewToken`이 받은 토큰 값을 바로 등록(재조회 생략) — 네트워크 왕복 하나를 아끼지만 호출 지점이 둘로 갈라지고, 두 경로가 다른 값을 등록할 여지(레이스)가 생겨 기각.
- **결정한 날**: 2026-09-04

## ~~R-006 알림 탭은 항상 `SplashActivity`를 거쳐 진입한다~~ 재검토됨(2026-09-04)

> [R-013](#r-013-알림-탭은-mainactivity를-겨냥하고-게이트-통과-여부는-탭-시점에-수신자가-판정한다)이 대체한다. 아래 본문은 처음의 결정과 기각 이력으로 남긴다.

- **결정**: ~~알림의 `PendingIntent`는 앱 실행 상태와 무관하게 항상 `SplashActivity`를 대상으로 한다. `MainActivity`를 직접 열지 않는다.~~
- **근거**: FR-010이 "앱이 종료된 상태에서 알림을 눌렀을 때, 앱의 기존 시작 경로(세션 확보 포함)를 거친 뒤 도착지로 이동한다"를 요구한다. `EnsureAnonymousSessionUseCase.ensureSession()`은 이미 확보된 세션이 있으면 왕복 없이 즉시 반환하는 멱등 함수라, 앱이 이미 실행 중이어도 Splash를 다시 거치는 비용은 캐시 히트 수준으로 작다. 두 경로(콜드/웜)를 가르면 "종료 상태 판정"을 앱이 직접 해야 하는데, `FirebaseMessagingService`(빌드 시점)는 알림을 누를 때의 앱 상태를 알 수 없다 — `PendingIntent`는 미래 시점에 실행되기 때문이다. 하나의 경로로 통일하면 이 판정 자체가 필요 없어진다.
- **대가**: 앱이 이미 켜져 있는 상태에서 알림을 눌러도 `MINIMUM_EXPOSURE`(3초) 스플래시 노출을 다시 거친다. spec SC-004는 "추가 조작 없이 도착한다"만 요구하고 지연 시간을 규정하지 않으므로 요구사항 위반은 아니다.
- **검토한 대안**: `MainActivity`를 직접 열고 필요할 때만(프로세스가 죽어 있을 때만) Splash로 우회 — 판정 근거(프로세스 생존 여부)를 `PendingIntent` 빌드 시점에 결정할 수 없어 기각.
- **결정한 날**: 2026-09-04

## ~~R-007 딥링크 Intent는 `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP`을 쓴다~~ 재검토됨(2026-09-04)

> [R-014](#r-014-mainactivity는-singletask이고-딥링크-intent는-new_task만-건다)가 대체한다. 여기서 "별도 과제"로 미뤘던 `launchMode` 조정을 그 항목이 채택했다.

- **결정**: ~~`SplashDeepLinkIntentFactory`가 만드는 Intent는 두 플래그를 함께 건다.~~
- **근거**: `Service` Context에서 `startActivity`/`PendingIntent.getActivity`를 쓰려면 `FLAG_ACTIVITY_NEW_TASK`가 필수다. 두 Activity 모두 `launchMode`가 기본값(`standard`)이라(`feature/main`·`feature/splash`의 `AndroidManifest.xml`), 이 플래그만 걸면 앱이 이미 실행 중일 때 기존 태스크 위에 `SplashActivity`·`MainActivity` 인스턴스가 새로 쌓인다. `CLEAR_TOP`을 더하면 기존 태스크의 루트 위에 쌓인 Activity들을 정리하고 그 자리를 재사용해 백스택이 알림을 누를 때마다 불어나지 않는다.
- **검토한 대안**: 두 Activity에 `singleTask`를 선언 — 더 근본적인 해법이지만 이 feature의 범위를 넘는 전역 launchMode 변경이라, 이번 변경은 Intent 플래그로 국한하고 launchMode 조정은 별도 과제로 남긴다.
- **결정한 날**: 2026-09-04

## R-008 방 상세의 탭 간 진입은 `PlaceDetailRequestHolder`를 그대로 본떠 새로 만든다

- **결정**: `core/navigation/entry/RoomDetailRequestHolder.kt`를 신설한다. `ActivityRetainedScoped`, `pending: StateFlow<String?>`(roomId), `request(roomId)`/`consume()`만 갖는다 — `PlaceDetailRequestHolder`와 달리 진입 출처(`origin`)를 싣지 않는다.
- **근거**: `ROOM_MEMBER_JOINED`·`ROOM_JOINED_SELF` 알림은 `roomId`를 직접 싣고(공동방 대상, FR-013), 방 상세는 저장 탭 안의 로컬 상태(`RoomListUiState.selectedRoomId`)로 열린다는 점이 장소 상세와 완전히 같다. `origin`을 두지 않는 이유는 방 상세의 [나가기] 규칙이 진입 경로에 따라 갈리지 않기 때문이다(장소 상세만 PRD 13.0.0에서 홈 진입 예외가 생겼다 — spec §3.2 "도착지 화면의 내용과 동작은 각자의 스펙이 정의한다"로 이미 이 문서 범위 밖).
- **검토한 대안**: `PlaceDetailRequestHolder`를 제네릭하게 확장해 장소·방을 함께 다루기 — 두 도메인의 진입 규칙(특히 origin 유무)이 달라 제네릭화가 오히려 각 소비자에서 쓰지 않는 필드를 갖게 해 기각.
- **결정한 날**: 2026-09-04

## ~~R-009 "알림 탭 목록" 도착지는 `MainTab.NOTIFICATION`을 그대로 쓴다~~ 부분 재검토됨(2026-09-04)

> `startTab`으로 시작 목적지를 정하는 콜드 경로는 유지한다. 여기서 기각한 명령형 `navigateToTab`은 NavHost가 이미 떠 있는 웜 경로에서는 유일한 방법이라 [R-015](#r-015-웜-경로의-탭-전환은-명령형이고-대기-중인-도착지-탭을-mainactivity가-상태로-든다)가 그 경로에 한해 채택한다.

- **결정**: 저장 오류·위치 기반 대표 알림·해석 불가 알림(FR-009 낙하 지점)은 `MainNavHost`의 시작 탭을 `MainTab.NOTIFICATION`으로 설정해 진입한다. `MainShell`·`MainNavHost`가 지금 하드코딩한 `startDestination = MainTab.HOME.route`를 `startTab: MainTab = MainTab.HOME` 매개변수로 바꾸고, `MainActivity`가 자신의 Intent extra로 값을 계산해 넘긴다.
- **근거**: `feature/main/MainDestinations.kt`에 이미 `Notification` Route가 탭 목록에 등록돼 있고(`MainTabPlaceholderScreen`으로 렌더링), [SCR-007] 알림 탭 화면(이슈 #160)이 아직 없어도 탭 자체는 존재한다. 화면이 나중에 채워져도 이 계약(시작 탭 지정)은 그대로 유효하다.
- **검토한 대안**: `MainShell` 컴포지션 이후 `navController.navigateToTab(NOTIFICATION)`을 명령형으로 호출 — 콜드 스타트에서는 `NavHost`가 아직 만들어지지 않아 이 시점에 `navController`가 없다. `startDestination`으로 구조적으로 지정하는 편이 유일하게 콜드·웜 두 경로에서 같은 코드로 동작한다.
- **결정한 날**: 2026-09-04

## R-010 Firebase Messaging SDK 예외의 도메인 매핑 지점을 새로 연다

- **결정**: `core/data/push/extension/Task.kt`에 `Task<String>.awaitDomain()`을 새로 만든다. 인증 제공자용(`core/data/auth/extension/Task.kt`)과 파일은 다르지만 형태는 같다 — `FirebaseNetworkException` → `MinoDomainException.Network`, 그 외 매핑 안 된 예외는 원본 그대로.
- **근거**: `docs/conventions/error_handling.md` §3이 "HttpClient를 거치지 않는 원천이 추가되면 그 원천의 모든 호출이 통과하는 지점을 하나 만들고 매핑을 거기에만 둔다"고 이미 규정한다. 인증 제공자용 매핑(`toDomainExceptionOrSelf`)은 `FirebaseAuthException` 전용이라 재사용하면 Messaging SDK 예외가 그 화이트리스트를 벗어나 전부 버그(CEH)로 샌다.
- **후속 문서화**: `docs/conventions/error_handling.md` §3 표에 "FCM Messaging SDK" 행 추가가 필요하다 — `/mino-plan`의 범위 가드가 규약 문서 편집을 금지하므로 완료 보고에서 후속 작업으로 제안한다.
- **결정한 날**: 2026-09-04

## R-011 알림 아이콘은 기존 런처 아이콘을 임시로 재사용한다

- **결정**: `NotificationCompat.Builder.setSmallIcon`에 앱의 기존 런처 아이콘을 우선 쓴다. 상태 표시줄 전용 모노크롬 아이콘(Android 요구사항 — 단색·투명 배경)이 디자인 자산으로 아직 없다.
- **참조 방법 (1.0.1 보강)**: 런처 아이콘(`@mipmap/ic_launcher`)은 `:app`의 리소스라 `:core:notification`이 컴파일 시점에 그 `R`을 볼 수 없다(헌법 원칙 II — core는 app을 의존하지 않고, `:app`은 바인딩을 두지 않으므로 Hilt로 리소스 ID를 내려보내는 길도 없다). 그래서 `context.applicationInfo.icon`으로 **런타임에** 리소스 ID를 얻는다 — `PackageManager`가 앱 아이콘을 알고 있으므로 모듈 의존 없이 같은 그림을 쓴다. 코드 한 줄이고 새 에셋이 없다. 전용 아이콘이 생기면 `PushNotificationBuilder`의 이 한 곳만 바꾼다.
- **근거**: Android는 상태 표시줄 아이콘에 알파 채널만 있는 실루엣을 요구하고, 컬러 런처 아이콘을 그대로 쓰면 OS가 흰 사각형으로 뭉갠다. 이 feature의 spec은 알림에 실을 이미지를 "전제하지 않는다"(§4 가정)고만 적어 전용 아이콘 자산 여부를 정하지 않았다. 기능 검증(토큰 등록·탭 진입)에는 영향이 없어 자산 없이도 구현·검증이 가능하다.
- **후속**: 전용 모노크롬 아이콘은 디자인 자산 제작이 필요한 별도 작업이다. `docs/conventions/component-asset-placement.md` 판정에 따라 배치할 모듈을 정한다.
- **결정한 날**: 2026-09-04

## R-012 `POST_NOTIFICATIONS` 선언은 FCM SDK의 매니페스트 병합에 맡긴다

- **결정**: 이 feature는 `POST_NOTIFICATIONS`를 어느 매니페스트에도 선언하지 않고, 런타임 요청도 하지 않는다. 선언은 `firebase-messaging` AAR이 자기 매니페스트에 이미 갖고 있어 병합으로 앱에 들어오고, 런타임 허용은 spec §3.2대로 [SCR-008] 마이페이지(#152)가 소유한다.
- **근거**: `firebase-messaging` AAR의 `AndroidManifest.xml`이 `<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>`를 선언한다(2026-09-03, Gradle 캐시의 23.4.0으로 확인 — `unzip -p firebase-messaging-*.aar AndroidManifest.xml | grep uses-permission`. 이 프로젝트의 BOM 34.14.0이 끌어오는 버전은 더 새롭고 같은 선언을 유지한다). 앱이 다시 선언해도 병합 결과는 같으므로 선언 한 줄을 이 feature가 갖는 것은 근거 없는 중복이다. `targetSdk = 36`이라 Android 13+ 기기에서는 런타임 허용이 없으면 알림이 표시되지 않지만, 그것은 FR-014·EC-006이 이미 "권한 없는 설치에는 알림이 뜨지 않는다"로 규정한 정상 동작이다.
- **검증 전제**: #152가 없는 동안 실기기 검증은 이슈 #275 본문대로 권한을 수동으로 켠 뒤 진행한다 — 기기 설정 → 앱 → 알림, 또는 `adb shell pm grant <applicationId> android.permission.POST_NOTIFICATIONS`([quickstart.md §0](quickstart.md#0-선행-조건)).
- **검토한 대안**: `core/notification/src/main/AndroidManifest.xml`에 명시 선언 — SDK 버전이 바뀌어 선언이 빠질 가능성에 대한 보험이지만, 그 가능성은 FCM이 알림을 표시하는 SDK인 이상 현실적이지 않고, 지금은 같은 선언이 두 곳에 생겨 어느 쪽이 근거인지 흐려진다. 기각.
- **결정한 날**: 2026-09-04

## R-013 알림 탭은 `MainActivity`를 겨냥하고, 게이트 통과 여부는 탭 시점에 수신자가 판정한다

> 게이트를 되돌리지 않는다는 부분은 [R-021](#r-021-로그인이나-온보딩으로-빠지면-도착지를-버리고-게이트를-닫는다)이 바꾼다. 아래 본문의 익명 세션 확보와 `ensureSession()`은 지금 코드에 없다. 세션 없이 보이는 화면은 `SessionGuard`가 스플래시로 보낸다.

- **결정** (사용자 확정 2026-09-04): 알림의 `PendingIntent`는 앱 실행 상태와 무관하게 항상 `MainActivity`를 대상으로 한다. 실행 상태의 판정은 알림을 **만드는 시점**이 아니라 **눌린 시점**에 `MainActivity`가 한다.
  - 앱이 살아 있으면(포그라운드·백그라운드) `singleTask`인 기존 인스턴스가 `onNewIntent`로 받아 [계약 §4](contracts/push-deeplink-contract.md#4-mainactivity--extra를-소비해-요청-홀더도착지-탭을-정한다)의 소비 함수를 그대로 부른다. 스플래시도 재생성도 없고 보고 있던 화면 상태가 보존된다.
  - 프로세스가 죽어 있으면 `MainActivity.onCreate`가 `super.onCreate` 직후·`setContent` **전에** "푸시 extra가 있고 `MainEntryGate`가 아직 통과 표시가 아니다"를 확인하고, extra를 그대로 실어 `SplashActivity`로 넘긴 뒤 `finish()`한다. 그 시점에 스플래시가 이미 진행 중이면(앱을 막 켠 참) 새로 띄우지 않고 그 스플래시에 extra를 건넨다 — [R-016](#r-016-스플래시가-진행-중일-때의-알림-탭은-그-스플래시가-이어받는다). 화면·ViewModel·서버 요청은 만들어지지 않는다. 스플래시는 평소대로 세션 확보·진입 판정·최소 노출을 거쳐 `MainLauncher`로 Main을 연다 — FR-010이 요구한 시작 경로를 그대로 지나고, 스플래시 spec UX-002(최소 노출)도 건드리지 않는다.
  - `MainEntryGate`(`core/navigation/entry/`)는 "스플래시가 Main 진입을 확정했다"는 사실 하나만 담는 프로세스 스코프 `@Singleton`이다. 스플래시가 `SplashEntry.Main`으로 전환할 때 켜고, 프로세스가 죽으면 저절로 사라진다. 온보딩·프로필 판정을 복제하지 않으므로 [ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)(진입 판정은 온보딩이 소유, 스플래시가 소비)와 충돌하지 않는다.
  - 분기 범위는 **푸시 extra가 있을 때만**이다. 프로세스가 죽은 뒤 최근 앱 목록에서 Main이 복원되는 경로는 건드리지 않는다 — 그 경로는 이 feature가 다룰 것이 없다(1.2.2 정정). 익명 세션은 SDK가 디스크에서 복원하고(`AnonymousAuthProviderImpl`, 익명 세션 spec FR-002) `RoomListViewModel`이 첫 요청 전에 `ensureSession()`을 선행하므로 세션은 확보된다. 건너뛰는 것은 그 실행의 푸시 토큰 재등록(스플래시가 하는 일)뿐이며, spec §4 "앱 시작마다 시도"에 따라 다음 정상 실행에서 회복된다(FR-001~003 위반 아님).
- **근거**: R-006이 Splash를 고른 근거("빌드 시점엔 눌릴 때의 앱 상태를 알 수 없다")는 사실이지만, 결론이 유일하지 않았다. 수신자는 자기 프로세스 상태를 오차 없이 알고, `setContent` 전에 우회하면 세션 없이 뜨는 위험이 없다. 웜 경로에서 3초 스플래시와 화면 상태 소실이 사라지는 것이 이득이다. 대조한 외부 사례(다른 프로젝트의 `activityCnt` 기반 분기)는 빌드 시점에 판정해 종료 후 탭에서 틀리고, 딥링크를 영속 저장소 + 500ms 지연으로 소비해 결정적이지 않아 방식은 가져오지 않았다. Android 12의 알림 트램폴린 금지는 Service·Receiver → Activity에만 걸리므로 Activity → Activity 우회는 허용된다.
- **검토한 대안**: (a) R-006 유지 — 요구사항 위반은 아니지만 웜 탭마다 3초 대기·상태 소실. (b) Splash를 계속 겨냥하고 `SplashActivity.onCreate`가 같은 플래그로 화면 없이 Main으로 넘김 — 동작은 같으나 스플래시 spec UX-002에 예외 조항(MINOR 개정)이 필요해 기각. (c) 빌드 시점 `activityCnt` 분기 — 위 근거대로 기각.
- **결정한 날**: 2026-09-04

## R-014 `MainActivity`는 `singleTask`이고, 딥링크 Intent는 `NEW_TASK`만 건다

- **결정**: `feature/main/src/main/AndroidManifest.xml`의 `MainActivity`에 `android:launchMode="singleTask"`를 선언한다. `MainDeepLinkIntentFactory`가 만드는 Intent는 `FLAG_ACTIVITY_NEW_TASK`만 건다 — `Service` Context에서 `PendingIntent.getActivity`를 쓰기 위한 필수 플래그다. R-007의 `CLEAR_TOP`은 `singleTask`가 같은 일(태스크 안에서 Main 위에 쌓인 Activity 정리, 인스턴스 재사용)을 구조적으로 하므로 걷어낸다.
- **근거**: `singleTask`는 인스턴스를 하나로 유지해 `onNewIntent`를 보장한다. `CLEAR_TOP`은 `standard`에서 Main을 **재생성**하므로 웜 경로의 상태 보존이 성립하지 않는다. 전역 `launchMode` 변경이지만 영향은 셋뿐이다 — `MainLauncher`가 Splash·온보딩에서 Main을 여는 경로(변화 없음), Main이 `RoomFormActivity`를 결과 요청으로 여는 경로(`singleTask` 제약은 결과를 **돌려주는 쪽**이 별도 태스크일 때 걸리므로 호출자인 Main에는 영향 없음), 그리고 Main 위에 `RoomForm`·`Profile`이 떠 있을 때 알림을 누르면 그 Activity가 정리되는 것(R-007의 `CLEAR_TOP`도 같은 동작이었으므로 새 손실이 아니다 — [quickstart.md §2.1](quickstart.md#21-시나리오)에 검증 행을 둔다).
- **검토한 대안**: `singleTop` — 태스크 최상단일 때만 재사용해, 폼이 떠 있으면 Main이 새로 쌓인다. 기각. R-007의 `CLEAR_TOP` 유지 — 위와 같이 재생성이라 기각.
- **결정한 날**: 2026-09-04

## R-015 웜 경로의 탭 전환은 명령형이고, "대기 중인 도착지 탭"을 `MainActivity`가 상태로 든다

- **결정**: 콜드 경로는 R-009대로 `startTab`으로 시작 목적지를 정한다. 웜 경로(`onNewIntent`)는 NavHost가 이미 떠 있으므로 `MainActivity`가 `pendingTab: MainTab?`를 Compose 상태로 들고 `MainShell`에 넘기며, `MainShell`이 `LaunchedEffect(pendingTab)`에서 `navController.navigateToTab(...)`을 부른 뒤 `onPendingTabConsumed()`로 비운다. 홀더(`PlaceDetailRequestHolder`·`RoomDetailRequestHolder`)에는 두 경로 모두 `request()`를 먼저 한다.
- **근거**: R-009가 명령형을 기각한 이유는 콜드 스타트에서 `navController`가 없다는 것뿐이었다. 웜에서는 그 전제가 뒤집혀 명령형이 유일하다. 상태 + `LaunchedEffect`로 두면 소비가 컴포지션 생명주기에 묶여, 외부 사례의 500ms 지연 같은 시간 가정이 필요 없다.
- **검토한 대안**: 웜 경로도 Activity를 재생성해 `startTab`으로 통일 — 상태 보존을 버리는 것이라 R-013의 목적과 어긋나 기각. 콜드도 `LaunchedEffect`로 통일 — 동작할 가능성은 있으나 R-009가 이미 `startDestination`을 구조적 보장으로 택했고 바꿀 근거가 없어 유지.
- **결정한 날**: 2026-09-04

## R-016 스플래시가 진행 중일 때의 알림 탭은 그 스플래시가 이어받는다

- **결정** (사용자 확정 2026-09-04): `SplashActivity`를 `launchMode="singleTop"`으로 두고, `MainActivity`의 콜드 우회 Intent(`SplashDeepLinkIntentFactory` 산출물)에 `FLAG_ACTIVITY_CLEAR_TOP`을 건다. `SplashActivity.onNewIntent`는 `setIntent` 후 보관 중인 푸시 extra(type·id)를 새 값으로 바꾼다.
- **근거**: 앱을 막 켜 스플래시가 세션을 확보하는 중에 알림을 누르면 스택이 `[Splash, Main(우회용)]`이 된다. `launchMode`만으로는 Splash가 최상단이 아니라 재사용되지 않아 두 번째 Splash가 뜨고 세션 확보가 두 번 돈다(2차 `/mino-analyze` C1). `CLEAR_TOP`은 태스크 안에 이미 있는 Splash 위의 Activity(우회용 Main)를 정리하고 그 Splash를 최상단으로 올리며, `singleTop`은 그때 Splash를 재생성하지 않고 `onNewIntent`로 전달하게 한다. 진행 중이던 `SplashViewModel`의 세션 확보·최소 노출은 그대로 이어지고, 전환 시점에 최신 extra를 Main에 싣는다. 결과는 스플래시 한 번·세션 확보 한 번·도착지는 알림 쪽. 스플래시가 없을 때는 `CLEAR_TOP`이 아무것도 정리하지 않고 새 Splash가 뜨므로 1.1.0의 콜드 경로와 같다.
- **영향 범위**: `feature/splash` 매니페스트 속성 하나와 Activity 콜백 하나가 는다. 사용자에게 보이는 스플래시 동작(최소 노출·재시도·온보딩 분기)은 그대로라 스플래시 spec의 요구사항은 바뀌지 않는다. 런처 아이콘 재탭은 태스크를 앞으로 가져올 뿐 새 Intent를 만들지 않으므로 `singleTop`이 그 경로에 끼어들 일이 없다.
- **검토한 대안**: `SplashActivity`를 `singleTask`로 — 재사용은 되지만 런처 진입 Activity의 태스크 규칙이 바뀌어 영향 범위가 이 feature를 넘는다. 기각. 아무것도 하지 않고 두 스플래시를 허용 — 결과는 맞지만(`singleTask` Main이 `onNewIntent`로 흡수) 스플래시가 겹쳐 보이고 세션 확보 요청이 중복된다. 기각.
- **결정한 날**: 2026-09-04

## R-017 세션과 프로필의 변화는 프로세스에 하나인 감시자가 푸시에 옮긴다

- **결정**: `:core:notification`에 `@Singleton`인 `PushSessionObserver`를 두고 `MinoApplication`이 `SessionGuard`처럼 시작한다. `SessionRepository.observeState()`와 `ProfileRepository.observeProfile()`을 구독해 두 가지를 한다.
  - 상태가 `None`이면 떠 있는 알림을 모두 지우고 토큰을 버린다([R-019](#r-019-세션이-끝나면-토큰을-버리고-버리지-못했으면-다음-등록-전에-버린다)). 첫 값이 `None`이어도 한다. 정리하기 전에 앱이 죽은 경우를 다음 실행이 메운다.
  - `Active.id`와 프로필 유무의 짝이 바뀌어 "세션과 프로필이 모두 있음"이 되면 토큰을 등록한다. 첫 값은 건너뛴다. 앱 시작의 등록은 지금처럼 스플래시가 한다.
- **근거**: 로그인은 스플래시, 온보딩, 방 만들기, 홈, 저장 탭, 마이페이지에서 일어나고, 세션은 로그아웃, 탈퇴, 갱신의 최종 실패로 끝난다. 결과는 모두 세션 상태에 모인다. `SessionManager`는 세션을 바꾸기 전에 프로필 캐시를 비우고, 로그인을 마친 곳은 세션 계약 S-8에 따라 프로필을 다시 받는다. 그래서 "프로필이 생김"은 온보딩의 첫 저장과 로그인 직후를 함께 잡는다. 기존 `SessionGuard`가 같은 형태의 선례다.
- **첫 값을 건너뛰는 이유**: 알림을 받아 프로세스가 깨어날 때마다 등록 요청이 나가는 것을 막는다.
- **검토한 대안**: 로그인과 프로필 저장, 로그아웃, 탈퇴의 UseCase마다 호출을 더한다. 갱신의 최종 실패는 UseCase를 지나지 않아 빠지고, 새 진입점이 생길 때마다 빠뜨릴 수 있어 기각. `SessionManager`가 직접 부른다. 세션이 푸시를 알게 되고 `NotificationManager`는 `:core:data`의 책임 밖이라 기각.
- **결정한 날**: 2026-12-30

## R-018 등록 조건은 Repository 한 곳이 확인한다

- **결정**: `PushRegistrationRepositoryImpl.registerCurrentToken()`이 시작할 때 세션(`SessionTokenProvider.current()`)과 프로필을 확인하고, 하나라도 없으면 토큰을 조회하지 않고 끝낸다. 프로필은 로컬 캐시에 있으면 있는 것으로 보고, 없으면 `UserRemoteDataSource.isRegistered()`로 확인한다.
- **근거**: FR-001과 TS-020은 조건이 맞지 않으면 요청 자체를 보내지 않기를 요구한다. 지금은 보내고 401을 삼킨다. 호출 지점이 넷(스플래시, 토큰 갱신, 마이페이지, 감시자)이라 호출자마다 확인하면 빠뜨린다. 캐시만 보면 캐시가 비어 있는 기존 회원이 등록되지 않는다.
- **`ProfileRegistrationRepository`를 쓰지 않는 이유**: 그 `isRegistered()`는 미등록이면 프로필 캐시를 비운다. 확인하는 사이 온보딩이 프로필을 저장하면 방금 저장한 캐시가 지워진다. 원격 조회만 하는 DataSource를 쓴다.
- **검토한 대안**: 지금처럼 보내고 `USER_NOT_REGISTERED`를 삼킨다. spec 2.0.0이 요청을 보내지 않도록 정해 기각.
- **결정한 날**: 2026-12-30

## R-019 세션이 끝나면 토큰을 버리고, 버리지 못했으면 다음 등록 전에 버린다

- **결정**: 토큰의 상태를 `IN_USE`, `DISCARD_PENDING`, `CLEAN` 셋으로 공유 DataStore(`mino_preferences`)에 적는다. 값이 없으면 `IN_USE`로 본다.
  - 버리기(`discardToken`): `CLEAN`이면 아무것도 하지 않는다. 아니면 `DISCARD_PENDING`을 적고 `FirebaseMessaging.deleteToken()`을 부른 뒤 `CLEAN`을 적는다. 실패하면 `DISCARD_PENDING`이 남는다.
  - 등록: `DISCARD_PENDING`이면 먼저 버린다. 버리지 못하면 등록하지 않고 다음 계기로 미룬다. 서버에 보내기 전에 `IN_USE`를 적는다.
  - 둘은 `Mutex` 하나로 차례를 지킨다. 그래서 Repository는 `@Singleton`이다.
- **근거**: 서버가 등록을 해제해도 이미 보낸 알림은 온다. 다른 사용자가 시작한 뒤에 오면 앱은 누구에게 온 알림인지 알 수 없다. payload에 받는 사람이 없기 때문이다. 토큰을 바꾸면 이전 토큰으로 보낸 알림이 닿지 않는다(EC-021). `deleteToken()`은 네트워크가 필요해 실패할 수 있으므로 할 일을 남겨야 한다.
- **비회원의 로그인은 버리지 않는다**: `None`을 지나지 않고 `Active`에서 `Active`로 바뀐다. 같은 토큰을 새 계정으로 다시 등록하면 서버가 옮긴다(FR-018).
- **값이 없을 때 `IN_USE`로 보는 이유**: 이 값을 모르는 이전 버전이 등록한 토큰일 수 있다. 새로 설치한 앱에서는 첫 실행에 한 번 버리는 비용이 든다. 토큰은 영속 저장하지 않는다는 기존 결정은 그대로다. 저장하는 것은 상태뿐이다.
- **앱의 삭제는 FR-015의 폐기 요청이 아니다**: FCM에서 이 설치의 토큰을 없애는 것이고, 꾹 서버에는 아무 요청도 보내지 않는다.
- **검토한 대안**: 로그아웃 요청 앞에서 토큰을 지운다. 로그아웃이 실패하면 계속 알림을 받아야 하는데(TS-033) 이미 지운 뒤라 기각. payload에 받는 사람을 싣는다. 서버 변경이 필요하고, FR-020을 앱만으로 지킬 수 있어 기각.
- **결정한 날**: 2026-12-30

## R-020 받은 알림은 띄우기 전과 띄운 뒤에 세션을 확인한다

- **결정**: `onMessageReceived`는 `SessionState.None`이면 띄우지 않는다. `notify()` 직전에 확인하고, `notify()` 직후에 다시 확인해 그 사이 `None`이 되었으면 방금 띄운 알림을 지운다.
- **근거**: 확장 이미지를 받는 데 최대 5초가 걸려 그 사이 로그아웃할 수 있다. 앞의 확인만으로는 확인과 표시 사이에 세션이 끝나고 감시자의 일괄 삭제가 먼저 지나갈 수 있다. 뒤의 확인이 있으면 어느 순서로든 하나가 지운다.
- **`LegacyPending`**: 업데이트했지만 아직 열지 않은 기존 사용자다. 띄운다. 기록이 그대로 이어지는 같은 사용자이고, 막으면 앱을 열 때까지 알림이 끊긴다. spec에는 이 상태가 없어 위키에도 물었고(#359 리뷰), 2026-12-30에 사용자가 띄우는 것으로 정했다.
- **검토한 대안**: 표시와 정리를 잠금 하나로 묶는다. 이미지를 받는 동안 정리가 막혀 기각.
- **결정한 날**: 2026-12-30

## R-021 로그인이나 온보딩으로 빠지면 도착지를 버리고 게이트를 닫는다

- **결정**: `SplashActivity`가 로그인 화면이나 온보딩을 열 때 보관한 푸시 도착지를 버리고 `MainEntryGate.reset()`을 부른다. 로그인 화면을 연 적이 있는 스플래시가 다시 만들어지면 시작 Intent의 푸시 extra를 읽지 않는다. 이미 저장하고 있는 `clearTaskOnExit`로 판단한다. 푸시로 열린 스플래시가 온보딩으로 갈 때는 태스크를 비운다.
- **근거**:
  - 지금은 로그인을 마친 뒤 Main으로 갈 때 보관한 도착지를 싣는다. EC-018은 로그인한 뒤에도 보내지 않기를 요구한다.
  - 게이트는 한 번 켜지면 프로세스가 끝날 때까지 켜져 있다. 로그아웃한 뒤 프로필이 없는 계정으로 시작해 온보딩을 하는 중에 알림을 누르면 우회 없이 Main이 열려 FR-010과 TS-022를 어긴다. 세션이 끝난 앱은 반드시 스플래시를 지나므로 거기서 닫으면 충분하다.
  - `removeExtra`만으로는 부족하다. 프로세스가 죽었다 살아나면 시스템이 처음의 Intent를 다시 준다.
  - 태스크를 비우지 않으면 멈춘 온보딩 위에 온보딩이 하나 더 쌓인다.
- **초대와 겹칠 때**: 초대로 온 비회원에게 로그인 화면을 열 때도 도착지를 버린다. 어느 쪽이 먼저인지는 위키에 물은 상태(#359 리뷰)이고, 초대가 앞서는 지금의 `MainNavHost`와 같은 방향이다.
- **검토한 대안**: 게이트 대신 Main이 온보딩 여부를 조회한다. `setContent` 전에 네트워크를 기다려야 하고 진입 판정이 두 곳이 되어 기각.
- **결정한 날**: 2026-12-30

## R-022 저장 오류 알림은 알림 탭을 거쳐 안내 화면을 연다

- **결정**: `PushDestination.SaveErrorGuide`와 extra 값 `save_error_guide`를 더한다. `MainActivity`는 알림 탭으로 옮기고 안내 화면을 열 차례임을 상태로 남긴다. `MainShell`이 알림 탭으로 옮긴 뒤 `:feature:notifications`가 여는 `NavHostController.navigateToSaveErrorGuide()`를 부른다.
- **근거**: 안내 화면은 알림 탭 그래프의 두 번째 목적지다. 목록 위에 쌓으면 뒤로가기로 목록이 보인다(TS-010). 다른 탭을 다녀오면 안내 화면을 걷어내는 기존 감시자도 같은 함수가 붙이므로, 셸이 직접 `navigate`하지 않고 그 함수를 밖으로 연다.
- **콜드 진입의 순서**: `NavHost`는 `Scaffold`의 본문이라 `LaunchedEffect`보다 늦게 만들어질 수 있다. `currentBackStackEntryFlow`의 첫 값을 기다린 뒤 이동한다.
- **검토한 대안**: 안내 화면을 `startDestination`으로 둔다. 뒤로 가면 목록이 아니라 앱이 닫혀 기각.
- **결정한 날**: 2026-12-30

## R-023 예전 공동방 알림의 로그인은 저장 탭이 맡고, 닫으면 알림 탭으로 보낸다

- **결정**: `RoomListViewModel`이 이미 가진 예전 공동방 처리(`requestLogin`·`onLoginResult`)를 넓힌다.
  - 장소 알림: `getPlaceDetail(pinId)`가 비회원에게 `403`이면 로그인이 필요한 것으로 보고 로그인 화면을 연다. 로그인하면 같은 핀을 다시 연다.
  - 알림에서 온 요청이면 로그인하지 않고 닫았을 때 알림 탭으로 보낸다. 방 요청은 알림에서만 홀더를 지나고, 장소 요청은 `PlaceDetailEntryOrigin.NOTIFICATION`으로 구분한다.
  - 기다리는 대상(방 또는 핀)과 알림에서 왔는지는 지금의 `KEY_ROOM_ID_AFTER_LOGIN`처럼 `SavedStateHandle`에 남긴다.
- **근거**: 알림 탭의 행도 같은 홀더를 지나므로 앱 안과 밖의 동작이 저절로 같다(SC-005). 지금은 예전 공동방의 장소 알림을 누르면 조회 실패를 삼켜 아무 일도 일어나지 않고, 방 알림에서 로그인 화면을 닫으면 저장 탭에 남는다.
- **`errorCode`를 읽지 않는 이유**: 서버는 `GET /api/v1/pins/{pinId}`의 `403`을 "게스트가 공동방을 이용하려면 소셜 로그인이 필요하다"로 정의한다. 비회원이라는 것은 앱이 안다. 둘을 합치면 충분하고, [에러 본문 ADR](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)이 정한 경계를 넓히지 않는다.
- **대상이 이미 없을 때(EC-010)**: 확인창은 `notifications` FR-023이 정한다. 이 설계는 요청이 저장 탭의 홀더를 지난다는 것까지만 보장한다. `notifications`의 설계는 확인을 알림 목록이 아니라 홀더를 소비하는 곳에 두어야 푸시에도 적용된다.
- **검토한 대안**: 알림 탭이 요청을 받아 대상과 로그인 여부를 먼저 확인한다. 저장 탭에 이미 있는 로그인 처리를 한 벌 더 만들어야 하고, 푸시마다 알림 탭이 잠깐 보여 기각.
- **결정한 날**: 2026-12-30

## R-024 앱 버전은 설치된 패키지의 `versionName`을 보낸다

- **결정**: `PushTokenRequest`에 `appVersion`을 더하고, `:core:data`가 `PackageManager`에서 이 앱의 `versionName`을 읽어 32자까지 보낸다. 값이 없으면 필드를 보내지 않는다.
- **근거**: 서버 스키마가 `appVersion`을 최대 32자의 선택 필드로 받는다. `versionName`은 `:app`만 알고 라이브러리의 `BuildConfig`에는 없다. 구버전은 이 필드를 보내지 않으므로 서버가 업데이트 여부를 가를 수 있다.
- **검토한 대안**: `:app`이 버전 문자열을 Hilt로 내려준다. `:app`에 바인딩을 두지 않는다는 헌법 [P-002]에 어긋나 기각.
- **결정한 날**: 2026-12-30

## R-025 기기 저장소의 읽기·쓰기 실패도 Repository가 삼킨다

- **결정**: `PushRegistrationRepositoryImpl`의 두 함수는 `MinoDomainException`과 함께 `IOException`도 삼킨다. 다음 계기가 재시도다. 호출하는 쪽은 따로 잡지 않는다.
- **근거**: 등록 조건을 확인하면서([R-018](#r-018-등록-조건은-repository-한-곳이-확인한다)) 프로필 캐시를, 버리기 상태를 확인하면서([R-019](#r-019-세션이-끝나면-토큰을-버리고-버리지-못했으면-다음-등록-전에-버린다)) 토큰의 상태를 DataStore에서 읽는다. DataStore는 디스크 실패를 `IOException`으로 던지고 `runCatchingDomain`은 이것을 잡지 않는다. `onNewToken`은 `runBlocking`으로 부르고 받아 줄 처리기가 없어 앱이 죽는다. FR-004는 등록 실패가 다른 기능을 막지 않기를 요구한다.
- **검토한 대안**: 호출하는 곳마다 잡는다. 호출 지점이 넷이라 빠뜨리기 쉬워 기각. `ProfileLocalDataSource`가 도메인 예외로 바꾼다. 이 DataSource를 쓰는 다른 feature의 동작까지 달라져 기각.
- **결정한 날**: 2026-12-30
