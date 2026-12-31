# .9-dev 原生扫码接口核验

Android 3.5.0-android.9-dev / 30005009，原版基线 `60afdcfd587676d466b41a48debf280cf13637b9`。本轮针对用户要求“不走网页登录”，只做扫码链路及其必要的账号衔接。未下载 HAP 或运行 HarmonyOS 版本。

## 入口与复测

设置 → 音乐服务 → 选择信任的来源。原生弹窗签发二维码，使用另一台设备上的对应官方应用扫码并检查授权对象。用户确认前不得声称登录成功。重新选择线路会开始一次新登录；不是扫码中途把旧 key 或登录态转交给别的服务器。四个地址由用户提供，服务端是否会自动切换节点以及实际负载均衡效果未经独立验证。

|选择项|地址|匿名读码|最后一次状态查询|
|---|---|---|---|
|网易云音乐 · 负载均衡|[music.dev.yby.zone](https://music.dev.yby.zone/)|540×540 链接转码|等待扫码|
|网易云音乐 · 雨云|[雨云](https://hx0elbtf.cn-nb1.rainapp.top/)|540×540 链接转码|等待扫码|
|QQ 音乐 · QQ 登录|[QQ](https://qm.dev.yby.zone/qq/)|111×111 内嵌图片|等待扫码|
|QQ 音乐 · 微信登录|[微信](https://qm.dev.yby.zone/wechat/)|470×470 内嵌图片|等待扫码|

[初次完整读码记录](</root/workspace/EdgeMusic-Android/qr-round10-probe.log>)中微信查询在 15 秒超时。仅对该预设的状态查询将读取超时调至 35 秒，其余接口仍为 15 秒；[最终匿名记录](</root/workspace/EdgeMusic-Android/qr-round10-checked.log>)四条均收到 HTTP 200、业务码 0、等待状态 0。一次成功不能证明服务持续稳定。使用[按需联网检查工具](</root/workspace/EdgeMusic-Android/tools/check-omsp-qr.py>)执行 `python3 tools/check-omsp-qr.py` 可复测：每个来源匿名签发、创建、检查各一次，禁止重定向。使用项目的 Java 载荷选择逻辑、宿主 ImageIO 与 ZXing 内存识读，不跟随二维码链接，不保存二维码、key 或登录态。它没有运行 Android 的 BitmapFactory、网络栈或屏幕渲染，也没有发送用户凭证。

## 与原版的对应关系

- [Omsp 原码](</root/workspace/EdgeMusic-Core/entry/src/main/ets/account/Omsp.ets#L31-L101>) → [Android 传输](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OmspClient.java>)：保留服务路径前缀及原查询参数，关闭重定向与缓存，扫码前三步不带现有 Token。`/connect/qr/key` 获取 `unikey`，`/connect/qr/create` 返回二维码，`/connect/qr/check` 仅在状态为 2 时接收本次 `cookie`，然后发送到同一端点的 `/connect/status`，要求有效的 `id` 与非空 `name` 才写入。直连仍为独立上下文，仅使用本轮 803 响应的有效会话，并校验身份；不是把第三方 Token 当作网易云直连凭证。
- [SignIn 原码](</root/workspace/EdgeMusic-Core/entry/src/main/ets/account/SignIn.ets#L45-L140>) → [单次状态](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/QrAttempt.java>)、[原生弹窗](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/QrLoginSheet.java>)：三分钟有效，每次查询结束三秒后再查，状态 -1/0/1/2 对应过期、等待、确认和校验。取消、过期及验证失败均不能覆盖当前连接。不同于原版通用 catch，临时网络问题和 HTTP 5xx 才重试，8821 等明确拒绝即停止；不引导打开网页，不模拟验证。
- [AccountCard 原码](</root/workspace/EdgeMusic-Core/entry/src/main/ets/account/AccountCard.ets#L141-L181>) → [绘制](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/QrCode.java>)：180dp 图像、白底、18dp 内边距，底部弹窗可滚动并使用 FLAG_SECURE。兼容 QQ/微信的 `qrurl` 实际为原始图片编码的情况，避免二次编码；仅解码有边界的 PNG/JPEG/WebP 图片。历史网页登录源码保留供追溯，没有注册或编入本次两个 APK。
- [歌单原码](</root/workspace/EdgeMusic-Core/entry/src/main/ets/music/Libraries.ets#L165-L169>) → [主界面](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/MainActivity.java>)：验证后保存 OMSP 用户 ID，歌单列表不再以存在网易云直连凭证为前提。一个 OMSP 连接与一个直连连接可并存；目前不同 OMSP 账号仍共用一个位置。账号凭证沿用 Android 应用私有偏好设置，并未实现[原版加密会话表和独立范围](</root/workspace/EdgeMusic-Core/entry/src/main/ets/account/DeviceSession.ets#L6-L53>)，旧队列与历史的账号隔离尚未完成。不得把开发包视为正式安全发布版。

## 验证范围

[回归记录](</root/workspace/EdgeMusic-Android/test-round10-final.log>)：19 个离线脚本、275542 项 Java 断言/检查（新增扫码 675 项）、Python 6 项、双语资源一致性及原函数差分。历史网页策略和加载模型测试仍保留，不代表安装包有网页入口。[双构建与 lint](</root/workspace/EdgeMusic-Android/build-round10-checked.log#L95-L114>)成功，0 错误、422 警告。[差异复查](</root/workspace/EdgeMusic-Android/diff-round10.log>)基于冻结 .8 源码包的既有文件，新文件另行核对。[包核验](</root/workspace/EdgeMusic-Android/verify-round10.log>)确认调试包 803158 字节、v1/v2 同调试证书签名，仍有 AGP 元数据未被 JAR 签名覆盖的提示。两种包均包含四个预设与原生扫码类，均不包含官方网页登录 Activity。

未连接 ADB 设备；未对真实账号扫码、授权、登录后歌单和持久化做真机验收。若用户复测失败，只需记录线路名、失败阶段和脱敏错误码，不发送二维码、Cookie、Token 或验证码。原直连用户遇到的 `NCM_POLL_API_8821` 没有被证明消失。
