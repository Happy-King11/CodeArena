# CodeArena

[![Checks](https://github.com/Happy-King11/CodeArena/actions/workflows/checks.yml/badge.svg)](https://github.com/Happy-King11/CodeArena/actions/workflows/checks.yml)

CodeArena 是一个面向算法练习的在线评测平台。用户可以从题库选题、提交代码、查看判题记录，也可以分享题解、接收评论通知，用积分兑换商品。管理员使用同一套网页管理题库、社区内容、商品和订单。

[本地启动](#本地启动) · [架构](docs/architecture.md) · [接口](docs/api.md) · [部署](docs/deployment.md) · [验证报告](docs/testing.md) · [网页端](frontend/README.md)

![访客首页，训练进度和 AI 导师显示示例，今日挑战读取示例库](docs/images/home.png)

<details>
<summary>查看隔离环境中的题库截图</summary>

![题库列表，支持题名、标签和难度筛选](docs/images/problems.png)

</details>

## 工程入口

| 位置 | 在这里做什么 |
| --- | --- |
| 仓库根目录 | 执行 Git 操作，查看共享文档和 GitHub Actions |
| [frontend/](frontend/) | Vue 3、TypeScript、Vite、Pinia 和 Playwright。管理员从账号菜单进入 `/admin` |
| [backend/pom.xml](backend/pom.xml) | JDK 11、Spring Boot、Spring Cloud Alibaba。聚合六个服务与三个共享模块 |
| [backend/sql/](backend/sql/) 和 [backend/deploy/](backend/deploy/) | 初始化 MySQL 表、索引、示例数据和 Redis 函数 |
| [backend/tests/](backend/tests/) | 隔离联调、消息恢复、履约和负载测试 |

**IntelliJ IDEA** 可以直接打开 `backend/pom.xml`。如果同时开发前后端，打开仓库根目录后，在 Maven 面板只关联这一份 POM。Git 根目录保持在上一级。遇到旧模块路径可参考[导入与排错](docs/deployment.md#idea)。

## 本地启动

从仓库根目录执行以下命令。准备 JDK 11、Maven 3.9、Node.js 24 和 npm。生产构建会同时检查 TypeScript 类型。

```sh
git clone https://github.com/Happy-King11/CodeArena.git
cd CodeArena
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run build --prefix frontend
```

### 在 Windows 体验示例数据

安装 Python 3、MySQL 8、Redis 7+ 及其命令行工具，启动 Nacos 2.x 单机实例。确认 [隔离测试端口](docs/testing.md#integration) 空闲，执行以下命令。

```powershell
python backend/tests/integration.py --preview
```

访问 <http://127.0.0.1:5175>，可直接注册普通账号。临时管理员登录文件的位置会显示在终端。按 Ctrl+C 结束体验并清理临时数据。该模式使用模拟判题，无法验证真实编译或运行隔离。

### 连接自己的开发环境

1. 按[部署说明](docs/deployment.md)配置 MySQL、Redis 和 Nacos。首次在空库中依次执行 [建表](backend/sql/create_table.sql)、[索引](backend/sql/index.sql) 和 [示例数据](backend/sql/init_data.sql)，加载 Redis 函数。
2. 按部署说明启动六个服务。真实判题需要独立沙箱，密钥只交给后端。网页与管理员共用登录会话，题库由管理员维护。
3. 运行 `npm run dev --prefix frontend`，访问 <http://localhost:5173>。网关默认监听 8101。检查每日一题可执行 `curl http://localhost:8101/api/question/daily/get`，正常响应的 `code` 为 0。

## 验证与协作

- 提交前运行 `npm test --prefix frontend` 检查访客首页的四种视口。完整联调另行运行，见[测试说明](docs/testing.md)。
- PR 说明应列出改动范围、复现命令和跳过的测试。数据库、接口和配置变更请同步更新对应文档。不要提交真实凭据、个人 IDE 设置或本地数据。
- 本仓库保留原始代码中的作者与来源声明。暂未指定项目级许可证。第三方组件及素材保留各自的许可与署名。
