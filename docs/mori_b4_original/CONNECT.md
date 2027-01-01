# 모리 B4 | 안티그래비티 연결 명세

## 1. 기존 코드 먼저 파악

대상은 기존 런처의 홈 안이며 앱 위에 뜨는 플로팅 창이 아니다. 기존 위젯 등록·Grid/Workspace·페이지 상태 저장·잠금 제스처·편집 모드의 경로를 확인한다. 홈 프로젝트가 네이티브가 아니면 현재 엔진의 Android Platform View 경계부터 찾는다. 기존 음성 제어기, 키·권한 처리, 스피커 출력 경로, 검색·캘린더 함수와 상태 스트림을 찾는다. 이름은 가정하지 않는다.

### 설치 구조

- android/java/dev/mori/b4/ → 실제 홈 모듈의 src/main/java/dev/mori/b4/
- android/assets/mori_b4/ → 같은 모듈의 src/main/assets/mori_b4/
- 자산 이름·경로·크기·대소문자를 유지한다. 중복 패키지 또는 동명 자산이 있으면 기존 것을 덮지 말고 새 이름으로 분리한다.
- 앱에 넣지 않는 것: ZIP, docs, checks, 지시문, 기존 무음 영상과 B4 HTML. 네이티브 코드에 별도 라이브러리나 셰이더 빌드 도구가 필요하지 않다. PNG는 res/drawable에 넣지 않는다. 밀도에 따른 자동 변환을 막기 위함이다.
- 런처 컴포넌트의 단일 인스턴스만 생성한다. 등록 유형 ID 예: mori_b4. 기존 런처의 위치·크기·페이지·선택값 저장 규칙을 따른다. 기본 비율은 너비:높이 3:4, 추천 첫 크기는 144×192dp 전후 또는 그리드 대응 크기. 최소 120×160dp를 목표로 한다. 카드에 맞춰 3:4 영역이 들어가도록 하고 남는 공간은 호스트에서 최소화한다. 화면 전체를 터치 레이어로 쓰지 않는다.
- 실시간 반응을 위해 홈이 직접 가진 자식 뷰를 사용한다. 별도 프로세스 RemoteViews로 이 클래스를 노출하지 않는다. 투명 오버레이·접근성 서비스·화면 캡처·백그라운드 마이크를 추가하지 않는다.

## 2. 호스트 연결

아래 Java 예제에서 대문자로 시작하는 Mori 타입은 제공한 실제 클래스다. host 또는 owner, 스케줄러·음성 플레이어의 이름은 **예시**이므로 저장소의 실제 구현으로 매핑한다. 이 예제는 추가 앱의 진입점이 아니다.

~~~java
import dev.mori.b4.MoriWidget;
import dev.mori.b4.MoriMotion;
import dev.mori.b4.MoriTurn;

// UI thread: 권한과 세션을 소유하는 런처 화면의 context 사용
MoriWidget card = new MoriWidget(activity);
card.setActions(new MoriWidget.Actions() {
    @Override public void onConversationToggle() {
        // 상태를 위젯 안에서 추측하지 말고 현재 공유 제어기에 명령 하나만 보낸다.
        host.requestCharacterVoiceToggle();
    }
    @Override public void onMotionAvailable(boolean ready) {
        // false면 카드가 원본 정지 초상을 자체 표시한다. 음성은 그대로 유지한다.
        // 여기에 음성 연결이나 녹음 시작 코드를 넣지 않는다.
    }
});
card.setReducedMotion(false);     // OS/런처의 동작 줄이기 설정에 연결
card.setMouthStrength(1.0f);      // 0.5~1.2, 첫 실기기 테스트는 1.0
// 실제 컨테이너가 자식 추가/위치·크기 조절을 맡는다.
homeSlot.addView(card);
card.setHomeActive(true);         // 반드시 현재 사용자가 보고 있는 홈 페이지에서만
card.showState(MoriMotion.Mode.IDLE, false);
~~~

