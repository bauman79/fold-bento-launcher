# Fold Bento Launcher — 개발 · 빌드 · 배포 안내

이 문서는 **다른 AI / 개발자가 GitHub `main` 브랜치에서 소스 수정과 테스트만 수행**하고, 서명·빌드·배포는 별도 서명 환경에서 진행하기 위한 기준 문서입니다.

- 저장소: `https://github.com/bauman79/fold-bento-launcher` (**공개 저장소**)
- 앱 ID: `com.personal.foldbento`
- 현재 버전: `versionCode = 59`, `versionName = "4.11.0"` (`app/build.gradle.kts`)
- 대상 기기: Galaxy Z Fold8 (`arm64-v8a`, `minSdk = 29`, `targetSdk = 35`)

> [!CAUTION]
> **공개 저장소입니다.** 다음 항목은 절대 커밋하지 마세요.
> `signing/`, `*.jks`, `*.keystore`, `keystore.properties`, `releases/`, `*.apk`, `*.aab`, API 키, 비밀번호, 사용자 개인정보/대화 기록.

---

## 1. 역할 분담

| 역할 | 담당 | 수행 작업 |
|---|---|---|
| **소스 수정 · 테스트** | 외부 AI / 개발자 | `main` 브랜치에서 코드 수정, JUnit 단위 테스트, `checks/MotionChecks.java` 실행, `main` 푸시. **APK 빌드·서명·GitHub Release 생성 금지.** |
| **서명 · 빌드 · 배포** | 서명 키 보유 환경 | `main` 최신 코드 pull → `versionCode`/`versionName` 확인 및 증가 → 전체 테스트 → Release APK 서명 빌드(`CN=FoldBento Personal`) → `apk-releases` 브랜치 업로드 → GitHub Release 생성 |

---

## 2. 전체 프로젝트 구조

```text
fold-bento-launcher/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── assets/scenery/          # 3D 풍경 7곳의 입체 모형 (tools/diorama 로 만듦)
│       │   ├── assets/samurai/          # 사무라이 자세 그림 31장 (tools/samurai 로 만듦)
│       │   ├── assets/mori_b4/          # neutral.png, face.png, lips.png, motion.f32, mori.vert, mori.frag, turns.webp/f16 · hand.webp (tools/mori 로 만듦)
│       │   └── java/
│       │       ├── com/personal/foldbento/
│       │       │   ├── MainActivity.kt          # 홈 루트 화면, 벤토 그리드, 시트/배너 연결
│       │       │   ├── companion/               # 로봇/고양이/사무라이 컴패니언 엔진 및 물리/렌더링
│       │       │   ├── data/                    # 앱 저장소, 날씨, 환율, 인앱 업데이터, 한글 검색
│       │       │   ├── model/                   # LauncherState, DashboardBlock, BlockType 등 모델
│       │       │   ├── scenery/                 # 3D 풍경 날씨 위젯: 지역→모형, 시간·날씨→빛과 비·눈, OpenGL ES 3.0
│       │       │   ├── settings/                # 설정 목록과 주제별 화면
│       │       │   ├── simple/                  # 심플모드(하루·조각·한마디) 화면, 일정 문장, 앱서랍
│       │       │   ├── theme/                   # Bauman/Matrix 테마 및 컬러 시스템
│       │       │   ├── ui/                      # 위젯 UI, 앱 서랍, 위젯 추가·편집 창, ViewModel
│       │       │   ├── voice/                   # Gemini Live/OpenAI Realtime/로컬 AI, TTS, 메모리, 모리 카드
│       │       │   └── widget/                  # Android AppWidget 호스트 매니저
│       │       └── dev/mori/b4/                 # 모리 B4 OpenGL ES 3.0 위젯 (Java 5개)
│       │           ├── MoriWidget.java          # TextureView 기반 위젯, 수명주기, 더블탭 연결
│       │           ├── MoriGl.java              # EGL14 / GLES30 셰이더·텍스처 업로더
│       │           ├── MoriMotion.java          # 26채널 포즈/표정/입모양 계산
│       │           ├── MoriTurn.java            # PCM16 에너지·대역 기반 립싱크 큐
│       │           └── MoriTapGate.java         # 더블탭 판정 가드
│       └── test/java/com/personal/foldbento/    # JUnit 단위 테스트 (178개 테스트)
├── tools/                               # 앱에 들어가지 않는 제작 도구 (Python): 3D 모형, 사무라이 그림 오리기, 모리의 고개·손 사진
├── checks/
│   ├── MotionChecks.java                # 모리 B4 JVM 계약 검사 원본 (PASS 25)
│   ├── Run.txt                          # 원본 패키지 제작 시 실행 기록 (Java + Mesa GL)
│   └── RESULTS.md                       # 원본 검증 범위 문서
├── docs/
│   ├── DEVELOPMENT.md                   # 본 문서
│   ├── MORI_B4.md                       # 26채널, PNG 3장, motion.f32 명세
│   ├── DEVICE_NOTES.md                  # 기기/TTS/Gemini Live 확인 vs 미확인 사항
│   ├── mori_avatar_next_plan.md         # 모리 차기 업그레이드 계획서 (v4.1.0 / v4.2.0)
│   └── mori_b4_original/                # 원본 B4 START_HERE / CONNECT / QA 문서
├── gradlew / gradlew.bat / gradle/wrapper/      # Gradle 8.8 wrapper
├── build.gradle.kts / settings.gradle.kts / gradle.properties
└── token-issuer-example/
```

