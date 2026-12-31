# 2026-12-30 开发版验证记录

## 范围声明

版本 `3.5.0-android.3-dev`，版本码 `30005003`，包名 `zone.yby.edgemusic`。
这是继续移植中的开发构建，**不是按鸿蒙原码百分百还原的验收交付**。界面、布局、动效、词级歌词、真实频谱、后台生命周期等仍有明确差距，见[31项审计矩阵](</root/workspace/EdgeMusic-Android/PARITY-AUDIT.md>)。

原仓库基线：`60afdcfd587676d466b41a48debf280cf13637b9`。最终MainActivity源码SHA-256：`36506796eeb78e477e78f1d5105003737581c127beffebe0c9f82d66f0711463`（2408行）。工程未初始化Git，本轮通过限定代理写入文件、审阅最终源码和独立交叉复核整合，不能提供不存在的Git diff。

## 已运行且通过

| 检查 | 结果 | 边界 |
|---|---|---|
| 收听账本离线测试 | 330条断言通过 | 不含MediaPlayer实机回调 |
| 推荐排序离线测试 | 33场景215条断言通过 | 使用明确标注的Entry测试替身 |
| 播放进度/队列规则测试 | 18项检查通过 | 缓冲/seek/暂停采样、队列别名和当前曲排队 |
| `assembleDebug` | 通过 | 不等于已安装运行 |
| `assembleRelease` | 通过 | 未配置正式发布签名，产物unsigned |
| `lintDebug` | 0 errors，5 warnings | 未关闭规则、未添加错误基线 |
| debug APK签名 | apksigner校验通过，v1/v2均true | 开发签名，不是正式发布证书 |
| APK元数据 | aapt核对版本/包名/云享社名称/原图标 | compile34 / target33 / min23 |

最终构建日志：[构建记录](</root/workspace/EdgeMusic-Android/build-round4-final-checked.log#L96-L114>)。

构建期间先发现compile30低于target33和3处API24专属removeIf，随后安装并校验官方API34平台、用迭代器替换调用后重跑。凭证备份隔离XML也经修正为工具支持的五类domain，并通过release vital lint与debug lint；没有用忽略规则掩盖失败。

最终5项警告：target33并非最新目标；dataExtractionRules仅在31+生效（低版本另用allowBackup/fullBackupContent禁用）；未使用的canvas资源；原样复制的方形原版图标不符合旧版Android图标轮廓建议；时间文字仍需迁移为资源格式化。没有声称“零警告”。

## 代码复核修正

- 准备播放不再直接计次或固定加五秒；基于进度采样累计，使用原版门槛/时段/flush/删除抑制规则。
- 保留未到门槛的最近记录，不把旧开发版未经测量的次数/时长当作真实统计迁移。
- 队列替换先做独立快照；排队当前歌不删除active条目；模式切换持久化。
- prepared/seek/completion/error回调同时校验renderer实例和请求代次；切歌/销毁不保留重复ticker；歌词响应防过期覆盖。
- 暂停、seek、释放、结束分别采样/排空；顺序队尾完成后重播会创建新票；完成后seek的位置保留至新renderer。
- 详情返回保存来源列表；迷你队列入口不再被openPlayer清标志；播放器收起不再强制跳回首页。
- QR修正为180秒单调时钟期限，按NetEase/OMSP各自状态映射；过期/旧尝试不覆盖新状态；NetEase从同次轮询响应取会话cookie。
- 网易云连接及verifyToken路径验证成功后才覆盖凭证。OMSP旧配置保存、完整多账号隔离和来源生命周期仍待迁移，不能把这次修复概括为账户系统完整等价。
- 原版应用图标二进制原样复制，SHA-256 `565eea9f014cbd28963a81a89b998d8e9fa702c33377a01fed5646e550e02a73`；Android实际资源打包可能重新压缩，不把文件字节相同等同于系统桌面显示完全相同。

## 没有执行/不能推断

`adb devices -l`无连接设备；未安装APK、没有真机截图/录屏、没有真实账号登录验收、没有播放或抓取网络音乐。
未验证具体设备的MediaPlayer回调时序、快速连续seek、音频焦点/后台杀进程、无障碍与大字号、折叠窗口、系统媒体面板。
纯Java测试、静态审查和构建通过都不能代替这些验证。当前没有任何整页获得“像素一致”或“动效一致”结论，移植目标保持进行中。
