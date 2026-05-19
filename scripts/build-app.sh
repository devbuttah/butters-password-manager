#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_NAME="ButtersPasswordManager"
APP_VERSION="0.1.0"
MAIN_CLASS="com.butters.passwordmanager.App"

BUILD_DIR="$ROOT_DIR/build"
CLASSES_DIR="$BUILD_DIR/classes"
DIST_DIR="$ROOT_DIR/dist"
JAR_PATH="$DIST_DIR/butters-password-manager.jar"
MANIFEST_PATH="$BUILD_DIR/manifest.mf"
PACKAGE_INPUT_DIR="$BUILD_DIR/package-input"
SAFE_LAUNCHER_PATH="$DIST_DIR/ButtersPasswordManager"

rm -rf "$BUILD_DIR"
mkdir -p "$CLASSES_DIR" "$DIST_DIR" "$PACKAGE_INPUT_DIR"

# Compile Java sources.
javac -d "$CLASSES_DIR" $(find "$ROOT_DIR/src/main/java" -name "*.java")

# Create runnable JAR.
printf 'Main-Class: %s\n' "$MAIN_CLASS" > "$MANIFEST_PATH"
jar --create --file "$JAR_PATH" --manifest "$MANIFEST_PATH" -C "$CLASSES_DIR" .

echo "Built runnable JAR: $JAR_PATH"
echo "Run it with: java -jar $JAR_PATH"

# Build native app image when jpackage is available.
if command -v jpackage >/dev/null 2>&1; then
  APP_IMAGE_DEST="$DIST_DIR/app-image"
  rm -rf "$APP_IMAGE_DEST"
  cp "$JAR_PATH" "$PACKAGE_INPUT_DIR/"

  jpackage \
    --type app-image \
    --name "$APP_NAME" \
    --app-version "$APP_VERSION" \
    --input "$PACKAGE_INPUT_DIR" \
    --main-jar "$(basename "$JAR_PATH")" \
    --main-class "$MAIN_CLASS" \
    --dest "$APP_IMAGE_DEST"

  echo "Built app image: $APP_IMAGE_DEST/$APP_NAME"
  echo "Launch binary: $APP_IMAGE_DEST/$APP_NAME/bin/$APP_NAME"
else
  echo "jpackage not found; skipped native app-image build."
fi

cat > "$SAFE_LAUNCHER_PATH" <<'EOF'
#!/usr/bin/env bash
set -euo pipefail

SELF_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
APP_ROOT="$SELF_DIR/app-image/ButtersPasswordManager"
JAR_PATH="$SELF_DIR/butters-password-manager.jar"

if [[ ! -f "$JAR_PATH" ]]; then
  echo "Error: runnable JAR not found at $JAR_PATH" >&2
  exit 1
fi

if [[ -x "$APP_ROOT/lib/runtime/bin/java" ]]; then
  exec "$APP_ROOT/lib/runtime/bin/java" -jar "$JAR_PATH"
fi

exec java -jar "$JAR_PATH"
EOF

chmod +x "$SAFE_LAUNCHER_PATH"
echo "Built safe launcher: $SAFE_LAUNCHER_PATH"