---

## 3. 빌드 환경 버전 (검증 환경 기준)

| 항목 | 버전 / 값 |
|---|---|
| JDK | OpenJDK `21.0.13.0.3` (소스/타깃 호환: **Java 17**, `jvmTarget = "17"`) |
| Gradle | `8.8` (`./gradlew`, `gradle-8.8-bin.zip`) |
| Android Gradle Plugin (AGP) | `8.5.2` |
| Kotlin | `2.0.21` (Compose / Serialization 플러그인 동일 버전) |
| Android `compileSdk` / `targetSdk` | `35` (`build-tools 35.0.0`, `platforms/android-35`) |
| Android `minSdk` | `29` |
| ABI | `arm64-v8a` 전용 (`jniLibs.useLegacyPackaging = true`) |
| R8 / Shrink | Release 빌드에서 `isMinifyEnabled = true`, `isShrinkResources = true` |

> 참고: AGP `8.5.2`는 `compileSdk = 34` 기준 테스트 경고 메시지를 출력하지만 `compileSdk = 35`에서 정상 빌드됩니다.

주요 의존성 (`app/build.gradle.kts`):
- Compose BOM `2024.10.01`, Material 3, Material Icons Extended, Animation
- `androidx.window:window:1.3.0`
- `org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3`
- `io.coil-kt:coil-compose:2.7.0`
- `com.squareup.okhttp3:okhttp:4.12.0`
- `com.google.mediapipe:tasks-genai:0.10.27`
- `net.ladenthin:llama-android:6.0.0`
- CameraX `1.4.2` (`camera-core`, `camera-camera2`, `camera-lifecycle`) — 모리 카메라 보기 전용, 사진·동영상 촬영 기능은 쓰지 않음
- Test: `junit:junit:4.13.2`, `org.json:json:20240303`

---

## 4. 테스트 및 빌드 명령

### 4-1. JUnit 단위 테스트 (178개 기준)
```bash
./gradlew testDebugUnitTest --no-daemon
```
(`v4.11.0` 기준 `231 tests completed, 0 failed`)

### 4-2. 모리 B4 `MotionChecks.java` JVM 계약 검사 (PASS 25 기준)
필요 파일:
- `checks/MotionChecks.java`
- `app/src/main/java/dev/mori/b4/MoriMotion.java`
- `app/src/main/java/dev/mori/b4/MoriTurn.java`
- `app/src/main/java/dev/mori/b4/MoriTapGate.java`
- `app/src/main/assets/mori_b4/motion.f32`

실행 명령:
```bash
OUT=/tmp/mori_motion_checks
rm -rf "$OUT" && mkdir -p "$OUT"
javac --release 8 -cp "$ANDROID_HOME/platforms/android-35/android.jar" -d "$OUT" \
  app/src/main/java/dev/mori/b4/MoriMotion.java \
  app/src/main/java/dev/mori/b4/MoriTurn.java \
  app/src/main/java/dev/mori/b4/MoriTapGate.java \
  app/src/main/java/dev/mori/b4/MoriLipSync.java \
  app/src/main/java/dev/mori/b4/MoriViseme.java \
  app/src/main/java/dev/mori/b4/MoriActor.java \
  app/src/main/java/dev/mori/b4/MoriEmotion.java \
  app/src/main/java/dev/mori/b4/MoriGesture.java \
  checks/MotionChecks.java checks/AvatarChecks.java
java -cp "$OUT" dev.mori.b4.MotionChecks app/src/main/assets/mori_b4/motion.f32 "$OUT/poses.json"
java -cp "$OUT" dev.mori.b4.AvatarChecks app/src/main/assets/mori_b4/motion.f32   # PASS 25
```
(이 VM에서는 `$ANDROID_HOME` 대신 `/opt/android-sdk` 경로 사용)

