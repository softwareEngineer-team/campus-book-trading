# 拾页前端

校园二手教材平台的基础页面与团队样式参考，使用 Vue 3、TypeScript、Vue Router 和普通 CSS，无新增 UI 组件库。

## 启动

在本目录执行：

```powershell
npm ci
npm run dev
```

访问终端显示的本地地址。环境与后端启动步骤见[开发环境与启动指南](../docs/开发环境与启动指南.md)。

## 页面

| 路径 | 内容 |
|---|---|
| `/` | 教材广场：本地搜索、筛选、排序、补充展示及空状态 |
| `/listings/1` | 示例教材详情 |
| `/publish` | 发布表单、图片选择、封面指定及本地预览 |
| `/login` | 登录与注册表单参考 |
| `/me/listings` | 我的教材参考 |
| `/me/reservations` | 我的预约参考 |
| `/me/reports` | 我的举报及空状态参考 |
| `/reference` | 团队组件与样式参考 |
| `/system/status` | 原有真实系统连接检查 |

教材和个人中心使用 `src/data/demo.ts` 等本地示例数据，均非真实交易记录。登录注册、发布预览不会提交数据；图片仅在浏览器中预览，不上传。接入业务接口后替换数据源，并去掉对应预览提示。`/system/status` 保留真实后端调用。

## 团队如何复用

- `src/App.vue`：共享导航、页面主体、页脚。业务页面放在 `src/views/`，无需重复创建站点导航。
- `src/router/index.ts`：增加页面路由和 `meta.title`。
- `src/styles/main.css`：全局颜色、间距、控件、布局及移动端适配。优先使用 `--color-primary` 等变量，页面专属样式使用 scoped，避免覆盖通用标签。
- `src/components/`：复用 `AppIcon`、`BookCard`、`BookCover`、`StatusBadge`、`EmptyState`。BookCover 是样式示意，正式教材使用实物图片；BookCard 当前接收示例数据类型，接入接口时再统一业务类型及图片展示。
- 普通页面采用 `.container.interior-page`；卡片采用 `.surface`；按钮采用 `.button.button-primary` 或 `.button.button-secondary`；表单使用 `.field` 和 `.form-grid`。
- 状态颜色：绿色表示正常或成功，琥珀色表示等待，灰色表示结束或不可用，红色表示失败。
- 请求继续使用 `src/api/http.ts` 的统一封装；页面参考不绕过现有认证或向数据库写入示例数据。

建议先打开 `/reference` 查看组件实物，再参照发布页、个人中心页开发自己的模块。

## 构建

```powershell
npm run build
```
