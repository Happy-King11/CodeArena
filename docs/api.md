# HTTP 接口

## 网页端联调

开发环境访问 `http://localhost:5173/api/question/daily/get`，由 Vite 转发到网关 `http://localhost:8101/api/question/daily/get`。修改 [frontend/.env.example](../frontend/.env.example) 对应的本地副本 `.env.local` 时，`CODEARENA_PROXY` 只填写网关来源。登录后浏览器自动携带会话 Cookie，通知连接使用同源 `/api/user/ws`。联调脚本将两个端口分别替换为 5174 和 18101。

网关基址为 http://localhost:8101/api 。下表的路径都相对此基址。请求体标注 JSON，其余参数使用查询字符串。响应使用 code、data、message，code 为 0 表示成功。管理员角色为 admin，普通用户为 user。注册后须登录，跨请求保存 CODEARENA_SESSION。雪花 ID 应由客户端以无损方式解析，不能转成低精度浮点数。

## 用户与提交

| 方法和路径 | 参数 |
|---|---|
| POST /user/register | JSON userAccount、userPassword、checkPassword |
| POST /user/login | JSON userAccount、userPassword |
| POST /user/logout | 无 |
| GET /user/get/login | 当前用户 |
| POST /user/update/my | JSON userName、userAvatar、userProfile |
| POST /user/follow/do | followId、active |
| GET /user/follow/list | userId、fans，true 查粉丝 |
| GET /user/follow/common | userId |
| GET /user/profile | userId，含个人信息、通过数、提交数、日历和连续签到 |
| GET /user/stats/uv | 管理员，今日登录用户访问数估计值 |
| GET /user/message/list | 最新 100 条消息 |
| POST /user/message/read | id |
| POST /question/list/page/vo | JSON current、pageSize、tags、difficulty、title |
| GET /question/get/vo | id |
| GET /question/daily/get | 每日一题 |
| POST /question/question_submit/do | JSON questionId、language、code |
| POST /question/question_submit/list/page | JSON questionId、userId、status、current、pageSize |
| POST /question/thumb/do、/question/favour/do | id、active |
| GET /question/favour/list、/question/solve/list、/question/stats | 当前用户 |

WebSocket 入口为 ws://localhost:8101/api/user/ws，连接时携带登录 Cookie。日历以提交日期统计。答案与测试用例仅作者及管理员可以通过完整题目接口查看。

```json
{
  "questionId": 101,
  "language": "java",
  "code": "public class Main { public static void main(String[] a) { System.out.println(Integer.parseInt(a[0])+Integer.parseInt(a[1])); } }"
}
```

代码示例假定外部沙箱把每组输入拆为命令行参数。根据真实执行器选择输入约定。返回 data 为提交 ID，轮询提交记录时状态 0 为等待，1 为执行中，2 为已完成，3 为系统错误。检查 judgeInfo.message 确定是否 Accepted。

## 外部沙箱约定

判题服务 POST JSON 到 SANDBOX_URL，请求头 auth 携带 SANDBOX_SECRET。请求字段为 code、language、inputList。成功响应示例：

```json
{"status":2,"outputList":["3","11"],"judgeInfo":{"time":25,"memory":1000}}
```

按顺序逐项比较输出，时间和内存单位须与题目配置一致。契约模拟器使用整数加法产生固定测试结果，不会运行提交的源代码。生产部署必须提供独立隔离沙箱。

## 商城

