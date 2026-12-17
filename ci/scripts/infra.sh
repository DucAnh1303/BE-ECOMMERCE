#!/usr/bin/env bash
# ──────────────────────────────────────────────────────────────────────────────
# Quản lý hạ tầng docker của ShopDA (Postgres auth_db, MySQL product_db, MySQL order_db,
# Redis, Kafka, Kafka UI) — chạy riêng, độc lập với các service Java.
#
# QUAN TRỌNG: project compose cố định là "docker" (= COMPOSE_PROJECT) để luôn dùng lại
# đúng các volume đang có dữ liệu (docker_postgres_data, docker_mysql_data,
# docker_mysql_order_data, docker_redis_data, docker_kafka_data). Đổi tên project
# = compose tạo volume MỚI RỖNG.
#
# Cách dùng:
#   ci/scripts/infra.sh up        khởi động (giữ dữ liệu), chờ healthy, rồi verify
#   ci/scripts/infra.sh verify    kiểm tra từng DB/broker thực sự dùng được
#   ci/scripts/infra.sh status    trạng thái container
#   ci/scripts/infra.sh restart   restart container (giữ dữ liệu)
#   ci/scripts/infra.sh stop      dừng container (giữ container + dữ liệu)
#   ci/scripts/infra.sh logs [service]
# Không có lệnh xoá volume — cố ý.
# ──────────────────────────────────────────────────────────────────────────────
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
COMPOSE_FILE="$REPO_ROOT/docker/docker-compose.yml"
COMPOSE_PROJECT="${COMPOSE_PROJECT:-docker}"
WAIT_TIMEOUT="${WAIT_TIMEOUT:-240}"

export PATH="/usr/local/bin:/opt/homebrew/bin:$PATH"

# Mật khẩu DB: ưu tiên $SHOPDA_DEPLOY_DIR/infra.env (máy CI, ngoài repo), không có thì dùng docker/.env
INFRA_ENV_FILE="${INFRA_ENV_FILE:-${SHOPDA_DEPLOY_DIR:-$HOME/shopda-deploy}/infra.env}"
[[ -f "$INFRA_ENV_FILE" ]] || INFRA_ENV_FILE="$REPO_ROOT/docker/.env"

dc() {
  [[ -f "$INFRA_ENV_FILE" ]] || die "Thiếu file biến môi trường hạ tầng: tạo $INFRA_ENV_FILE từ docker/.env.example"
  docker compose -p "$COMPOSE_PROJECT" -f "$COMPOSE_FILE" --env-file "$INFRA_ENV_FILE" "$@"
}
die() { echo "❌ $*" >&2; exit 1; }

ensure_docker() {
  if docker info >/dev/null 2>&1; then
    return 0
  fi
  echo "Docker chưa chạy → mở Docker Desktop ..."
  open -a Docker 2>/dev/null || die "Không mở được Docker Desktop"
  for ((i = 0; i < 120; i++)); do
    docker info >/dev/null 2>&1 && { echo "✅ Docker sẵn sàng (${i}s)"; return 0; }
    sleep 1
  done
  die "Docker không sẵn sàng sau 120s"
}

# Container đang chạy của service nhưng thuộc project khác → cảnh báo (tránh trùng container_name)
check_foreign_containers() {
  local name project
  for name in postgres-auth redis-auth mysql-product mysql-order kafka-broker kafka-ui; do
    project="$(docker inspect "$name" --format '{{index .Config.Labels "com.docker.compose.project"}}' 2>/dev/null || true)"
    if [[ -n "$project" && "$project" != "$COMPOSE_PROJECT" ]]; then
      die "Container '$name' thuộc project compose '$project' (không phải '$COMPOSE_PROJECT'). Chạy lại với COMPOSE_PROJECT=$project để dùng đúng dữ liệu."
    fi
  done
}

verify() {
  local fail=0
  check() {  # <tên> <lệnh...>
    local name="$1"; shift
    if out="$("$@" 2>&1)"; then
      echo "✅ $name ${out:+→ $out}"
    else
      echo "❌ $name → ${out:-lỗi}"
      fail=1
    fi
  }
  # Mật khẩu đọc từ biến môi trường BÊN TRONG container, không đi qua Jenkins/log
  check "postgres auth_db  :5432" docker exec postgres-auth \
    sh -c 'psql -U "$POSTGRES_USER" -d auth_db -Atc "select current_database()"'
  check "mysql product_db :3306" docker exec mysql-product \
    sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -N -e "select schema_name from information_schema.schemata where schema_name=\"product_db\"" | grep -x product_db'
  check "mysql order_db   :3307" docker exec mysql-order \
    sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -N -e "select schema_name from information_schema.schemata where schema_name=\"order_db\"" | grep -x order_db'
  check "redis            :6379" docker exec redis-auth redis-cli ping
  check "kafka            :9094" docker exec kafka-broker \
    sh -c '/opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list | wc -l | xargs printf "%s topic"'
  # Cổng phía host mà các service Java kết nối tới
  for port in 5432 3306 3307 6379 9094; do
    nc -z -G 2 127.0.0.1 "$port" >/dev/null 2>&1 || { echo "❌ host port $port không mở"; fail=1; }
  done
  [[ $fail -eq 0 ]] || die "Hạ tầng chưa sẵn sàng"
  echo "✅ Hạ tầng sẵn sàng (project '$COMPOSE_PROJECT')"
}

cmd="${1:-}"
shift || true
case "$cmd" in
  up)
    ensure_docker
    check_foreign_containers
    dc up -d --wait --wait-timeout "$WAIT_TIMEOUT"
    dc ps
    verify
    ;;
  verify)  ensure_docker; verify ;;
  status)  ensure_docker; dc ps ;;
  restart) ensure_docker; check_foreign_containers; dc restart; dc up -d --wait --wait-timeout "$WAIT_TIMEOUT"; verify ;;
  stop)    ensure_docker; dc stop ;;
  logs)    ensure_docker; dc logs --tail 200 "$@" ;;
  *)       sed -n '2,21p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
