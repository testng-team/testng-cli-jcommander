#!/usr/bin/env bash
# Tells whether Maven Central holds a version of testng-cli-jcommander.
#
#   central.sh published VERSION   prints true or false, as the Central Portal answers
#   central.sh wait VERSION        waits until the public repository serves the version
#
# An answer that says neither yes nor no (network, credentials, server) is tried again, then fails:
# it never counts as "not published". `published` reads NEXUS_USERNAME and NEXUS_PASSWORD.
set -euo pipefail

COMMAND="${1:?command}"
VERSION="${2:?version}"
ARTIFACT=testng-cli-jcommander
PORTAL="${CENTRAL_PORTAL:-https://central.sonatype.com}"
REPOSITORY="${CENTRAL_REPOSITORY:-https://repo1.maven.org/maven2}"
RETRY_DELAY="${CENTRAL_RETRY_DELAY:-20}"
BODY="$(mktemp)"
trap 'rm -f "$BODY"' EXIT

# Prints the HTTP status, or 000 when there was no answer.
status() {
  curl -sS --max-time 30 -o "$BODY" -w '%{http_code}' "$@" || true
}

case "$COMMAND" in
  published)
    # The endpoint that the Central Maven plugin uses. The Portal knows a version as soon as it is
    # published, before the public repository serves it.
    TOKEN="$(printf '%s:%s' "$NEXUS_USERNAME" "$NEXUS_PASSWORD" | base64 | tr -d '\n')"
    URL="$PORTAL/api/v1/publisher/published?namespace=org.testng&name=$ARTIFACT&version=$VERSION"
    for attempt in 1 2 3 4 5; do
      # The header goes through standard input, so that the token is not in the process list.
      CODE="$(status -H @- "$URL" <<<"Authorization: Bearer $TOKEN")"
      if [ "$CODE" = 200 ]; then
        case "$(jq -r .published "$BODY" 2>/dev/null)" in
          true) echo true; exit 0 ;;
          false) echo false; exit 0 ;;
        esac
      fi
      echo "Attempt $attempt: the Central Portal answered $CODE" >&2
      sleep "$RETRY_DELAY"
    done
    echo "::error::Cannot tell whether Maven Central holds $VERSION" >&2
    exit 1
    ;;
  wait)
    URL="$REPOSITORY/org/testng/$ARTIFACT/$VERSION/$ARTIFACT-$VERSION"
    # 90 times 20 seconds: half an hour.
    for attempt in $(seq "${CENTRAL_WAIT_ATTEMPTS:-90}"); do
      POM="$(status -I "$URL.pom")"
      JAR="$(status -I "$URL.jar")"
      if [ "$POM" = 200 ] && [ "$JAR" = 200 ]; then
        echo "Maven Central serves $VERSION"
        exit 0
      fi
      echo "Attempt $attempt: pom $POM, jar $JAR"
      sleep "$RETRY_DELAY"
    done
    echo "::error::Maven Central does not serve $VERSION yet. Run again later with resumeTag=v$VERSION" >&2
    exit 1
    ;;
  *)
    echo "Unknown command $COMMAND" >&2
    exit 2
    ;;
esac
