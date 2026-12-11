# 视觉精修：定向轻阴影

- `Design.noteSurface()`：用两层圆角 Drawable 实现右移 1dp、下移 2dp 的低透明度定向投影，替代系统四周均匀 elevation 光晕。
- `MainActivity.noteCard()`：关闭旧的 2dp elevation，避免双重阴影。
- 不修改底栏几何结构、数据库、笔记内容、图片或录音逻辑。
- 静态核对已完成；Android 编译和实机视觉验收未完成。
