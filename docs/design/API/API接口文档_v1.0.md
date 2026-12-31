# 校园二手教材交易管理系统 API 接口文档 v1.0

文档版本：v1.0。

需求依据：SRS v1.0


## 公共约定

业务 API 基础路径为 `/api/v1`。以下表格中的业务路径均省略该前缀。普通数据使用 JSON。图片上传使用 `multipart/form-data`，图片读取返回图片文件。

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

| HTTP | 业务码 | 含义 |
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
| 429 | `RATE_LIMITED` | 验证码请求过于频繁 |
| 503 | `MAIL_SERVICE_UNAVAILABLE` | 邮件服务无法受理验证邮件 |
| 500 | `INTERNAL_ERROR` | 服务内部异常 |
| 503 | `DATABASE_UNAVAILABLE` | 数据库暂时不可用 |

重复预约/举报和幂等内容冲突使用409 STATE_CONFLICT；验证码限流使用429 RATE_LIMITED，邮件服务无法受理使用503 MAIL_SERVICE_UNAVAILABLE。

## 账号与会话

会话通过 `BOOK_SESSION` Cookie 传递。会话有效期为两小时，Cookie 使用 `HttpOnly`、`SameSite=Lax`，`Secure` 由部署配置控制。前端使用同源请求并让浏览器携带 Cookie。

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

## 系统状态

| 方法 | 路径 | 访问要求 | 响应 |
|---|---|---|---|
| GET | `/system/status` | 访客可用 | 查询成功时返回 `application` 与 `database`，两者均为 `UP`。数据库不可用返回 `503 DATABASE_UNAVAILABLE` |
| GET | `/actuator/health` | 访客可用 | Spring Boot 健康检查，路径位于 `/api/v1` 之外，返回 Actuator 自身格式，例如 `{"status":"UP"}` |

## 教材查询

教材查询字段和权限按SRS规定，搜索结果、详情和图片使用同一教材记录。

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

教材对象还可包含 `author`、`isbn`、`course`、`major`、`description`。新发布/编辑的ISBN必填；历史记录可能缺失，其他选填空值也可能省略。`seller` 为展示用户名，`coverImageId` 是受控图片接口的资源编号。

### 教材详情 `GET /listings/{id}`

`id` 为正整数教材编号。公开教材允许访客查看。`SOLD`、`WITHDRAWN` 仅允许具备有效会话的正常发布者、存在关联预约的买家或管理员查看。历史预约也可用于认定买家关联关系。

返回 `data` 为教材对象，增加 `canEdit` 布尔值；已登录时附 `activeReservationId`（没有有效预约为null），并附 `images` 数组，元素包含 `id`、`isCover` 和 `sortOrder`。例如 `[{"id":208,"isCover":true,"sortOrder":1}]`。图片文件由`GET /images/{id}` 读取，按图片和教材的访问权鉴权。无图片时 `images` 为空数组。访问非公开教材时，匿名用户返回 `401 UNAUTHENTICATED`，无关用户返回 `403 ACCESS_DENIED`。教材不存在返回 `404 RESOURCE_NOT_FOUND`。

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

金额使用JSON数字，后台使用BigDecimal/NUMERIC(12,2)，前端展示两位小数，不进行权威金额运算；接口格式变更须先评审兼容方式。

## 教材发布、管理与图片

所有写操作要求正常学生会话及CSRF。操作者取自会话，输入不包含sellerId、status、withdrawalType。未知操作者字段不能改变归属或状态。管理接口只操作本人教材。

### 发布与编辑请求 ListingInput

| 字段 | 类型/约束 |
|---|---|
| title、publisher | 必填非空字符串，各最多100字符 |
| isbn | 必填字符串，最多32字符；移除普通空格和连字符后符合ISBN-10/13字符结构，10位末位允许X，13位以978/979开头；不唯一，不核验真实书目 |
| price | 必填JSON数字，0～9999999999.99，最多两位小数 |
| condition | 必填NEAR_NEW/LIGHTLY_USED/HEAVILY_USED/DAMAGED |
| author、edition、course、major | 可省略或null，各最多100字符；空白归一为null |
| description | 可省略或null，最多500字符 |
| photoIds | 必填，1～6个互不重复的正整数，属于本人、可用且未被其他教材占用 |
| coverId | 必填正整数，必须出现在photoIds内 |