Compose에서는 AndroidView의 factory에서 한 번 생성, update에서 변경된 상태만 적용, DisposableEffect/적절한 onRelease에서 구독 해제와 dispose를 수행한다. recomposition 때마다 위젯이나 세션을 만들지 않는다. 편집 모드에서는 card.setEditing(true)를 호출하고 편집 호스트가 드래그·리사이즈·삭제를 담당한다. 롱프레스 진입은 부모에서 우선 처리하거나 card.setOnLongClickListener로 기존 편집 명령 하나에 연결한다. 부모가 가로 스와이프를 가져갈 때 ACTION_CANCEL을 전달한다. 부모의 홈 전역 잠금·더블탭 분기는 모리 영역을 제외한다. 기존 런처가 포인터를 전부 가로채면 먼저 hit test를 고친다.

**모리 안쪽:** MoriWidget이 플랫폼 GestureDetector의 쌍 판정을 사용하고, 두 번째 손을 뗄 때 이동·취소·긴 누름을 확인한 뒤 performClick → Actions를 딱 한 번 호출한다. 별도 Compose 더블탭 처리기를 동시에 붙이지 않는다. TalkBack/키보드 활성화는 접근성 클릭으로 같은 명령을 호출한다. 보이는 별도 접근성 메뉴에서도 ‘대화 시작’ 또는 ‘대화 종료’를 제공한다.

**홈 빈 곳:** 설정 키 예시 mori.emptyHomeDoubleTap=false. 사용자가 명시적으로 기능을 고른 경우, 모리가 현재 페이지에 보이고 편집/잠금 상태가 아니며 두 탭이 모두 홈이 판정한 빈 곳일 때만 기존 홈 제스처에서 동일 host 명령을 호출한다. 아이콘·위젯·독·폴더·검색 위의 탭은 절대 훔치지 않는다. 기존 잠금과 동시에 실행하지 않는다. 모리가 없으면 기존 제스처로 복귀한다.

## 3. 단일 대화 세션

상태의 소유자는 기존 캐릭터 대화 제어기다. 위젯은 표시와 입력만 담당한다. UI 명령은 main에서 직렬화한다. 플래그나 generation ID로 권한·연결·응답의 늦은 콜백을 검증한다. OFF/키 없음은 설정 안내만, 권한은 사용자가 시작을 요청한 뒤 기존 경로에서만 받는다. 설정만 다녀왔다고 녹음을 시작하지 않는다.

| 실제 사건 | 카드 표시와 동작 |
|---|---|
| 사용자 시작 전 | IDLE. 음성 연결·녹음 없음. 눈 깜빡임과 고개만 작게 |
| 연결 요청 | CONNECTING. 중복 시작 금지. 더블탭 시 취소 |
| 사용자의 발화 차례 | LISTENING. 마이크 실제 가동 여부는 별도 인자로 전달. 입은 닫힘 |
| 모델 대기/기존 도구 실행 | THINKING. 답변이 버퍼에 도착했다고 입을 열지 않음 |
| 실제 출력 재생 | SPEAKING + 해당 MoriTurn. 마이크가 동시 가동 중이면 계속 표시 |
| 음성 출력 한 턴 소진 | setReply(null) 후 기존 서비스 상태에 따라 듣기 또는 대기. 대화 전체를 끊지 않음 |
| 끼어들기 | 기존 플레이어의 중단·버퍼 처리를 따름. 즉각 turn.cancel(), 해당 응답만 해제, 늦은 이벤트 무시 |
| 두 번째 더블탭 / 사용자가 종료 | 진행 중 요청 취소 → 기존 세션·마이크·출력 종료 → IDLE. 연결 중 재탭도 종료 |
| 실패·권한 거절 | 실제 녹음 정리 후 ERROR, 재시도·설정 안내. 무한 재연결 금지 |

카드 UI의 실제 호출은 card.showState(MoriMotion.Mode.LISTENING, isRecording) 등이다. 음성 출력과 동시에 마이크가 열릴 수 있으므로 녹음 표시는 Mode가 아니라 실제 캡처 상태로 전달한다. 에러 팝업에 API 키, 원시 응답, 일정 원문을 노출하지 않는다. 기존 Gemini Live 공급자나 사용자가 선택한 다른 공급자를 몰래 전환하지 마라. 결제·보안 정책과 인증 경로는 건드리지 않는다.

