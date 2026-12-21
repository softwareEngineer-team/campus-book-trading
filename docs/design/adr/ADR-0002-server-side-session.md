# ADR-0002 服务端会话与 Cookie 身份认证

| 项目 | 内容 |
|---|---|
| 状态 | 待评审 |
| 编写日期 | 2026年12月18日 |
| 适用范围 | 登录凭证的签发、传递、校验和撤销 |
| 关联需求 | SRS v1.0 FR-01、FR-14、NFR-02、BR-11 |
| 核对版本 | 主分支 `012aabea8ac334332f3077f2cb1d065f706e2041` |

## 1. 背景

系统需要识别当前用户，并根据账号状态、角色和具体业务关系控制访问。FR-01 要求提供登录、退出和密码重置功能，FR-14 要求封禁账号后，原有登录凭证不能继续用于业务操作。因此，凭证方案需要支持服务端主动撤销，不能只依靠浏览器删除本地信息。

现有设计进一步约定，退出时撤销当前会话，密码重置及封禁时撤销该用户的相关会话。浏览器中的登录凭证即使尚未到期，也应在撤销后失效。该约定决定了服务端需要保留可查询、可删除的认证状态。

2026年12月15日，账号模块开发者在项目群说明，不依赖邮件的部分已在本地完成开发和测试，并推送至 `auth-login(zlf)` 分支。注册邮箱资格与登录会话分属不同问题：邮箱限制用于减少重复注册，会话撤销用于阻止已有凭证继续操作。邮箱规则及其讨论依据见 [ADR-0004](ADR-0004-student-email-registration.md)。

## 2. 方案比较

| 方案 | 凭证校验与撤销方式 | 本项目需要承担的成本 |
|---|---|---|
| 自包含 JWT，仅验证签名和有效期 | 服务端可校验令牌本身；令牌签发后，单靠签名与到期时间无法立即撤销它。 | 若满足退出、封禁后的即时失效要求，需要增加撤销名单、账号版本号或其他服务端检查。 |
| 服务端会话 | 浏览器持有随机令牌，服务端保存会话，按会话是否存在及是否过期识别用户。 | 每次凭证校验需要查询会话及账号状态，同时维护到期记录。 |

Cookie 是浏览器传递凭证的方式，JWT 是令牌格式，两者并非互斥选项。本次比较的核心是认证状态是否由服务端保存，以及系统如何使已经签发的凭证失效。

系统采用单一后端应用，尚无跨多个独立服务验证令牌的需求。服务端会话可以直接利用现有数据库完成签发、查询和撤销，处理方式与账号治理要求相符。

## 3. 决策内容

采用数据库保存的服务端会话，浏览器通过 `BOOK_SESSION` Cookie 传递随机令牌。数据库仅保存令牌的 SHA-256 摘要，认证时将请求令牌计算为摘要，再查询对应会话、到期时间和用户信息。登录令牌用于标识会话，不包含前端可以自行修改后生效的角色或权限信息。

当前实现使用安全随机数生成32字节令牌，并进行 URL 安全的 Base64 编码。会话有效期为两小时。登录成功后签发新令牌，并撤销当前浏览器携带的旧会话；退出时删除当前会话，并清除相应 Cookie。密码重置及封禁流程应调用用户会话撤销能力，同时执行账号状态和业务规则检查。

会话 Cookie 设置 `HttpOnly` 和 `SameSite=Lax`。`HttpOnly` 限制页面脚本直接读取会话 Cookie，`SameSite` 用于限制部分跨站请求携带 Cookie 的行为。正式 HTTPS 部署应启用 `Secure`，使浏览器仅通过 HTTPS 发送该 Cookie；本地开发通过配置控制该属性。

由于浏览器会自动携带 Cookie，修改请求仍需进行 CSRF 校验，防止其他站点利用用户的登录状态发起请求。前端按 API 约定获取 CSRF 令牌，并在登录、退出等修改请求中携带指定请求头。登录成功后需要重新获取 CSRF 令牌，再发起后续修改请求。