```json
{
  "title": "高等数学", "publisher": "高等教育出版社", "isbn": "9787040396638",
  "price": 18.50, "condition": "LIGHTLY_USED",
  "edition": "第七版", "photoIds": [208], "coverId": 208
}
```

| 方法/路径 | 输入与成功data | HTTP与失败条件 |
|---|---|---|
| POST /listings | ListingInput → {id} | 201；字段/图片400，未登录401，非正常或非学生403 |
| PUT /listings/{id} | 完整ListingInput → {id} | 200；非本人403，不在售或存在待确认预约409 |
| POST /listings/{id}/withdraw | 无请求体 → {id} | 200；非本人403，非ON_SALE409；取消待确认预约、记录SELF下架及通知 |
| POST /listings/{id}/mark-sold | 无请求体 → {id} | 200；权限/状态同上，取消待确认预约并通知 |
| GET /me/listings | status可选四种教材状态；page=1、size=20 → `Page<ManagedListing>` | 200；page 1～1000000，size 1～100，非法400，未登录401 |
| POST /uploads/images | multipart字段file，真实JPEG/PNG、单张≤5 MB → {id,width,height,sizeBytes,url} | 201；空/损坏/过大400或由上传层413，不支持类型415 |
| GET /images/{id} | 无请求体 → 图片二进制，Content-Type为真实类型，Cache-Control:no-store | 200；不可访问或文件不存在404，不返回ApiResponse图片包装 |

ManagedListing为教材字段加hasPending，封面统一coverImageId；个人列表与详情不缓存。图片尚未绑定且未超过24小时时仅上传者可读，绑定后遵守教材可见性；图片上传和发布分开失败时，不能创建不完整教材。

POST发布、下架和售出支持可选Idempotency-Key：1～128个可见ASCII字符，按用户＋操作目标＋键判定，24小时内相同内容重放原{id}，不同内容409。PUT编辑不承诺幂等键。修改接口失败时前端保留输入；遇409刷新权限/状态，不能自动重试关闭教材。

## 预约查询与申请

预约统一使用后文定义的ReservationView；本节简称Reservation。其基本字段为id、listingId、title、price、buyerId、buyer、sellerId、seller、status、createdAt、cancelReasonCode、cancelReason，选填空值可省略。时间为ISO 8601，买卖双方展示名不是独立角色类型。

| 方法/路径 | 输入/查询 → data | 权限及业务失败 |
|---|---|---|
| POST /listings/{id}/reservations | 无请求体 → Reservation，HTTP 200 | 正常登录用户；本人教材403，不在售/卖家封禁/重复有效预约409 |
| GET /me/reservations | role=BUYER或SELLER（默认BUYER），status可选预约五态，page=1、size=12 → `Page<Reservation>` | 仅本人参与，分页约束同教材查询；参数非法400 |
| GET /reservations/{id} | 无请求体 → Reservation | 仅对应买卖双方；不存在或无关用户404 |
| POST /reservations/{id}/reject | 无请求体 → Reservation，200 | 仅卖家处理PENDING，否则403或409 |
| POST /reservations/{id}/cancel | 无请求体或可选取消原因 → ReservationView，200 | PENDING仅买家可取消；CONFIRMED任一正常参与者可取消，完整规则见后文 |

教材服务在同一外层事务和业务锁内更新教材后调用ReservationService.cancelPendingForListing，自动取消原因和买卖双方通知一并落库。存在待确认预约不能编辑教材；拒绝/取消后允许重新申请，必须创建新预约记录。

## 账号、交易及治理接口

本节补充注册、完整交易、私聊及治理接口。页码从1开始，每页默认12、最大100，页码最大1000000，排序默认创建时间及id倒序。除明确说明外，查询返回200，创建返回201，更新/动作返回200；响应使用公共ApiResponse。所有修改请求校验CSRF，访问角色和账号状态由后端决定。

### 共用数据对象与枚举

