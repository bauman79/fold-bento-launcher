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

---

## v4.2.0 장기 기억 · 카메라 보기

**장기 기억 (`ConversationMemoryStore.kt`)**
- 자동 삭제와 개수 제한이 없다. 삭제는 사용자의 말이나 설정 화면에서만 한다. AI가 전체 삭제를 시도하면 사용자의 다음 대답이 있어야 실행된다.
- 프롬프트에는 기억할 사실과 최근 12턴만 넣고, 그 밖의 기억은 `manage_memory`의 `search`로 찾는다.
- 저장 위치는 `noBackupFilesDir`이다. 앱을 삭제하거나 폰을 바꾸면 사라진다. 읽을 수 없는 파일은 `.damaged`로 따로 보관한다.

**카메라 보기 (`LookCamera.kt`, `CameraXLookCamera.kt`, `MoriCameraOverlay.kt`)**
- 켜는 주체는 사용자(버튼, "나 봐줘", "이거 봐줘")뿐이다. AI는 `camera_look`으로 제안만 한다.
- 대화 종료, 홈 화면 이탈, 모리 카드가 화면에서 사라짐, 60초 침묵, 카메라 오류 때 꺼진다.
- 프레임은 파일·로그·기억에 저장하지 않는다. 카메라를 켠 턴은 사용자의 말만 기억하고 AI가 본 내용은 저장하지 않는다.
- Gemini는 `realtimeInput.video`(JPEG), OpenAI는 `input_image`로 보낸다. 형식은 두 회사 공식 SDK 소스로 확인했고 **실제 서버 연결은 미확인**이다.
- OpenAI 연결은 종료된 베타 형식에서 정식(GA) 형식으로 바꿨고 기본 모델은 `gpt-realtime-2.1`이다. **실제 연결 미확인**.

**실기기에서 확인할 것**
1. 펼친 화면과 커버 화면에서 "나 보기"가 사용자를 향한 카메라를 여는지. 아니면 카드의 "다른 카메라"로 바꾼다(화면별로 기억됨).
2. 사진 방향(위아래·좌우)이 맞는지, 5분 사용 시 발열과 끊김이 없는지.
3. 접기·펴기, 다른 앱으로 이동, 화면 끄기, 다른 앱의 카메라 사용 때 꺼지는지.

### v4.2.0 웃음 얼굴
- 뺨 채널(15번)의 `2..3`은 `face.png`의 웃는 얼굴 전체로 넘어가는 정도입니다(윙크가 깜빡임 채널을 쓰는 방식과 같음). `0..1`은 기존 뺨이고 채널 수는 26개 그대로입니다.
- 눈이나 입만 따로 붙이면 다른 사람처럼 보이므로 얼굴 전체를 함께 바꿉니다. 말하는 중에는 나오지 않고, 말이 끝난 뒤 웃습니다.

## v4.3.0 심플모드 · 위젯 접기

- 심플모드의 음악 칸은 앱 이름과 재생 여부만 보여 줍니다. 곡 제목은 알림 접근 권한이 있어야 알 수 있어 넣지 않았습니다.
- 날씨는 실제로 받은 값만 표시하고, 받기 전에는 비워 둡니다.
- 심플모드는 `LauncherState.simpleMode`에만 저장되며 기존 블록과 탭은 건드리지 않습니다.
- 접힌 두 위젯이 한 줄에 있을 때 음성 메모 녹음 중 옆 위젯을 열면 녹음이 멈춥니다.
- 실제 폰에서 확인할 것: 접고 펼칠 때 화면 전환, 홈 버튼으로 앱서랍 닫힘, 길게 눌러 화면 고르기, 전화·메시지·카메라 기본 앱 열기, 모리 대화 시작과 닫기, 일정 승인 카드

## v4.3.1 눈꺼풀

- 실제 폰(새벽 4:59)에서 밤 표정의 눈이 찌그러져 보인 문제입니다. `mori.frag`의 눈꺼풀 곡선이 `neutral.png`의 실제 가장자리보다 4~8px 위에 있었습니다.
- `upL/upR/loL/loR`은 `neutral.png`에서 잰 두 눈의 가장자리입니다. 사진을 바꾸면 다시 재야 합니다.
- 계속 유지하는 눈꺼풀 값은 0.28 이하로 둡니다. 0.35~0.85는 깜빡임처럼 지나가는 움직임에만 씁니다.

## v4.3.1 목소리 미리듣기
- 목소리 목록은 `voice/VoiceCatalog.kt` 한 곳에서만 관리한다. 화면 두 곳(위젯 편집, 음성 설정)은 `VoicePicker`를 같이 쓴다.
- `VoicePreviewer`는 사용자 키로 짧은 실시간 세션을 한 번 열어 문장 하나를 읽히고 `cacheDir/voice_preview`에 저장한다. 대화가 시작되면 먼저 멈춘다.
- 실기기 확인 필요: 30개 목소리가 모두 현재 모델에서 소리가 나는지, 첫 재생까지 걸리는 시간.

## v4.4.0 캐릭터와 표정
- 실제 폰에서 확인할 것: 표정이 바뀔 때 끊김이 없는지, 오래 켜 두었을 때 발열, 캐릭터를 바꿀 때 카드가 잠깐 정지 사진으로 보인 뒤 움직이는지.
- `mood.f16`을 올리지 못하는 기기에서는 기존과 같이 정지 사진으로 대체되고 대화는 계속됩니다.

## v4.5.1 위젯 옮기기 · 백업 · 절전

- `WidgetDragState`(`ui/WidgetDrag.kt`)가 편집 모드의 이동을 맡는다. 드래그 중에는 배치 데이터를 바꾸지 않는다. 바꾸면 기준점이 움직여 카드가 손가락에서 튄다. 놓는 순간 `dropWidget`을 한 번 부른다.
- 순서를 바꾸는 편집 버튼은 `drag.rearrange { }` 안에서 불러야 카드가 미끄러지듯 움직인다.
- 접은 화면은 `column`과 관계없이 한 줄 목록이고, 펼친 화면만 두 열이다.
- `SafeTextFile`: `.bak`은 이전 정상본, `.damaged`는 읽지 못한 원본이다.
- `LockedBackup`: PBKDF2-HMAC-SHA256 310,000회, AES-256-GCM. 비밀번호를 잊으면 복구할 방법이 없다.
- 새 폰에서는 시스템 위젯과 고른 사진을 다시 연결해야 한다.

## v4.6.0 설정 목록 · 화면별 탭

- 설정은 별도 창이 아니라 홈과 같은 창 위에 그린다(`settings/SettingsScreen.kt`). 그래서 '화면 모양'에서 실제 홈이 바로 바뀌어 보인다. 심플모드에서는 뒤의 홈이 바뀌지 않으므로 보여주지 않는다.
- `DashboardTab.onlyOn`이 비어 있으면 두 화면에 모두 나오고, 값이 있으면 그 화면에만 나온다.
- 기억의 '함께'는 `fact`이거나 `who`가 없는 항목이다. AI에 전달하는 기준(`knownTo`)과 같아야 한다.
- 실제 폰에서 확인할 것: 설정을 여닫는 움직임, 키보드가 입력칸을 가리는지, 설정을 연 채로 접거나 펼칠 때, 모리가 움직이는 동안의 끊김.
