# 기기 · TTS · 음성 API 확인 노트

이 문서는 **직접 확인한 사실**과 **미확인(실기기/라이브 API 확인 필요)** 항목을 구분해 기록합니다. 추측을 사실처럼 적지 않습니다.

---

## 1. 테스트 기기 및 OS

| 항목 | 상태 | 내용 |
|---|---|---|
| 기기 모델 | 사용자 언급 | Galaxy Z Fold8 (`arm64-v8a`, 커버/메인 펼침 전환 환경) |
| Android / One UI 정확한 버전 | **미확인** | 이 작업 환경에는 실기기가 연결되어 있지 않아 정확한 빌드 번호는 미확인 |
| `minSdk` / `targetSdk` | 직접 확인됨 | `minSdk = 29`, `targetSdk = 35` (`app/build.gradle.kts`) |
| GL 렌더러 실기기 동작 | **미확인** | 원본 패키지 검증은 Mesa OpenGL ES 3.2(llvmpipe) 및 Chromium WebGL 2에서 수행됨 ([checks/RESULTS.md](../checks/RESULTS.md)) |

---

## 2. 한국어 TTS 엔진 및 `onRangeStart`

| 항목 | 상태 | 내용 |
|---|---|---|
| 코드에서 사용하는 TTS | 직접 확인됨 | `android.speech.tts.TextToSpeech` + `engine.setLanguage(Locale.KOREAN)` (`VoiceAudioIO.kt`) |
| 사용자 폰에 설정된 기본 TTS 엔진 | **미확인** | 삼성 TTS / Google 음성 서비스 중 어느 것이 선택·다운로드되어 있는지 미확인 |
| 현재 로컬 음성 재생 경로 | 직접 확인됨 | `engine.synthesizeToFile(text, null, tmpWav, synthUid)` → `decodeWavToPcm16Mono24k` → `playbackPump` → `MoriTurn` (실패 시 `engine.speak` 직접 폴백) |
| `UtteranceProgressListener.onRangeStart` 사용 여부 | 직접 확인됨 | **현재 코드에서 미사용** (`onStart` / `onDone` / `onError`만 오버라이드) |
| 실기기에서 `onRangeStart` 실제 호출 여부 | **미확인** | `synthesizeToFile` 경로에서는 재생 시점과 합성 시점이 다르므로, `onRangeStart`를 쓸 경우 실기기 TTS 엔진별 호출 여부와 오프셋 정확도 테스트가 필요함 |

---

## 3. `gemini-live-1` 및 `NON_BLOCKING` 도구 지원

| 항목 | 상태 | 내용 |
|---|---|---|
| 현재 코드의 모델 ID | 직접 확인됨 | `VoiceProvider.GEMINI_LIVE.defaultModel = "gemini-live-1"` (`VoiceModels.kt`) |
| 현재 도구 선언 방식 | 직접 확인됨 | `RealtimeVoiceClients.kt`에서 `tools[].functionDeclarations`에 `name`, `description`, `parameters`만 전송 (`behavior` 필드 미포함) |
| `gemini-live-1`의 `NON_BLOCKING` 도구 지원 여부 | **미확인** | 이 환경에서 라이브 API 호출 테스트를 수행하지 못함. 구현 전 실제 Gemini Live WebSocket 세션에서 `behavior: "NON_BLOCKING"` 수락/거절 여부 및 오류 응답을 확인하고, 거절 시 일반 선언으로 자동 폴백하는 방어 코드를 권장함 |

---

## 4. 알려진 문제 및 설계상 제약

1. **모리 B4 입모양 한계 (직접 확인됨)**
   - `MoriTurn`은 PCM16 에너지·대역 4개 값만 사용하므로 한국어 양순음(ㅁ/ㅂ/ㅍ)에서 입술이 완전히 닫히지 않거나 작은 소리에서 흐릿하게 움직일 수 있음.
2. **모리 B4 손 제스처 불가 (직접 확인됨)**
   - `neutral.png` 1장 기반 2.5D 셰이더 변형이므로 얼굴·고개·어깨·시선 제스처는 가능하나, 손 흔들기·가리키기 같은 손 동작은 별도 에셋 없이 구현할 수 없음.
3. **로컬 TTS 음질 (직접 확인됨)**
   - `loudkit`은 한국어 미지원·Android 공식 SDK 없음·모바일 CPU 속도 부담으로 미도입. 현재는 Android 기본 TTS 엔진 품질을 따름.
4. **로컬 AI 모델별 카메라 입력 (일반 사실 / 실기기 속도 미확인)**
   - `.gguf`(EXAONE, HyperCLOVA X)는 텍스트 전용. Gemma 3n(`.task`)의 온디바이스 이미지 입력 속도는 **미확인**.
5. **원본 B4 검증 범위 (직접 확인됨)**
   - `MotionChecks.java` PASS 25는 JVM 합성 노이즈 기반 계약 테스트이며, 실제 Android `GestureDetector` 판정·`TextureView` 드라이버·오디오 출력 지연은 실기기 QA([docs/mori_b4_original/QA.md](mori_b4_original/QA.md))가 필요함.