| 名称 | 字段/约束 |
|---|---|
| `Page<T>` | items:T[]、total:非负整数、page:正整数、size:1～100 |
| CurrentUser | id、username、role:STUDENT/ADMIN、status:NORMAL/BANNED；与/me结构一致 |
| ReservationView | 前述Reservation字段，加confirmedAt/rejectedAt/cancelledAt/completedAt（可null）、cancelActorType/cancelActorId（可null）、canSendMessage、canReadHistory；服务端计算资格 |
| Message | id、reservationId、senderId、sender:展示名、content、createdAt；本人发送结果还可返回clientMessageId；不返回邮箱/认证信息 |
| ReportView | id、targetType、targetListingId/targetUserId/reservationId（按类型可null）、violationType、reason、status:PENDING/PROCESSED、result:SUBSTANTIATED/UNSUBSTANTIATED或null、resolutionNote/handledAt（待处理时为null）、createdAt；普通用户仅可读本人提交 |
| AdminUser | id、email、username、role、status、activeBan（durationDays、startsAt、endsAt，可null）；不含密码或哈希 |
| ModerationRecord | id、operationId、administratorId或null、actorType、actionType、targetType、targetId、reportId或null、reason、脱敏details、createdAt |
| ViolationType | FALSE_LISTING、MISLEADING_DESCRIPTION、IRRELEVANT_CONTENT、MALICIOUS_TRADING、ABUSIVE_COMMUNICATION，分别对应SRS五种人工核实违规类型 |

所有路径id须为正整数；时间由后端产生。原因和处理说明为非空、去首尾空白后1～1000字符，除明确选填的取消原因外均必填。可选文本省略或null表示未填写，不允许借空值绕过业务必填。举报对象/状态/事件枚举与数据库设计一致。

### 账号、验证码与密码重置（FR-01）

| 方法/路径 | 请求体 | 成功data/HTTP | 前置条件与错误 |
|---|---|---|---|
| POST /auth/email-codes | {email,purpose:REGISTER或RESET_PASSWORD} | {purpose,retryAfterSeconds:60,expiresInSeconds:300}，202 | 访客可用；格式/域名/用途400，频率429，无法受理邮件503；受理不表示送达 |
| POST /auth/register | {email,username,password,code} | CurrentUser，201；不自动登录 | 正确REGISTER验证码、邮箱唯一；无效验证码400，已注册409；不能提交ADMIN角色 |
| POST /auth/password-reset | {email,code,newPassword} | null，200 | 正确RESET_PASSWORD验证码；无效/过期400；更新密码并撤销全部会话，不解除封禁 |

email非空≤254字符，去首尾空白并转小写；username为2～20字符，不唯一；password/newPassword为6～64字符；code为6位数字且不得重复消费。邮箱资格使用经确认的学校域名及地址规则；ADR-0004中的学号格式建议在实际评审后写入配置，不由前端推测或改写邮箱。验证码5分钟有效、同邮箱同用途间隔60秒、一小时最多10次，最多5次错误；失败计数必须保存。

重置密码响应不披露密码、验证码或账号内部状态；验证码与账号/用途不匹配时统一校验错误。管理员只能通过受控初始化创建。SMTP异常不得使尚未完成验证的用户注册成功。

### 预约处理与私聊（FR-08～FR-11）

