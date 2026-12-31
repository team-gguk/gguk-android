# 글자 수를 세는 함수는 `:core:common:kotlin`에 하나만 두고, `MinoTextArea`의 입력 차단은 고를 수 있게 한다

- **상태**: Accepted
- **작성일**: 2026-12-31
- **작성자**: Jaesung Lee

## 컨텍스트

[글자 수 ADR](2026-08-25-grapheme-count-for-text-input.md)은 `MinoTextArea`의 상한과 카운터를 grapheme cluster로 세기로 하고, 세는 함수를 `:core:design-system`에 `internal`로 두었다. 두 번째 사용처가 생기면 자리를 다시 판정하기로 했다.

공동방 폼이 그 두 번째 사용처다. 방 설명이 30자를 넘으면 입력을 막지 않고 오류로 알리며 저장 버튼도 막는다. 그래서 두 가지가 맞지 않게 됐다.

- **판정하는 자리**: 버튼의 활성은 화면 밖에서 정하므로 `:core:domain`도 글자 수를 세야 한다. 도메인은 디자인 시스템도 `android.icu`도 볼 수 없다.
- **입력 차단**: `MinoTextArea`는 언제나 초과 입력을 되돌려 `31/30`을 보일 수 없다.

## 결정

**`graphemeLength()`를 `:core:common:kotlin`의 `util`로 옮기고 `java.text.BreakIterator`로 구현한다.** 카운터, 입력 차단, 도메인의 판정이 이 함수 하나를 쓴다. `:core:design-system`은 `:core:common:kotlin`에 의존한다.

**`MinoTextArea`에 `enforceMaxLength: Boolean = true`를 더한다.** `false`면 초과 입력을 막지 않고 접근성의 최대 길이도 알리지 않는다. 기본값이 `true`라 기존 호출부는 그대로다.

[글자 수 ADR](2026-08-25-grapheme-count-for-text-input.md)은 유효하다. 세는 단위는 바꾸지 않으며, 이 ADR은 그 문서가 적은 함수의 자리와 구현, 언제나 차단하던 동작을 대신한다.

## 근거

- **세는 함수가 둘이면 화면이 스스로 모순된다.** 카운터와 판정이 다르게 세면 `30/30`인데 오류인 화면이 생긴다.
- **`java.text`는 순수 Kotlin 모듈에서 쓸 수 있다.** Android에서는 같은 클래스가 ICU로 동작하고, JVM은 JDK 20부터 grapheme cluster로 센다. 빌드 JDK가 [21로 고정](2026-09-15-build-jvm-temurin-21-vendor-pinned.md)돼 있어 단위 테스트의 결과를 믿을 수 있다.
- **차단할지는 화면의 요구다.** 코멘트 입력은 막고 공동방 폼은 오류로 알린다. 컴포넌트가 한쪽을 정할 수 없다.

## 결과

- 앞선 ADR이 후속 과제로 남긴 검증 공백이 풀린다. `GraphemeLengthTest`가 JVM에서 이모지 묶음, 국기, 결합 문자를 확인한다.
- JDK 20보다 낮은 JVM으로 테스트를 돌리면 이모지 묶음을 나눠 세어 실패한다.
- 앱은 OS의 ICU로 세므로, 기기보다 새로 나온 이모지 묶음은 기기마다 다르게 셀 수 있다.
- `enforceMaxLength = false`인 화면은 초과를 직접 판정해 오류로 알려야 한다.

## 고려한 대안

**1. 도메인에서 `length`로 센다** — 이모지가 있으면 카운터와 어긋난다.

**2. `MinoTextArea`가 초과 여부를 콜백으로 올린다** — 입력 규칙이 UI 컴포넌트에 있게 되고 ViewModel 테스트로 볼 수 없다.

**3. 모든 화면에서 차단을 없앤다** — 코멘트 입력의 동작까지 바뀐다.

**4. 함수를 두 모듈에 각각 둔다** — 한쪽만 고쳐질 때 어긋나고, `android.icu`와 `java.text`의 차이도 그대로 드러난다.
