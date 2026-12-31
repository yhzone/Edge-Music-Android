# .8-dev 验证记录：网页登录状态与 PCM 输出基础

版本 `3.5.0-android.8-dev / 30005008`，Core dev 基线 `60afdcfd587676d466b41a48debf280cf13637b9`。

## 仍需复测的用户问题

.6 扫码收到 `NCM_POLL_API_8821`；.7 的官方登录页实际白屏，底部却显示“官方站点已打开”。该文案来自主页面加载结束回调，不证明显示成功。此次没有取得真实账号授权结果，不将故障归因于账号、IP 或某种验证。

[官方页](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>)启用宽视口、概览和双指缩放，重排原生控制区。[状态模型](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialPageLoad.java>)要求同次页面收到 `onPageFinished` 和 `onPageCommitVisible`，才允许用户主动采用会话。两者顺序不限；即使两个回调都到了，空白文档也可能已提交，无法证明登录表单实际可见。没有读取网页内容、注入脚本、自动读取会话或伪造登录结果。

覆盖安装后进入「音乐服务 → 官方网页登录 / 安全验证」：

- 看得到官网且已核对账号时才点击「使用此页登录状态」。仍经账号接口验证，外部登录不会自动转成本应用连接。
- 若仍白屏，不要采用未知会话。可点「外部打开官网」，只把固定 `https://music.163.com/` 交给系统，可能由浏览器或官方应用处理，不传送网页凭证。仅反馈底部状态码与外部能否显示，无需提供账号、二维码、链接参数或验证码。
- `NCM_WEB_LOAD_WAIT_COMMIT` 表示收到结束回调，仍等待显示提交。20 秒窗口内只等到结束回调则报 `NCM_WEB_LOAD_NO_COMMIT`；没有等到结束回调报 `NCM_WEB_LOAD_TIMEOUT`。`NCM_WEB_LOAD_READY` 只代表两个回调均到达，不等于登录成功。
- 失败后不自动重载，延迟到达的开始或结束事件不能将失败模型改回加载状态。只有手动重试才重新启动。渲染器退出时销毁失效视图并保留外部入口。纯模型的代次测试不能证明设备内核给同 URL 重载的每一次原生回调都附上正确的导航身份。

[相对 .7 源码包的差异](</root/workspace/EdgeMusic-Android/diff-round9.log>)包含现有登录页与版本变更。新增类单独审查；未更改官方 HTTPS 顶层站点策略、TLS 错误取消、用户明示采用和账号校验要求。

## PCM：独立输出类，不是主播放器已经切换

依据 [Core PcmOutput](</root/workspace/EdgeMusic-Core/entry/src/main/ets/playback/PcmOutput.ets#L57-L169>) 和 [Dynamics](</root/workspace/EdgeMusic-Core/entry/src/main/ets/playback/Dynamics.ets#L31-L79>)，新增 [AndroidPcmOutput](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/AndroidPcmOutput.java>)，在专用串行线程上连接提取器、解码器和 AudioTrack；主线程收取状态快照。只允许调用方已获许可的 content/file URI，仅接受单声道或立体声 PCM16/float，显式拒绝加密样本、其他格式及中途格式切换。缺少编码字段时遵循平台 PCM16 默认值。输入结束先判轨道索引，不把无样本时的负标志误判为加密。

- [帧规则](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmFrames.java>)按 BufferInfo 范围取视图，seek 从前一个同步点解码，向上取整丢弃目标前的帧。只按成功写入字节累计帧数并向节律采样器传递该区间；非整帧返回报错。
- [时钟](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmClock.java>)按 32 位播放头展开，拒绝超过已写入帧的值或歧义回退。采样须短于半个回绕周期，切轨或 flush 后须从零重建。时钟不使用已写入量、解码时间戳或墙钟推测已播放位置。尚未实现 AudioTimestamp 辅助校正。
- 首次格式就绪前暂存 seek。暂停时等待唤醒，不每 5 毫秒空转。尾包即使带 EOS 也先写完，零写超时仍有效；解码结束后等已写帧排空才结束。与原端时长末尾 50 毫秒阈值的精确事件时序未等价。准备超时、切轨和关闭设置取消标志，不能强制终止 Android 阻塞的原生调用。三个资源独立尝试释放。
- 仍由主界面的 MediaPlayer 实际播放。未接入服务所有权、可见节律、FFT、固定十段 EQ、DRC、焦点及路由策略。未使用音乐或用户文件进行解码或试听。

## 可复现证据

[回归日志](</root/workspace/EdgeMusic-Android/test-round9-final.log>)：工程根目录逐一运行 18 个测试脚本，再运行 Python unittest 和资源 `--check`。Java 共 274867 条断言/检查，其中新增播放头 240493、帧边界 20144、网页加载 61；大量为循环计数及数值边界，不是独立页面用例。另有 Dynamics 原函数 432 场景/29376 探针、歌词 483 例/6519 探针、文档 150 例、Python 6 项与双语资源一致性检查。

[首次 lint](</root/workspace/EdgeMusic-Android/build-round9-attempt1.log#L114-L119>)发现显式传入会话 ID 0 不符合 Builder 参数范围，已改用系统默认分配，不屏蔽 lint。[最终构建](</root/workspace/EdgeMusic-Android/build-round9-checked.log#L95-L109>)在 Gradle 8.2.1 / JDK 17 下离线执行 `assembleDebug assembleRelease lintDebug` 成功，0 错误、438 警告，其中 400 条资源未使用。debug v1/v2 验签通过，旧版同一调试证书，仍有 AGP 元数据未被 JAR 签名覆盖的提示；release 未正式签名。[包核验](</root/workspace/EdgeMusic-Android/verify-round9.log>)记录 APK 为 811507 字节，SHA256 `5fe0abb54526fe21e6def8ad8712303bae3910581837b77ebc0843a4bd3a61cd`。ADB 未枚举到设备，没有真机 WebView、播放链、双端截图或录屏验收。