| 方法/路径 | 请求体/查询 | 成功data | 权限和状态 |
|---|---|---|---|
| POST /reservations/{id}/accept | 无请求体或{} | ReservationView | 仅正常卖家；PENDING、ON_SALE且双方正常；同事务取消其他PENDING并将教材设为RESERVED |
| POST /reservations/{id}/cancel | 可省略请求体或{reason?:string}，原因≤1000字符 | ReservationView | 兼容空请求体；PENDING仅买家，CONFIRMED任一正常参与者可单方取消；终态409 |
| POST /reservations/{id}/complete | 无请求体或{} | ReservationView | 仅卖家完成CONFIRMED；预约COMPLETED、教材SOLD，不要求买家二次确认 |
| GET /reservations/{id}/messages | afterId或beforeId二选一，可省略，正整数；size默认50、最大100 | {items:Message[],hasMore:boolean,nextAfterId:number或null,nextBeforeId:number或null} | 正常参与者且曾确认；无关或从未确认404；已结束仍可读历史 |
| POST /reservations/{id}/messages | {clientMessageId:UUID,content:string} | Message，201；同编号同正文重试返回原消息200 | CONFIRMED且双方NORMAL；正文去首尾空白后1～2000字符；无资格403/409；同编号不同正文409 |
| PUT /reservations/{id}/read-cursor | {lastReadMessageId:正整数} | null | 具有历史读取资格，消息必须属于此预约；旧位置只忽略不回退 |
| GET /me/reservation-unread | 无请求参数 | {items:[{reservationId,unreadCount}],totalUnread} | 正常登录，仅本人且有历史访问资格的预约；只统计对方未读消息 |

消息数组按id升序返回：无游标时取最近size条，afterId取后续最早size条，beforeId取之前最近size条；hasMore表示该次查询方向仍有数据。历史与增量游标只返回实际消息id，无消息时为null；请求不得同时传前后游标。未读提示不逐条发送邮件。详情页可见时每3秒轮询新消息，列表每15秒更新未读；隐藏页面暂停、失败退避，发送失败保留正文。

接受/完成/取消均须在锁内重新认证和检查状态。状态冲突返回409，不能依据旧canSendMessage或页面缓存授予权限。GET预约列表和详情统一返回ReservationView字段。

### 举报提交及本人记录（FR-12）

| 方法/路径 | 请求体/查询 | 成功data | 访问条件 |
|---|---|---|---|
| POST /reports | {targetType:LISTING或USER,targetListingId?,targetUserId?,reservationId?,violationType,reason} | ReportView，201 | 正常登录、非本人对象、无同对象PENDING举报；重复409 |
| GET /me/reports | status可选PENDING/PROCESSED，page、size | `Page<ReportView>` | 仅当前用户提交的举报，不支持指定reporterId |
| GET /reports/{id} | 无 | ReportView | 仅举报人；无关用户或不存在404 |

LISTING必须有targetListingId，不传targetUserId；USER必须有targetUserId及reservationId，不传targetListingId，且举报人和对象必须是对应预约双方。历史非公开教材举报须验证预约参与关系，关联预约也须属于该教材。禁止自举报、额外证据上传和主动撤回，不提供PUT/DELETE举报接口。提交不修改教材/预约状态；被举报人接口不返回举报人身份。

### 管理查询与处置（FR-13、FR-14、FR-16～FR-18）

以下接口均要求正常ADMIN；匿名401、普通学生403。管理查询不返回密码、哈希或认证凭据；一般预约管理不返回聊天正文。

| 方法/路径 | 查询/请求体 | 成功data及约束 |
|---|---|---|
| GET /admin/reports | status、targetType可选，page、size | `Page<ReportView>`；管理员可看待处理及历史举报 |
| GET /admin/reports/{id} | 无 | {report:ReportView,target:教材或用户摘要,reservation:ReservationView或null}；不存在404 |
| POST /admin/reports/{id}/resolve | ResolveInput（见下） | {report:ReportView,operationId}；仅PENDING，已处理409 |
| GET /admin/reports/{id}/messages | beforeId可选，size默认50、最大100 | 消息分页同上；只允许相关PENDING举报且关联曾确认预约，额外记录查阅审计；无合法关联403/404 |
| GET /admin/listings | status为四种教材状态之一、q可选，page、size | `Page<ManagedListing>`；包含非公开记录，不允许直接修改教材 |
| GET /admin/listings/{id} | 无 | 扁平教材详情，加withdrawalType、withdrawalReason、createdAt、updatedAt |
| POST /admin/listings/{id}/withdraw | {reason} | {id,status:WITHDRAWN,operationId}；ON_SALE/RESERVED可处置，SOLD等终态409，取消全部有效预约 |
| GET /admin/reservations | status、listingId、buyerId、sellerId可选，page、size | `Page<ReservationView>`，不含消息正文 |
| GET /admin/reservations/{id} | 无 | ReservationView；访问记录不意味着可随意查聊天 |
| POST /admin/reservations/{id}/cancel | {reason} | {reservation:ReservationView,operationId}；仅PENDING/CONFIRMED；按条件恢复教材 |
| GET /admin/users | q按邮箱或用户名查询、status可选，page、size | `Page<AdminUser>` |
| GET /admin/users/{id} | 无 | {user:AdminUser,banRecords:[{id,durationDays,startsAt,endsAt,reason,releasedAt,releaseType}]} |
| POST /admin/users/{id}/ban | {reason,durationDays:1/3/7/30或null}，null为永久 | {user:AdminUser,operationId}；仅正常学生账号；结束时间服务端推导；已有未解除封禁409 |
| POST /admin/users/{id}/unban | {reason} | {user:AdminUser,operationId}；仅当前被封禁学生，手动原因必填；不恢复旧教材/预约/会话 |
| GET /admin/moderation-records | targetType、targetId、reportId、actionType可选，page、size | `Page<ModerationRecord>`；仅追加审计，无修改/删除接口 |