服务端在认证时查询账号当前状态，封禁账号不得继续执行业务操作。对可能与封禁、密码重置等操作并发的业务写入，还应在事务取得业务锁后重新核对相关凭证和账号状态，避免仅依赖请求开始时的认证结果。事务控制方式见 [ADR-0003](ADR-0003-business-consistency.md)。

## 4. 选择理由与影响

服务端会话使凭证撤销具有明确的数据操作：删除一条会话使当前登录失效，删除用户全部会话使该用户已有登录失效。账号封禁后，后续请求还需通过账号状态检查，从而将登录识别和账号治理保持一致。

数据库保存令牌摘要，可以减少数据库内容泄露后直接取得原始会话令牌的风险。它不能替代 HTTPS、日志脱敏或页面安全措施，原始令牌仍需在签发和传输过程中受到保护。

这一方案增加了认证查询和会话清理的成本。数据库不可用时，系统无法正常确认用户身份，需要返回明确错误，不能继续放行业务请求。若将来增加后端实例，会话也必须继续使用共享存储，不能分别保存在各实例的进程内存中。

Cookie 认证还要求前后端统一处理同源访问、代理和 CSRF。部署时应核对 `Secure` 配置，开发时也不能将关闭 CSRF 作为解决联调问题的长期方案。页面脚本即使不能读取会话 Cookie，仍可能在页面受到攻击时发起操作，因此权限校验和输入处理仍需保留。

## 5. 实现情况与验证要求

核对版本中的 `SessionService` 已实现令牌生成、摘要计算、两小时有效期、会话签发、当前会话撤销及按用户撤销全部会话。`SessionMapper` 已提供会话与账号关联查询，并排除到期会话。`SecurityConfig` 已接入 Cookie 认证、账号封禁检查和 CSRF 校验，API 文档也记录了前端调用方式。

当前使用的是应用自行管理的数据库会话。安全配置中的 `SessionCreationPolicy.STATELESS` 用于禁止依赖 Spring Security 自动保存的 HTTP 会话，不代表系统没有服务端会话数据。

主分支已包含登录相关代码，注册页仍提示邮箱验证暂未开放，密码重置、封禁及完整联动流程也尚未完成。后续集成应确认相关用例实际调用了撤销方法，并核对请求进入事务后的凭证和状态复查。

验证至少应覆盖：退出后重用旧令牌被拒绝；会话到期后不能访问受保护接口；账号封禁后旧凭证不能继续操作；密码重置后原会话失效；缺少或携带错误 CSRF 令牌的修改请求被拒绝。正式部署还应检查 Cookie 属性和 HTTPS。本记录依据代码及文档整理，未将上述场景记为已通过。

## 6. 依据

- 项目群讨论记录，2026年12月15日17:26～17:27：账号模块开发者说明不依赖邮件部分的开发进度，以及注册邮箱限制的理由。
- [SRS v1.0](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/docs/requirements/SRS_v1.0.md)：FR-01、FR-14、NFR-02 及 BR-11。
- [系统设计说明书 v0.1](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/docs/design/系统设计说明书_v0.1.md)：第2.5节身份认证选型、第9.2节登录凭证及退出机制、第9.4节封禁后的凭证失效。
- [SessionService.java](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/backend/src/main/java/com/campus/booktrading/auth/service/SessionService.java)与[SessionMapper.java](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/backend/src/main/java/com/campus/booktrading/auth/mapper/SessionMapper.java)：会话生成、保存、查询及撤销。
- [SecurityConfig.java](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/backend/src/main/java/com/campus/booktrading/auth/config/SecurityConfig.java)与[API 接口文档 v0.1](https://github.com/softwareEngineer-team/campus-book-trading/blob/012aabea8ac334332f3077f2cb1d065f706e2041/docs/design/API接口文档_v0.1.md)：认证过滤、CSRF 及账号会话接口约定。
