# 首页卡片：取消阴影与正文两端对齐

- `Design.noteSurface()` 删除偏移的 `LayerDrawable` 阴影层，仅保留纯色圆角与原有细边框；系统 elevation / translationZ 保持为零。
- `Design.noteCardBody()` 为卡片正文启用 `JUSTIFICATION_MODE_INTER_WORD` 与高质量换行。
- `MainActivity.noteCard()` 使用新的卡片专用正文样式。编辑器不受影响，末行遵循 Android TextView 原生排版（通常不拉伸）。
- 未修改数据库、底栏、图片存储或应用版本号。
- 未完成 Gradle 编译及真机渲染验收。