최근 실행 결과 (`2027-01-01`, 현재 `main` 커밋 `37ebe12` 기준):
```text
probe gap=18.525696 jaw=7.2451187 tail=0.0
...
PASS 25
```

### 4-3. Release APK 빌드 (서명 환경 전용)
```bash
./gradlew testDebugUnitTest assembleRelease --no-daemon --stacktrace
```
서명 정보는 `signing/keystore.properties` (로컬 전용, Git 미포함) 또는 환경 변수 `FOLD_KEYSTORE_PATH`, `FOLD_KEYSTORE_PASSWORD`, `FOLD_KEY_ALIAS`, `FOLD_KEY_PASSWORD`에서 읽습니다.

---

## 5. 배포 순서 (인앱 업데이터 호환)

아래 1~8단계를 `scripts/release.sh`가 한 번에 처리합니다. 서명 키가 있는 환경의 `main`에서 실행합니다.
```bash
scripts/release.sh            # 테스트·빌드·버전·서명 확인까지만, 아무것도 올리지 않음
scripts/release.sh --publish  # 확인을 통과하면 main, APK, GitHub Release까지 배포
```
새 버전은 `versionCode`/`versionName`을 올리고 `docs/release-notes/vX.Y.Z.md`를 추가한 뒤 실행합니다.

1. `app/build.gradle.kts`에서 `versionCode`(배포한 값보다 크게)와 `versionName` 증가
2. `./gradlew testDebugUnitTest assembleRelease --no-daemon --stacktrace` 통과
3. `aapt2 dump badging`으로 `versionCode`/`versionName` 확인
4. `apksigner verify --print-certs`로 서명 인증서 DN이 `CN=FoldBento Personal`인지 확인
5. 소스 변경분만 `main` 브랜치에 커밋·푸시 (APK/서명키 제외)
6. 고아 브랜치 `apk-releases`에 `FoldBentoLauncher-vX.Y.Z.apk` 추가 후 커밋·푸시
7. GitHub Release `vX.Y.Z` 생성 — 본문에 반드시 아래 형식의 줄 포함:
   ```text
   APK_URL: https://github.com/bauman79/fold-bento-launcher/raw/apk-releases/FoldBentoLauncher-vX.Y.Z.apk
   ```
   (`gh release create --notes "$(cat <<'EOF' ... EOF)"`처럼 반드시 작은따옴표 heredoc 사용)
8. `curl -sIL <APK_URL>`로 `HTTP/2 200` 확인

---

## 6. 작업 시 주의사항

- `dev.mori.b4`의 셰이더(`mori.frag`) 입력 채널 수(**26개**)와 PNG 3장(`neutral.png`, `face.png`, `lips.png`)을 임의로 변경하지 말 것.
- `app/src/main/assets/mori_b4/`의 PNG는 밀도 자동 스케일 방지를 위해 **`res/drawable/`로 옮기지 말 것**.
- `checks/`, `docs/`는 앱 APK 빌드에 포함되지 않으며 포함시키지 말 것.
- 기존 `LauncherState` 직렬화 필드를 삭제/이름 변경하면 사용자 저장 설정이 깨질 수 있으므로 신규 필드는 항상 기본값과 함께 추가할 것.
- `MotionChecks.java`의 **PASS 25**를 반드시 유지하고, 수정 사항이 있으면 검사를 추가할 것.

## 폰 정보 도구 (v4.11.0)
- `PhoneClock`(시각), `PhoneStatus`(배터리·알람·소리·인터넷·노래·걸음 수), `KoreanCalendar`(공휴일·음력)는 묻는 순간에만 읽는다. 두 온라인 AI에는 `PhoneTools.all()`로 함께 선언하고, 로컬 AI는 도구를 못 쓰므로 `handleLocalUtterance`에서 직접 답한다.
- `NowPlayingAccess`는 재생 중인 노래를 보는 데 필요한 알림 접근 권한을 위해서만 있다. 알림을 읽는 코드를 넣지 않는다.
- 공휴일 규칙이 바뀌면 `KoreanCalendar.work`를 고치고 `app/src/test/resources/korean_holidays.txt`를 새 정답표로 바꾼다. 음력 표는 2049년까지다.
