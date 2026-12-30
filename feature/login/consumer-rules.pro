# 카카오 SDK(v2-auth·v2-common)는 enum 상수 이름으로 필드를 찾아 @SerialName을 읽는다
# (GenericEnumSerializer, Prompt, ClientError). 필드 이름이 바뀌면 인증 요청과 오류 해석이 깨진다.
# SDK가 규칙을 번들하지 않아 카카오 공식 가이드의 규칙을 둔다.
-keep class com.kakao.sdk.**.model.* { <fields>; }

# 카카오 SDK가 끌어오는 Retrofit 2.9.0은 서비스 메서드의 반환 타입(Call<T>)에서 제네릭을 리플렉션으로 읽는다.
# R8 full mode는 keep되지 않은 타입의 제네릭 시그니처를 지우는데, 2.9.0이 번들한 규칙에는 이 항목이 없다.
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>
