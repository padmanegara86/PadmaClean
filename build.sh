#!/bin/bash
# Build APK release PadmaClean (release-signed, keystore khusus)
set -e
BASE=$HOME/workspace/padmaclean-apk
TOOL=$HOME/workspace/kingdapin-apk
export JAVA_HOME=$TOOL/jdk17
export ANDROID_HOME=$TOOL/sdk
export ANDROID_SDK_ROOT=$TOOL/sdk
export PATH=$JAVA_HOME/bin:$TOOL/gradle-8.2/bin:$PATH
# Daemon Gradle tidak bisa dipakai di VM ini (socket client-daemon rusak,
# "Unexpected type tag 109"); build in-process: tanpa org.gradle.jvmargs
# di gradle.properties + GRADLE_OPTS di sini.
export GRADLE_USER_HOME=$BASE/.gradle-home

PROXY_URL="${https_proxy:-$HTTPS_PROXY}"
PROXY_HOST=$(echo "$PROXY_URL" | sed -E 's#^https?://([^:]+):[^@]+@([^:]+):([0-9]+).*#\2#')
PROXY_PORT=$(echo "$PROXY_URL" | sed -E 's#^https?://([^:]+):[^@]+@([^:]+):([0-9]+).*#\3#')
PROXY_USER=$(echo "$PROXY_URL" | sed -E 's#^https?://([^:]+):[^@]+@.*#\1#')
PROXY_PASS=$(echo "$PROXY_URL" | sed -E 's#^https?://[^:]+:([^@]+)@.*#\1#')

PROPS="-Dhttp.proxyHost=$PROXY_HOST -Dhttp.proxyPort=$PROXY_PORT -Dhttp.proxyUser=$PROXY_USER -Dhttp.proxyPassword=$PROXY_PASS -Dhttps.proxyHost=$PROXY_HOST -Dhttps.proxyPort=$PROXY_PORT -Dhttps.proxyUser=$PROXY_USER -Dhttps.proxyPassword=$PROXY_PASS -Dhttp.nonProxyHosts=localhost|127.0.0.1 -Dhttps.nonProxyHosts=localhost|127.0.0.1"

# Proxy lewat GRADLE_OPTS + systemProp di GRADLE_USER_HOME agar autentikasi
# proxy benar-benar dikirim HTTP client Gradle (lewat -D saja koneksi di-reset proxy)
export GRADLE_OPTS="-Xmx1024m $PROPS"
mkdir -p "$GRADLE_USER_HOME"
{
  echo "systemProp.http.proxyHost=$PROXY_HOST"
  echo "systemProp.http.proxyPort=$PROXY_PORT"
  echo "systemProp.http.proxyUser=$PROXY_USER"
  echo "systemProp.http.proxyPassword=$PROXY_PASS"
  echo "systemProp.https.proxyHost=$PROXY_HOST"
  echo "systemProp.https.proxyPort=$PROXY_PORT"
  echo "systemProp.https.proxyUser=$PROXY_USER"
  echo "systemProp.https.proxyPassword=$PROXY_PASS"
  echo "systemProp.http.nonProxyHosts=localhost|127.0.0.1"
  echo "systemProp.https.nonProxyHosts=localhost|127.0.0.1"
} > "$GRADLE_USER_HOME/gradle.properties"
chmod 600 "$GRADLE_USER_HOME/gradle.properties"

cd "$BASE/project"
exec "$TOOL/gradle-8.2/bin/gradle" assembleRelease --no-daemon --max-workers=1 "$@"
