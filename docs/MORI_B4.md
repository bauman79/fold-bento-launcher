# 모리 B4 (Mori B4) 기술 명세

이 문서는 `app/src/main/java/dev/mori/b4/` 및 `app/src/main/assets/mori_b4/`의 실제 소스코드(`MoriGl.java`, `MoriMotion.java`, `MoriTurn.java`, `mori.frag`, `motion.f32`)를 기준으로 정리했습니다.

원본 B4 패키지 문서는 아래에 그대로 보관되어 있습니다.
- [docs/mori_b4_original/START_HERE.md](mori_b4_original/START_HERE.md)
- [docs/mori_b4_original/CONNECT.md](mori_b4_original/CONNECT.md)
- [docs/mori_b4_original/QA.md](mori_b4_original/QA.md)

---

## 1. 에셋 파일 (`app/src/main/assets/mori_b4/`)

| 파일 | 셰이더 uniform | 해상도 / 크기 | 역할 |
|---|---|---|---|
| `neutral.png` | `base` (texture unit 0) | `1031 × 1526` (2,668,085 B) | **기본 초상 이미지** (얼굴·상반신·배경 원본). `MoriGl.java`가 `1031×1526` 정확 일치를 검증함. |
| `face.png` | `ex` (texture unit 1) | `1536 × 1024` (2,460,267 B) | **표정 아틀라스**: 감은 눈꺼풀(blink) 영역 + 웃는 치아(upper/lower smile enamel) 아틀라스. |
| `lips.png` | `srcLip` (texture unit 2) | `1536 × 1024` (2,524,879 B) | **입 내부 아틀라스**: 입속 깊이·혀 영역 + 아래 치아(lower teeth) 아틀라스. |
| `motion.f32` | (CPU에서 읽어 `state[26]`에 보간) | `74,880 B` (`720 × 26 × 4`) | 12초(60fps × 720프레임) 반복 대기 동작 트랙. |
| `mori.vert` | — | `146 B` | 전체화면 삼각형 버텍스 셰이더. |
| `mori.frag` | — | `13,344 B` | 26채널(`uniform float state[26]`) 기반 GLSL ES 3.00 변형 셰이더. |

> 주의: `MoriGl.java`는 `GLUtils.texImage2D`로 **상단 행 우선(뒤집지 않음)**으로 업로드합니다. PNG를 `res/drawable`로 옮기면 밀도 스케일이 걸려 깨지므로 반드시 `assets/mori_b4/`에 그대로 둡니다.

---

## 2. `motion.f32` 바이너리 형식

- 엔디안: **little-endian `float32`**
- 구조: `[N = 720][C = 26]` 행 우선(row-major) 배열, 총 `18,720`개 float (`74,880` 바이트)
- 검증 조건 (`MoriMotion` 생성자):
  - `bytes.length == 4 * 720 * 26`
  - 모든 값 `abs(v) < 1024f` (NaN / Inf 방지)
- 재생 방식: `(elapsed * 60) % 720` 위치에서 인접 프레임 선형 보간 (12초 루프)
- 원칙: **무음 참조 트랙의 입 움직임을 발화 루프로 직접 재생하지 않습니다.** `IDLE`/`LISTENING`/`THINKING`에서는 `gap(ch[16])`과 `jaw(ch[25])`가 반드시 `0`입니다.

---

## 3. `state[26]` 채널별 의미와 안전 범위

`mori.frag`의 `struct P` 순서와 정확히 일치합니다.
`motion.f32` 실측 범위는 `app/src/main/assets/mori_b4/motion.f32`의 720프레임 전체에서 직접 계산한 값입니다.