## 4. 출력 음성 연결: 실행할 부분

**가장 중요한 원칙:** 모리는 볼륨을 보고 입을 벌리는 동영상을 틀지 않는다. 기존 출력의 저역·중역·고역·에너지를 짧은 구간별로 읽고 실제 재생 위치에 해당하는 입술/턱 제어값을 계산한다. 발음 인식기가 아니다. 출력 소리가 없으면 발화하지 않는다.

1. 최종 디코딩·리샘플·효과 처리 후 실제 플레이어 입력 포맷을 확인한다. 사용자의 마이크, 오디오 수신 이벤트, 텍스트 자막, 음악 위젯 오디오를 연결하면 안 된다. 실제 출력이 PCM16 모노/스테레오인 경우 아래 코드를 사용한다. 샘플레이트를 추측하지 않는다.
2. 앱에 이미 있는 1개 출력 writer에서만, 기존 write가 양수를 반환한 후 정확히 수락된 구간을 전달한다. 아래의 코드에 write 자체는 없다. 새 쓰기·녹음·재생기를 만들지 않는다. 분석은 출력 경로를 차단하지 않아야 한다. 고우선순위 콜백에서 비용이 문제가 되면 작은 풀을 쓰는 비차단 단일 분석기와 실제 프레임 인덱스를 같이 사용한다. 누락 시 해당 시각을 보존하거나 그 턴 모션만 중단한다. 앱에서 재사용하는 버퍼를 비동기 소비자에게 그대로 넘기지 않는다.
3. 재생 커서는 턴의 첫 출력 샘플 기준 상대 프레임이다. 1 frame=채널당 1 sample. 네트워크 수신 바이트 수, 재생 대기 큐 길이, 벽시계, 글자 수로 대체하면 안 된다. 플레이어·프레임의 소유권은 기존 런처에 둔다.

~~~java
// 응답 한 번에 하나. 스레드 간 전달은 기존 직렬 이벤트/안전한 참조를 쓴다.
MoriTurn turn = new MoriTurn(actualOutputSampleRateHz, actualChannelCount);
// 현재 세션 ID·턴 ID 일치가 확인된 경우에만 main에 게시:
card.setReply(turn);

// original write()가 받아들인 정확한 구간만. 다음 중 하나만 사용한다.
// byte[]: little-endian PCM16. offset, accepted 모두 바이트 수.
if (acceptedBytes > 0) turn.acceptBytes(bytes, originalOffset, acceptedBytes);
// 또는 short[]: offset, accepted 모두 short 개수. stereo면 frame 수의 2배.
// if (acceptedShorts > 0) turn.acceptShorts(shorts, originalShortOffset, acceptedShorts);

// 오디오 소유자: 기존 재생 위치 이벤트나 16~33ms 위치 샘플링. UI/GL에서 player 접근 금지.
turn.present(playedFramesRelativeToThisReply, actuallyPlaying);
// 실제 재생이 시작되면 UI:
card.showState(MoriMotion.Mode.SPEAKING, isRecording);

// 마지막 write 후 (아직 스피커 버퍼가 비었다는 뜻이 아님):
turn.endOfWrites();
// 재생 소진 뒤 해당 응답 ID가 최신인 경우에만 UI:
card.setReply(null);
card.showState(MoriMotion.Mode.LISTENING, isRecording);
~~~

### AudioTrack 직접 쓰기 경로

호스트가 상대 재생 프레임을 이미 제공하면 위 present만 사용한다. 대안으로, 같은 streaming AudioTrack의 연속 프레임 기준을 알고 있을 때만 아래 어댑터를 대신 쓴다.

~~~java
// 최초 write 이전. 두 값은 같은 트랙 세대의 누적 frame, 바이트도 ms도 아님.
turn.bindTrack(extendedPlaybackHeadNow, firstWrittenFrameOfThisReply);
// 이후 플레이어 소유 스레드에서만. 취소·해제 시 이 샘플러도 같이 제거한다.
turn.tickTrack(track.getPlaybackHeadPosition(),
               track.getPlayState() == android.media.AudioTrack.PLAYSTATE_PLAYING);
~~~

