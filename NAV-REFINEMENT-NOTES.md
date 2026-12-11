底栏精修（源码候选，未完成 Android 编译与真机验收）
- 导航内容区最低高度 60dp → 56dp。
- 加号顶部预留空间 21dp → 17dp；上移 16dp → 14dp，保留完整圆形。
- 加号外圈 elevation 8dp → 3dp，移除额外 translationZ 2dp。
- 首页卡片 elevation 4dp → 2dp，移除额外 translationZ 1dp。
- 保持导航五入口、点击及长按逻辑。
- 截图中的弧形也可能来自被底栏遮挡的第三张卡片圆角；本轮未裁切或删除笔记卡片。
