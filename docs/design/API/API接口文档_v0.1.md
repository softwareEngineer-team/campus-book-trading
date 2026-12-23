# 校园二手教材交易管理系统 API 接口文档 v0.1

更新日期 2026-12-17。接口目录沿用[系统设计说明书第 7 章](../系统设计说明书_v0.1.md#7-接口设计)。

| 文档状态 | 对照版本 |
|---|---|
| 主分支已实现 | `main` 的 `30d0708`，包含 7 个业务接口，以及系统状态和健康检查接口 |
| 设计约定 | 系统设计说明书 v0.1。仅列出已约定的路径和业务职责，字段及响应待实现后核对 |

## 公共约定

业务 API 基础路径为 `/api/v1`。以下表格中的业务路径均省略该前缀。普通数据使用 JSON。设计中的图片上传使用 `multipart/form-data`，图片读取返回图片文件。

业务响应通过 HTTP 状态码与 `code` 共同识别，`data` 为业务数据，`requestId` 用于排查请求。响应头 `X-Request-Id` 可作为排查依据。成功示例：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": { "application": "UP", "database": "UP" },
  "requestId": "example-request-id"
}
```

业务错误示例：

```json
{
  "code": "UNAUTHENTICATED",
  "message": "请先登录",
  "data": null,
  "requestId": "example-request-id"
}
```

| HTTP | 业务码 | 当前含义 |
|---|---|---|
| 400 | `VALIDATION_ERROR` | 参数、字段或请求格式校验失败 |
| 400 | `REQUEST_ERROR` | 通用请求处理错误 |
| 401 | `UNAUTHENTICATED` | 需要登录或会话失效 |
| 401 | `INVALID_CREDENTIALS` | 邮箱或密码错误 |
| 403 | `ACCESS_DENIED` | 访问权限不足或 CSRF 校验未通过 |
| 403 | `ACCOUNT_BANNED` | 账号已封禁 |
| 404 | `RESOURCE_NOT_FOUND` | 资源不存在或不可访问 |
| 405 | `METHOD_NOT_ALLOWED` | 请求方法不支持 |
| 409 | `STATE_CONFLICT` | 当前业务状态不允许操作 |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | 请求内容类型不支持 |
| 500 | `INTERNAL_ERROR` | 服务内部异常 |
| 503 | `DATABASE_UNAVAILABLE` | 数据库暂时不可用 |

设计说明书另外约定了重复预约、重复举报、幂等冲突、限流和邮件服务错误码，随相应功能落实。

## 账号与会话 · 主分支已实现

会话通过 `BOOK_SESSION` Cookie 传递。当前会话有效期为两小时，Cookie 使用 `HttpOnly`、`SameSite=Lax`，`Secure` 由部署配置控制。前端使用同源请求并让浏览器携带 Cookie。

| 方法 | 路径 | 访问要求 | 成功时的 `data` |
|---|---|---|---|
| GET | `/auth/csrf` | 访客可用 | `headerName`、`token` |
| POST | `/auth/login` | 访客可用，携带 CSRF 请求头 | 当前用户 |
| GET | `/auth/me` | 有效会话 | 当前用户 |
| POST | `/auth/logout` | 有效会话及 CSRF 请求头 | `null` |

**获取 CSRF。** 调用 `GET /auth/csrf`，保留浏览器接收的 Cookie。发送登录、退出等修改请求时，以 `data.headerName` 为请求头名，`data.token` 为值。登录成功会清除旧 CSRF Cookie，进行下一次修改请求前重新获取。

**登录。** `POST /auth/login` 的请求体为 JSON。`email` 必填，最长 254 字符，服务端去除首尾空白并转为小写。`password` 必填，长度 6～64 字符。成功响应通过 `Set-Cookie` 写入会话，`data` 与 `/auth/me` 的用户信息结构一致。

```json
{
  "email": "student@example.invalid",
  "password": "example-only-password"
}
```

当前用户 `data` 示例：

```json
{ "id": 12, "username": "小林", "role": "STUDENT", "status": "NORMAL" }
```

登录常见失败包括参数错误 `400 VALIDATION_ERROR`、邮箱或密码错误 `401 INVALID_CREDENTIALS`、账号封禁 `403 ACCOUNT_BANNED`、CSRF 校验失败 `403 ACCESS_DENIED`。`GET /auth/me` 在会话缺失或失效时返回 `401 UNAUTHENTICATED`。退出成功后撤销当前会话并清除登录及 CSRF Cookie。

## 系统状态 · 主分支已实现

| 方法 | 路径 | 访问要求 | 响应 |
|---|---|---|---|
| GET | `/system/status` | 访客可用 | 查询成功时返回 `application` 与 `database`，两者均为 `UP`。数据库不可用返回 `503 DATABASE_UNAVAILABLE` |
| GET | `/actuator/health` | 访客可用 | Spring Boot 健康检查，路径位于 `/api/v1` 之外，返回 Actuator 自身格式，例如 `{"status":"UP"}` |

## 教材查询 · 主分支已实现

以下字段和权限以合并后的主分支 `30d0708` 为准。教材查询与账号会话已在主分支集成。使用真实登录后的非公开详情权限和定价参考，可按本页末尾的检查项验证。[教材查询 PR #51](https://github.com/softwareEngineer-team/campus-book-trading/pull/51)

### 教材广场 `GET /listings`

访客可访问。公开结果仅包含在售和已预约的教材，组合筛选条件同时生效。

| 参数 | 类型 | 默认值及约束 |
|---|---|---|
| `q` | 字符串 | 空。教材名称完整或部分匹配，按字面处理 `%` 与 `_` |
| `status` | 枚举 | 空。可选 `ON_SALE`、`RESERVED` |
| `condition` | 枚举 | 空。可选 `NEAR_NEW`、`LIGHTLY_USED`、`HEAVILY_USED`、`DAMAGED` |
| `minPrice`、`maxPrice` | 十进制文本 | 空。非负，整数最多 10 位，小数最多 2 位，最低价不高于最高价 |
| `edition`、`course`、`major` | 字符串 | 空。分别筛选版本、课程、专业，支持不区分大小写的部分匹配 |
| `sort` | 枚举 | `recent`。可选 `priceAsc`、`priceDesc` |
| `includeSupplement` | 布尔文本 | `true`。传 `false` 关闭补充展示 |
| `page` | 整数 | 1。严格匹配结果页码，范围 1～1,000,000 |
| `supplementPage` | 整数 | 1。补充结果页码，范围 1～1,000,000 |
| `size` | 整数 | 12。两区每页条数，范围 1～100 |

请求示例 `GET /api/v1/listings?q=高等数学&edition=第七版&sort=priceAsc&page=1&supplementPage=1&size=12`，传输时对查询字符串按 URL 规则编码。

响应 `data` 由 `strict` 和 `supplemental` 两个分页对象组成，每区字段均为 `items`、`total`、`page`、`size`。严格匹配默认按教材 ID 降序，价格相同时也按 ID 降序。补充区按缺失字段数量升序，再按教材 ID 降序。参与筛选的版本、课程或专业字段缺失时才计入 `missingFields`，对应显示名为 `版本`、`课程`、`专业`。已填写但明确不匹配的记录会被排除。关闭补充展示后，补充区返回空列表和总数 `0`。参数非法时返回 `400 VALIDATION_ERROR`。

`data` 示例：

```json
{
  "strict": {
    "items": [{
      "id": 101,
      "title": "高等数学",
      "publisher": "高等教育出版社",
      "edition": "第七版",
      "price": 18.00,
      "condition": "LIGHTLY_USED",
      "status": "ON_SALE",
      "sellerId": 12,
      "seller": "小林",
      "coverImageId": 208,
      "missingFields": []
    }],
    "total": 1,
    "page": 1,
    "size": 12
  },
  "supplemental": { "items": [], "total": 0, "page": 1, "size": 12 }
}
```

教材对象还可包含 `author`、`isbn`、`course`、`major`、`description`。选填空值可能省略。`seller` 为展示用户名，`coverImageId` 是受控图片接口的资源编号。

### 教材详情 `GET /listings/{id}`

`id` 为正整数教材编号。公开教材允许访客查看。`SOLD`、`WITHDRAWN` 仅允许具备有效会话的正常发布者、存在关联预约的买家或管理员查看。历史预约也可用于认定买家关联关系。

返回 `data` 为教材对象，并附 `images` 数组，元素包含 `id`、`isCover` 和 `sortOrder`。例如 `[{"id":208,"isCover":true,"sortOrder":1}]`。图片文件由设计中的 `GET /images/{id}` 读取，按图片和教材的访问权鉴权。无图片时 `images` 为空数组。访问非公开教材时，匿名用户返回 `401 UNAUTHENTICATED`，无关用户返回 `403 ACCESS_DENIED`。教材不存在返回 `404 RESOURCE_NOT_FOUND`。

### 定价参考 `GET /listings/pricing-reference`

需要正常账号登录。`title` 和 `publisher` 必填，去除首尾空白后分别精确匹配，长度均不超过 100 字符。支持 `page` 和 `size`，规则与教材广场一致。

统计范围为其他用户发布的全部匹配在售教材，版本和成色不限。列表按价格升序和 ID 升序分页。`data` 返回 `count`、`minimum`、`maximum`、`average`、`items`、`page`、`size`。`count` 为全部匹配数量，`average` 保留两位小数。无匹配时，`count` 为 `0`，列表为空，三项统计字段为 `null`。未登录返回 `401 UNAUTHENTICATED`，参数错误返回 `400 VALIDATION_ERROR`。

```json
{
  "count": 0,
  "minimum": null,
  "maximum": null,
  "average": null,
  "items": [],
  "page": 1,
  "size": 12
}
```

**金额约定待统一。** 系统设计说明书约定使用十进制字符串。主分支当前将数据库金额和统计结果序列化为 JSON 数字，本节示例采用当前实现。联调时确认最终契约，同步调整实现或设计说明。

## 后续接口目录 · 设计约定

本节列出设计稿中尚未在上述基线落地的业务接口。标注“后续阶段”的功能依开发计划分批开放。请求体、响应字段和准确错误码由实现 PR 补充。

### 账号与身份认证接口

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| POST | `/auth/email-codes` | 发送指定用途验证码 | 第一阶段 |
| POST | `/auth/register` | 注册学生账号 | 第一阶段 |
| POST | `/auth/password-reset` | 验证邮箱并重置密码 | 第一阶段 |

### 教材查询及管理接口

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| POST | `/listings` | 发布教材 | 第一阶段 |
| PUT | `/listings/{id}` | 编辑教材 | 第一阶段 |
| POST | `/listings/{id}/withdraw` | 主动下架 | 第一阶段 |
| POST | `/listings/{id}/mark-sold` | 自行标记售出 | 第一阶段 |
| GET | `/me/listings` | 本人教材记录 | 第一阶段 |

### 预约与私聊接口

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| POST | `/listings/{id}/reservations` | 发起预约 | 第一阶段 |
| GET | `/me/reservations` | 本人买入或卖出预约 | 第一阶段 |
| GET | `/reservations/{id}` | 预约详情 | 第一阶段 |
| POST | `/reservations/{id}/accept` | 接受 | 后续阶段 |
| POST | `/reservations/{id}/reject` | 拒绝 | 第一阶段 |
| POST | `/reservations/{id}/cancel` | 取消预约，第一阶段仅处理待确认预约 | 第一阶段 |
| POST | `/reservations/{id}/complete` | 完成 | 后续阶段 |
| GET | `/reservations/{id}/messages` | 历史及增量消息 | 后续阶段 |
| POST | `/reservations/{id}/messages` | 发送文字 | 后续阶段 |
| PUT | `/reservations/{id}/read-cursor` | 更新已读进度 | 后续阶段 |
| GET | `/me/reservation-unread` | 未读摘要 | 后续阶段 |

### 举报及管理员接口

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| POST | `/reports` | 提交举报 | 第一阶段 |
| GET | `/me/reports` | 本人举报列表 | 第一阶段 |
| GET | `/reports/{id}` | 本人举报详情 | 第一阶段 |
| GET | `/admin/reports` | 管理员举报列表 | 后续阶段 |
| GET | `/admin/reports/{id}` | 举报核实信息 | 后续阶段 |
| POST | `/admin/reports/{id}/resolve` | 提交处理结果及处置 | 后续阶段 |
| GET | `/admin/reports/{id}/messages` | 关联预约聊天只读查询 | 后续阶段 |
| GET | `/admin/listings` | 全部教材记录 | 后续阶段 |
| GET | `/admin/listings/{id}` | 教材管理详情 | 后续阶段 |
| POST | `/admin/listings/{id}/withdraw` | 违规下架 | 后续阶段 |
| GET | `/admin/reservations` | 预约管理列表 | 后续阶段 |
| GET | `/admin/reservations/{id}` | 预约管理详情，不含聊天正文 | 后续阶段 |
| POST | `/admin/reservations/{id}/cancel` | 取消违规预约 | 后续阶段 |
| GET | `/admin/users` | 用户列表 | 后续阶段 |
| GET | `/admin/users/{id}` | 用户基本信息及封禁历史 | 后续阶段 |
| POST | `/admin/users/{id}/ban` | 封禁 | 后续阶段 |
| POST | `/admin/users/{id}/unban` | 解封 | 后续阶段 |
| GET | `/admin/moderation-records` | 管理记录 | 后续阶段 |

### 图片上传接口

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| POST | `/uploads/images` | 上传临时图片 | 第一阶段 |
| GET | `/images/{id}` | 按权限读取图片 | 第一阶段 |

邮件组件按设计调用外部 SMTP 服务。邮箱验证码由相应认证接口触发，交易通知随业务事件触发。

## 合并后验证

验证基线为 `main` 的 `30d0708`，包含账号登录（PR #54）和教材查询（PR #51）。合并后的教材详情页调用真实详情接口。在售详情页为访客提供登录入口，并保留登录后返回当前详情的路径。

| 检查 | 结果 |
|---|---|
| 前端构建及 TypeScript 检查 | 通过 |
| 前端单元测试 | 11 项通过 |
| 后端测试（本地 PostgreSQL） | 11 项通过，覆盖登录会话、教材查询和应用上下文启动 |

完整的浏览器端到端流程仍待联调。

## 联调检查

1. 获取 CSRF 后登录，再调用 `/auth/me` 核对同一会话。退出后再次调用应返回 `401`。
2. 在主分支对应的本地环境验证严格匹配、缺失字段补充、零元价格及两区分页。补充区顺序应独立于价格排序。
3. 使用访客、发布者、关联买家和无关账号分别核对非公开详情，使用不同账号核对定价参考的本人教材排除规则。
4. 图片与发布功能合并后，用真实发布数据检查详情与图片权限，再更新本页的版本标记。
