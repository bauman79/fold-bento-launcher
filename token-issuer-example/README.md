# Fold Bento Ephemeral Token-Issuer Example

현재 Fold Bento 앱(`v2.8.0`)은 **개인 단독 사용(BYOK: 사용자 본인 API 키 입력)**을 기본으로 동작합니다.
향후 이 런처를 **다수 사용자에게 배포**할 때는 앱에 장기 API 키를 넣지 않고, 이 예제처럼 서버에서 **짧은 수명의 임시(Ephemeral) 토큰**만 발급해 클라이언트에 전달하는 구조를 권장합니다.

## 포함된 보안 장치
- **호출자 인증**: `Authorization: Bearer <APP_CLIENT_SECRET>` 검증 (운영 시 사용자 로그인 JWT 등으로 교체)
- **제공사·모델·음성 화이트리스트**: `gpt-realtime`, `gemini-live-1` 및 지원 음성 외 요청 거부
- **요청 속도 제한(Rate Limit)**: IP당 분당 12회 제한
- **짧은 만료(TTL)**: OpenAI Realtime 60초 / Gemini Live 1회 사용·1분 세션 시작 제한
- **로그 마스킹**: 원본 API 키와 발급 토큰은 로그에 절대 출력하지 않음

## 로컬 실행 예시 (Node.js 22+, 추가 패키지 설치 불필요)
```bash
APP_CLIENT_SECRET="replace-with-random-secret" \
OPENAI_API_KEY="your-openai-key" \
GEMINI_API_KEY="your-gemini-key" \
node server.mjs
```

## 테스트 호출 예시
```bash
curl -X POST http://127.0.0.1:8787/v1/voice/token \
  -H "Authorization: Bearer replace-with-random-secret" \
  -H "Content-Type: application/json" \
  -d '{"provider":"openai_realtime","model":"gpt-realtime","voice":"marin"}'
```
