#!/usr/bin/env bash
set -euo pipefail

base=${CAMPUS_SOURCE_ROOT:-/srv/campus/releases/167079a/source}
node=/opt/campus-node/bin/node
java_bin=/usr/bin/java
module=$1
cd "/srv/campus/data/$module"
args=()
case "$module" in
  gateway) exec "$node" "$base/deploy/public-gateway.mjs" ;;
  m08-gateway) exec "$node" "$base/module8/deploy/gateway.mjs" ;;
  auth) target="$base/backend/target" ;;
  m02)
    target="$base/module02/source/backend/target"
    args+=(--spring.web.resources.static-locations="file:$base/module02/source/frontend/dist/")
    ;;
  m03)
    target="$base/module3/backend/target"
    args+=(--spring.web.resources.static-locations="file:$base/module3/frontend/dist/")
    ;;
  m04) target="$base/module4/source/backend/target" ;;
  m05)
    target="$base/module05/source/backend/target"
    args+=(--spring.profiles.active=campus)
    ;;
  m06) target="$base/module06/source/backend/target" ;;
  m07)
    target="$base/module7/第7组_交付包/backend/target"
    args+=(--spring.profiles.active=integrated --spring.sql.init.mode=never)
    args+=(--spring.web.resources.static-locations="file:$base/module7/第7组_交付包/frontend/dist/")
    ;;
  m09) target="$base/module9/backend/target" ;;
  m10) target="$base/module10/source/backend/target" ;;
  m11) target="$base/module11/source/backend/target" ;;
  m12)
    target="$base/module12/source/backend/target"
    args+=(--spring.profiles.active=campus)
    ;;
  m13)
    target="$base/module13/source/backend/target"
    java_bin=${M13_JAVA_BIN:-$java_bin}
    args+=(--spring.profiles.active=campus)
    ;;
  m14) target="$base/module14/source/backend/target" ;;
  m15) target="$base/modules/m15/backend/target" ;;
  m08-0[0-5])
    for candidate in "$base/module8/subsystem-$(cut -d- -f2 <<< "$module")-"*; do
      target="$candidate/backend/target"
    done
    port=$((8080 + 10#$(cut -d- -f2 <<< "$module")))
    export SERVER_PORT=$port PORT=$port
    ;;
  *) exit 2 ;;
esac
shopt -s nullglob
jars=("$target"/*.jar)
if (( ${#jars[@]} != 1 )); then
  printf 'Expected a single runnable JAR under %s\n' "$target" >&2
  exit 1
fi
exec "$java_bin" -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -Xms48m -Xmx256m -Duser.timezone=Asia/Shanghai \
  -jar "${jars[0]}" --server.address=127.0.0.1 "${args[@]}"
