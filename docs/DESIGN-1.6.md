# 片羽 · 藏 / 序 / 无感 — Design System 3.0

不需要的，不出现；需要出现的，遵循同一种秩序。用户在一个页面学会的操作，应能自然迁移到另一个页面。

## 唯一设计参数

`DesignTokens.java` 为 Java 设计值来源；`res/values/design_tokens.xml` 和 `res/interpolator/pianyu_ease.xml` 为原生主题/小组件/动画的镜像，CI 检查一致性。业务页面不得直接定义同类组件样式。品牌启动图和 PDF 纸面排版是独立媒介，不强制套用移动屏幕尺寸。

| 角色 | 统一规范 |
|---|---|
| 普通卡片 | 14dp 圆角；16dp 内容边距。笔记头部因48dp菜单触摸区采用4dp顶部光学补偿 |
| 小控件 | 8dp |
| 应用内弹窗 | 20dp；最大400dp窗口、两侧16dp屏幕留白（窄屏自适应）；32%遮罩；支持系统模糊时启用 |
| 圆形/输入胶囊 | 24dp（48dp高的半径） |
| 页面与间距 | 4/8/12/16/24/32dp；固定控件宽高使用具名语义参数 |
| 正文 | 16sp（大字19sp）、Regular、1.40/1.65倍行距；系统中文无衬线字体 |
| 文字层次 | 标题21sp、小标题17sp、操作14sp、辅助12sp、统计22sp |
| 图标 | 22dp视觉尺寸、1.7/24基准线宽、圆形端点；可点击图标48dp触摸区 |
| 颜色 | 原有纸白、墨灰、青黛绿不变；危险操作仅在明确的确认场景使用警示色 |

## 公共组件

`Design` 提供 card / article / button / toolbarIcon / chip / navigationItem / setting / toggle / check / input / editor / seek / playbackButton / playbackState / disclosure / emptyState / status / showFeedback / dialog / dangerDialog / datePicker / timePicker。业务回调、数据权限与 AI 请求继续由原页面管理。弹窗共用原生框架外观和按钮规范，确认/单选/菜单/日期布局因内容职责不同而保留原生结构；三按钮弹窗采用文字按钮以减少小屏拥挤。系统权限、系统文件选择器由 Android 控制，不强制套皮。

## 统一运动

`AppMotion`：可取消的进入动画和恢复初始状态，使用 cubic-bezier(.2,0,0,1)。一级页面180ms，详情300ms/6dp，折叠展开及箭头160ms。原生弹窗240ms进、160ms出，采用相同缓动。重复刷新同一详情不重新播放入场；原有返回位置恢复机制保留。系统或应用减少动效时直接进入目标状态。没有引入真实共享元素、手势驱动底部弹层或实时底栏毛玻璃；这些尚需 Android 环境实测。MICRO/SHEET 为预留规范，并非本版已实现的动效。

## 防止设计退化

`tests/design_lint.py` 检查 MainActivity 中控件直接创建、硬编码色值、字号、圆角、动画时长及尺寸/间距，检查公共组件调用与 XML 镜像值。新增 Activity/Fragment 时应扩展扫描范围；该检查是静态规则而不是像素测试，也不是 Android Lint。任何例外应记录具体原因，优先修改公共组件而不是复制样式。

## 安全与验收

不得隐藏原文来源、AI 生成标识、上传/收费确认、录音状态、不可逆风险及错误提示。数据库、录音格式、档案与 AI 协议保持不变。实际字体、原生控件细节、各 OEM 系统弹窗、触摸与动画仍需真机验证。完整验收见 RELEASE-CHECKLIST.md。
