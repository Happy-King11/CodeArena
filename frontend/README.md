# CodeArena 网页端

## 从仓库根目录执行

`npm ci --prefix frontend` 安装锁定版本，`npm run dev --prefix frontend` 启动开发服务器。提交前执行 `npm run build --prefix frontend` 和 `npm test --prefix frontend`。参阅[完整联调说明](../docs/testing.md#integration)了解四组用例的运行条件。

同一个 Vue 3 工程提供中文用户端和 `/admin` 管理区，管理员从账号菜单进入。登录后可使用提交记录、消息中心、社区、积分与订单。访客可以浏览首页和题库。

## 本地启动

1. 按 [后端部署说明](../docs/deployment.md) 配置 JDK 11、MySQL、Redis 函数、Nacos、六个应用以及可选的独立判题沙箱。使用本次修改后构建的服务，旧版本没有新增的商城查询和题库写权限限制。
2. 使用 Node.js 22.12 以上或 Node.js 24，在本目录执行下面的命令。测试环境使用 Node.js 24。
3. 用浏览器打开 http://localhost:5173 。在新库需要管理员时，按部署说明为用户服务设置首次初始化账号。普通注册不会获得管理员权限。

```powershell
npm ci
npm run dev
```

默认网关为 http://localhost:8101 。如需切换网关，复制 `.env.example` 为 `.env.local`，设置 CODEARENA_PROXY 为不带 /api 后缀的地址并重启 Vite。仅当测试后端确实连接模拟器时设置 VITE_STUB_JUDGE=true，网页将显示模拟提示。该开关不改变判题服务实际使用的执行器。浏览器无需配置沙箱密钥。

## 构建与上线

```powershell
npm run build
npm run preview
```

将 dist 下的静态文件部署到站点根目录。预览服务器用于本地核对构建。对外部署使用 HTTPS，网关和前端保持同源，未知前端路径回退至 index.html。确认 CODEARENA_ORIGIN 与实际前端来源一致。Nginx 的 server 块示例如下。

```nginx
location = /api/user/ws {
    proxy_pass http://127.0.0.1:8101;
    proxy_http_version 1.1;
    proxy_set_header Host $http_host;
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_read_timeout 300s;
}
location /api/ {
    proxy_pass http://127.0.0.1:8101;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
}
location / {
    try_files $uri $uri/ /index.html;
}
```

## 回归测试

需要本地体验临时环境时，先完成下方联调所需的依赖准备，在仓库根目录执行 `python backend/tests/integration.py --preview`。它使用独立的临时 MySQL 和 Redis，网页位于 http://127.0.0.1:5175 ，管理员登录文件路径会输出到本机终端。普通账号可直接注册。按 Ctrl+C 或在输出的临时目录创建名为 STOP 的空文件即可关闭。正常关闭后临时账号与数据一同清理。此模式使用模拟执行器，仅用于本机体验，不和回归测试同时启动。

在本目录执行 `npm test` 可检查访客首页和四种视口。浏览器测试使用本机 Chrome，已安装 Edge 时也可以设置 CHROME_CHANNEL=msedge。测试服务使用独立的 5174 端口。

准备 [后端验证环境](../docs/testing.md)，在 `frontend` 中安装依赖后，进入同级的 `backend` 目录执行 `mvn package`，确认 Nacos 已启动。继续在 `backend` 中执行 `python tests/integration.py --web`，脚本创建临时数据库和服务，自动注入隔离管理员配置，在原有回归后运行浏览器用例，测试完成后关闭临时进程。测试账号和订单不写入日常使用的数据库。

模拟器只根据占位字符串 sum 和预设输入模拟返回，不会编译代码。验证真实环境时，给判题服务配置独立隔离的 SANDBOX_URL 与 SANDBOX_SECRET，重启服务，关闭前端模拟提示。分别使用执行器支持的语言提交正确和错误代码，核对输出、耗时、资源和最终状态。生产环境禁止使用测试模拟器。

## 目录与接口

- src/api 与 src/composables 处理会话、无损 ID、错误显示、分页和加载状态。
- src/views 按业务分组。用户端与管理员页面共用布局组件、数据访问和表单。路由与权限在 src/router 中配置。
- src/components 按需加载 Monaco 编辑器和 ECharts 提交日历。首页的 AI 对话是演示，个人数据由登录后的接口返回。
- [接口文档](../docs/api.md) 记录管理端新增接口、普通用户权限和异步返回约定。
