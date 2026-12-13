#!/usr/bin/env bash
# Upload a Nimbus release to CurseForge (Core API v1).
# Usage:
#   CURSEFORGE_API_KEY=<your-token> ./scripts/upload-curseforge.sh [path-to-jar]
# Get a token: https://support.curseforge.com/en/support/solutions/articles/9000208208-about-the-api
set -euo pipefail

JAR="${1:-dist/nimbus-1.0.0.jar}"
ICON="${ICON:-icon.png}"
SLUG="nimbus"
NAME="Nimbus"
VERSION="1.0.0"
MC_VERSION="1.21.1"
LOADER_SLUG="neoforge"
GAME_ID=432            # Minecraft
SECTION_ID=6           # mc-mods
CATEGORY_SLUGS="cosmetic misc"   # resolved by slug below
REPO_URL="https://github.com/DivByDiamond/nimbus"

: "${CURSEFORGE_API_KEY:?Set CURSEFORGE_API_KEY to your CurseForge API token}"
API="https://api.curseforge.com/v1"
AUTH=(-H "X-Api-Key: $CURSEFORGE_API_KEY" -H "Accept: application/json")

[ -f "$JAR" ] || { echo "jar not found: $JAR" >&2; exit 1; }

jq_get() { grep -o "\"$1\":[0-9]*" | head -1 | cut -d: -f2; }

echo "==> Checking token"
code=$(curl -s -o /tmp/cf-check.json -w "%{http_code}" "${AUTH[@]}" "$API/mods/search?gameId=$GAME_ID&slug=$SLUG"); echo "    token check: HTTP $code"; [ "$code" = "200" ] || { head -c 200 /tmp/cf-check.json; echo; echo "token rejected or API unreachable" >&2; exit 1; } || { echo "token rejected or API unreachable" >&2; exit 1; }

echo "==> Resolving game version $MC_VERSION and loader $LOADER_SLUG"
VERSION_ID=$(curl -sf "${AUTH[@]}" "$API/games/$GAME_ID/versions" \
  | tr ',' '\n' | grep -B0 -A0 "\"slug\":\"$MC_VERSION\"" >/dev/null && \
  curl -sf "${AUTH[@]}" "$API/games/$GAME_ID/versions" \
  | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{const a=JSON.parse(d).data;const v=a.find(x=>x.slug==="'"$MC_VERSION"'");console.log(v?v.id:"")})')
LOADER_ID=$(curl -sf "${AUTH[@]}" "$API/games/$GAME_ID/modloadercategories" \
  | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{const a=JSON.parse(d).data;const v=a.find(x=>x.slug==="'"$LOADER_SLUG"'");console.log(v?v.id:"")})')
echo "    mc version id=$VERSION_ID loader id=$LOADER_ID"

echo "==> Resolving categories"
CAT_IDS=$(for c in $CATEGORY_SLUGS; do
  curl -sf "${AUTH[@]}" "$API/games/$GAME_ID/categories?sectionId=$SECTION_ID" \
    | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{const a=JSON.parse(d).data;const v=a.find(x=>x.slug==="'"$c"'");if(v)console.log(v.id)})'
done | paste -sd, -)
echo "    category ids=$CAT_IDS"

echo "==> Finding or creating project '$SLUG'"
PROJECT_ID=$(curl -sf "${AUTH[@]}" "$API/games/$GAME_ID/mods?slug=$SLUG" \
  | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>{const a=JSON.parse(d).data;console.log(a.length?a[0].id:"")})')
if [ -z "$PROJECT_ID" ]; then
  PROJECT_ID=$(curl -sf -X POST "${AUTH[@]}" -H "Content-Type: application/json" \
    -d "{\"name\":\"$NAME\",\"slug\":\"$SLUG\",\"summary\":\"Volumetric cloud generator: replaces vanilla clouds with generated cumulus, altocumulus and cirrus bands\",\"links\":{\"homepageUrl\":\"$REPO_URL\",\"sourceUrl\":\"$REPO_URL\",\"issuesUrl\":\"$REPO_URL/issues\"},\"categories\":[$CAT_IDS],\"licenseId\":8109}" \
    "$API/games/$GAME_ID/mods" | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>console.log(JSON.parse(d).data.id))')
  echo "    created project id=$PROJECT_ID"
else
  echo "    existing project id=$PROJECT_ID"
fi

if [ -f "$ICON" ]; then
  echo "==> Uploading logo"
  curl -sf -X POST "${AUTH[@]}" -F "file=@$ICON" "$API/mods/$PROJECT_ID/logo" > /dev/null
fi

echo "==> Uploading $JAR as version $VERSION"
FILE_ID=$(curl -sf -X POST "${AUTH[@]}" \
  -F "data={\"displayName\":\"Nimbus $VERSION\",\"changelog\":\"Initial release: volumetric cloud generator extracted from the Terra Incognita modpack. Requires NeoForge 21.1.x on Minecraft 1.21.1.\",\"gameVersions\":[$VERSION_ID,$LOADER_ID],\"releaseType\":1,\"isMarkedForDistribution\":true}" \
  -F "file=@$JAR" \
  "$API/mods/$PROJECT_ID/files" | node -e 'let d="";process.stdin.on("data",c=>d+=c).on("end",()=>console.log(JSON.parse(d).data.id))')

echo "==> Done. File id: $FILE_ID"
echo "    https://www.curseforge.com/minecraft/mc-mods/$SLUG"
