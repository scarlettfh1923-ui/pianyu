# 第三方说明

片羽运行时零第三方依赖：纯 Java + Android 系统 API，界面矢量图形由代码绘制；应用图标随源码提供，工程内未见第三方素材声明。不随包分发字体或词库。

- 可选服务（用户自备凭证、逐项授权）：DeepSeek API（转写、润色、打标、洞察）、Notion API、腾讯微信读书 Agent API。片羽与这些服务无隶属关系，使用须遵守各自条款。
- 「导入浮墨」只读取用户自己导出的 ZIP 文件格式，不包含浮墨的代码或素材。
- 字体设置页链接到 MiSans、HarmonyOS Sans、OPPO Sans、方正书宋的官方页面；字体文件不随项目分发，导入前请确认自己有权使用。
- 仅测试时可选的依赖：JUnit 4.13.2（EPL-1.0）、Robolectric 4.14.1（MIT），不进入应用运行时。
- 构建工具：Android Gradle Plugin 8.7.3（Apache-2.0）。
- `tests/fixtures/synthetic-594.zip.base64.txt` 是本地生成的合成测试档案，不含真实用户数据。