| 方法和路径 | 参数 |
|---|---|
| POST /mall/point/sign | 每天首次签到返回 true，重复签到返回 false |
| GET /mall/point/balance、/mall/point/streak、/mall/point/rank | 余额、连续签到、前 100 名用户 ID |
| POST /mall/point/list/page | JSON current、pageSize |
| POST /mall/category/add | 管理员，name |
| GET /mall/category/list | 分类列表 |
| POST /mall/product/add | 管理员，JSON name、categoryId、price、stock、physical |
| POST /mall/product/update | 管理员，id、onSale、restock。restock 为增量，单纯上下架时传 0 |
| POST /mall/product/list/page | JSON current、pageSize、categoryId、name |
| POST /mall/product/admin/list | 管理员，JSON current、pageSize、可选 categoryId、name、onSale。省略 onSale 查全部，false 只查下架，true 只查在售。返回分页 records 和 total。普通商品列表始终只返回在售。 |
| GET /mall/product/get | id |
| POST /mall/address/add | JSON contact、phone、address |
| GET /mall/address/list | 当前用户的地址 |
| POST /mall/address/delete | id |
| POST /mall/cart/update | productId、quantity，0 表示移除 |
| GET /mall/cart/list | 购物车 |
| POST /mall/cart/clear | 清空 |
| POST /mall/order/add | JSON requestId、productId、quantity、addressId；fromCart=true 表示批量兑换 |
| POST /mall/order/list/page、/mall/order/admin/list | JSON current、pageSize，分别查询本人订单及管理员全部订单 |
| GET /mall/order/detail | id |
| GET /mall/order/admin/detail | 管理员，查询参数 id。返回 data.order 订单摘要和 data.items 明细数组，每项含 productId、productName、price、quantity。订单不存在返回 40400。买家原接口仍校验归属，仅返回明细数组。 |
| POST /mall/order/cancel、/mall/order/complete | id，取消或确认收货 |
| POST /mall/order/process | 管理员，id；首次处理实物单进入 READY，再传 tracking 发货；虚拟单直接完成 |
| POST /mall/seckill/add | 管理员，JSON productId、price、stock、startAt、endAt，时间用毫秒时间戳 |
| POST /mall/seckill/warm | 管理员，id |
| GET /mall/seckill/list | 未结束的活动 |
| POST /mall/seckill/do | activityId、可选 addressId，返回字符串预约编号 |
| GET /mall/seckill/result | activityId、id，返回 QUEUED、SUCCESS 或 FAILED |

请求编号使用字母、数字、短横线和下划线，最多 64 个字符。同一操作重试时复用编号，新订单使用新编号。客户端不传用户 ID 或结算金额。秒杀返回预约编号后须查询结果，余额不足会异步失败。

## 论坛

| 方法和路径 | 参数 |
|---|---|
| POST /forum/post/add | JSON title、content，附带 questionId 时按题解进入审核 |
| POST /forum/post/edit | JSON id、title、content |
| POST /forum/post/delete | id，本人或管理员 |
| POST /forum/post/pending | 管理员，JSON current、pageSize |
| POST /forum/post/review | 管理员，id、visible、featured |
| GET /forum/post/get | id |
| POST /forum/post/list/page | JSON current、pageSize、questionId、userId、hot、keyword、favourite |
| POST /forum/comment/add | JSON postId、content，回复带 parentId |
| POST /forum/comment/list/page | JSON postId、current、pageSize，按 parentId 组织楼层 |
| POST /forum/comment/delete | id |
| POST /forum/thumb/do、/forum/comment/thumb、/forum/favour/do | id、active |
| GET /forum/thumb/list | id、comment，返回点赞状态和用户 ID |
| GET /forum/feed/list | 首次无参数，后续传上次返回的 max 和 offset |

普通分页默认每页 10 条，业务查询限制每页最多 20 条。active=true 表示建立关系，false 表示撤销。

## 账号与题库管理

下表接口仅管理员可以调用。普通用户使用公开题面和代码提交接口，不能创建、修改或删除题目。论坛的题解审核独立运行。

| 方法和路径 | 参数 |
|---|---|
| POST /user/list/page | JSON current、pageSize、可选 userName、userRole |
| GET /user/get | 查询参数 id |
| POST /user/add | JSON userAccount、userPassword、userName、userRole、可选 userAvatar |
| POST /user/update | JSON id、userName、userAvatar、userProfile、userRole |
| POST /user/delete | JSON id |
| POST /question/list/page | JSON current、pageSize、可选 title、tags、difficulty |
| POST /question/add | JSON title、content、tags 字符串数组、difficulty（1 到 3）、answer、judgeCase 数组和 judgeConfig 对象 |
| POST /question/update、/question/edit | JSON id 与修改字段。编辑表单将完整题目中的 tags、judgeCase 和 judgeConfig 从 JSON 字符串还原为数组或对象再提交。 |
| POST /question/delete | JSON id |

完整题目接口 `GET /question/get?id=…` 沿用原有作者或管理员读取规则。判题用例的每项包含 input 和 output，限制包含 timeLimit 和 memoryLimit。管理端应避免在有待判提交时更换测试用例，判题服务按题号读取执行时的配置。
