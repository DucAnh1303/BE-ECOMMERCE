// ─────────────────────────────────────────────────────────────────────────────
// Pipeline CI/CD cho toàn bộ backend ShopDA — một nguồn (monorepo), 5 service Gradle độc lập.
//
// Cùng một Jenkinsfile dùng cho nhiều job (xem ci/jenkins/README.md):
//   ShopDA/all      → build + deploy cả 5 service
//   ShopDA/auth     → chỉ auth          ShopDA/product → chỉ product
//   ShopDA/order    → chỉ order         ShopDA/notice  → chỉ notice
//   ShopDA/gateway  → chỉ gateway
// Tên job (phần sau dấu '/' hoặc '-') quyết định service mặc định; tham số SERVICES ghi đè được.
//
// Cô lập giữa các service:
//   - Mỗi service build trong nhánh parallel riêng (failFast = false): service này lỗi
//     không chặn service khác build/deploy.
//   - Mỗi service chạy từ thư mục deploy riêng ($SHOPDA_DEPLOY_DIR/<service>), jar được copy ra
//     khỏi workspace nên build lần sau không đụng vào process đang chạy.
//   - Deploy chỉ restart đúng service được chọn, các service khác giữ nguyên.
// ─────────────────────────────────────────────────────────────────────────────

// Thứ tự deploy: auth (phát JWKS) → các service nghiệp vụ → gateway
SERVICE_DIRS = [
    auth   : 'be_service_auth',
    product: 'be_service_product',
    order  : 'be_service_order',
    notice : 'be_service_notice',
    gateway: 'gateway',
]
ALL_SERVICES = ['auth', 'product', 'order', 'notice', 'gateway']
DEPLOY_WAVES = [['auth'], ['product', 'order', 'notice'], ['gateway']]
// Service cần DB/Redis/Kafka khi chạy
NEEDS_INFRA = ['auth', 'product', 'order', 'notice']

selectedServices = []
builtServices = []
failedServices = []

pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '5'))
        timeout(time: 45, unit: 'MINUTES')
    }

    parameters {
        string(name: 'SERVICES', defaultValue: 'AUTO',
               description: 'AUTO = theo tên job (job "all" → tất cả). Hoặc ALL, hoặc danh sách cách nhau dấu phẩy: auth,product,order,notice,gateway')
        booleanParam(name: 'DEPLOY', defaultValue: true,
                     description: 'Sau khi build, restart (start) các service vừa build thành công trên máy Jenkins')
        booleanParam(name: 'RUN_TESTS', defaultValue: false,
                     description: 'Chạy ./gradlew build (có test). Test hiện cần hạ tầng docker đang chạy.')
        booleanParam(name: 'START_INFRA', defaultValue: false,
                     description: 'Gọi job ShopDA/infra (ACTION=up) để khởi động Postgres, MySQL x2, Redis, Kafka trước khi deploy')
    }

    environment {
        // launchd cho Jenkins PATH tối giản → bổ sung Homebrew & Docker
        PATH = "/opt/homebrew/bin:/usr/local/bin:${env.PATH}"
        SHOPDA_DEPLOY_DIR = "${env.SHOPDA_DEPLOY_DIR ?: env.HOME + '/shopda-deploy'}"
        GRADLE_OPTS = '-Dorg.gradle.daemon=false'
    }

    stages {
        stage('Chuẩn bị') {
            steps {
                script {
                    env.JAVA_HOME = sh(script: '/usr/libexec/java_home -v 21', returnStdout: true).trim()
                    selectedServices = resolveServices(params.SERVICES, env.JOB_BASE_NAME)
                    currentBuild.description = selectedServices.join(', ') + (params.DEPLOY ? ' (deploy)' : ' (build)')
                    echo "Service được chọn: ${selectedServices}"
                    echo "JAVA_HOME=${env.JAVA_HOME} | DEPLOY_DIR=${env.SHOPDA_DEPLOY_DIR}"
                }
                sh 'chmod +x ci/scripts/*.sh */gradlew'
                sh 'git log -1 --pretty="Commit: %h %s (%an)"'
            }
        }

        stage('Build') {
            steps {
                script {
                    def branches = [:]
                    for (s in selectedServices) {
                        def svc = s
                        branches[svc] = {
                            stage("Build ${svc}") {
                                catchError(buildResult: 'FAILURE', stageResult: 'FAILURE') {
                                    dir(SERVICE_DIRS[svc]) {
                                        def task = params.RUN_TESTS ? 'build' : 'bootJar'
                                        try {
                                            sh "./gradlew clean ${task} --no-daemon --console=plain"
                                        } finally {
                                            if (params.RUN_TESTS) {
                                                junit allowEmptyResults: true, testResults: 'build/test-results/test/*.xml'
                                            }
                                        }
                                    }
                                    // Archive từ gốc workspace để giữ prefix thư mục service, tránh trùng tên jar
                                    archiveArtifacts artifacts: "${SERVICE_DIRS[svc]}/build/libs/*.jar",
                                                     excludes: "${SERVICE_DIRS[svc]}/build/libs/*-plain.jar",
                                                     fingerprint: true
                                    builtServices << svc
                                }
                                if (!builtServices.contains(svc)) {
                                    failedServices << svc
                                }
                            }
                        }
                    }
                    branches.failFast = false
                    parallel branches
                }
            }
        }

        stage('Hạ tầng') {
            when {
                expression { params.DEPLOY && builtServices.any { NEEDS_INFRA.contains(it) } }
            }
            steps {
                script {
                    if (params.START_INFRA) {
                        // Hạ tầng chạy bằng job riêng ShopDA/infra (cùng folder với job hiện tại)
                        def folder = env.JOB_NAME.contains('/') ? env.JOB_NAME.substring(0, env.JOB_NAME.lastIndexOf('/') + 1) : ''
                        build job: "/${folder}infra", parameters: [string(name: 'ACTION', value: 'up')], wait: true
                    }
                }
                // Kiểm tra thật từng DB (auth_db, product_db, order_db), Redis, Kafka
                sh 'ci/scripts/infra.sh verify'
            }
        }

        stage('Deploy') {
            when {
                expression { params.DEPLOY && !builtServices.isEmpty() }
            }
            steps {
                script {
                    for (wave in DEPLOY_WAVES) {
                        def targets = wave.findAll { builtServices.contains(it) }
                        if (targets.isEmpty()) {
                            continue
                        }
                        def branches = [:]
                        for (s in targets) {
                            def svc = s
                            branches[svc] = {
                                stage("Deploy ${svc}") {
                                    catchError(buildResult: 'FAILURE', stageResult: 'FAILURE') {
                                        def jar = sh(returnStdout: true, script: """
                                            ls ${SERVICE_DIRS[svc]}/build/libs/*.jar | grep -v -- '-plain.jar\$' | head -n 1
                                        """).trim()
                                        if (!jar) {
                                            error("Không tìm thấy jar của ${svc}")
                                        }
                                        withEnv(['JENKINS_NODE_COOKIE=dontKillMe', 'BUILD_ID=dontKillMe']) {
                                            sh "ci/scripts/service.sh restart ${svc} '${jar}'"
                                        }
                                    }
                                }
                            }
                        }
                        branches.failFast = false
                        parallel branches
                    }
                }
            }
        }
    }

    post {
        always {
            script {
                echo "Build OK : ${builtServices}"
                echo "Build lỗi: ${failedServices}"
                if (params.DEPLOY) {
                    sh 'ci/scripts/service.sh status || true'
                }
            }
        }
    }
}

/**
 * Xác định danh sách service cần chạy, theo thứ tự chuẩn của ALL_SERVICES.
 *  - SERVICES = AUTO (mặc định): theo tên job; job không mang tên service (vd "all") → tất cả
 *  - SERVICES = ALL: tất cả
 *  - SERVICES = "auth,order": đúng các service đó
 */
def resolveServices(String requested, String jobName) {
    def req = (requested ?: 'AUTO').trim()
    if (req.equalsIgnoreCase('AUTO')) {
        def name = (jobName ?: '').toLowerCase()
        def fromJob = ALL_SERVICES.find { name == it || name.endsWith('-' + it) || name.endsWith('_' + it) }
        return fromJob ? [fromJob] : ALL_SERVICES
    }
    if (req.equalsIgnoreCase('ALL')) {
        return ALL_SERVICES
    }
    def wanted = req.toLowerCase().tokenize(', ')
    def unknown = wanted.findAll { !ALL_SERVICES.contains(it) }
    if (!unknown.isEmpty()) {
        error("Service không hợp lệ: ${unknown}. Hợp lệ: ${ALL_SERVICES}")
    }
    return ALL_SERVICES.findAll { wanted.contains(it) }
}
