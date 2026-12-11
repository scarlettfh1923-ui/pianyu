# 片羽 3.4：源码审查与风险修复记录

## 基线与改动
基线：`Pianyu-v3.3.14-risk-fixes-round2-source.zip`。保留此前两轮针对标签计数、候选标签属性、标签迁移和档案图片校验的修复。

本轮修复：`Restore.java` 原先要求 `tags` 表完全为空才能恢复，但 `MainActivity.onCreate()` 会先构造 `TagJobs`，其构造器调用 `seedFoundations()` 自动创建30个基础标签。因此，新安装首次启动后即无法通过“空白资料库”恢复校验。本轮改为：仅允许已经预置的基础标签；若存在成长/人工标签或分类关联，仍拒绝恢复。Schema 2 归档恢复时，`Knowledge.importData()` 将替换预置标签，保持归档标签ID。Schema 1 保留预置标签。

构建配置：`versionCode=124`，`versionName=3.4`；未改变数据库版本。

## 检查范围
核对了 Store 数据库迁移与保存、Knowledge 标签初始化和计数、TagJobs 初始化、Restore 与 ArchiveInput 图片校验、首页卡片正文的对齐设置、Gradle 版本信息，并执行源码静态断言、模拟 SQLite 恢复前置条件、ZIP 完整性检查。

## 仍未解决或未验证的风险
- 本环境未找到可用 Android SDK / Gradle，未进行 Android 编译、资源链接、APK 安装或设备回归测试。
- 草稿 SharedPreferences 提交在数据库事务提交之后；提交失败时仍可能出现“数据库已恢复、草稿未恢复”的部分完成状态。
- 恢复时数据库事务和音频/图片文件复制不具备跨介质原子性；失败时会清理新复制文件，但进程崩溃场景未测试。
- 图片原位预览、键盘白条、底栏裁切和两端对齐的实际效果均未经过设备验收。
- `Store.save()` 仍会调用 `PlainNoteTypography.display()` 规范化正文，可能改变用户输入文本；本轮没有贸然调整数据语义。
- 标签升级、旧档案导入和 AI 分类尚未经过 Android 仪器化测试。

**发布判断：3.4 源码候选版，非经编译验收的正式发布包。** 请在有 Android SDK 的环境构建并完成真机验收，安装前备份原始数据。
