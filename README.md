# 云享社 3.5 Android 移植

[![Release](https://img.shields.io/badge/release-3.5.0--android.23--dev-blue)](https://github.com/yhzone/Edge-Music-Android/releases)
[![Android](https://img.shields.io/badge/Android-6.0%2B-3ddc84)](https://developer.android.com)
[![Java](https://img.shields.io/badge/Java-17-orange)](https://openjdk.org)
[![Status](https://img.shields.io/badge/status-development-yellow)](CHANGELOG.md)

原版基线为 [`Edge-Music/Core`](https://github.com/Edge-Music/Core) 的 `dev` 提交 `60afdcfd587676d466b41a48debf280cf13637b9`。目标是按原有 ArkTS 代码迁移功能、UI、布局、交互、状态和动效，**不是功能相似的播放器**。

> 这是 Android 移植分支，不是上游官方发布。开发版 APK 仅用于测试和反馈；登录、在线播放、封面网络加载与系统媒体能力仍依赖你的账号、服务配置和真机环境。

## 快速导航

- [下载最新开发版](https://github.com/yhzone/Edge-Music-Android/releases)
- [版本变更](CHANGELOG.md)
- [逐页差异审计](PARITY-AUDIT.md)
- [.23 回归清单](ROUND24-VERIFICATION.md)
- [贡献与反馈](CONTRIBUTING.md)
- [安全说明](SECURITY.md)
- [上游项目](https://github.com/Edge-Music/Core)

## 当前状态

| 项目 | 状态 |
| --- | --- |
| 版本 | `3.5.0-android.23-dev` / `30005023` |
| 最低系统 | Android 6.0（API 23） |
| 编译 / 目标 | compileSdk 34 / targetSdk 33 |
| 播放器 | 封面、唱片/方图、歌词、进度、两排播控 |
| 主题 | 明暗、8 组强调色、封面取色、可恢复设置 |
| 宽屏 | 左侧歌词 + 右侧独立播放器卡片 |
| 真机验收 | 待同条件截图和录屏复验，见[验收清单](ROUND24-VERIFICATION.md) |

当前源码为 **`3.5.0-android.23-dev` / `30005023`**，见[构建配置](<app/build.gradle#L9-L20>)。双端视觉和动效仍未验收；[逐页审计](<PARITY-AUDIT.md>)按版本保留历史，不把旧结论当成当前能力。

## 下载与安装

1. 打开 [Releases](https://github.com/yhzone/Edge-Music-Android/releases)，下载最新的 `-debug.apk` 和校验文件。
2. 直接覆盖安装即可，不需要先卸载或清除应用数据。
3. 打开应用，从已连接服务的搜索、歌单或本地列表选择一首有权播放的歌曲。
4. 若封面或播控仍有异常，请反馈竖屏/宽屏、唱片/方图、刚切歌与否，并附脱敏截图；不要发送账号、Cookie、验证码、二维码或完整播放链接。

## 构建

需要 JDK 17、Android SDK API 34 和 Gradle 8.2.1+（仓库已包含 Wrapper）。

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
export ANDROID_HOME=/usr/lib/android-sdk
./gradlew --no-daemon assembleDebug assembleRelease lintDebug
```

本仓库的 [`gradle.properties`](gradle.properties) 为当前 arm64/proot 设备配置了 `android.aapt2FromMavenOverride=/usr/bin/aapt2`。普通开发机如果不需要这个覆盖，请删除该行，或在命令行传入适合本机 SDK 的路径；不要直接复用本机 Ubuntu 的可执行文件路径。

## .23-dev：逐字歌词高频采样、拖动预览和格式补齐

- 歌词页可见且播放时以 50ms 读取 MediaPlayer 真实位置，驱动行切换、逐字扫光、播放页小歌词和舞台当前行；通用进度仍为 250ms。
- 暂停、缓冲、后台或样本超过 150ms 未更新时停止外推并回落到真实位置，避免高亮超前。
- 拖动播放器或歌词页时间轴时即时预览目标行和扫光，seek 完成后用真实位置校准；预览期间暂停旧位置采样。
- 支持 QRC 二元组逐字时间戳；末词长音优先使用行尾或曲目时长；重叠词尾截断到下一词；单行首时间戳不再伪装成逐字扫光。
- 普通 LRC 与 YRC 合并时保留空格、标点和遮蔽词的真实显示文本，同时保留可对齐的逐字时标。
- 搜索页同步 Core 按钮/类型 chips/最近搜索历史，并修复搜索时重置类型的问题。

详见[.23 回归清单](ROUND24-VERIFICATION.md)。

## .22-dev：歌曲 ellipsis 菜单按 Core 面板重做

发现页歌曲行的 ellipsis 不再使用系统文本列表，而是打开 Core `CollectionPanel` 风格的底部面板：封面/标题/副标题/来源、收藏和下载按钮、下一首播放/查看歌手/查看专辑描边按钮、本机歌单加入/移除和新建歌单入口；本地歌曲保留附加歌词入口。详见[.22 回归清单](ROUND23-VERIFICATION.md)。

## .21-dev：发现页按 Core 重排与离线下载导入

- 发现页按 Core `MusicPage.discovery` 重排：今日歌曲卡片（首曲封面、说明、40dp 播放按钮）、小型描边模式切换、听歌足迹行、前三首歌曲、横向“为你选的歌单”和“排行榜”卡片、“继续听”及剩余歌曲。
- 歌曲行改为 48dp 封面、16sp 中等标题、来源标签和副标题、时长与 ellipsis 菜单；移除临时“常用入口/最近播放”区块。
- 推荐刷新部分来源失败时改为卡片内紧凑警告；登录过期时提示重新登录；有其他数据时不再用 toast 提示“部分推荐加载失败”。
- 下载完成后的音频会导入本机离线列表，并尽力保存歌词侧车和应用私有封面；支持 App 未运行时完成后恢复核对。详见[.21 回归清单](ROUND22-VERIFICATION.md)。

## .20-dev：播放器主控制行居中

用户截图显示播放页底部主播放按钮偏右。原因是左侧“顺序”按钮比右侧队列图标宽，四个等权重间隔把中间按钮推偏。现在左右外侧按钮改为等宽，播放按钮中心与整行中心一致；生产界面回归增加主按钮水平中心断言。详见[.20 回归清单](ROUND21-VERIFICATION.md)。

## .19-dev：主题保存失败提示与版本显示

主题和播放器外观改动改用可检测结果的持久化写入；磁盘写入失败时在主题设置底部显示 Core 的“无法保存，重启后将恢复上次设置”警告。设置 → 关于现在显示实际版本号，便于确认安装的是哪个开发包。详见[.19 回归清单](ROUND20-VERIFICATION.md)。

## .18-dev：回填歌单曲目封面

用户反馈歌单内的小封面和播放器大封面缺失。网易云歌单详情现在按 Core `orderedTracks` 规则补齐缺失曲目详情，并为缺失封面的曲目批量调用 `songDetail` 回填；OMSP 歌单详情若曲目缺少封面，会在后台用 `/song/detail` 的 artwork 逐首补图并分批刷新列表，不阻塞首次显示。另保留 `.17` 的 OMSP 负数错误码修复。

详见[.18 回归清单](ROUND19-VERIFICATION.md)。

## .17-dev：修复 OMSP 负数错误码被误报为 RESPONSE

用户反馈“一开始可以播放，过一段时间提示 `OMSP_URL_RESPONSE`”。定位到 OMSP 会话过期或服务端返回负数错误码时，`OmspClient` 把错误码拼成 `API_-1` 这类格式；错误码白名单不接受它，于是被统一改写成 `INVALID_RESPONSE`，最终显示 `OMSP_URL_RESPONSE`。现在负数错误码按 `API_NEG_...` 保留，界面会显示真实阶段码，并将 401/403/负数错误提示为“登录可能已过期，请重新登录”。详见[.17 回归清单](ROUND18-VERIFICATION.md)。

## .16-dev：沉浸式系统栏、真实音频律动与转场补齐

- 状态栏和底部导航栏改为透明，应用内容延伸到系统栏下方；通过 WindowInsets 避让状态栏、手势导航条和刘海/挖孔，系统栏图标仍随明暗主题切换。设置、舞台和时钟页都保留安全区。
- “律动歌词”接入真实音频频段：Android `Visualizer` 读取当前 MediaPlayer 的 FFT，经低/中/高三频段映射驱动 Core 同款五段条；仅播放、前台、有歌词、未浏览时运行。首次开启才请求 `RECORD_AUDIO` 权限，拒绝或设备不支持时关闭并提示，不伪造波形。
- 补齐设置关闭/进入、宽屏设置详情切换和迷你封面切换的离场/入场；离场快照不接收点击、不进入无障碍树，检测到密码输入时跳过快照。
- 继续修正 shared-axis 透明度、沉浸退出、按压瞬时缩放、背景渐变和按显示尺寸计算的模糊半径。

本版新增 `RECORD_AUDIO` 权限；只有手动开启“律动歌词”才会弹出系统授权提示。详见[.16 回归清单](ROUND17-VERIFICATION.md)。

## .15-dev：OMSP 播放与播放器细节修复

用户反馈 `OMSP_URL_RESPONSE`、重新登录后 `OMSP_URL_SOURCE`，以及封面两侧出现上一首/下一首小封面。本版据此修复：

- `/song/detail` 兼容对象、数组、`{songs:[...]}`、嵌套 `{data:...}` 和字符串 `meta`；非法 JSON/结构分别显示 `OMSP_URL_JSON`、`OMSP_URL_DETAIL`，不再吞成笼统的 `OMSP_URL_RESPONSE`。
- 登录生成新 scope 时，按 Core `MusicModel.changed` 清理旧 scope 队列、历史和歌单；启动恢复队列时拒绝包含失效远程 scope 的快照，保留本地条目。
- 播放器封面不再显示上一首/下一首小封面，封面统一使用无邻居的 16dp 边距；设置页移除相邻封面开关。
- 主题开关补齐 SparkUI `chart1-4` 分组色、暗色轨道/拇指和可访问性；服务页去掉重复返回/标题；设置菜单图标改为 32/16dp 分组色块。
- 动效对齐：shared-axis 无快照时的进入透明度分段、沉浸舞台/时钟 150ms 退出、按压瞬时缩放、背景渐变不参与淡入淡出、背景模糊按实际显示尺寸计算。
- 收藏粒子改为服务确认成功后才播放；队列定位动画跟随歌词 `still` 开关；旧 `auto`/未知外观值规范化为 Core 的 `system`/`blue`。

仍需真机复验 OMSP 实际响应、重新登录后的旧队列清理和双端动效。详见[.15 回归清单](ROUND16-VERIFICATION.md)。

## .14-dev：按实拍布局修复播放器

收到竖屏实拍后，确认上一版不是单纯缺图：播放器的横向撑开控件被错误地按纵向 `WRAP_CONTENT` 测量，导致封面高度为 0、底部播控溢出屏幕。现仅封面区域拥有剩余高度权重，顺序/上一首/播放/下一首/队列两排使用固定原版高度，唱片和方图能在同一位置切换。生产类 Robolectric 测量：旧版封面 `0px`，修订后同条件 `1531px`；分栏和短横屏也有非零封面与完整末排。

本版还接入原版的可换行主题选择、封面取色恢复、36dp 滑轨命中区、拖动取消回滚，以及宽屏歌词和右侧播放器的独立层。请从原有列表打开同一首歌，先看封面是否出现，再试暂停、切换唱片、歌词和主题。仍需真机复验，不能把框架测量当作像素级验收。

## .13-dev：播放页封面与动效专项

可从 .12 覆盖安装，不必先卸载。先从原有列表打开一首能播放的歌，对比迷你栏与主图，再试快速切歌、暂停、恢复和唱片模式。若仍异常，请说明是空白、上一首残留、裁切、尺寸还是清晰度问题。可提供脱敏短录屏，无需账号、二维码、链接或日志。

- 迷你栏与主图保留正在显示的图层。主图在首张同源位图可见时入场，高清图随后替换，不从头再动一次；缺图时优先复用同曲返回值和已解码图片。切歌后旧图只能作为短时过渡，不能写回当前媒体会话。
- 页面切换、暂停缩放、迷你栏、背景、收藏粒子和歌词行明暗按原版及 SparkUI 1.3.0 参数调整。系统动画关闭或设置中打开“减少动效”会影响观感。详见[本版验收清单](<ROUND14-VERIFICATION.md>)。仍未验证用户现场和双端逐帧观感。

## .12-dev：封面、播放器、桌面卡片与夜间时钟

用户已确认 .11 可以播放。建议直接覆盖安装，不卸载、不清数据。新版本保留已能播放的登录、地址解析与 MediaPlayer 路线。封面异步读取，失败保留占位；播放时尝试向系统媒体会话和通知发布曲目信息及封面。

- 在 **设置 → 主题与播放器** 调整封面取色、模糊、背景浓度、圆角、相邻封面、唱片、收藏粒子、触感与减少动效。唱片不是默认选项。点击封面进歌词，长按打开歌曲菜单，左右滑切歌。
- 在 **桌面 → 添加小组件 → 云享社** 选择“音乐播控”或“桌面歌词”，拖动调整尺寸。歌词会显示到桌面；对隐私有要求时不要添加。进程终止后不依赖旧卡片指令自动播放，重新打开应用再操作。
- 播放器右上角更多菜单 → 息屏时钟。实际是应用前台常亮页面，**不是系统熄屏显示**。轻触隐藏或唤醒控件，长按调样式，横滑切歌，下滑退出。默认 4 秒隐藏控件、12 秒调暗内容，时钟每分钟挪动一次。长时间常亮仍会耗电。
- 全屏律动现接原版极简模式，歌词跟随播放，无真实音频频谱；旧版固定高度的示意柱已删除。详见[本轮验收清单](<ROUND13-VERIFICATION.md>)。

## .11-dev：登录后播放一直显示解析中

用户已确认 .10 能登录。覆盖安装，不卸载、不清数据。先从已连接服务的搜索或歌单重新选择有权播放的歌曲，确认实际出声、进度和暂停。旧队列中混入的其他服务条目不会自动改派到当前服务。

此版按当前 OMSP 身份和所选音质获取地址，同时检查网易云直连的返回码。普通 HTTP 媒体地址只尝试同主机 HTTPS，不关闭明文限制；仅支持 HTTP 的服务可能无法播放。获取地址限时 30 秒，打开和准备播放器合计限时 20 秒，加载时按暂停可取消。失败时只需反馈播放器显示的完整阶段码，例如 `OMSP_URL_TIMEOUT` 或 `NCM_PREP_1/-1004`，不要提供链接、二维码或登录数据。

测试：安装宿主包 `libandroid-json-java` 或设置 `ANDROID_JSON_JAR` 指向其 JAR 后执行 `sh tests/run-stream-tests.sh`。宿主库不进 APK。测试用虚构服务响应，禁止真实网络；无法证明在线服务及设备解码可用。见[回归日志](<test-round12-final.log>)。

## .10-dev：同机截屏扫码紧急修复

二维码显示时允许系统截屏。不要关闭扫码弹窗，切到对应官方应用，如其支持相册扫码，可从“扫一扫”选取截图。请核对授权对象，勿转发二维码，使用后删除截图。切回时复核三分钟期限；进程被回收后不恢复旧二维码。详见[修复差异](<diff-round11.log>)、[离线验证](<test-round11-final.log>)和[包核验](<verify-round11.log>)。第三方扫码器是否允许从相册登录需真机确认，非本应用可控制。

## .9-dev：原生扫码，不经过网页登录

设置 → 音乐服务：网易云负载均衡、雨云、QQ 音乐（QQ 或微信）均使用第三方 OMSP 服务，另保留网易云直连扫码及自定义 OMSP 地址。仅在信任该服务时选择。扫码登录后验证身份，验证成功才替换当前 OMSP 连接，不覆盖网易云直连账号。退出弹窗即取消，不将已有会话传给其他服务。不提供网页跳转。当前是一个直连、一个 OMSP 位置，并非多服务同时连接。新增[扫码核验记录](<QR-VERIFICATION.md>)区分匿名读码和账号授权结果。

## .8-dev 历史：官方网页白屏与本地 PCM 输出基础

用户在 .7 看到“官方站点已打开”，但网页实际空白。新版本启用宽视口、概览缩放和双指缩放，缩短原生提示区；[加载状态](<app/src/main/java/zone/yby/edgemusic/OfficialPageLoad.java>)同时等待主页面加载结束和显示提交回调。两者到齐仍不能证明登录表单可见。20 秒内只收到结束回调报 `NCM_WEB_LOAD_NO_COMMIT`，失败后需要手动重新加载；不清理已有会话。**白屏时不要采用登录状态。**“外部打开官网”只把固定 HTTPS 官网地址交给系统处理，不传凭证，也不导回浏览器或官方 App 会话。尚无白屏消失、8821 解决或真实登录成功的证据。

[AndroidPcmOutput](<app/src/main/java/zone/yby/edgemusic/AndroidPcmOutput.java>)已实现独立本地 URI 解码输出适配，按实际成功写入的帧采样节律，使用已播放帧推进时钟。**默认播放仍是 Activity 持有的 MediaPlayer**，未接服务、音效及歌词画面，无设备播放验证。详见[本轮验证](<ROUND9-VERIFICATION.md>)。

## .7-dev 历史：用户实际收到8821，补官方网页手动登录/验证入口

**用户已在.6反馈 `NCM_POLL_API_8821`，所以.6没有解决该用户的扫码登录问题。** .7在[主界面](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)的 `openOfficialLogin/onActivityResult` 加入官方网页入口，8821提示用户让官网自行处理必要的登录/验证，**不要求反复生成QR，不换私有接口绕过官方校验**。网页返回（request1003）仍进入现有凭证规范化与profile/正整数userId验证；`loginAttempt/officialLoginAttempt` 过滤失效返回，取消或验证失败不替换原连接。

[OfficialLoginActivity](<app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>)与[OfficialLoginPolicy](<app/src/main/java/zone/yby/edgemusic/OfficialLoginPolicy.java>)约束顶层官网HTTPS导航（包括主框架POST资源拦截），禁HTTP混合内容、file/content访问及自动新窗，拒绝网页权限请求；TLS错误取消加载，不使用SSL错误继续。官网运行所需JavaScript已开启，**但没有JS bridge或脚本注入提取凭证**。仅在用户点击“使用此页登录状态”、确认当前页仍符合官网HTTPS策略且无页面加载错误后，读取固定 `music.163.com` 会话并返回Main验证；不轮询/自动读取，不显示或记录cookie。子帧导航回调做域名检查，但非主框架资源许可为任意合法HTTPS443，不能声称每个iframe或所有资源均受官网域名白名单约束。

页面设置FLAG_SECURE并在[Manifest](<app/src/main/AndroidManifest.xml#L14-L16>)声明不导出；若官网未提供网页登录，关闭后由用户在官方App处理验证，不伪造页面或自动转接验证码。仅向主代理反馈非敏感错误阶段码，不发送网页cookie、密码或验证码；官网没有提供可用登录入口时，本应用不能保证通过此页完成登录。

[社区PR #6](https://github.com/iR4in/ncmp/pull/6)有其他项目把8821称为“行为验证码”的经验记录，**它不是网易云官方码表，也不能证明本用户账号、IP或设备异常**。这里不自动解验证码、不代填凭证；用户自行完成官网要求的操作。官方页尚未实际打开、WebView兼容性及真机登录未知；源码入口存在不等于已修好，不能承诺可登录。

### .7-dev 六字段侧车已接通，下载附件全链仍缺

[LyricFiles](<app/src/main/java/zone/yby/edgemusic/LyricFiles.java>)现在通过[LyricDocument](<app/src/main/java/zone/yby/edgemusic/LyricDocument.java>)实际读写私有六字段 `.lyrics`；主界面 `fetchLyrics` 已改用 `readWords`。**“仅纯codec、未接磁盘”仅属.6历史，不再是当前事实。** 新JSON优先，现存空文件表示无歌词；损坏的新文件报错，不能静默回退旧LRC复活旧内容。只有新文件不存在时兼容读取.5的 `.lrc`，保留原文件、不自动迁移，并保留旧版已接受的极限边界。

手动附加LRC现在以只含normal的新对象**完整覆盖整个歌词版本**，不会遗留旧译/音/逐词字段。LRC受512KiB原始字节上限及清洗后canonical JSON的524288 UTF-16单元上限双约束；六字段JSON按字符上限校验，读取另有有界UTF-8字节保护，不能把JSON字符上限误写成固定512KiB字节上限。扩展Sources/Files测试148项已实际通过，见下方最终日志。下载附带歌词/封面、offlineId对应关系及完整离线附件链仍缺，不因私有侧车接通就称整链完成。

### .7-dev PCM：原节律不依赖FFT，解码/FFT/EQ仍pending

[原Dynamics](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/playback/Dynamics.ets#L31-L78>)的歌词节律用220/3000Hz两路低通分出低/中/高三带并聚合RMS，再更新包络，**并不依赖FFT**。不能把“缺FFT”当成该原算法无法迁移的理由。本轮纯算法迁移与PCM解码/UI消费必须分开记录；成熟FFT、EQ与MediaCodec实际接入仍为用户已许可的**pending路线**，不代表已有PCM播放内核或实际音频验收。

已冻结并阅读的[PcmDynamics](<app/src/main/java/zone/yby/edgemusic/PcmDynamics.java>)移植上述订阅、capture、三带RMS与tick包络；没有内置timer，50ms tick须调用方驱动。Core格式1为PCM16LE、3为**有符号PCM32LE，不是Android float常量**；另加4=float32LE是Android适配扩展，非原Core行为。此类尚未接decoder、Main或UI，不能称完整PCM内核已接入。原输出/时钟/服务所有权与Math3.6.1、iirj1.7候选许可证证据见[PCM实施契约](<PCM-IMPLEMENTATION.md>)，尚未引入这些第三方库。

## .6-dev 历史认证修订（用户后续反馈8821，非登录成功记录）

> 下文.6匿名探测、构建、测试与当时复测建议仅属历史。当前用户应优先使用上方官方网页入口，不再把反复生成二维码当作8821解决方案。旧“纯codec”状态已由本轮侧车集成更新。

用户反馈的旧文案“登录失败，请重新生成二维码”对应旧轮询状态落入800–803之外；**这只定位了失败分支，未证明服务器拒绝的具体原因，也未证明用户故障已端到端修好。** 本轮修改的是[认证边界辅助类](<app/src/main/java/zone/yby/edgemusic/NetEaseAuth.java>)、[网易云客户端](<app/src/main/java/zone/yby/edgemusic/NetEaseClient.java>)与[主界面](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)的 `startQrLogin/joinQrLogin/loginWithCredential/verifyToken`：

- **每个二维码独立会话**：一次QR使用新的client及独立CookieManager，不把旧账号Cookie当seed；issue与后续poll复用同client，保留服务端下发的匿名NMTID。CookieManager仅接受/发送到网易云官方HTTPS同源，不修改全局CookieHandler。
- **响应边界**：key必须是非空有效字符串，二维码链接进行UTF-8百分号编码；cookie处理合并Set-Cookie、重复项、空值/删除指令及属性，避免把Expires逗号当cookie分隔、把属性当凭证。只有**本次803响应新下发的有效MUSIC_U**可进入账号验证，不能拿旧jar冒充授权。
- **验证后才保存**：803取得的凭证还必须通过account profile与正整数userId校验，成功才覆盖本机连接；缺MUSIC_U、无效profile或旧attempt均不保存。QR与手工Cookie入口统一规范化后验证，手工输入不表示二维码可绕过803。
- **传输、重试与安全错误**：HTTP禁cache、不自动跟随重定向，始终断开连接；错误只显示受限的 `NCM_ISSUE_* / NCM_POLL_* / NCM_SESSION_* / NCM_ACCOUNT_*` 阶段码，不展示响应体、Cookie或token。poll遇网络/timeout/5xx在**原180秒deadline**内延迟重试，不重新延长；未知API状态、4xx及无效响应停止，不降级绕过官方校验。

**匿名官方探测的范围很窄**：据主代理本轮记录，ISSUE为HTTP200/code200/key非空；POLL为HTTP200/code801，仅记录cookie名称NMTID；匿名account的GET和POST均HTTP200/code200、profile=false。它们证明这次匿名发码/等待态可达，**不能证明GET错误，也不能证明用户真实803授权、profile验证、凭证保存或重新启动后登录成功**。本轮没有请求音乐、歌词、封面或播放内容，没有安装/界面/视觉验证。

**用户复测**：待主代理交付并确认新APK后，在新版本里**重新生成二维码**再用网易云官方App扫码并确认；旧二维码不用于复测。若仍失败，只反馈完整 `NCM_*` 阶段码；不要发送二维码、key、Cookie、MUSIC_U、token或响应正文。当前不承诺“登录已修复成功”。

### .6-dev 其余边界：纯codec不等于附件全链；PCM仍pending

[LyricDocument](<app/src/main/java/zone/yby/edgemusic/LyricDocument.java>)已新增纯Java六字段JSON codec及测试，包含严格JSON、字段清洗、大小/有效cue校验；**尚未接入磁盘或UI**，不能据此声称离线 `.lyrics` 读写、下载附带歌词/封面全链已完成。现有手工LRC私有侧车与它不是同一条已整合链路。

纠正原版范围：[Core Sidecars](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Sidecars.ets#L58-L71>)的 `embedded` **只提取封面，不是嵌入歌词**；[旧版迁移](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Offline.ets#L309-L318>)才尝试读取同名LRC，普通导入不自动关联同名LRC。不能把“缺嵌入歌词/普通导入同名LRC”列作原版差距，更不能增加原版没有的功能冒充还原。

用户已许可后续PCM路线：评估并接入成熟FFT、EQ与MediaCodec解码；**当前pending、尚未实现**，并不表示已有成熟DSP库、PCM播放链或真实音频验收。

## .5-dev 历史歌词迁移（已有源码能力，非.7重新验收）

- **多格式解析及版本合并**：[LyricParser](<app/src/main/java/zone/yby/edgemusic/LyricParser.java>)的 `parseCues/build/lineAt/heldCue/standardLyrics` 已接普通LRC、多时间标签与offset、增强绝对词时间、相对词时间及YRC词时长；包含署名/元信息过滤、行结束裁剪、无效词时序降级、普通/逐词版本合并、译文/音译400ms最近对齐。原先“没有词级模型/仍只整行TextView”的描述已过时；这不等于所有异常输入都与原端完全等价。
- **六字段数据边界**：[LyricSources](<app/src/main/java/zone/yby/edgemusic/LyricSources.java>)保留 `normal/wordforword/wordTranslation/wordTransliteration/translation/transliteration` 六字段；网易云分别读取 `lrc/yrc/ytlrc/yromalrc/tlyric/romalrc` 内的 `lyric` 字符串。主界面 `playAt/fetchLyrics/lyricMap` 缓存OMSP流详情 `meta.lyric` 的六字段，再供歌词解析使用，不伪造额外歌词端点；回调用播放generation、request及完整曲目标识防旧请求覆盖。**未执行真实服务歌词请求或播放。**
- **本地LRC关联**：本地歌曲菜单经系统选择器调用 `pickLyrics/onActivityResult`；[LyricFiles](<app/src/main/java/zone/yby/edgemusic/LyricFiles.java>)严格校验UTF-8、上限512KiB、非空且存在有效时间行，接受UTF-8 BOM。文本复制到应用私有侧车，按provider/owner/kind/id关联并原子替换，不改原始歌词或音频文件。它不是自动扫描同名LRC，也不是跨设备歌词同步；选择器和实际文件导入仍未设备验收。
- **专用歌词面板与跟随**：[LyricsPane](<app/src/main/java/zone/yby/edgemusic/LyricsPane.java>)用固定标题/时间轴/控制区包围虚拟化ListView，区分loading/empty/error与播放失败重试；支持行点击seek、顺序首末禁用、触摸浏览暂停跟随、follow按钮恢复。布局重建保留同曲同revision的浏览与可见位置；[LyricFollow](<app/src/main/java/zone/yby/edgemusic/LyricFollow.java>)提供绝对时间解析弹簧，面板把活动行居中。像素位置、字体与原端弹簧位移曲线尚未双端对照。
- **WordSweep与采样边界**：[WordSweepView](<app/src/main/java/zone/yby/edgemusic/WordSweepView.java>)按Android实际排版的换行/Bidi方向分盒，复用shaped layout，按词时序裁剪渐变，而非整句横移色条；[SweepTiming](<app/src/main/java/zone/yby/edgemusic/SweepTiming.java>)限制采样外推最多300ms，根播放位置采样为250ms，显式seek重置绘制平滑。仅活动/可见/前台/播放时续帧，样本超过300ms不再无限外推；回收/移除会释放。`still`、关闭sweep或全局减少动效**实际切到词起点离散高亮**，still/减少动效时居中跟随直接定位，不运行连续扫光/弹簧。
- **共享设置与持久化**：[LyricOptionsView](<app/src/main/java/zone/yby/edgemusic/LyricOptionsView.java>)接入设置详情与歌词更多底部对话框；字号19/23/28、行距35/60/85、原/译/音、居中、still/sweep、三弹簧预设和高级参数均有实际消费点。底部对话框不等同已复现原端sheet的度量/过渡；保存失败反馈和视觉一致性仍需验证。

**仍缺或未验收**：原文字形与字体度量、歌词节律meter与音频驱动缩放/位移、字号/颜色等属性渐变、页面/sheet转场、浮窗与系统歌词bridge。存在词级渲染代码和离线数值证据，不等于逐字效果已获得双端视觉/动效验收。

## .4-dev 已接入且保留的壳层能力（非本轮重新验收）

- **响应式壳层**：[LayoutRules](<app/src/main/java/zone/yby/edgemusic/LayoutRules.java>)、[ShellPresentation](<app/src/main/java/zone/yby/edgemusic/ShellPresentation.java>)已接入[主界面](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)的 `buildShell/applyPresentation/renderContent`。按安全内容宽高判定 `W≥720`、`H≥520或W<600`，音乐区最大1160、设置1100、导航550；窄/宽页边20/28，设置菜单38%与24间隔。音乐侧栏播放器、拖柄调宽/取消恢复/点击重置、播放器靠左及尺寸变化重排已有代码；不再是单一固定边距整页滚动布局。系统栏、挖孔、键盘和真实测量结果仍需设备验证。
- **首页、导航、设置目录**：[LibraryLandingView](<app/src/main/java/zone/yby/edgemusic/LibraryLandingView.java>)接入未连接 Landing 与“我的”入口；三Tab增加图标与选中呈现。设置恢复五组14项及图标/分隔/宽屏菜单选中态；`windows/sync` 是**明确未迁移的占位说明**，不是已支持浮窗或跨设备同步。[CoreIconView](<app/src/main/java/zone/yby/edgemusic/CoreIconView.java>)路径和次色仍近似 SparkUI，不能称图标逐像素一致。
- **固定播放器和封面**：`renderPlayerExpanded` 使用独立非 Scroll 容器，封面区域 `weight=1` 消费剩余高度；[PlayerArtwork](<app/src/main/java/zone/yby/edgemusic/PlayerArtwork.java>)与[ArtworkRules](<app/src/main/java/zone/yby/edgemusic/ArtworkRules.java>)接入自适应封面、邻曲、唱片、30秒线性旋转、暂停缩放0.92及前台/可见性门控，不再是固定220封面。触摸动作和顺序模式首末禁用已有代码，视觉、相位、手势冲突及生命周期仍未设备验收。
- **队列与浏览状态**：[QueuePane](<app/src/main/java/zone/yby/edgemusic/QueuePane.java>)固定头部加虚拟化 ListView、定位当前曲及滚动恢复；[PanelState](<app/src/main/java/zone/yby/edgemusic/PanelState.java>)处理歌词/队列互斥和队列返回歌词。详情按访问标识与滚动偏移（`detailVisit/paneContext/paneOffsets`）区分上下文；搜索保留 draft、重建时焦点及选择区。它们不代表完整导航持久化、所有详情筛选/排序状态已等价。
- **播放顺序与持久化**：[PlaybackOrder](<app/src/main/java/zone/yby/edgemusic/PlaybackOrder.java>)接入稳定随机顺序、前后曲与下一首插队；[QueueStore](<app/src/main/java/zone/yby/edgemusic/QueueStore.java>)保存/读取 `order`，不是每次“下一首”独立随机。规则测试不覆盖真实音频管线或完整 Android JSON/存储异常链。
- **完整原版界面字符串目录**：[默认资源](<app/src/main/res/values/core_strings.xml>)与[英语资源](<app/src/main/res/values-en/core_strings.xml>)各495条，全部 `core_` 前缀；25条/语言格式文本经过顺序占位转换。壳层已消费资源，但不表示其余页面全部硬编码都已替换。
- **联网封面代码已接回**：[Ui](<app/src/main/java/zone/yby/edgemusic/Ui.java>)的 `loadImage` 支持 HTTP(S) 和本地 URI，并被播放器主封面/邻曲调用；不能再描述为“播放器仅支持本地图”。**本轮未实际执行封面请求，也未播放、试听音乐。** 加载/失败/快速换曲实测与封面主题取色仍未完成。

## 已有业务能力及仍存边界

- 发现、搜索、本机/云歌单、本地文件、下载、历史/统计、服务登录等已有部分实现；网易云与单个 OMSP 地址有 HTTP 适配。扫码/Token 流程有180秒期限、协议状态映射、旧请求保护和验证后保存代码；**没有真实账号登录或在线接口全链验收**，多来源/多账号 scope 尚未迁移完整。
- 收听账本基于播放增量：5秒/短曲半长门槛、每票计一次、15秒累计、flush、四时段统计；seek/暂停/缓冲不当成听歌时长。旧开发版本准备播放即加计数/固定五秒的数据不迁移为真实统计；多账号可见性隔离仍待迁移。
- Discovery 的来源交错、去重、fresh/familiar、时间衰减评分已有实现并接到 daily/mix；网络来源和账号 scope 未完全一致，不保证推荐结果等价。
- 系统选择器导入及 DownloadManager 部分任务状态已有实现；本轮新增本地LRC关联，下载暂停/继续与恢复仍不完整。
- MediaSession 与通知服务已有代码，但**播放器和媒体会话仍由 Activity 持有，服务尚未取得完整播放所有权**；进程回收后后台播放、焦点/混音/淡入淡出和 DSP 均不能据入口存在宣称完成。

## 离线回归与复现：.9 见扫码核验记录，以下为历史数字

**当前.7回归14169条Java断言/检查通过**：.6的12682 + Sources/Files净增95 + Dynamics1343 + 网页策略49。15脚本/16个Java测试类均实际运行，见[.7最终日志](<test-round8-final.log>)；原Dynamics432场景/29376探针、原歌词483例/6519探针、文档150例直接原码差分及Python6/990资源单列，不与Java数量混算。这些不是WebView、真实登录、音频或整包视觉测试；详细范围见[.7专项验证](<OFFICIAL-LOGIN-VERIFICATION.md>)。

**历史.6回归通过12682条Java断言/检查**：原.5的12383+认证215+文档codec84。结果见[.6最终日志](<test-round7-final.log#L1-L29>)。原歌词483例/6519探针、新文档150例原码差分、Python6/990资源另列不混算；[认证测试脚本](<tests/run-netease-auth-tests.sh>)和[歌词文档测试脚本](<tests/run-lyric-document-tests.sh>)在该轮实际执行。详见[.6认证验证](<AUTH-VERIFICATION.md>)；用户后续已反馈8821，旧回归通过不是当前登录成功证据。

历史.5结果见[.5最终离线日志](<test-round6-final.log#L1-L26>)：**12383条 Java 断言/检查通过，另有原Core差分483个虚构案例/6519个位置探针匹配、Python 6项通过、990条资源逐条反解roundtrip及生成 `--check` 一致通过。** 这些是不同统计口径，差分案例/探针、Python测试和资源条数不混加到Java合计。该轮旧.4的5774项保留通过，新增歌词相关6609项；下表为**.5历史数量，不是.6结果**。

| 逻辑模块 | 实际通过数量 |
|---|---:|
| ListeningLedger | 330 |
| Recommendation（33场景） | 215 |
| PlaybackProgress / QueueActions | 18 |
| LayoutRules | 237 |
| ShellPresentation | 796 |
| PanelState | 216 |
| PlaybackOrder | 3909 |
| ArtworkRules | 53 |
| LyricParser（手写断言） | 232 |
| LyricSources / LyricFiles / LyricPlaybackSample | 53 |
| SweepTiming / 段落双向方向 | 2229 |
| LyricFollow | 4095 |
| **Java 合计** | **12383** |

在工程根目录可执行当前 19 个脚本与资源命令；本版执行记录见[本轮日志](<test-round10-final.log>)：

```sh
sh tests/run-listening-tests.sh
sh tests/run-recommendation-tests.sh
sh tests/run-playback-tests.sh
sh tests/run-layout-tests.sh
sh tests/run-shell-tests.sh
sh tests/run-order-tests.sh
sh tests/run-artwork-tests.sh
sh tests/run-appearance-tests.sh
sh tests/run-player-effects-tests.sh
sh tests/run-rhythm-tests.sh
sh tests/run-audio-bands-tests.sh
sh tests/run-playlist-rows-tests.sh
sh tests/run-offline-download-tests.sh
sh tests/run-discovery-status-tests.sh
sh tests/run-lyrics-tests.sh
sh tests/run-lyric-sources-tests.sh
sh tests/run-sweep-tests.sh
sh tests/run-follow-tests.sh
sh tests/run-netease-auth-tests.sh
sh tests/run-lyric-document-tests.sh
sh tests/run-dynamics-tests.sh
sh tests/run-official-login-tests.sh
sh tests/run-qr-attempt-tests.sh
sh tests/run-web-load-tests.sh
sh tests/run-pcm-clock-tests.sh
sh tests/run-pcm-frames-tests.sh
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover \
  -s tests -p 'test_core_strings.py' -v
python3 tools/import-core-strings.py --check
```

[资源导入脚本](<tools/import-core-strings.py>)默认读取[既定Core工程](<https://github.com/Edge-Music/Core>)，可用 `--core-root` 指定；[资源测试](<tests/test_core_strings.py>)可用 `EDGE_MUSIC_CORE_ROOT` 指定同一根目录。推荐等测试使用明确的 Entry 替身，不覆盖账号隔离、Android 运行时或网络接口。

[歌词测试脚本](<tests/run-lyrics-tests.sh>)先运行Java手写断言；原Core差分还需要本地Core工程和具有内置 `stripTypeScriptTypes` 的Node，本轮两者可用，日志明确记录差分已执行而不是skipped。测试使用自行构造的非作品文本，不联网取歌/歌词，不生成或播放音乐；差分仅覆盖构造案例及其位置探针，不证明全部输入、Android字形排版、真实音频时钟或UI效果等价。

**上述是离线逻辑/资源证据，不是整包 UI、系统后台或实际音频测试。历史 .7 验证时 ADB 设备枚举为 0，没有双端截图/录屏；用户 .6 实际失败已记录，没有任何整页验收通过。**

## 构建命令与历史状态（.9 见扫码核验记录）

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
export ANDROID_HOME=/usr/lib/android-sdk
./gradlew --no-daemon assembleDebug assembleRelease lintDebug
```

当前 `compileSdk 34`、`targetSdk 33`、`minSdk 23`、AGP8.2.2；使用已核验的 API34 平台与本机 arm64 AAPT2。`targetSdk 33` 不符合当前商店最新目标要求，正式发布前仍需适配。**.7最终debug/release/lint构建成功，0错误433警告，debug v1/v2签名通过**；见[最终构建](<build-round8-checked.log>)、[包核验](<verify-round8.log>)、[专项验证/用户步骤](<OFFICIAL-LOGIN-VERIFICATION.md>)。首次资源命令拼写及首次API27门控lint失败已保留历史并修正重跑；未关闭lint/未加baseline。**没有官方网页登录成功证据，不把构建当故障修好。**

历史.6debug/release构建与lint成功，0错误428警告，debug v1/v2签名通过；见[.6构建](<build-round7-checked.log>)、[.6包核验](<verify-round7.log>)与[.6认证报告](<AUTH-VERIFICATION.md>)。release未正式签名；**用户后续实际反馈8821，历史构建成功不能当作故障已修复**。

历史.5最终debug/release构建与lint成功：0错误、428警告，debug v1/v2签名通过，release未正式签名；这些是[.5歌词验证](<LYRICS-VERIFICATION.md>)、[.5最终构建](<build-round6-checked.log>)及[.5签名/版本核验](<verify-round6.log>)的历史结论，**不证明当前.7构建或登录结果**。

[.4响应式验证报告](<RESPONSIVE-VERIFICATION.md>)和[.4最终构建日志](<build-round5-checked.log>)同样只作历史证据。普通开发机须按本机SDK调整AAPT2 override；不需要本机arm64覆盖时删除该配置，不要直接复用Ubuntu可执行文件路径。

## 主要未还原项

1. 已接入断点、Landing、双栏和固定播放器仍缺同条件设备测量；Spark 路径/次色近似，字体、ripple、阴影、组件度量和列表细节尚未等价。
2. 歌词专用时间轴、词级模型、WordSweep、spring和手动浏览/follow已接入，**视觉/动效尚未验收**；节律meter虽有纯算法但未接真实PCM/UI，原文字形、音频驱动变换、属性渐变和转场仍未完成或没有设备证据，不能继续笼统写成“没有词级实现”。
3. 已接封面取色、主要页面过渡和粒子，仍缺原端取样器与 SparkUI 动画参数的逐帧对齐、完整重置及详情转场。
4. 极简歌词舞台、时钟走时、隐藏/调暗与漂移已接；真实 PCM 驱动频谱、波形、环形、星尘和时钟迷你律动仍缺。
5. 服务播放所有权、完整账号 scope/动态 OMSP slots、云歌单操作、红心一致性、音频焦点/混音/淡入淡出、DSP链路仍未完成或未验收。
6. 两个桌面组件仍需各厂商桌面验收；备份恢复、完整下载、浮窗/PiP、折叠姿态、跨设备流转仍不完整；设置中 `windows/sync` 明确占位。

页面内可实现的布局/动效不能归咎于平台差异。HarmonyOS 系统媒体卡片、窗口框架和跨设备协议需逐项做 Android 适配，单列真正不能等价的项目。

## 凭证与备份注意

服务凭证保存在应用私有 SharedPreferences，尚不是加密凭据库；已关闭 Android 自动备份。手动 JSON 导出不包含 Cookie/Token 和音频文件，包含歌单歌曲及收听账本；**目前没有恢复入口**。本地条目 URI/名称等元数据仍可能出现在导出中，分享前应检查；导出 JSON 不等于原版兼容备份格式。
