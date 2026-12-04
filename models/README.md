# 分析模型

本目录统一存放类图、状态图、顺序图及配套说明。模型仍按原有草稿和评审状态使用；目录整理不代表已通过评审。

## 如何查看

- 看图：打开下表的图片目录，再点 SVG 文件；状态图另有 PNG。
- 改图：打开对应的 `.mmd` 源文件，用支持 Mermaid 的编辑器编辑或预览。
- 核对覆盖范围：查看[需求追溯矩阵](docs/需求追溯矩阵.md)；类职责见[分析类职责与约束](docs/分析类职责与约束.md)。

| 类型 | 源文件 | 图片 |
|---|---|---|
| 类图（4 张） | [class/](class/) | [class/images/](class/images/) |
| 状态图（4 张） | [state/](state/) | [state/images/](state/images/) |
| 顺序图（13 张） | [sequence/](sequence/) | [sequence/images/](sequence/images/) |

## 文件索引

### 类图

| 编号 | 源码 | 图片 |
|---|---|---|
| CL-01 | [CL-01-textbook-management.mmd](class/CL-01-textbook-management.mmd) | [查看](<class/images/CL-01 教材管理类图.svg>) |
| CL-02 | [CL-02-reservation-trading.mmd](class/CL-02-reservation-trading.mmd) | [查看](<class/images/CL-02 预约交易类图.svg>) |
| CL-03 | [CL-03-governance.mmd](class/CL-03-governance.mmd) | [查看](<class/images/CL-03 平台治理类图.svg>) |
| CL-04 | [CL-04-auth-notification.mmd](class/CL-04-auth-notification.mmd) | [查看](<class/images/CL-04 身份认证与消息通知类图.svg>) |



### 顺序图

| 编号 | 源码 | 图片 |
|---|---|---|
| SD-01 | [SD-01-publish.mmd](sequence/SD-01-publish.mmd) | [查看](<sequence/images/SD-01 发布教材顺序图.svg>) |
| SD-02 | [SD-02-search-supplement.mmd](sequence/SD-02-search-supplement.mmd) | [查看](<sequence/images/SD-02 教材检索与查看详情顺序图（补充）.svg>) |
| SD-03 | [SD-03-request.mmd](sequence/SD-03-request.mmd) | [查看](<sequence/images/SD-03 发起购买预约顺序图.svg>) |
| SD-04 | [SD-04-confirm.mmd](sequence/SD-04-confirm.mmd) | [查看](<sequence/images/SD-04 处理预约申请顺序图.svg>) |
| SD-05 | [SD-05-chat.mmd](sequence/SD-05-chat.mmd) | [查看](<sequence/images/SD-05 交易私聊顺序图.svg>) |
| SD-06 | [SD-06-cancel.mmd](sequence/SD-06-cancel.mmd) | [查看](<sequence/images/SD-06 正常取消预约顺序图.svg>) |
| SD-07 | [SD-07-complete.mmd](sequence/SD-07-complete.mmd) | [查看](<sequence/images/SD-07 确认交易完成顺序图.svg>) |
| SD-08 | [SD-08-ban.mmd](sequence/SD-08-ban.mmd) | [查看](<sequence/images/SD-08 管理员封禁账号顺序图.svg>) |
| SD-09 | [SD-09-withdraw-supplement.mmd](sequence/SD-09-withdraw-supplement.mmd) | [查看](<sequence/images/SD-09 管理员违规下架教材顺序图（补充）.svg>) |
| SD-10 | [SD-10-report-supplement.mmd](sequence/SD-10-report-supplement.mmd) | [查看](<sequence/images/SD-10 提交举报顺序图（补充）.svg>) |
| SD-11 | [SD-11-review-report.mmd](sequence/SD-11-review-report.mmd) | [查看](<sequence/images/SD-11 核实及处理举报顺序图.svg>) |
| SD-12 | [SD-12-admin-cancel-supplement.mmd](sequence/SD-12-admin-cancel-supplement.mmd) | [查看](<sequence/images/SD-12 管理员取消违规预约顺序图（补充）.svg>) |
| SD-13 | [SD-13-manage-listing-supplement.mmd](sequence/SD-13-manage-listing-supplement.mmd) | [查看](<sequence/images/SD-13 卖家管理个人教材顺序图（补充）.svg>) |



状态图索引及联动规则见 [state/README.md](state/README.md)。
