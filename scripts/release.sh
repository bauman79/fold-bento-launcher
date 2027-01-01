#!/usr/bin/env bash
# Test, build, verify and publish a release. Run on the machine that holds signing/ (never committed).
#   scripts/release.sh           everything up to a verified APK, publishes nothing
#   scripts/release.sh --publish the same, then pushes main, the APK and the GitHub Release
set -euo pipefail
cd "$(dirname "$0")/.."
REPO=bauman79/fold-bento-launcher
die() { echo "중단: $*" >&2; exit 1; }
step() { echo; echo "== $*"; }

GRADLE=app/build.gradle.kts
VER=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' $GRADLE)
CODE=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' $GRADLE)
NAME=FoldBentoLauncher-v$VER.apk
NOTES=docs/release-notes/v$VER.md
URL=https://github.com/$REPO/raw/apk-releases/$NAME

step "준비 확인: v$VER ($CODE)"
[ "$(git branch --show-current)" = main ] || die "main 브랜치에서 실행하세요."
[ -z "$(git status --porcelain)" ] || die "커밋되지 않은 변경이 있습니다."
[ -f "$NOTES" ] || die "$NOTES 가 없습니다."
[ -f signing/keystore.properties ] || [ -n "${FOLD_KEYSTORE_PATH:-}" ] || die "서명 정보가 없습니다."
if git ls-files | grep -E '(^signing/|^releases/|\.(jks|keystore|apk|aab)$|keystore\.properties$)'; then die "올리면 안 되는 파일이 Git에 있습니다."; fi
git fetch -q origin +main:refs/remotes/origin/main +apk-releases:refs/remotes/origin/apk-releases
git merge-base --is-ancestor origin/main HEAD || die "origin/main에 새 커밋이 있습니다. 먼저 git pull 하세요."
if git ls-tree --name-only origin/apk-releases | grep -qx "$NAME"; then die "$NAME 은 이미 배포되었습니다."; fi
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}
[ -d "$SDK/build-tools" ] || die "Android SDK를 찾을 수 없습니다 (ANDROID_HOME)."
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
export ANDROID_HOME=$SDK

step "테스트와 빌드"
./gradlew testDebugUnitTest assembleRelease --no-daemon --console=plain -q
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
javac --release 8 -Xlint:-options -encoding UTF-8 -d "$OUT" \
  app/src/main/java/dev/mori/b4/Mori{Motion,Turn,TapGate,LipSync,Viseme,Actor,Emotion,Gesture}.java checks/*.java
java -cp "$OUT" dev.mori.b4.MotionChecks app/src/main/assets/mori_b4/motion.f32 "$OUT/p.json" | grep -x 'PASS 25'
java -cp "$OUT" dev.mori.b4.AvatarChecks app/src/main/assets/mori_b4/motion.f32 | grep '^PASS'

step "APK 확인"
APK=app/build/outputs/apk/release/app-release.apk
[ -f "$APK" ] || die "서명된 APK가 만들어지지 않았습니다."
"$BT/aapt2" dump badging "$APK" > "$OUT/badging"
grep -q "versionCode='$CODE' versionName='$VER'" "$OUT/badging" || die "APK 버전이 다릅니다."
"$BT/apksigner" verify --print-certs "$APK" > "$OUT/certs"
grep -q 'CN=FoldBento Personal' "$OUT/certs" || die "서명 인증서가 다릅니다. 이 APK는 기존 앱 위에 설치되지 않습니다."
echo "통과: $APK"
[ "${1:-}" = --publish ] || { echo "배포하려면: scripts/release.sh --publish"; exit 0; }

step "배포"
command -v gh >/dev/null || die "gh가 필요합니다."
git push origin main
git worktree add -q --detach "$OUT/apk" origin/apk-releases
trap 'git worktree remove --force "$OUT/apk" 2>/dev/null || true; rm -rf "$OUT"' EXIT
cp "$APK" "$OUT/apk/$NAME"
git -C "$OUT/apk" add -f "$NAME"
git -C "$OUT/apk" commit -qm "Add $NAME"
git -C "$OUT/apk" push -q origin HEAD:apk-releases
for i in 1 2 3 4 5 6; do
  [ "$(curl -sIL -o /dev/null -w '%{http_code}' "$URL")" = 200 ] && break
  [ "$i" = 6 ] && die "APK 주소가 아직 열리지 않습니다: $URL (Release는 만들지 않았습니다)"
  sleep 10
done
{ cat "$NOTES"; printf '\n---\nAPK_URL: %s\n' "$URL"; } > "$OUT/notes.md"
gh release create "v$VER" --repo "$REPO" --target main --title "Fold Bento Launcher v$VER" --notes-file "$OUT/notes.md"
echo "완료: v$VER"
