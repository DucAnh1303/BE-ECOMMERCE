#!/usr/bin/env bash
# ──────────────────────────────────────────────────────────────────────────────
# Quản lý vòng đời từng service ShopDA (dùng cho Jenkins hoặc chạy tay).
#
# Mỗi service được cô lập trong thư mục riêng $SHOPDA_DEPLOY_DIR/<service>/:
#   app.jar       jar đang chạy (copy từ build, nên build lại không ảnh hưởng process đang chạy)
#   app.pid       pid của process
#   console.log   stdout/stderr của lần chạy gần nhất
#   service.env   biến môi trường riêng của service, ví dụ DB_PASSWORD=... (mẫu: ci/env/<service>.env.example)
# Biến môi trường dùng chung cho mọi service: $SHOPDA_DEPLOY_DIR/common.env (mẫu: ci/env/common.env.example).
# Service chạy với SPRING_PROFILES_ACTIVE=prod (mặc định) nên secrets bắt buộc phải có trong các file này.
#
# Cách dùng:
#   ci/scripts/service.sh restart <service> <path/to/app.jar>
#   ci/scripts/service.sh start|stop|logs <service>
#   ci/scripts/service.sh status [service]
#   ci/scripts/service.sh check-infra
# service: gateway | auth | product | order | notice
# ──────────────────────────────────────────────────────────────────────────────
set -euo pipefail

DEPLOY_ROOT="${SHOPDA_DEPLOY_DIR:-$HOME/shopda-deploy}"
START_TIMEOUT="${START_TIMEOUT:-180}"
STOP_TIMEOUT="${STOP_TIMEOUT:-30}"
ALL_SERVICES="auth product order notice gateway"

die() { echo "❌ $*" >&2; exit 1; }

usage() {
  sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'
  exit 2
}

# Gán SVC_DIR (thư mục source), SVC_PORT, SVC_HOME, PID_FILE, JAR cho service
resolve() {
  case "${1:-}" in
    gateway) SVC_DIR=gateway;            SVC_PORT=8080 ;;
    auth)    SVC_DIR=be_service_auth;    SVC_PORT=8089 ;;
    product) SVC_DIR=be_service_product; SVC_PORT=8088 ;;
    order)   SVC_DIR=be_service_order;   SVC_PORT=8087 ;;
    notice)  SVC_DIR=be_service_notice;  SVC_PORT="${NOTICE_PORT:-8086}" ;;
    *) die "Service không hợp lệ: '${1:-}'. Hợp lệ: $ALL_SERVICES" ;;
  esac
  SVC_HOME="$DEPLOY_ROOT/$1"
  PID_FILE="$SVC_HOME/app.pid"
  JAR="$SVC_HOME/app.jar"
}