ResolveInput为{result:SUBSTANTIATED或UNSUBSTANTIATED,resolutionNote,actions?:[{type,targetId,reason,durationDays?}]}。type只允许WITHDRAW_LISTING、CANCEL_RESERVATION、BAN_USER，分别复用上述处置规则；BAN_USER的durationDays必填且允许null。UNSUBSTANTIATED时actions必须为空；SUBSTANTIATED可只记录历史违规而不改变已结束交易。动作目标必须与该举报实际关联，不能借核实接口处置任意对象。处理结果、合法动作、审计和通知必须同事务提交；一项失败全部回滚。批量核实仍须逐条提交各举报结果。

### 统一错误与重复请求处理

重复有效预约、重复待处理举报和幂等内容冲突统一返回409 STATE_CONFLICT；验证码限流返回429 RATE_LIMITED，邮件服务无法受理返回503 MAIL_SERVICE_UNAVAILABLE。

校验错误400，登录缺失401，封禁/越权403，资源不存在404，业务状态冲突409。私有预约、举报、消息对无关用户采用404；教材详情对匿名用户返回401、无关用户403，图片不可访问统一404。接口权限不能由前端路由守卫替代。

创建教材、创建预约、提交举报和重要状态操作支持可选Idempotency-Key：按用户、接口与目标范围、请求键保存成功结果24小时；相同内容重放原结果，不同内容409；失败事务不占用成功结果。过期后仍通过状态检查、条件更新及唯一约束防止重复生效。教材编辑使用完整PUT请求；消息发送使用clientMessageId去重。验证码与认证接口不保存可重放的凭证或验证码结果。客户端对已结束预约重新申请时使用新键并创建新记录。

### 外部邮件适配器（内部契约，不开放HTTP发送接口）

MailGateway.send(to,subject,text,deadline)返回{outcome:ACCEPTED/FAILED/UNKNOWN,providerMessageId?,errorCode?}。to必须来自已验证流程或业务关联，subject≤200字符、正文仅含所需信息，不发送密码/验证码以外的认证秘密或完整聊天正文。SMTP服务商、域名和认证参数经项目组确认后由部署配置提供，不写入文档或仓库凭据。

验证码由EmailCodeService管理发送状态；业务邮件由NotificationWorker处理持久化任务。ACCEPTED只代表邮件服务接受，不能展示为已送达；失败/未知不回滚业务。验证邮件超时恢复、通知重试与领取令牌见系统设计说明书 v1.0 第5.1节（验证码发送与超时恢复）、第5.7节（业务通知重试与领取令牌）。

## 接口验证与版本记录

接口验证覆盖输入边界、响应结构、角色权限、状态转换、重复请求和事务失败回滚，并用真实前后端请求核对契约。预约确认、取消、封禁与消息发送须验证并发情况下的数据和权限一致性；异常响应不得泄露认证信息。


| 版本 | 修订内容 |
|---|---|
| v0.1 | 初始接口目录和部分接口说明 |
| v1.0 | 按SRS v1.0统一完整接口的输入输出、权限、错误及重复请求规则 |
