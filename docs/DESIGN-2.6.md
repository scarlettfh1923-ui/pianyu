# v2.6 液态材质实验

参考 Apple Meet Liquid Glass (https://developer.apple.com/videos/play/wwdc2025/219/) 与 Materials HIG；独立 Android 实现，不是 Apple 原生材质。参考 Android 官方 RuntimeShader / AGSL 文档 https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl 。

## 材质
- 阅读卡片始终不透明，导航图标保留方案 A，无选中胶囊。删除 2.5 光学折光带、双描边、绿色渐变与厚阴影。弹窗继续使用方案 C。
- 首页输入框与导航共享单一底部采样。RuntimeShader 计算圆角矩形有符号距离、法向和限定在边缘附近的像素偏移；使用原背景与加权九点采样的雾化背景混合。局部触摸光泽随位置变化，释放后衰减，减少动效设置时关闭。
- 10dp 边缘计算区（不是可见描边）、7dp 最大像素偏移、32dp 垂直采样余量、每48ms最多重采样一次；低分辨率上限512。底栏上缘渐入背景。具体观感及流畅度需在 Android 验证。
- API33+尝试 AGSL；API31–32 局部模糊；低内存、旧系统、失败降级为实体。输入框在非AGSL模式下为白色实体。菜单、录音与确认弹窗保留系统跨窗口模糊及中性覆盖，不实现跨窗口折射，不能称为完整 Liquid Glass。
- 原有统一微弹、录音呼吸及来源坐标缩放保留；没有实现双向连续共享元素形变。

## 验证
本地纯 Java、桌面 SQLite、设计静态检查及 Java/XML 解析已执行；Android 原生 shader 构造测试已加入 smoke，未执行。无 Android SDK/Gradle/adb，未编译 APK 或验证实际 GPU 输出、性能、API。此前 HTML 原型仅为视觉参考，与本版 Android 输出不同。