# pid đang chạy đúng jar của service này (tránh nhầm pid bị hệ điều hành tái sử dụng)
running_pid() {
  [[ -f "$PID_FILE" ]] || return 1
  local pid
  pid="$(cat "$PID_FILE")"
  [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null || return 1
  ps -o command= -p "$pid" | grep -qF -- "$JAR" || return 1
  echo "$pid"
}

port_listeners() { lsof -nP -t -iTCP:"$1" -sTCP:LISTEN 2>/dev/null | sort -u || true; }

describe() { for p in "$@"; do ps -o pid=,command= -p "$p" 2>/dev/null | cut -c1-180; done; }

stop_svc() {
  resolve "$1"
  local pid
  if pid="$(running_pid)"; then
    echo "[$1] Dừng pid=$pid ..."
    kill "$pid" 2>/dev/null || true
    for ((i = 0; i < STOP_TIMEOUT; i++)); do
      kill -0 "$pid" 2>/dev/null || break
      sleep 1
    done
    if kill -0 "$pid" 2>/dev/null; then
      echo "[$1] Không dừng sau ${STOP_TIMEOUT}s → kill -9"
      kill -9 "$pid" 2>/dev/null || true
    fi
    echo "[$1] Đã dừng"
  else
    echo "[$1] Không có process đang chạy"
  fi
  rm -f "$PID_FILE"
}

start_svc() {
  local svc="$1"
  resolve "$svc"
  mkdir -p "$SVC_HOME"
  [[ -f "$JAR" ]] || die "[$svc] Chưa có $JAR — hãy chạy 'restart $svc <jar>' với jar vừa build"

  local pid
  if pid="$(running_pid)"; then
    echo "[$svc] Đang chạy sẵn (pid=$pid), bỏ qua start"
    return 0
  fi

  # Chặn chạy chồng cổng: nếu port đang bị process khác chiếm (IDE bootRun, Jenkins cũ, ...)
  # thì dừng lại và báo rõ, thay vì để 2 process cùng nghe 1 port gây lỗi khó hiểu.
  local others
  others="$(port_listeners "$SVC_PORT")"
  if [[ -n "$others" ]]; then
    echo "❌ [$svc] Port $SVC_PORT đang bị process khác chiếm:" >&2
    # shellcheck disable=SC2086
    describe $others >&2
    die "[$svc] Hãy dừng process trên (hoặc đổi port) rồi chạy lại"
  fi

  # Nạp biến môi trường: chung → riêng service
  set -a
  # shellcheck disable=SC1091
  [[ -f "$DEPLOY_ROOT/common.env" ]] && . "$DEPLOY_ROOT/common.env"
  # shellcheck disable=SC1091
  [[ -f "$SVC_HOME/service.env" ]] && . "$SVC_HOME/service.env"
  set +a

  # Mặc định chạy profile prod: không nạp application-local.yaml, secrets (DB_PASSWORD,
  # INTERNAL_API_TOKEN, ...) bắt buộc có trong common.env/service.env, thiếu thì service không khởi động.
  export SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-prod}"

  # Log ghi ra ngoài ~/Documents: macOS (TCC) chặn process chạy nền như Jenkins truy cập
  # ~/Documents, ~/Desktop, ~/Downloads → "Operation not permitted".
  export LOG_BASE_DIR="${LOG_BASE_DIR:-$DEPLOY_ROOT/logs}"
  mkdir -p "$LOG_BASE_DIR"

  # Auth cần private key RSA; key bị gitignore nên jar build từ Git không chứa key.
  if [[ "$svc" == auth && -z "${JWT_PRIVATE_KEY_LOCATION:-}" ]]; then
    local key="$DEPLOY_ROOT/secrets/private_key.pem"
    [[ -f "$key" ]] || die "[auth] Thiếu $key — copy key (be_service_auth/src/main/resources/keys/private_key.pem) vào đó, hoặc đặt JWT_PRIVATE_KEY_LOCATION trong $SVC_HOME/service.env"
    export JWT_PRIVATE_KEY_LOCATION="file:$key"
  fi

  local java_bin="java"
  [[ -n "${JAVA_HOME:-}" ]] && java_bin="$JAVA_HOME/bin/java"

  echo "[$svc] Khởi động trên port $SVC_PORT (log: $SVC_HOME/console.log)"
  cd "$SVC_HOME"
  # - JENKINS_NODE_COOKIE/BUILD_ID=dontKillMe: Jenkins không kill process khi build kết thúc
  # - setsid: tách khỏi process group của Jenkins để process sống tiếp khi Jenkins restart
  # shellcheck disable=SC2086
  JENKINS_NODE_COOKIE=dontKillMe BUILD_ID=dontKillMe \
    nohup perl -MPOSIX -e 'POSIX::setsid(); exec @ARGV or die "exec failed: $!"' \
    "$java_bin" ${JAVA_OPTS:-} -jar "$JAR" >"$SVC_HOME/console.log" 2>&1 </dev/null &
  pid=$!
  echo "$pid" >"$PID_FILE"

  # Chờ tới khi CHÍNH process này nghe trên port
  for ((i = 0; i < START_TIMEOUT; i++)); do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "❌ [$svc] Process thoát trong lúc khởi động. 80 dòng log cuối:" >&2
      tail -n 80 "$SVC_HOME/console.log" >&2 || true
      rm -f "$PID_FILE"
      exit 1
    fi
    if port_listeners "$SVC_PORT" | grep -qx "$pid"; then
      echo "✅ [$svc] Đã chạy: pid=$pid, port=$SVC_PORT (${i}s)"
      return 0
    fi
    sleep 1
  done

  echo "❌ [$svc] Không lên sau ${START_TIMEOUT}s. 80 dòng log cuối:" >&2
  tail -n 80 "$SVC_HOME/console.log" >&2 || true
  exit 1
}

restart_svc() {
  local svc="$1" new_jar="${2:-}"
  resolve "$svc"
  if [[ -n "$new_jar" ]]; then
    [[ -f "$new_jar" ]] || die "[$svc] Không tìm thấy jar: $new_jar"
  fi
  stop_svc "$svc"
  if [[ -n "$new_jar" ]]; then
    mkdir -p "$SVC_HOME"
    cp "$new_jar" "$JAR.new" && mv -f "$JAR.new" "$JAR"
    echo "[$svc] Cập nhật jar từ $new_jar"
  fi
  start_svc "$svc"
}

status_svc() {
  resolve "$1"
  local pid
  if pid="$(running_pid)"; then
    printf '%-8s RUNNING  pid=%-7s port=%s\n' "$1" "$pid" "$SVC_PORT"
  else
    local others
    others="$(port_listeners "$SVC_PORT" | tr '\n' ' ')"
    if [[ -n "$others" ]]; then
      printf '%-8s STOPPED  (port %s đang bị pid %s chiếm — không phải bản Jenkins deploy)\n' "$1" "$SVC_PORT" "$others"
    else
      printf '%-8s STOPPED\n' "$1"
    fi
  fi
}

check_infra() {
  local missing=0
  for spec in "postgres(auth):5432" "mysql-product:3306" "mysql-order:3307" "redis:6379" "kafka:9094"; do
    local name="${spec%%:*}" port="${spec##*:}"
    if nc -z -G 2 127.0.0.1 "$port" >/dev/null 2>&1; then
      echo "✅ $name :$port"
    else
      echo "❌ $name :$port chưa sẵn sàng"
      missing=1
    fi
  done
  [[ $missing -eq 0 ]] || die "Hạ tầng chưa đủ — chạy: docker compose -f docker/docker-compose.yml up -d"
}

cmd="${1:-}"
shift || true
case "$cmd" in
  start)       [[ $# -ge 1 ]] || usage; start_svc "$1" ;;
  stop)        [[ $# -ge 1 ]] || usage; stop_svc "$1" ;;
  restart)     [[ $# -ge 1 ]] || usage; restart_svc "$1" "${2:-}" ;;
  logs)        [[ $# -ge 1 ]] || usage; resolve "$1"; tail -n 200 -f "$SVC_HOME/console.log" ;;
  status)      if [[ $# -ge 1 ]]; then status_svc "$1"; else for s in $ALL_SERVICES; do status_svc "$s"; done; fi ;;
  check-infra) check_infra ;;
  *)           usage ;;
esac