| # | 이름 | 역할 (`mori.frag`) | `motion.f32` 실측 범위 | `MoriMotion.java` 현재 처리 / 안전 범위 |
|---|---|---|---|---|
| 0 | `yaw` | 고개 좌우 회전 (원근/음영 포함) | `-0.1841 ~ +0.1772` | 루프값 × `g` (`reduce` 시 `0`) |
| 1 | `pitch` | 고개 상하 끄덕임 | `-0.0588 ~ +0.1302` | 루프값 × `g` + 강조/듣기/끄덕임 보정 |
| 2 | `tilt` | 고개 기울임(갸웃) | `-0.1649 ~ +0.1461` | 루프값 × `g` + `ponderTilt` |
| 3 | `x` | 머리 수평 이동(px) | `-19.9980 ~ +16.9998` | 루프값 × `g` |
| 4 | `y` | 머리 수직 이동(px) | `-4.3000 ~ +14.9951` | 루프값 × `g` + 강조/끄덕임 보정 |
| 5 | `body` | 상체 좌우 흔들림 | `-12.2676 ~ +8.9574` | 루프값 × `g` |
| 6 | `lift` | 어깨/상체 들썩임 | `-0.6900 ~ +0.6900` | 루프값 × `g` |
| 7 | `breath` | 호흡(흉부 확장·상하) | `-0.9293 ~ +1.0489` | 루프값 × `g` |
| 8 | `hair` | 머리카락 끝 잔움직임 | `-5.5856 ~ +5.8285` | 루프값 × `g` |
| 9 | `gazeX` | 시선 좌우(눈동자 이동) | `-6.2999 ~ +8.1200` | `reduce` 시 `0`, 그 외 `0.57*p[9] + 2.4*ponder` |
| 10 | `gazeY` | 시선 상하(눈동자/눈꺼풀 연동) | `-1.8990 ~ +1.4000` | `reduce` 시 `0`, 그 외 `0.6*p[10] + 0.8*ponder` |
| 11 | `blink` | 눈 깜빡임 (`0`=열림, `1`=감김) | `0.0000 ~ 1.0000` | `reduce` 시 `0`, `0..1` 범위 |
| 12 | `raise` | 양 눈썹 올림 | `-0.2089 ~ +0.8511` | `reduce` 시 `0`, 그 외 `0.44*p[12] + 0.54*emphasis + 0.22*listen + 0.14*ponder` |
| 13 | `browDelta` | 좌우 눈썹 비대칭 | `-0.5599 ~ +0.5000` | `reduce` 시 `0`, 그 외 `0.46*p[13]` |
| 14 | `wide` | 눈 크게 뜨기 | `-0.0499 ~ +0.8799` | `reduce` 시 `0`, 그 외 `0.34*p[14]` |
| 15 | `cheek` | 볼 올림(웃음 연동) | `0.0000 ~ 0.9767` | `0.85*smile + 0.16*wide` |
| 16 | `gap` | **입술 벌어짐(px)** | `0.0000 ~ 22.5456` | **`0 ~ 22.3f`** (`MotionChecks`: `max ∈ [4, 22.31f]`, 무음·비발화 시 `0`) |
| 17 | `spread` | 입 가로 폭 확장/축소(px) | `-4.0753 ~ +4.0072` | `3.25*wide - 4.35*round - 0.3*air` |
| 18 | `purse` | 입 오므림(ㅗ/ㅜ) | `0.0000 ~ 0.7855` | `round` (감쇠된 저역 비율) |
| 19 | `smile` | 미소(입꼬리·볼 연동) | `0.0003 ~ 0.9783` | `reduce` 시 `0`, 그 외 `0.16*p[19] + 0.082*slow + 0.105*listen` |
| 20 | `liftLip` | 윗입술 들어올림 | `-0.5352 ~ +4.1631` | `1.9*wide + open*0.091 - 1.42*round` |
| 21 | `press` | 입술 다물기/압박 | `0.0000 ~ 0.8006` | `0.6*air*(1-pulse)` |
| 22 | `teeth` | 윗니 노출 강도 | `0.2464 ~ 1.0000` | `1 - 0.68*round` |
| 23 | `tongue` | 혀 위치 보정 | `0.0000 ~ 0.8249` | `0.26*pulse + 0.32*air` |
| 24 | `asym` | 입꼬리 좌우 비대칭 | `-0.3791 ~ +1.0396` | `(reduce ? 0 : 0.14*p[24]) + 0.10*wide` |
| 25 | `jaw` | **턱 힌지 이동(px)** (`gap`과 분리) | `0.0000 ~ 9.7627` | **`0 ~ 9.4f`** (`MotionChecks`: `jaw ∈ (1, 9.41f]`, 무음·비발화 시 `0`) |

---

## 4. `MoriTurn` 현재 동작 요약

- 입력: 실제 재생 중인 PCM16 모노/스테레오(8–192 kHz, 런처 기본 `24kHz mono`).
- 저장: 10ms 윈도우별 4개 양자화 값(`strength`, `round`, `wide`, `hiss`)만 `AtomicLongArray(2048)`(~20.48초 순환 버퍼)에 저장. PCM 원본은 보관하지 않음.
- 오프셋 보정: `setSyncOffsetMs(-80..200)` 지원.
- 안전 장치: `AudioTrack` 헤드 역행, 정렬 불일치 쓰기, 커서 정지(120ms 초과) 시 시각 탭만 취소하며 오디오 재생은 건드리지 않음.
