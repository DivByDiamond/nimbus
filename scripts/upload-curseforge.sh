#!/usr/bin/env bash
# Upload every Nimbus jar in the given folders to CurseForge, one file per Minecraft version and loader.
# Usage: CURSEFORGE_TOKEN=<upload token> CHANGELOG=<markdown> upload-curseforge.sh <dir>...
#   DRY_RUN=1     resolve the version ids, print what would be sent and upload nothing
#   RELEASE_TYPE  release (default), beta or alpha
# The token comes from https://authors.curseforge.com/#/settings/api-tokens
set -euo pipefail

(($#)) || { echo "usage: upload-curseforge.sh <dir with jars>..." >&2; exit 1; }
# The slug "nimbus" belongs to another CurseForge project, so the project is addressed by its id.
project=${CURSEFORGE_PROJECT_ID:-1886322}
release_type=${RELEASE_TYPE:-release}
changelog=${CHANGELOG:-See https://github.com/DivByDiamond/nimbus/blob/master/CHANGELOG.md}
: "${CURSEFORGE_TOKEN:?set CURSEFORGE_TOKEN to a CurseForge upload token}"
api=https://minecraft.curseforge.com/api

# The token goes through a config on stdin so it never shows up in the process list.
cf() {
    curl -sS --fail-with-body -K - "$@" <<<"header = \"X-Api-Token: $CURSEFORGE_TOKEN\""
}

shopt -s nullglob
jars=()
for dir in "$@"; do
    for jar in "$dir"/nimbus-*.jar; do
        [[ $jar == *-sources.jar ]] || jars+=("$jar")
    done
done
((${#jars[@]})) || { echo "no jars in $*" >&2; exit 1; }

# A name like "1.21.1" is listed under several version types (plugins, addons, mods), so send ids.
versions=$(cf "$api/game/versions")
types=$(cf "$api/game/version-types")
version_id() { # <version type slug prefix> <version name>
    jq -en --slurpfile v <(printf %s "$versions") --slurpfile t <(printf %s "$types") --arg slug "$1" --arg name "$2" \
        '[$t[0][] | select(.slug | startswith($slug)) | .id] as $ids
         | first($v[0][] | select(.name == $name and (.gameVersionTypeID | IN($ids[])))) | .id' ||
        { echo "CurseForge has no $1 version named $2" >&2; return 1; }
}

for jar in "${jars[@]}"; do
    # nimbus-<version>+mc<minecraft>-<loader>.jar
    [[ $(basename "$jar") =~ ^nimbus-(.+)\+mc([0-9.]+)-(fabric|neoforge|forge)\.jar$ ]] ||
        { echo "unexpected jar name: $jar" >&2; exit 1; }
    version=${BASH_REMATCH[1]} mc=${BASH_REMATCH[2]}
    if [[ ${BASH_REMATCH[3]} == fabric ]]; then
        loader=Fabric relations='{"projects":[{"slug":"fabric-api","type":"requiredDependency"}]}'
    elif [[ ${BASH_REMATCH[3]} == neoforge ]]; then
        loader=NeoForge relations=null
    else
        loader=Forge relations=null
    fi
    java_version=21
    if [[ -f gradle/versions/$mc.properties ]]; then
        java_version=$(sed -n 's/^java_version=//p' "gradle/versions/$mc.properties")
    elif [[ ${mc%%.*} -ge 26 ]]; then
        java_version=25
    fi
    [[ -n $java_version ]] || { echo "cannot determine the Java version for $mc" >&2; exit 1; }
    mc_id=$(version_id minecraft- "$mc")
    loader_id=$(version_id modloader "$loader")
    java_id=$(version_id java "Java $java_version")
    client_id=$(version_id environment Client)
    metadata=$(jq -nc --arg name "Nimbus $version ($loader $mc)" --arg log "$changelog" --arg type "$release_type" \
        --argjson ids "[$mc_id,$loader_id,$java_id,$client_id]" --argjson relations "$relations" \
        '{displayName: $name, changelog: $log, changelogType: "markdown", releaseType: $type,
          gameVersions: $ids} + if $relations then {relations: $relations} else {} end')
    echo "==> $(basename "$jar")"
    if [[ -n ${DRY_RUN:-} ]]; then
        echo "$metadata"
        continue
    fi
    response=$(cf --form-string "metadata=$metadata" -F "file=@$jar" \
        "$api/projects/$project/upload-file") ||
        { echo "upload failed: $response" >&2; exit 1; }
    echo "    file id $(jq -r .id <<<"$response")"
done
