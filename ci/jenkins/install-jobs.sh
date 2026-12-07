#!/usr/bin/env bash
# ──────────────────────────────────────────────────────────────────────────────
# Tạo các job Jenkins cho ShopDA trên máy local (ghi thẳng vào $JENKINS_HOME/jobs):
#   ShopDA/infra (docker DB/Redis/Kafka), ShopDA/all, ShopDA/{auth,product,order,notice,gateway}
# Tất cả dùng chung Jenkinsfile ở gốc repo (một nguồn), tên job quyết định service.
# Đồng thời chuẩn bị thư mục deploy $SHOPDA_DEPLOY_DIR (mặc định ~/shopda-deploy).
#
# Cách dùng:
#   ci/jenkins/install-jobs.sh [--repo URL] [--branch main] [--force] [--restart]
#     --force    ghi đè config job đã tồn tại
#     --restart  restart Jenkins (launchd label local.jenkins) để nạp job mới;
#                nếu không, vào Manage Jenkins → Reload Configuration from Disk
# ──────────────────────────────────────────────────────────────────────────────
set -euo pipefail

REPO_URL="https://github.com/DucAnh1303/ShopSystem.git"
BRANCH="main"
FORCE=0
RESTART=0
JENKINS_HOME="${JENKINS_HOME:-$HOME/.jenkins}"
JENKINS_LABEL="${JENKINS_LABEL:-local.jenkins}"
DEPLOY_ROOT="${SHOPDA_DEPLOY_DIR:-$HOME/shopda-deploy}"
FOLDER="ShopDA"
JOBS="infra all auth product order notice gateway"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --repo)    REPO_URL="$2"; shift 2 ;;
    --branch)  BRANCH="$2"; shift 2 ;;
    --force)   FORCE=1; shift ;;
    --restart) RESTART=1; shift ;;
    *) sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
  esac
done

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

[[ -d "$JENKINS_HOME" ]] || { echo "❌ Không thấy JENKINS_HOME=$JENKINS_HOME"; exit 1; }

write_if_needed() {  # <file> ; nội dung đọc từ stdin
  local file="$1"
  if [[ -f "$file" && $FORCE -eq 0 ]]; then
    echo "• Giữ nguyên (đã có): $file"
    cat >/dev/null
    return
  fi
  mkdir -p "$(dirname "$file")"
  cat >"$file"
  echo "✓ Ghi: $file"
}

# ─── Folder ───────────────────────────────────────────────────────────────────
write_if_needed "$JENKINS_HOME/jobs/$FOLDER/config.xml" <<'XML'
<?xml version='1.1' encoding='UTF-8'?>
<com.cloudbees.hudson.plugins.folder.Folder>
  <description>Backend ShopDA – build từ một nguồn (monorepo), mỗi service một job riêng. Pipeline: Jenkinsfile ở gốc repo.</description>
  <properties/>
  <healthMetrics/>
</com.cloudbees.hudson.plugins.folder.Folder>
XML

# ─── Pipeline jobs ────────────────────────────────────────────────────────────
for job in $JOBS; do
  script_path="Jenkinsfile"
  if [[ "$job" == infra ]]; then
    script_path="ci/jenkins/Jenkinsfile.infra"
    desc="Chạy riêng hạ tầng docker: Postgres auth_db, MySQL product_db + order_db, Redis, Kafka (giữ nguyên dữ liệu, project compose 'docker')."
  elif [[ "$job" == all ]]; then
    desc="Build song song cả 5 service, deploy theo thứ tự auth → product/order/notice → gateway."
  else
    desc="Chỉ build + restart service '$job'. Các service khác không bị ảnh hưởng."
  fi
  write_if_needed "$JENKINS_HOME/jobs/$FOLDER/jobs/$job/config.xml" <<XML
<?xml version='1.1' encoding='UTF-8'?>
<flow-definition>
  <description>$desc</description>
  <keepDependencies>false</keepDependencies>
  <properties/>
  <definition class="org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition">
    <scm class="hudson.plugins.git.GitSCM">
      <configVersion>2</configVersion>
      <userRemoteConfigs>
        <hudson.plugins.git.UserRemoteConfig>
          <url>$REPO_URL</url>
        </hudson.plugins.git.UserRemoteConfig>
      </userRemoteConfigs>
      <branches>
        <hudson.plugins.git.BranchSpec>
          <name>*/$BRANCH</name>
        </hudson.plugins.git.BranchSpec>
      </branches>
      <doGenerateSubmoduleConfigurations>false</doGenerateSubmoduleConfigurations>
      <submoduleCfg class="empty-list"/>
      <extensions/>
    </scm>
    <scriptPath>$script_path</scriptPath>
    <lightweight>true</lightweight>
  </definition>
  <triggers/>
  <disabled>false</disabled>
</flow-definition>
XML
done

# ─── Thư mục deploy & private key cho auth ────────────────────────────────────
mkdir -p "$DEPLOY_ROOT/secrets"
chmod 700 "$DEPLOY_ROOT/secrets"
for s in auth product order notice gateway; do mkdir -p "$DEPLOY_ROOT/$s"; done
if [[ ! -f "$DEPLOY_ROOT/secrets/private_key.pem" ]]; then
  src="$REPO_ROOT/be_service_auth/src/main/resources/keys"
  if [[ -f "$src/private_key.pem" ]]; then
    cp "$src/private_key.pem" "$src/public_key.pem" "$DEPLOY_ROOT/secrets/" 2>/dev/null || cp "$src/private_key.pem" "$DEPLOY_ROOT/secrets/"
    chmod 600 "$DEPLOY_ROOT/secrets/"*.pem
    echo "✓ Copy RSA key của auth vào $DEPLOY_ROOT/secrets/"
  else
    echo "⚠ Chưa có RSA key. Chạy be_service_auth/scripts/generate-rsa-keys.sh rồi chạy lại script này."
  fi
else
  echo "• Giữ nguyên key: $DEPLOY_ROOT/secrets/private_key.pem"
fi

# ─── Nạp lại Jenkins ──────────────────────────────────────────────────────────
if [[ $RESTART -eq 1 ]]; then
  echo "↻ Restart Jenkins ($JENKINS_LABEL) ..."
  launchctl kickstart -k "gui/$(id -u)/$JENKINS_LABEL"
  echo "  Jenkins đang khởi động lại, mở http://localhost:9090/job/$FOLDER/ sau ~30s"
else
  echo "→ Vào Manage Jenkins → Reload Configuration from Disk (hoặc chạy lại với --restart)"
fi
