# CodeArena

网页版位于 [frontend](frontend/README.md)，后端 Maven 聚合工程位于 [backend](backend/pom.xml)。用户端和管理后台共用登录会话。

CodeArena 将在线评测、积分兑换、技术社区和限量兑换接入同一套用户系统。后端使用 JDK 11、Spring Boot 2.7.13、Spring Cloud Alibaba、MyBatis-Plus、MySQL 8 和 Redis 7+。

## 本地运行

后端命令在 `backend` 目录执行。使用 IntelliJ IDEA 时导入 `backend/pom.xml`。

1. 准备 MySQL、Redis、Nacos 和独立代码沙箱。配置环境变量和 Redis 函数库，见[部署说明](docs/deployment.md)。
2. 在空库环境按顺序执行 [DDL](backend/sql/create_table.sql)、[索引](backend/sql/index.sql)、[示例数据](backend/sql/init_data.sql)。脚本只使用 codearena 库，索引脚本仅运行一次。
3. 使用 JDK 11 执行 `mvn clean package`，启动六个可执行 JAR。common、model 和 service-client 为共享库。
4. 通过 `http://localhost:8101/api` 注册登录，后续请求携带 CODEARENA_SESSION Cookie。示例题 101 要求计算两个整数之和。积分商品 201 为虚拟奖品。
5. 在另一个终端进入 `frontend`，首次安装执行 `npm ci`，随后执行 `npm run dev`，打开 http://localhost:5173 。

| 服务 | 端口 | 入口 |
| --- | --- | --- |
| gateway | 8101 | /api |
| user-service | 8102 | /api/user |
| question-service | 8103 | /api/question |
| judge-service | 8104 | 仅内网 |
| mall-service | 8105 | /api/mall |
| forum-service | 8106 | /api/forum |

- [服务划分与一致性](docs/architecture.md)
- [接口与请求示例](docs/api.md)
- [配置、初始化和恢复操作](docs/deployment.md)
- [验证报告](docs/testing.md)

原项目的版权和来源声明保留在相应文件中。`backend/src` 为原有演示代码，不参与聚合工程的构建。
