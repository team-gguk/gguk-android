---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 알림함 (Notifications)

## 요약

바텀 네비게이션 세 번째 탭에 받은 알림을 최신순으로 나열하고(FR-001·FR-015), 행마다 썸네일·유형 문구·대상 이름·경과 시간을 그린다(FR-002·FR-003·FR-004·FR-012). 목록은 서버 기본 묶음 단위로 이어 붙이며(FR-018), 화면 상태는 목록·빈 상태·오류 셋뿐이다(FR-006·UX-001·UX-002). 읽음 여부도 권한 유도도 두지 않는다(FR-016·FR-017). 알림을 누르면 유형에 따라 장소 상세·방 상세·저장 오류 안내 중 하나로 간다(FR-005·FR-010).

이 탭은 **탭 feature 모듈 `:feature:notifications`** 이고 밖으로 여는 표면은 `NotificationGraph`와 `notificationGraph()` 하나다([R-001](./research.md)). 저장 오류 안내는 같은 그래프의 두 번째 목적지라 바텀 네비게이션이 배선 없이 유지된다([R-002](./research.md)). 알림 목록의 원천은 `GET /api/v1/notifications` 하나이고, 유형 문구는 서버의 `typeLabel`을, 썸네일은 서버의 `thumbnailUrl`을 그대로 쓴다([R-004](./research.md)·[R-005](./research.md)). 도착지는 서버가 `payload`에 실어 준 `pinId`·`roomId`로 정하는 순수 매핑이며 조회가 없다([R-008](./research.md)). 장소 상세와 방 상세는 저장 탭 안의 화면이라 셸이 요청 홀더에 값을 남기고 탭을 옮긴다([R-010](./research.md)·[R-014](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21 툴체인(`gradle/libs.versions.toml`)
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5(type-safe Route), Hilt 2.59.2, Ktor 3.3.0(kotlinx-serialization 1.9.0), Coroutines 1.10.2, kotlinx-collections-immutable 0.4.0, Coil 3.3.0(`MinoAsyncImage` 경유). Paging 라이브러리는 쓰지 않는다([R-003](./research.md)). feature 모듈은 `mino.android.feature` 컨벤션 플러그인으로 구성하며, 이 플러그인이 `:core:navigation`·`:core:analytics`·`:core:common:*`·`:core:design-system`·`:core:domain`·`:core:error-handling`을 붙인다. `:core:data`는 의존하지 않는다
- **저장소**: 없다. 알림 목록도 도착지도 기기에 저장하지 않는다(spec §4의 온라인 전제)
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test로 JVM 단위 테스트를 돌린다. `:feature:notifications`는 `FakeNotificationRepository`로 ViewModel을, `:core:domain`은 UseCase를, `:core:data`는 Mapper를, `:core:common:kotlin`은 경과 시간 판정의 경계값을 검증한다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:feature:notifications`는 `testDebugUnitTest`, `:core:data`는 `testQaDebugUnitTest`, `:core:domain`·`:core:common:kotlin`은 `test`)
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36
- **성능 목표와 제약**: SC-001(2초 안에 첫 화면)과 SC-011(첫 화면에 20건을 넘게 기다리지 않음)은 진입 시 나가는 요청이 첫 묶음 하나뿐이라는 구조로 만족한다([R-005](./research.md)). SC-002(스크롤 끊김 없음)는 `LazyColumn`의 키·`contentType` 지정과 묶음 이어 붙이기의 `PersistentList`로 다룬다. SC-005(경과 시간 경계값)는 `:core:common:kotlin`의 순수 함수 테스트로 확인한다. SC-003(6종 문구 일치)은 서버 `typeLabel`에 기대므로 [quickstart.md](./quickstart.md)의 실기기 확인으로만 판정한다([R-004](./research.md)). SC-004·SC-014(탭 1회, 방 선택 0회)는 도착지 해석에 분기 질문이 없다는 사실로 만족한다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 유형 문구를 클라이언트가 따로 들지 않아 서버와 두 벌이 되지 않는다([R-004](./research.md)). 경과 시간 구간 판정은 `:core:common:kotlin`의 `elapsedTime` 하나이고 장소 상세 코멘트와 같은 함수를 쓴다. 서버 유형 문자열 ↔ `NotificationType` 대응은 `NotificationMapper` 하나가 갖는다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:notifications`는 `:core:domain`·`:core:design-system`·`:core:navigation`·`:core:common:*`·`:core:error-handling`만 쓰고 다른 feature도 `:core:data`도 모른다. 셸(`:feature:main`) → 탭 feature 의존은 헌법이 허용한 예외다. 바인딩은 구현을 가진 `:core:data`의 `datasource/di`·`repository/di`가 소유한다([dependency-injection.md](../../conventions/dependency-injection.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-014에 있고, 뒤집힌 결정(R-005·R-006·R-007·R-013)은 취소선과 `재검토됨`으로 남아 있다. 모듈을 넘는 결정은 기존 ADR을 따른다(장소 상세의 소속은 [ADR 2026-09-02](../../adr/2026-09-02-immersive-map-screen-shares-one-map-in-tab-feature.md), 서비스 단위는 [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)). 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어진다. 대상 생사 판정(EC-009·EC-010), 「경과일 초기화 확인」, 알림 발송·권한 동선처럼 spec §3이 다른 화면에 넘긴 범위는 넣지 않았다([R-009](./research.md)) |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(네트워크, HTTP, 인증)는 `MinoDomainException`으로 올라온다. ViewModel은 `launchSafely`·`runCatchingDomain`·`onDomainFailure`로 소비한다. 첫 묶음 실패는 상태와 `DomainErrorEmitter`로, 추가 묶음 실패는 상태로만 내보낸다([R-011](./research.md), [error_handling.md](../../conventions/error_handling.md)). 서버가 모르는 유형이나 식별자 없는 항목은 예외가 아니라 Mapper가 버린다 |

## 구조

```text
feature/notifications/
├── build.gradle.kts                          # mino.android.feature
└── src/
    ├── main/
    │   ├── java/team/mino/feature/notifications/
    │   │   ├── NotificationNavigation.kt     # NotificationGraph(public) · NotificationMain · SaveErrorGuide
    │   │   │                                 # notificationGraph() · SaveErrorGuideDismisser(private)
    │   │   └── main/
    │   │       ├── component/
    │   │       │   ├── NotificationRow.kt
    │   │       │   ├── NotificationEmptyContent.kt
    │   │       │   ├── NotificationErrorContent.kt
    │   │       │   └── NotificationListFooter.kt
    │   │       ├── model/
    │   │       │   ├── NotificationItemUiModel.kt
    │   │       │   └── NotificationThumbnail.kt
    │   │       ├── screen/
    │   │       │   ├── NotificationRoute.kt
    │   │       │   ├── NotificationScreen.kt
    │   │       │   └── SaveErrorGuideScreen.kt
    │   │       └── vm/
    │   │           ├── NotificationIntent.kt
    │   │           ├── NotificationSideEffect.kt
    │   │           ├── NotificationUiState.kt  # + NotificationPhase
    │   │           └── NotificationViewModel.kt
    │   └── res/
    │       ├── drawable-{m,x,xx}hdpi/        # notification_empty_illustration · notification_save_error_illustration
    │       │                                 # notification_thumbnail_save_error (.webp)
    │       └── values/strings.xml
    └── test/java/team/mino/feature/notifications/
        ├── fake/FakeNotificationRepository.kt
        └── main/vm/NotificationViewModelTest.kt

core/domain/src/
├── main/kotlin/team/mino/core/domain/
│   ├── model/Notification.kt · NotificationType.kt · NotificationTarget.kt
│   │         NotificationPage.kt · NotificationDestination.kt
│   ├── repository/NotificationRepository.kt
│   └── usecase/ResolveNotificationDestinationUseCase.kt
└── test/kotlin/team/mino/core/domain/usecase/ResolveNotificationDestinationUseCaseTest.kt

core/data/src/
├── main/java/team/mino/core/data/
│   ├── network/service/NotificationApiService.kt
│   ├── network/dto/response/NotificationResponse.kt   # NotificationPageResponse · NotificationResponse
│   │                                                  # NotificationPayloadResponse (PaginationResponse는 공용)
│   ├── datasource/NotificationRemoteDataSource.kt(+Impl)
│   ├── datasource/di/NotificationDataSourceModule.kt
│   ├── repository/NotificationRepositoryImpl.kt
│   ├── repository/di/NotificationRepositoryModule.kt
│   └── repository/mapper/NotificationMapper.kt
└── test/java/team/mino/core/data/repository/mapper/NotificationMapperTest.kt

core/common/kotlin/src/main/kotlin/team/mino/core/common/kotlin/util/ElapsedTime.kt   # 공용(장소 상세 코멘트와 함께 씀)

feature/main/src/main/java/team/mino/feature/main/
├── MainTab.kt                                # NOTIFICATION.route = NotificationGraph
├── MainNavHost.kt                            # notificationGraph(...) 등록
├── MainShell.kt                              # onRequestRoomDetail 전달
└── MainActivity.kt                           # roomDetailRequestHolder::request 주입

settings.gradle.kts · feature/main/build.gradle.kts   # :feature:notifications 등록·의존
```

**구조 결정**: 알림은 바텀 네비게이션의 한 탭이고 셸 안에서 그려지므로 **탭 feature**로 둔다. Activity·Launcher 골격 없이 진입 Route와 등록 함수만 연다([feature-module.md](../../architecture/feature-module.md), [R-001](./research.md)). 저장 오류 안내는 알림 탭 안에 머물러야 하므로 같은 그래프의 목적지로 둔다([R-002](./research.md)). 장소 상세·방 상세는 저장 탭 그래프 안의 화면이라 이 모듈은 `pinId`·`roomId`를 콜백으로 올리고, 홀더와 탭 목록은 셸이 쥔다([feature-navigation.md](../../architecture/feature-navigation.md) 3장, [R-010](./research.md)·[R-014](./research.md)). 도메인 모델과 조회 계약은 `:core:domain`에, 구현은 `:core:data`에 둔다. 데이터 계층은 서버 리소스 단위로 묶으므로 `NotificationApiService`가 이 엔드포인트를 맡는다([ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md), [core/data/README.md](../../../core/data/README.md)). 경과 시간 구간 판정은 장소 상세 코멘트와 같은 규칙이라 `:core:common:kotlin`에 있고, 문구는 각 모듈의 리소스가 갖는다([component-asset-placement.md](../../conventions/component-asset-placement.md)). `:core:design-system`에는 변경이 없다([R-013](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `NotificationGraph` · `NotificationMain` · `SaveErrorGuide` · `notificationGraph(navController, onNavigateToPlaceDetail, onNavigateToRoomDetail)` | `feature/notifications/src/main/java/team/mino/feature/notifications/NotificationNavigation.kt` | public은 `NotificationGraph`와 등록 함수뿐이다. 그래프는 `NotificationMain`(시작)과 `SaveErrorGuide` 두 목적지다. 밖으로 나가는 두 전환은 콜백으로 올리고, 저장 오류 안내로 가는 전환과 그 되돌림은 받은 `navController`로 그래프 안에서 끝낸다. 안내 화면의 상단 뒤로가기는 `popBackStackIfResumed`로 목적지를 걷어내 시스템 뒤로가기와 같은 결과를 낸다([UI 계약](./contracts/notification-ui.md) §1, [R-002](./research.md)) | FR-005, FR-010, FR-011, FR-015, UX-008, UX-014 |
| `SaveErrorGuideDismisser` | `NotificationNavigation.kt`(private) | 안내 화면을 열 때 `NavController`에 붙는 `OnDestinationChangedListener`다. 알림 그래프를 떠났다는 사실을 기억했다가, 탭 복원으로 `SaveErrorGuide`가 다시 현재 목적지가 되면 동기로 pop해 목록을 보인다. 목록으로 돌아오면 스스로 떨어진다. 앱을 백그라운드로 보냈다 돌아오는 것은 목적지를 바꾸지 않아 발동하지 않는다 | FR-011, UX-008 |
| `NotificationRoute` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationRoute.kt` | 진입하면 `Load`를 보낸다. 상태를 구독하고 사이드 이펙트를 콜백으로 흘린다(`NavigateToPlaceDetail`·`NavigateToRoomDetail` → 밖으로, `NavigateToSaveErrorGuide` → 그래프 안, `NavigateBack` → 아무것도 하지 않는다). 첫 묶음 실패는 `CollectDomainError`로 받아 리프별 문구(네트워크 / 그 밖)로 셸의 스낵바에 띄운다. 이동 전에 대상이 살아 있는지 묻지 않는다 | FR-005, UX-002, UX-006 |
| `NotificationScreen` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/NotificationScreen.kt` | 상단 `알림` 제목 바로 아래에 `phase`에 따른 자리 하나를 그린다. `Loading`은 아무것도 그리지 않고, `Content`는 목록, `Empty`는 빈 상태, `Error`는 재시도 오류 상태다. 권한 배너 자리를 두지 않는다. 목록은 `LazyColumn`(키 = 알림 id)이고, `!canScrollForward`를 `derivedStateOf`로 읽어 끝에 닿거나 목록이 뷰포트를 못 채우면 `ReachedEnd`를 보낸다. 목록 위에 `MinoScrollBar`를 얹는다 | FR-001, FR-006, FR-015, FR-017, FR-018, UX-001, UX-002, UX-010, UX-011 |
| `NotificationRow` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/NotificationRow.kt` | 썸네일·유형 문구·대상 이름·경과 시간 네 요소를 한 행에 놓는다. 행 전체에 `rippleSingleClickable` 하나를 건다. 유형 문구와 대상 이름은 각각 `maxLines = 1` + 말줄임이다. `NotificationThumbnail`을 남김없이 갈라 `Image`는 `MinoAsyncImage`(`null`이면 플레이스홀더), `SaveError`는 `notification_thumbnail_save_error`를 그린다. `ElapsedTime` 갈래를 모듈 문자열(`방금`·`N시간 전`·`N일 전`·`N월 N일`)로 옮긴다. 읽음 상태를 인자로 받지 않는다 | FR-002, FR-003, FR-004, FR-012, FR-016, UX-005, UX-007, UX-009 |
| `NotificationEmptyContent` · `NotificationErrorContent` · `NotificationListFooter` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/component/` | 빈 상태는 스팟 일러스트와 `받은 알림이 없어요`다. 오류 상태는 재시도 버튼(`Retry`)을 갖는다. 목록 끝 표시는 `isAppending`이면 진행 표시, `appendError`면 재시도 버튼(`RetryAppend`)을 그리고, 둘 다 아니면 그리지 않는다 | FR-006, FR-018, UX-002, UX-012 |
| `SaveErrorGuideScreen` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/screen/SaveErrorGuideScreen.kt` | `MinoTopNavigation`(뒤로가기만) 아래에 스팟 일러스트, `확인해주세요`, 고정 3줄 안내를 그린다. ViewModel을 갖지 않고 어느 저장 오류를 눌렀든 같은 화면이다 | FR-010, FR-011 |
| 문자열 리소스 | `feature/notifications/src/main/res/values/strings.xml` | 경과 시간 4종, 제목, 빈 상태, 조회 실패 2종과 재시도, 추가 로드 실패, 안내 화면의 제목과 3줄 | FR-003, FR-006, FR-010, UX-002, UX-012 |
| `NotificationIntent` · `NotificationSideEffect` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/` | 인텐트는 `Load`·`Retry`·`ReachedEnd`·`RetryAppend`·`NotificationClicked(id)`·`SaveErrorGuideBackClicked`다. 사이드 이펙트는 `NavigateToPlaceDetail(pinId)`·`NavigateToRoomDetail(roomId)`·`NavigateToSaveErrorGuide`·`NavigateBack`이다. 목록 갱신·오류·추가 로드는 사이드 이펙트로 보내지 않는다([UI 계약](./contracts/notification-ui.md) §2·§3) | FR-005, FR-018, UX-011, UX-012 |
| `NotificationUiState` · `NotificationPhase` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationUiState.kt` | 필드는 `items: PersistentList<NotificationItemUiModel>`·`phase`·`isAppending`·`appendError`·`hasNext`다. `phase`는 `Loading`/`Content`/`Empty`/`Error` 넷이고 `Error`는 첫 묶음 실패 전용이다. 읽음·권한·배너 필드가 없다([data-model.md](./data-model.md) §2.3) | FR-006, FR-016, FR-017, FR-018, UX-001, UX-002, UX-009, UX-012 |
| `NotificationViewModel` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/vm/NotificationViewModel.kt` | ① `Load`는 첫 묶음을 한 번만 부르고(탭 복귀 시 재조회하지 않음) 이동 자물쇠를 푼다. ② 첫 묶음은 `getNotifications(0)`이고, 0건이면서 `hasNext`가 거짓일 때만 `Empty`다. 실패하면 `Error`로 바꾸고 리프를 `emitDomainError`로 보낸다. ③ `ReachedEnd`는 `hasNext && !isAppending && !appendError`일 때만 다음 묶음을 부른다. 추가 실패는 `appendError`만 세우고 `items`·`phase`를 건드리지 않는다. `RetryAppend`는 같은 묶음 번호로 다시 부른다([R-003](./research.md)·[R-011](./research.md)). ④ 묶음마다 받은 시점의 `Clock.System.now()`로 한 번 `elapsedTime`을 끊고 다시 계산하지 않는다([R-012](./research.md)). ⑤ `NotificationClicked(id)`는 보관한 도메인 목록에서 알림을 찾아 `ResolveNotificationDestinationUseCase`에 넘기고, 자물쇠를 걸어 두 번째 탭을 버린다 | FR-001, FR-003, FR-005, FR-015, FR-018, FR-022, UX-001, UX-002, UX-011, UX-012 |
| `NotificationItemUiModel` · `NotificationThumbnail` | `feature/notifications/src/main/java/team/mino/feature/notifications/main/model/` | 행 모델은 `id`·`typeLabel`·`targetName`·`elapsed: ElapsedTime`·`thumbnail`이고 유형과 대상 참조를 담지 않는다. 썸네일은 `Image(url: String?)`·`SaveError` 두 갈래다. 저장 오류만 유형으로 갈리고 나머지 5종은 서버 이미지 한 장이다([data-model.md](./data-model.md) §2, [R-005](./research.md)) | FR-002, FR-003, FR-004, FR-012 |
| `ElapsedTime` · `elapsedTime(createdAt, observedAt, zone)` | `core/common/kotlin/src/main/kotlin/team/mino/core/common/kotlin/util/ElapsedTime.kt` | `JustNow`·`HoursAgo`·`DaysAgo`·`AbsoluteDate(year, month, day)` 네 갈래로 끊는 순수 함수다. 경계는 다음 구간에 속하고, 미래 시각은 `JustNow`로 흡수한다. 날짜는 기기 시간대 기준이며 알림함은 `year`를 그리지 않는다 | FR-003 |
| `Notification` · `NotificationType` · `NotificationTarget` · `NotificationPage` · `NotificationDestination` | `core/domain/src/main/kotlin/team/mino/core/domain/model/` | `Notification(id, type, typeLabel, targetName, thumbnailUrl, target, createdAt: Instant)`에는 읽음 필드가 없다. `NotificationType`은 서버 6종에 1:1이며 대표 알림 값이 없다. `NotificationTarget`은 `Pin(pinId)`·`Room(roomId)`·`None`이고 `placeId`를 싣지 않는다. `NotificationPage(items, hasNext)`. `NotificationDestination`은 `PlaceDetail(pinId)`·`RoomDetail(roomId)`·`SaveErrorGuide`이며 `Unreachable`이 없다([data-model.md](./data-model.md) §1) | FR-004, FR-005, FR-016, FR-018, FR-019, FR-022 |
| `NotificationRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/NotificationRepository.kt` | `suspend fun getNotifications(page: Int): NotificationPage` 하나다. `pageSize`를 받지 않고, 정렬하지 않으며, 실패는 던진다. 읽음·삭제·수신 설정 함수를 두지 않는다([repository 계약](./contracts/notification-repository.md) §1) | FR-001, FR-016, FR-018 |
| `ResolveNotificationDestinationUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveNotificationDestinationUseCase.kt` | `operator fun invoke(notification): NotificationDestination`. `suspend`가 아니고 저장소를 주입받지 않는다. `target` 하나로 `Pin → PlaceDetail`, `Room → RoomDetail`, `None → SaveErrorGuide`를 정한다. 표시 기준 방을 읽지 않고 방을 묻지 않으며 `recordAccess`를 부르지 않는다([R-008](./research.md)·[R-009](./research.md)) | FR-005, FR-010, FR-022, UX-006, UX-016 |
| `NotificationApiService` | `core/data/src/main/java/team/mino/core/data/network/service/NotificationApiService.kt` | `getNotifications(page: Int): NotificationPageResponse`. `GET api/v1/notifications`에 `page`만 문자열로 싣고 `pageSize`는 보내지 않는다. `data`와 `pagination`이 나란히 오므로 `MinoResponse`로 벗기지 않는다. 정렬과 위치 권한 필터는 서버가 끝낸 것을 그대로 받는다([API 계약](./contracts/notification-api.md) §1) | FR-001, FR-014, FR-018 |
| `NotificationPageResponse` · `NotificationResponse` · `NotificationPayloadResponse` | `core/data/src/main/java/team/mino/core/data/network/dto/response/NotificationResponse.kt` | 서버 표현을 담는다. `type`은 문자열, `thumbnailUrl`·`payload`는 nullable, `payload`는 `pinId`·`roomId`만 받는다. `pagination`은 공용 `PaginationResponse`다 | FR-012, FR-018, FR-022 |
| `NotificationRemoteDataSource`(+`Impl`) · `NotificationDataSourceModule` | `core/data/src/main/java/team/mino/core/data/datasource/` | `NotificationApiService`에 위임만 하고 DTO를 그대로 돌려준다. 바인딩은 `datasource/di`의 `@Binds @Singleton`이다 | FR-018 |
| `NotificationMapper` | `core/data/src/main/java/team/mino/core/data/repository/mapper/NotificationMapper.kt` | 서버 유형 문자열(`PIN_DUPLICATED` 등)을 `NotificationType`으로 바꾼다. 모르는 유형, 또는 유형이 요구하는 식별자(장소 대상의 `pinId`, 방 대상의 `roomId`)가 없는 항목은 그 항목만 버린다. 받은 항목 하나가 행 하나다. `createdAt`은 `Instant.parse`로, 끝 판정은 `pagination.hasNext`만 쓴다 | FR-004, FR-019, FR-021, FR-022, UX-015 |
| `NotificationRepositoryImpl` · `NotificationRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` | 원격 응답을 Mapper로 바꿔 돌려준다. 캐시가 없다. DTO는 이 클래스 밖으로 나가지 않는다. 바인딩은 `repository/di`의 `@Binds @Singleton`이다 | FR-001, FR-018 |
| `MainTab.NOTIFICATION` · `MainNavHost`의 `notificationGraph(...)` | `feature/main/src/main/java/team/mino/feature/main/MainTab.kt` · `MainNavHost.kt` | 세 번째 탭의 route가 `NotificationGraph`다. 장소 콜백은 `onRequestPlaceDetail(pinId, PlaceDetailEntryOrigin.NOTIFICATION)` 후 `navigateToTab(MainTab.SAVED)`, 방 콜백은 `onRequestRoomDetail(roomId)` 후 같은 탭 전환이다. 탭 전환의 `saveState`/`restoreState`가 목록과 스크롤을 되살린다 | FR-005, FR-015, FR-020, UX-013, UX-014 |
| `MainShell` · `MainActivity`(배선만) | `feature/main/src/main/java/team/mino/feature/main/` | `MainActivity`가 `placeDetailRequestHolder::request`·`roomDetailRequestHolder::request`를 `MainShell` → `MainNavHost`로 내린다. `MainShell`은 바텀 바를 항상 그리고 상위 그래프로 선택 탭을 찾으며 건수 배지를 두지 않는다. 몰입 화면에서 바텀 바를 감추는 것은 기존 `ImmersiveRouteRegistry`·`LocalBottomNavVisibility`다. 푸시 딥링크가 도착지를 못 정하면 `MainTab.NOTIFICATION`으로 떨어진다 | FR-011, FR-015, FR-016, FR-020, UX-009, UX-014 |

이 설계는 다른 feature가 만든 표면 두 가지를 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다.

- `PlaceDetailRequestHolder.request(pinId, origin)` · `RoomDetailRequestHolder.request(roomId)`(`core/navigation/src/main/java/team/mino/core/navigation/entry/`): 저장 탭이 이 요청을 읽어 장소 상세·방 상세를 연다. `NOTIFICATION` 출처의 [나가기]가 방 상세로 내려가고 방 상세의 나가기가 방 리스트 탭으로 가는 것은 저장 탭의 규칙이다(FR-020, [R-014](./research.md)).
- 대상이 사라졌을 때의 안내는 [SCR-006] 장소 상세·[SCR-005] 방 상세가 맡는다(UX-006, spec §3). 그 화면들이 「없는 대상」과 「일시적 실패」를 가르는 과제는 [research.md](./research.md) 「인접 spec에 전할 것」에 넘겨 두었다.

### 주요 흐름

**US1. 알림 목록 조회**

1. 사용자가 세 번째 탭을 누르면 `MainNavHost`가 `NotificationGraph`의 시작 목적지 `NotificationMain`을 띄우고, `NotificationRoute`가 `Load`를 보낸다.
2. `NotificationViewModel`이 `phase = Loading`으로 두고 `NotificationRepository.getNotifications(0)`을 부른다. `NotificationScreen`은 제목만 그리고 아래 자리를 비워 둔다.
3. `NotificationRepositoryImpl` → `NotificationRemoteDataSource` → `NotificationApiService`가 `GET /api/v1/notifications?page=0`을 보낸다. `NotificationMapper`가 모르는 유형과 식별자 없는 항목을 버리고 `NotificationPage`를 만든다.
4. `NotificationViewModel`이 받은 시각으로 `elapsedTime`을 한 번 끊어 `NotificationItemUiModel`을 만든다. 항목이 있으면 `Content`, 0건이고 `hasNext`가 거짓이면 `Empty`다. `NotificationRow`가 서버 `typeLabel`·`targetName`·썸네일·경과 문구를 그린다.
5. 목록 끝에 닿으면 `NotificationScreen`이 `ReachedEnd`를 보낸다. `NotificationViewModel`은 `hasNext`이고 받는 중이 아닐 때만 다음 번호를 부르고, 받은 묶음을 `items` 뒤에 잇는다. 이미 그린 행은 다시 계산하지 않는다.
6. 추가 묶음이 실패하면 `appendError`만 서고 `NotificationListFooter`가 재시도 버튼을 그린다. `RetryAppend`는 같은 번호를 다시 부른다. 첫 묶음이 실패하면 `phase = Error`가 되어 `NotificationErrorContent`가 서고, `NotificationRoute`가 리프별 문구를 스낵바로 띄운다. `Retry`는 처음부터 다시 세운다.
7. 다른 탭에 갔다 돌아오면 `navigateToTab`의 `restoreState`가 백스택과 ViewModel을 되살린다. 다시 들어온 `Load`는 첫 묶음 요청 여부로 걸러져 재조회하지 않으므로 스크롤 위치와 목록이 그대로다.

**US2. 알림 클릭 후 대상 화면 이동**

1. 행을 누르면 `NotificationRow`의 클릭이 `NotificationClicked(id)`로 들어온다. 자물쇠가 걸려 있으면 버린다.
2. `NotificationViewModel`이 보관한 도메인 목록에서 그 알림을 찾아 `ResolveNotificationDestinationUseCase`에 넘긴다. 대상이 `Pin(pinId)`이면 `PlaceDetail`, `Room(roomId)`이면 `RoomDetail`이다. 대상의 생사도 표시 기준 방도 묻지 않는다.
3. 자물쇠를 걸고 `NavigateToPlaceDetail(pinId)` 또는 `NavigateToRoomDetail(roomId)`를 보낸다. `NotificationRoute`가 `notificationGraph`의 콜백으로 올린다.
4. `MainNavHost`가 장소면 `PlaceDetailRequestHolder`에 `(pinId, NOTIFICATION)`을, 방이면 `RoomDetailRequestHolder`에 `roomId`를 남기고 `navigateToTab(MainTab.SAVED)`로 옮긴다. 저장 탭이 요청을 읽어 그 핀의 방 지도 위에 장소 상세를, 또는 방 상세를 연다. 바텀 바는 몰입 화면 규칙으로 감춰진다.
5. 이후의 나가기는 저장 탭 화면의 규칙대로다. 사용자가 `알림` 탭을 다시 누르면 목록이 직전 위치로 되살아나고, `Load`가 자물쇠를 풀어 같은 알림을 다시 누를 수 있다.

**US3. 저장 오류 안내 확인**

1. 저장 오류 행을 누르면 UseCase가 `SaveErrorGuide`를 내고, `NotificationViewModel`이 `NavigateToSaveErrorGuide`를 보낸다.
2. `NotificationRoute`가 `onNavigateToSaveErrorGuide`를 부르고, `notificationGraph`가 `navController.navigate(SaveErrorGuide)` 뒤에 `SaveErrorGuideDismisser`를 붙인다. 같은 그래프 안이라 바텀 바가 남고 `알림` 탭이 선택된 채다.
3. `SaveErrorGuideScreen`이 일러스트, `확인해주세요`, 3줄 안내를 그린다.
4. 상단 뒤로가기는 `popBackStackIfResumed`로, 시스템 뒤로가기는 기본 목적지 pop으로 목록에 돌아온다. 감시자는 목록으로 돌아온 것을 보고 스스로 떨어진다.
5. 안내 화면에서 다른 탭으로 갔다가 `알림`으로 돌아오면 복원된 `SaveErrorGuide`가 현재 목적지가 되는 순간 감시자가 pop해 목록을 보인다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-11-22T08:44:21.777Z(목록) · 2026-11-22T08:44:26.276Z(펼침) | 꾹(GGUK) API 1.0.0 | `GET /api/v1/notifications` bB_listNotifications |

계약의 본문은 `contracts/`에 있다. 서버 엔드포인트는 [notification-api.md](./contracts/notification-api.md), 도메인 표면은 [notification-repository.md](./contracts/notification-repository.md), 모듈 표면과 화면의 상태·이벤트는 [notification-ui.md](./contracts/notification-ui.md)가 다룬다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
