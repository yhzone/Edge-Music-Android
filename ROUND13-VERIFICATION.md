# .12-dev：原码对照与待验收清单

基线：Core dev `60afdcfd587676d466b41a48debf280cf13637b9`，Android `.11-dev`（用户确认播放可用）。本轮未主动请求在线音乐、歌词或真实账号。调试包用于覆盖升级测试，不代表全部迁移通过。

## 依据与边界

| 原端位置（entry/src/main/ets） | Android 实现 | 不能由离线结果证明的部分 |
|---|---|---|
| music/Mapping、Catalog、MusicPage:342–380、Libraries:184–207 | CoverSource / CoverRequests / CoverDecoder；歌单索引越界回到首曲，云端地址不当本地 URI 读取。OMSP 码率取 bitrate，兼容 br，直连取 br。 | 已过期地址、需要特殊授权的图片、内容提供方无法重复打开的文件仍可能无图。 |
| music/MusicPage:811–855、916–1000，DiscArt、HeartButton | 800px 主图、160px 邻图、192px 迷你栏和 256px 歌单头请求目标；只有播放中的可见唱片中心旋转。毫秒进度、失败重试、服务确认收藏。 | 像素是请求目标，不代表源图质量。SparkUI 曲线、手势冲突和排版需逐帧对照。 |
| pages/Index，theme/Palette | 480px 会话图、256/320px 背景、主色及饱和色备选、明暗对比修正。 | 对给定颜色对的差分不涵盖 effectKit 选色。模糊为三次可分离近似，状态栏仍由系统着色。 |
| system/SessionArtwork、playback/SystemPlayback、widget/NowPlaying | MediaSession、MediaStyle 和两个私有 AppWidgetProvider；缩略图和模糊背景复用，歌词增量更新，旧曲指令失效。 | Android 版本和桌面决定锁屏图、按钮及裁切；API 23–30 不使用 Android 12 的 XML 轮廓裁剪。活动进程被回收后不承诺继续播放。 |
| music/NightClock、RhythmStage、StageControls、StageOptions | 前台常亮、真实时间、四向漂移、控件隐藏、内容透明度调暗；极简舞台显示当前行与第二行，短句减弱平移。 | 调暗不修改系统亮度；未接音频可视化或系统级常亮显示。 |

## 复核方法

使用 Java 17、Android SDK 34、Gradle 8.2.1。执行 `assembleDebug assembleRelease lintDebug`；按顺序执行 `sh tests/run-*-tests.sh` 对应的每个独立脚本、`python3 -m unittest discover -s tests -p 'test_*.py'`、`python3 tools/import-core-strings.py --check`。差分需要相邻的 Core 检出及支持 `stripTypeScriptTypes` 的 Node，宿主网络替身需要 Android JSON JAR。查看 `build-round13-checked.log`、`test-round13-final.log`、`verify-round13.log`；历史日志不代表当前包。APK、源码与断言统计见同版本 checksums。

## 真机待验收（均非已通过）

1. 从 .11 覆盖安装后验证登录、播放、暂停、进度拖动、断网重试；确认码率缺失时不显示估计值。
2. 选不同封面的曲目快速连续切换，核对迷你栏、主图、邻图、队列、通知、锁屏与桌面没有旧图回写；对照无图、本地内嵌图、离线情况。
3. 明暗模式切换，打开取色与唱片，验证暂停缩至 0.92、前台可见时约 30 秒一圈、长按菜单、标题滑动、减少动效和收藏失败状态。核对横屏、短屏、大字体。
4. 添加两类卡片，拖到窄条、方形和大尺寸，验证歌词切行与标题回退、切歌、红心、点封面返回播放器。分别在 Android 12 前后及厂商桌面验证。
5. 时钟停留跨分钟、锁屏再回前台，检查常亮释放、走时、调暗、轻触、下滑退出；极简舞台验证密集歌词平移、译文与无歌词曲名回退。
6. 同主题、窗口、字体、曲目状态与起始位置采集双端截图/录屏。比对封面占比、间隔、裁切、过渡时间与手势阈值。不要收集二维码、凭证、个人账户信息或播放链接。
