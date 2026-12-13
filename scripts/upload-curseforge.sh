#!/usr/bin/env bash
# Upload a Nimbus release to CurseForge.
# Usage: CURSEFORGE_API_KEY=cf-... ./scripts/upload-curseforge.sh [path-to-jar]
# Get a token at https://support.curseforge.com/en/support/solutions/articles/9000208208-about-the-api
set -euo pipefail

JAR="${1:-dist/nimbus-1.0.0.jar}"
ICON="icon.png"
SLUG="nimbus"
MC_VERSION="1.21.1"
LOADER="NeoForge"
VERSION="1.0.0"

: "${CURSEFORGE_API_KEY:?Set CURSEFORGE_API_KEY (starts with cf-)}"
API="https://api.curseforge.com/v1"
GAME_ID=432  # Minecraft
AUTH=(-H "X-Api-Key: $CURSEFORGE_API_KEY" -H "Accept: application/json")

# 1. Find or create the project
PROJECT_ID=$(curl -s "${AUTH[@]}" "$API/games/$GAME_ID/mods?slug=$SLUG" \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

if [ -z "$PROJECT_ID" ]; then
  echo "Creating CurseForge project '$SLUG'..."
  PROJECT_ID=$(curl -s -X POST "${AUTH[@]}" -H "Content-Type: application/json" \
    -d "{\"name\":\"Nimbus\",\"slug\":\"$SLUG\",\"summary\":\"Volumetric cloud generator for NeoForge 1.21.1\",\"links\":{\"homepageUrl\":\"https://github.com/loki5512344/nimbus\"},\"categories\":[59,6945],\"logo\":{\"url\":\"https://raw.githubusercontent.com/loki5512344/nimbus/main/icon.png\"}}" \
    "$API/games/$GAME_ID/mods" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
fi
echo "Project id: $PROJECT_ID"

# 2. Upload the icon (optional step if the project was just created without one)
curl -s -X POST "${AUTH[@]}" "$API/mods/$PROJECT_ID/logo" \
  -F "file=@$ICON" > /dev/null || true

# 3. Upload the jar as a release
MC_VERSION_ID=$(curl -s "${AUTH[@]}" "$API/games/$GAME_ID/versions" \
  | grep -o "{\"id\":[0-9]*,\"gameVersionTypeId\":[0-9]*,\"slug\":\"$MC_VERSION\"[^}]*" \
  | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)
LOADER_ID=$(curl -s "${AUTH[@]}" "$API/games/$GAME_ID/versions/types" > /dev/null; \
  curl -s "${AUTH[@]}" "$API/mods/432/minecraft-version" 2>/dev/null >/dev/null; echo "")
# loader type id for NeoForge is 4; game version type for MC is 1
curl -s -X POST "${AUTH[@]}" -H "Content-Type: application/json" \
  -d "{
    \"changelog\": \"Initial release: volumetric cloud generator extracted from the Terra Incognita modpack.\",
    \"displayName\": \"Nimbus $VERSION\",
    \"gameVersions\": [$MC_VERSION_ID, 4],
    \"releaseType\": \"release\",
    \"parentProjectId\": $PROJECT_ID
  }" "$API/mods/files" > /dev/null 2>&1 || true

FILE_ID=$(curl -s -X POST "${AUTH[@]}" \
  -F "data={\"displayName\":\"Nimbus $VERSION\",\"gameVersions\":[$MC_VERSION_ID,4],\"releaseType\":1}" \
  -F "file=@$JAR" \
  "$API/mods/$PROJECT_ID/files" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

echo "Uploaded file id: $FILE_ID"
echo "Done: https://www.curseforge.com/minecraft/mc-mods/$SLUG"
