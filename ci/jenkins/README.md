# Jenkins cho backend ShopDA

Một nguồn duy nhất (repo `ShopSystem`, `Jenkinsfile` ở gốc) build cả 5 service, và mỗi service có job riêng để build/start độc lập.

```
Jenkins (localhost:9090)
└── ShopDA/
    ├── infra     chạy RIÊNG docker: Postgres auth_db, MySQL product_db + order_db, Redis, Kafka, Kafka UI
    ├── all       build song song 5 service → deploy: auth → product | order | notice → gateway
    ├── auth      chỉ auth     (8089)
    ├── product   chỉ product  (8088)
    ├── order     chỉ order    (8087)
    ├── notice    chỉ notice   (8086)
    └── gateway   chỉ gateway  (8080)
```

> Jenkins phải chạy ở **9090** (LaunchAgent `local.jenkins`), không ở 8080. Port 8080 thuộc về gateway. Nếu Jenkins nằm ở 8080, FE sẽ nhận trang HTML của Jenkins thay cho JSON của gateway.

## Cô lập giữa các service

| Cơ chế | Tác dụng |
|---|---|
| Nhánh `parallel` riêng cho mỗi service, `failFast = false`, `catchError` | Service A build hoặc deploy lỗi không chặn service B |
| Job riêng cho mỗi service, mỗi job có workspace riêng | Build `auth` không đụng tới `order` |
| Thư mục chạy riêng `~/shopda-deploy/<service>/` (`app.jar`, `app.pid`, `console.log`, `service.env`) | Jar được copy ra khỏi workspace, nên build lần sau không ảnh hưởng process đang chạy |
| `service.sh` chỉ dừng đúng pid của jar thuộc service đó | Restart service này không kill nhầm service khác |
| Kiểm tra port trước khi start | Port đang bị process khác chiếm (IDE `bootRun`, Jenkins…) thì dừng lại và báo rõ pid/lệnh, không chạy chồng |
| `setsid` + `JENKINS_NODE_COOKIE=dontKillMe` | Service vẫn sống khi build kết thúc hoặc Jenkins restart |

## Cài đặt (một lần)

```bash
cd BE
# 1. Đưa Jenkinsfile + ci/ lên GitHub (job checkout từ GitHub, nhánh main)
git add Jenkinsfile ci && git commit -m "Add Jenkins pipeline" && git push

# 2. Tạo job ShopDA/* và thư mục ~/shopda-deploy (copy RSA key của auth vào ~/shopda-deploy/secrets)
ci/jenkins/install-jobs.sh --restart          # --restart = restart Jenkins để nạp job
#   hoặc bỏ --restart rồi vào Manage Jenkins → Reload Configuration from Disk
#   tuỳ chọn: --branch feature/payment  --repo <url>  --force (ghi đè job đã có)
```

## Sử dụng

- **Build with Parameters** trên job:
  - `SERVICES`: mặc định `AUTO`, tức là theo tên job. Có thể ghi đè, ví dụ `auth,order` hoặc `ALL`.
  - `DEPLOY`: mặc định bật. Sau khi build sẽ restart đúng các service vừa build thành công.
  - `RUN_TESTS`: `./gradlew build` có test. Test smoke cần docker hạ tầng đang chạy.
  - `START_INFRA`: chạy `docker compose -f docker/docker-compose.yml up -d` trước khi deploy.
- **Trước lần deploy đầu tiên**, phải dừng các service đang chạy từ IDE/`bootRun`, nếu không `service.sh` sẽ báo port bị chiếm.
- Không nên chạy song song job `all` và job của từng service: cả hai có thể cùng restart một service.

## Hạ tầng docker (job `ShopDA/infra`)

- Tham số `ACTION`: `up` (mặc định), `verify`, `status`, `restart`, `stop`, `logs`. **Không** có thao tác xoá volume.
- Project compose luôn là `docker` (`ci/scripts/infra.sh`), nên Jenkins luôn dùng lại đúng các volume đang có dữ liệu: `docker_postgres_data`, `docker_mysql_data`, `docker_mysql_order_data`, `docker_redis_data`, `docker_kafka_data`.
- Nếu container đang chạy thuộc project compose khác, script dừng lại và báo, chứ không tạo bộ dữ liệu mới.
- `verify` kiểm tra thật từng nguồn: `auth_db` (psql), `product_db` và `order_db` (mysql), Redis `PING`, danh sách topic Kafka, và các cổng phía host.
- Job service (`all`/`<service>`):
  - Luôn chạy `infra.sh verify` trước khi deploy.
  - Nếu bật `START_INFRA`, job service sẽ gọi job `infra` (`ACTION=up`) trước.
- Lần `up` đầu tiên từ Jenkins sẽ **recreate** container một lần, vì container cũ được tạo từ đường dẫn compose cũ. Dữ liệu vẫn giữ trong volume. Các lần sau không thay đổi gì.
- Docker Desktop chưa chạy thì script tự `open -a Docker` và chờ tối đa 120s.

## Vận hành tay

```bash
ci/scripts/service.sh status                 # trạng thái 5 service
ci/scripts/service.sh logs order             # tail log
ci/scripts/service.sh stop order
ci/scripts/service.sh start order            # chạy lại jar đã deploy
ci/scripts/service.sh restart order path/to/app.jar
ci/scripts/service.sh check-infra            # Postgres/MySQL/Redis/Kafka
```

## Cấu hình & secret

- `~/shopda-deploy/common.env`: biến dùng chung, ví dụ `JAVA_OPTS=-Xmx512m`.
- `~/shopda-deploy/<service>/service.env`: biến riêng của từng service, ví dụ `DB_PASSWORD=...`, `VENDOR_APPROVAL_DEFAULT_APPROVER_IDS=1`.
- `~/shopda-deploy/secrets/private_key.pem`: key RSA của auth, dùng qua `JWT_PRIVATE_KEY_LOCATION`. Key bị gitignore nên jar build từ Git không chứa key.
- Không commit các file trên. Chúng nằm ngoài repo.

## Xử lý sự cố

| Triệu chứng | Nguyên nhân / cách xử lý |
|---|---|
| FE nhận HTML có `resURL="/static/..."` | Jenkins đang nghe 8080. Chuyển Jenkins sang 9090 (`--httpPort=9090` trong `~/Library/LaunchAgents/local.jenkins.plist`) |
| `Port 80xx đang bị process khác chiếm` | Dừng process được in ra (thường là IDE `bootRun`) rồi build lại |
| `[auth] Thiếu .../secrets/private_key.pem` | Chạy `ci/jenkins/install-jobs.sh` (tự copy key), hoặc copy tay key vào thư mục đó |
| `Hạ tầng chưa đủ` | `docker compose -f docker/docker-compose.yml up -d`, hoặc bật `START_INFRA` |
| `java_home: Unable to find any JVMs matching version "21"` | Cài JDK 21 (máy hiện đã có Corretto 21) |
| `FileNotFoundException ... (Operation not permitted)` khi ghi log/file | macOS chặn Jenkins (process nền) truy cập `~/Documents`, `~/Desktop`, `~/Downloads`. Mọi đường dẫn runtime phải đọc từ env (`LOG_BASE_DIR`…). `service.sh` đặt log ở `~/shopda-deploy/logs/<Service>_Logs` |