처음부터 텅 빈 새 트랙이 확실한 경우만 두 기준점이 모두 0이다. 예를 들어 이전 답변까지 쓰기 성공한 프레임이 48,000, 현재 헤드가 45,600이면 bindTrack(45600L,48000L)이다. 남은 2,400프레임이 끝나기 전에는 새 입모양을 쓰지 않는다. 이전 응답이 끝나기 전에 새 응답이 미리 써지면 별도 MoriTurn에 분석하되, setReply는 재생 경계를 넘을 때 수행한다. 기존 응답이 말하는 동안 교체하면 이전 입이 먼저 닫힌다. flush/stop/재생기 교체·seek·사용자 끼어들기 시에는 이전 turn.cancel() 후 새 기준을 설정한다. tickTrack과 present를 중복 호출하지 않는다. 장치의 실제 지연을 반영하는 신뢰도 높은 플레이아웃 시계가 있다면 present 방식을 권장한다.

**오류 회피:** PCM16 형식이 아니면 현 플레이어를 바꾸지 않는다. Float/ByteBuffer는 재생에 영향 없는 읽기 전용 복제 뷰와 사전 할당 버퍼를 사용하여 같은 시간축의 분석용 신호만 변환한다. 오디오 출력 샘플에 접근할 수 없는 WebRTC/외부 앱이라면 재생측에서 지원하는 수단을 조사하고, 경로가 없으면 기존 대화와 대기 표정만 유지한다. 어떤 형식도 지원한다고 단정하지 않는다. 파일 저장이나 루프백 녹음을 새로 추가하지 않는다.

## 5. 수명과 성능

- visibleHome = 실제 홈 전면 + 해당 페이지가 보임 + 미잠금 + 화면 켜짐 + 위젯 배치. 홈 페이지 변경, 앱서랍/폴더, 화면 꺼짐, 편집 중에는 호스트가 상태를 명시한다. 권한 팝업이 잠깐 뜰 때의 포커스 손실과 실제 이탈을 구분한다.
- 화면이 가려지면 소유한 세션 및 마이크는 **호스트가** 중지하고 녹음이 멈췄는지 확인한 뒤 setHomeActive(false)를 호출한다. 이 메서드는 렌더와 시각 정보만 끄며 마이크를 직접 제어할 수 없다. 다시 보이면 setHomeActive(true)만 하고 음성은 재개하지 않는다. 영구 삭제 시 관찰자·재생 샘플러를 먼저 해제한 후 dispose(). View 분리 후 다시 붙였을 때에도 가시성을 새로 전달한다.
- 렌더러는 배경 스레드에서만 PNG를 해독한다. 탭·GL 생성·오디오·네트워크를 서로 기다리게 만들지 말 것. 중앙 초상은 약 19MiB의 RGBA 원본 텍스처 + 디코드·화면 버퍼가 필요하다. 한 번에 한 장면만 활성화하고 실제 기기 메모리를 측정한다.
- 렌더링 실패 시 중립 이미지와 두 번 탭 콜백을 사용한다. 앱의 하드웨어 가속이 완전히 꺼져 있거나 TextureView가 부적합하면 host가 별도의 정지 ImageView로 전환하고 동일한 제스처 정책을 쓴다. 모든 폰에서 정상 구동된다고 가정하지 않는다.
- 홈이 유지되어야 한다. 백그라운드 수신, 잠금 중 사용, 마이크용 새 서비스, API 키 전달, 새로운 권한과 서버, 자동 유료 호출은 범위에서 제외한다.

## 6. 참조 문서
- [Android App widgets: gesture limitations](https://developer.android.com/develop/ui/views/appwidgets/overview#gestures) · [GestureDetector](https://developer.android.com/reference/android/view/GestureDetector.OnDoubleTapListener)
- [TextureView](https://developer.android.com/reference/android/view/TextureView) · [SurfaceTexture lifecycle](https://developer.android.com/reference/android/view/TextureView.SurfaceTextureListener) · [EGL14](https://developer.android.com/reference/android/opengl/EGL14)
- [AudioTrack playback cursor](https://developer.android.com/reference/android/media/AudioTrack#getPlaybackHeadPosition())
