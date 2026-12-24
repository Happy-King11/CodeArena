# 部署与运维

<a id="idea"></a>
## IDEA 导入和旧路径排错

1. 对仓库根目录和 `backend/` 分别执行 `git rev-parse --show-toplevel`，两个结果应指向同一仓库。无需在 backend 内初始化 Git。
2. 使用 JDK 11。在 Maven 面板取消关联已经不存在的旧根 POM，保留 `backend/pom.xml`，重新加载 Maven 项目。不要逐个添加子模块。
3. 聚合工程应有九个子模块。判题模块的路径为 `backend/codearena-backend-judge-service`。如果启动项仍指向旧目录，在运行配置中重新选择模块及工作目录。
4. 在仓库根运行 `mvn -f backend/pom.xml validate`。命令通过而 IDE 仍报告旧路径时，再考虑清理 IDE 缓存并重启。

`backend/src/` 保留历史演示代码，不参与 Maven 聚合构建。服务启动用各子模块生成的 JAR。

## 环境

使用 JDK 11、Maven 3.9、MySQL 8、Redis 7+ 和 Nacos 2.x。Redis 默认单节点 DB 1，建议开启持久化，使用独立实例。Redis Functions 在实例级生效。部署时确认目标函数库属于本项目。服务端口仅向内部网络开放，对外只开放网关。为 Nacos、MySQL、Redis 配置独立凭据及网络访问控制。

| 环境变量 | 默认值或说明 |
|---|---|
| SPRING_DATASOURCE_URL | jdbc:mysql://localhost:3306/codearena |
| SPRING_DATASOURCE_USERNAME | root，部署时使用受限业务账号 |
| SPRING_DATASOURCE_PASSWORD | 默认空，使用环境密钥注入 |
| SPRING_REDIS_HOST / SPRING_REDIS_PORT / SPRING_REDIS_DATABASE | localhost / 6379 / 1 |
| SPRING_REDIS_PASSWORD | Redis 密码 |
| SPRING_CLOUD_NACOS_DISCOVERY_SERVER_ADDR | 127.0.0.1:8848 |
| CODEARENA_ADMIN_ACCOUNT / CODEARENA_ADMIN_PASSWORD | 用户服务首次创建管理员，账号至少 4 字符，密码至少 8 字符且不超过 72 字节。已有账号不提升权限 |
| CODEARENA_ORIGIN | 网关允许的前端来源，默认 http://localhost:5173 |
| SANDBOX_URL / SANDBOX_SECRET | 默认 http://localhost:8090/executeCode，通过 auth 请求头传递密钥 |
| CODESANDBOX_TIMEOUT | 远程沙箱超时毫秒数，默认 30000 |

统一设置 JVM 参数 `-Duser.timezone=Asia/Shanghai` 和数据库时区。管理员配置仅在首次初始化时提供。使用新库和独立 Cookie，不迁移旧账号或会话。

## 初始化

从仓库根目录进入 `backend`，下列数据库、Redis 和 Maven 命令均以此目录为起点。通过 mysql 客户端运行以下语句。

```sql
source sql/create_table.sql
source sql/index.sql
source sql/init_data.sql
```

执行 `pwsh -File deploy/redis/load.ps1 -RedisHost 127.0.0.1 -Port 6379`。Redis 认证可通过 REDISCLI_AUTH 提供。部署用户负责加载函数，业务服务只需调用。命令会替换同名 v1 库，不应覆盖其他环境的同名实现。变更函数语义时创建新版本，旧队列处理完后再下线旧版本。检查 `FUNCTION LIST LIBRARYNAME codearena_seckill_v1`，确认存在 reserve、confirm、cancel 三个函数。服务每 30 秒检查一次。

运行 `mvn clean package`。分别在六个终端按 user、question、judge、mall、forum、gateway 顺序启动。以下为用户服务示例。

```powershell
java "-Duser.timezone=Asia/Shanghai" -jar codearena-backend-user-service/target/codearena-backend-user-service-0.0.1-SNAPSHOT.jar
```

网关使用 codearena-backend-gateway 目录及同名 JAR。通过 Nacos 确认六个实例健康。浏览器可查看业务服务的 /api/user/doc.html、/api/question/doc.html、/api/mall/doc.html 和 /api/forum/doc.html。管理员登录后在活动有效期内调用 POST /api/mall/seckill/warm?id=301 预热样例活动。示例商品库存 200 件，另有 100 件预留给活动。

## 服务端口

| 服务模块 | 默认端口 | 联调端口 | 访问入口 |
| --- | --- | --- | --- |
| gateway | 8101 | 18101 | `/api` |
| user-service | 8102 | 18102 | `/api/user` |
| question-service | 8103 | 18103 | `/api/question` |
| judge-service | 8104 | 18104 | 仅服务间调用 |
| mall-service | 8105 | 18105 | `/api/mall` |
| forum-service | 8106 | 18106 | `/api/forum` |

浏览器只连接网关，业务服务端口供内部调用。开发、预览、回归分别使用网页端口 5173、5175、5174。

## 监控与恢复

- 检查 question_reward_event 的 sent、notified 和 attempts，排查长期未处理事件与对应 Feign 服务。
- 查看活动的 stock、users、orders、stream、dead 和 retries 键。前缀为 codearena:seckill:{活动ID}:。使用 XPENDING 查询消费组 codearena-orders。
- 临时故障恢复后等待重新认领，核对订单与流水，避免手工重复扣款或清除 Pending。Redis 数据缺失时暂停入口，核对 MySQL 的 mall_seckill.stock 和 mall_seckill_order，先处理未完成消息，再对 PAUSED 活动执行 warm。
- 如需回退，先停止秒杀入口和新提交，等待在途订单与奖励处理完毕，备份新库和 Redis 后停止服务，恢复上一版本 JAR、配置和配套函数库。原项目数据库及原项目目录不参与切换。
