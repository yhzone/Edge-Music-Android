# 贡献与反馈

感谢你帮助改进云享社 Android 移植。

## 报告问题

- 使用 [Issue 模板](https://github.com/yhzone/Edge-Music-Android/issues/new/choose)。
- 说明版本（例如 `3.5.0-android.14-dev`）、Android 版本、屏幕方向、方图/唱片模式、是否能复现。
- 附脱敏截图或 5–10 秒静音录屏。**不要发送账号、Cookie、Token、验证码、二维码或完整播放链接。**
- 播放失败时只需提供播放器显示的阶段码，例如 `OMSP_URL_TIMEOUT`、`NCM_PREP_1/-1004`。

## 开发

1. 从 `main` 创建分支，保持改动聚焦。
2. 阅读 [README](README.md) 的构建和测试说明。
3. 运行相关离线测试；涉及界面时补充布局回归或说明真机复验步骤。
4. 提交 Pull Request，说明对照的 Core 原码位置、验证结果和未验证项。

## 代码约定

- 以 `EdgeMusic-Core` 的 ArkTS 实现为行为依据，不为 Android 方便而简化交互。
- 不把账号、凭据、二维码、Cookie 或播放地址写入日志、测试夹具和截图。
- 网络测试使用合成响应，不访问真实音乐、歌词或封面服务。
- 新增依赖或系统能力时，说明许可证、Android 版本边界和不可等价之处。
- 提交信息使用清晰的中文或英文摘要。

## 测试环境

部分差分测试需要本地 `EdgeMusic-Core` 和 SparkUI v1.3.0 源码；缺少时脚本会明确输出 `skipped`。这不能当作差分已通过。Android 构建还需要 API 34 平台和可执行的 AAPT2。
