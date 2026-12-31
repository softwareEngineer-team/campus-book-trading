# 分析模型

本目录统一存放类图、状态图、顺序图及配套说明，作为需求分析规约与模型包 v1.0（项目组确认定稿）。需求基准为 [SRS v1.0](../docs/requirements/SRS_v1.0.md)，覆盖关系见需求追溯矩阵 v1。

## 如何查看

- 看图：打开下表的图片目录，再点 SVG 文件；状态图另有 PNG。
- 改图：打开对应的 `.mmd` 源文件，用支持 Mermaid 的编辑器编辑或预览。
- 核对覆盖范围：查看[需求追溯矩阵](docs/需求追溯矩阵.md)；类职责见[分析类职责与约束](docs/分析类职责与约束.md)。

| 类型 | 源文件 | 图片 |
|---|---|---|
| 总类图（1 张，17 个分析类） | [analysis-class.mmd](class/analysis-class.mmd) | [类图.svg](class/images/类图.svg) |
| 状态图（4 张） | [state/](state/) | [state/images/](state/images/) |
| 顺序图（13 张） | [sequence/](sequence/) | [sequence/images/](sequence/images/) |

## 文件索引

### 总类图与汇总预览

| 编号 | 模型 | 源码 | 图片 |
|---|---|---|---|
| CL-01 | 总分析类图（17 类：10 个实体类、7 个控制类） | [analysis-class.mmd](class/analysis-class.mmd) | [类图.svg](class/images/类图.svg) |

![CL-01 总分析类图：17 个分析类](class/images/类图.svg)

总图统一表达身份认证与通知、教材管理、预约交易、平台治理四个业务领域。领域颜色仅用于分组，不代表四张独立类图；SVG 治理区的“用户账号（同一类）”是 User 的视觉引用，不增加类数量。源码逐项列出属性与操作，SVG 为同一模型的手工排版预览，部分操作采用合并文字显示。

修改总图后，应同步核对源码、SVG、[需求追溯矩阵](docs/需求追溯矩阵.md)及[分析类职责与约束](docs/分析类职责与约束.md)。顺序图和状态图编号沿用原编号。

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
