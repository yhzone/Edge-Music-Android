# Edge-Music 3.5 → Android 高保真差异审计与逐页验收矩阵

> Timeline：`tree-1480cbf319019991` · task：`parity-audit`  
> 审计日期：2026-12-30（Asia/Shanghai）。方法：只读源码审计；本报告是差距清单和验收规范，不是“百分百还原”合格证。

## 0. 当前修订：3.5.0-android.23-dev / 30005023

`.23` 打磨逐字歌词：50ms 真实播放位置采样、暂停/缓冲/后台回退、拖动时间轴即时预览、QRC 二元组、长音末词、重叠词截断、单 cue 降级、普通歌词空格/标点/遮蔽词显示回填；搜索页同步 Core 按钮、类型 chips 和最近搜索历史。详见[.23 回归清单](ROUND24-VERIFICATION.md)。

## 历史修订：3.5.0-android.22-dev / 30005022

`.22` 将发现页歌曲 ellipsis 菜单从系统文本列表改为 Core CollectionPanel 风格底部面板：歌曲封面/标题/副标题/来源、收藏/下载、下一首/查看歌手/查看专辑、本机歌单加入/移除和新建歌单；本地歌曲保留附加歌词入口。详见[.22 回归清单](ROUND23-VERIFICATION.md)。

## 历史修订：3.5.0-android.21-dev / 30005021

`.21` 按 Core `MusicPage.discovery` 重排发现页：今日歌曲卡片、模式切换、听歌足迹、前三首歌曲、横向歌单/排行榜、继续听和剩余歌曲；歌曲行改为 48dp 封面、16sp 中等标题、来源标签、时长和 ellipsis 菜单。推荐刷新部分失败改为卡片内警告，登录过期时提示重新登录，有其他数据时不再用 toast 报“部分推荐加载失败”。另接入下载完成后的本机离线导入、歌词侧车和封面保存。详见[.21 回归清单](ROUND22-VERIFICATION.md)。

## 历史修订：3.5.0-android.20-dev / 30005020

用户截图显示播放页底部主播放按钮偏右。原因是左侧模式文字按钮宽于右侧队列图标，等权重间隔把中间按钮推偏；`.20` 将左右外侧按钮设为等宽，并增加主播放按钮水平中心的生产界面断言。详见[.20 回归清单](ROUND21-VERIFICATION.md)。

## 历史修订：3.5.0-android.19-dev / 30005019

`.19` 为外观设置增加保存失败反馈：主题/播放器外观使用可检测的持久化写入，失败时显示 Core 的 `save_failed` 警告；设置 → 关于显示实际版本名。保留 `.18` 的歌单封面回填和 `.17` 的 OMSP 负数错误码修复。详见[.19 回归清单](ROUND20-VERIFICATION.md)。

## 历史修订：3.5.0-android.18-dev / 30005018

用户反馈歌单内小封面和播放器大封面缺失。`.18` 为网易云歌单详情增加 Core `orderedTracks` 式的缺失曲目/封面回填：按 `trackIds` 顺序合并，缺失详情批量请求 `songDetail`；OMSP 歌单详情缺少封面时，后台逐首查询歌曲详情 artwork 并分批刷新列表。另保留 `.17` 的 OMSP 负数错误码修复。详见[.18 回归清单](ROUND19-VERIFICATION.md)。真实歌单响应和封面网络加载仍需真机复验。

## 历史修订：3.5.0-android.17-dev / 30005017

用户反馈“一开始可以播放，过一段时间提示 `OMSP_URL_RESPONSE`”。根因是 OMSP 服务返回负数错误码（常见于会话过期）时，Android 拼出 `API_-1`，不满足 `NetEaseAuth.Failure` 的允许格式，被改写为 `INVALID_RESPONSE`。`.17` 改为 `API_NEG_...`，并对 401/403/负数错误提示登录可能过期。详见[.17 回归清单](ROUND18-VERIFICATION.md)。

## 历史修订：3.5.0-android.16-dev / 30005016

用户反馈状态栏/底部导航栏需要沉浸式。`.16` 将系统栏透明化并让背景/内容延伸到系统栏下方，同时用 WindowInsets 为状态栏、手势导航条和刘海保留安全区；系统栏图标随明暗主题切换。另将“律动歌词”接入 Android Visualizer 的真实 FFT 低/中/高频段，新增仅手动开启时请求的 `RECORD_AUDIO` 权限；拒绝权限或设备不支持时关闭并提示，不伪造频段。补齐设置关闭/进入、宽屏详情切换和迷你封面转场。详见[.16 回归清单](ROUND17-VERIFICATION.md)。真机上的手势条、刘海和 Visualizer 仍待复验。

## 历史修订：3.5.0-android.15-dev / 30005015

用户反馈 `OMSP_URL_RESPONSE`、重新登录后 `OMSP_URL_SOURCE` 和封面两侧相邻小封面。`.15` 按 Core 的响应/账号 scope 规则修复：`/song/detail` 兼容常见包装形状并区分 JSON/结构错误；登录生成新 scope 时清理旧队列、过滤旧历史和歌单，恢复队列拒绝失效 scope 快照；封面彻底移除上一首/下一首缩略图和命中区。另按 Core/SparkUI 对齐 shared-axis 进入透明度、沉浸退出、按压瞬时缩放、背景模糊尺寸、`chart1-4` 分组色、服务页标题、收藏粒子和队列定位开关。详见[.15 回归清单](ROUND16-VERIFICATION.md)。仍需真机复验 OMSP 实际响应和重新登录后的队列状态。

## 历史修订：3.5.0-android.14-dev / 30005014

用户提供了竖屏与宽屏原版截图及安卓版异常实拍。按旧版源码包和当前生产 View 树复现：`.13` 的横向播控行内 `new View(0, WRAP_CONTENT, weight=1)` 在 Android 首轮测量中取得了父级可用高度，两个 spacer 各占约 2112px，把封面权重压成 `940×0`，控制行溢出屏幕；这不是图源本身的唯一问题。`.14` 改为零高度横向 spacer、控制行固定 40/36dp、进度条采用 36dp 触控区，并让封面独占剩余高度。Robolectric API34 生产类测试在 1076×2375、1264×1668、1920×1220 和 1440×680 合成窗口通过，覆盖唱片/方图、暂停比例、图片预览、歌词层和主题切换；仍没有真实设备截图或双端录屏。

播放页现按 Core `MusicPage.ets:812–845,916–1001` 和 `PlaybackTimeline.ets:19–32` 组织：唱片中心标签、65%唱片图、暂停 0.92、两排播控；宽屏 `Index.ets:1161–1171` 独立分栏。主题预览/控件按 `Index.ets:186–303` 与 SparkUI `SSwitch`、`SToggle`、`SSlider` 同版参数重建。源码仓库地址为 [Edge-Music/Core](https://github.com/Edge-Music/Core)，本次基线仍为 dev commit `60afdcfd587676d466b41a48debf280cf13637b9`。

.12 收到播放页封面显示异常与动效偏差反馈，现已更改主图双层测量、圆形唱片裁切、异步加载与绑定、同曲补图、迷你栏复用和背景衔接。保留原播放方式，未用图片成功代替播放许可。时序依据由估算改为 Core 所用 SparkUI 1.3.0 同版源码。按每毫秒独立比较横轴预设的分段输入和双向位移参数；另检验粒子坐标、大小、透明度和外晕，不等同于比较了真实渲染帧。歌词行明暗已接入，真实频段驱动仍待接入音频路径。

尚无本机异常画面、同歌双端截图和录屏。不能由代码检查断定当时的具体根因，也不能把 Android 合成、缓动采样、模糊或触摸反馈视为逐帧等价。原码位置、测试范围和真机步骤见[本轮验收清单](<ROUND14-VERIFICATION.md>)。

## 历史修订：3.5.0-android.12-dev / 30005012

用户确认 .11 已能播放。本轮以原版 MusicPage、DiscArt、HeartButton、Palette、Index、SessionArtwork、NowPlaying、NightClock、RhythmStage 与 StageControls 为依据。列表、歌单、迷你栏、主图和队列改走统一图片加载；当前曲目向 Android 系统媒体和两种桌面组件提供封面，卡片按尺寸使用四个布局。背景从封面取色并模糊，播放器接入切换、暂停、唱片与收藏反馈。时钟、歌词舞台由静态示意切换为系统时间和当前歌词驱动。

下方各轮记录和旧矩阵按当时版本理解。本次仅数值调色对给定主色和备选色做了原码差分，不能推断原生图像取样一致、Android 动效时序相同或设备上所有封面都能加载。当前仍由 Activity 持有播放器，桌面歌词不是悬浮歌词，常亮时钟不是系统 AOD，极简舞台不提供伪造频谱。更多版本边界和设备验收条件见[本轮验收清单](<ROUND13-VERIFICATION.md>)。

## 历史修订：3.5.0-android.11-dev / 30005011

用户确认 .10 可登录，点歌后停在“正在解析播放地址”。原版 [OMSP 播放请求](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Libraries.ets#L184-L190>)将账号 ID 和曲库归属分开；[直连播放](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Libraries.ets#L412-L417>)取 `data[0].url`。旧安卓将空归属作为 0 传给 OMSP，并固定音质；直连未登录时仍会混入匿名搜索结果。旧提示也无法区分请求阻塞和播放器未准备好。不能据此断定用户遇到的是其中哪一种。

[请求参数](<app/src/main/java/zone/yby/edgemusic/StreamRequest.java>)按来源取凭证和账号，缺少 OMSP UID 时查询当前服务；[解析器](<app/src/main/java/zone/yby/edgemusic/StreamResolver.java>)不跨线路回退。旧会话兼容空归属，无法追溯历史上同一位置的不同账号；新登录会更新本地归属标识，重新登录同账号也会令旧条目失效。完整多服务身份迁移仍待做。Android 直连并非原 `ncmapi` 的逐字节移植。

获取地址和准备播放分别计时。播放请求不再与列表加载共享执行器；暂停、超时、切歌及销毁使旧回调失效。虚构响应和定时器测试不能替代 MediaPlayer、后台通知及真实账号联调。待复测实际出声、切歌、加载时暂停、断网超时与恢复；本版不作为端到端通过证据。

## 历史修订：3.5.0-android.10-dev / 30005010

用户确认 .9 扫码弹窗禁止截屏，无法同机通过相册扫码。原版 [AccountCard](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/account/AccountCard.ets#L146-L167>)展示二维码时 Android 端额外设置的窗口限制并非原版要求。[扫码弹窗](<app/src/main/java/zone/yby/edgemusic/QrLoginSheet.java>)本版仅在有效二维码显示时解除自身截屏限制；取消、过期、出错、转入账号校验时清码并恢复保护。切换应用不主动取消，返回复核时限，不延长原有凭证有效期。没有设备截屏、相册识别或真实授权成功的证据。

## 历史修订：3.5.0-android.9-dev / 30005009

按照用户要求移除网页登录入口，四条用户提供的 OMSP 地址通过原生扫码选择。对照原版 [SignIn](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/account/SignIn.ets#L45-L140>)、[Omsp](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/account/Omsp.ets#L72-L101>)、[AccountCard](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/account/AccountCard.ets#L141-L181>)，增加[扫码面板](<app/src/main/java/zone/yby/edgemusic/QrLoginSheet.java>)及[单次授权状态](<app/src/main/java/zone/yby/edgemusic/QrAttempt.java>)。QQ 和微信的原始图片编码不得被当作普通链接再次编码。原端多来源管理与加密会话存储尚未对齐。真实授权、登录后数据及视觉仍待设备验证，见[扫码核验记录](<QR-VERIFICATION.md>)。

## 历史修订：3.5.0-android.8-dev / 30005008

用户已实测 .6 扫码返回 8821、.7 官网提示“已打开”却白屏。[官方页](<app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>)本轮支持宽视口、概览和双指缩放；[加载模型](<app/src/main/java/zone/yby/edgemusic/OfficialPageLoad.java>)要求结束与提交两个信号，对超时、渲染器退出和过期事件作区分。两个信号也不是实际像素或可用登录表单的证据，未对 DOM、账号或页面内容作自动采集。外部打开官网只提供独立对照，不是本应用登录。**两项真实用户问题均未取得成功证据。**

对照 [Core 输出](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/playback/PcmOutput.ets#L57-L119>)，[本地 PCM 输出适配](<app/src/main/java/zone/yby/edgemusic/AndroidPcmOutput.java>)已在独立类中串起解码、短写、播放头、暂停/恢复、跳转与尾缓冲。原端按接近时长末尾判结束，适配器按解码结束并排空已写帧判定，时序不能视为完全等价。主播放链和通知所有权未切换，未增加 FFT、EQ、DRC 或模拟频谱。测试与设备验收边界见[本轮验证](<ROUND9-VERIFICATION.md>)。

## 历史修订：3.5.0-android.7-dev / 30005007

Timeline `tree-1480cbf319019991` / tasks `round8-verify, netease-official-web, lyrics-offline-code`。[版本配置](<app/build.gradle#L9-L16>)为.7-dev/30005007。**用户已实际反馈.6的 `NCM_POLL_API_8821`，不能继续称用户登录故障已修好。** 下方.6/.5/.4均是历史，旧构建/单测成功不是用户真实登录证据。

### 0.1 官方网页用户手动登录/验证，不绕过官方校验

[MainActivity](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>) `openOfficialLogin/onActivityResult` 增加官方网页入口；8821提示已改为用户到官网处理必要的登录/验证，不再建议反复生成QR。request1003返回仍经 `loginWithCredential/verifyToken` 的profile/正整数userId验证，attempt门控防止过期返回替换连接，取消不改原连接。不自动填密码/验证码，也不改走私有接口规避拒绝。

[OfficialLoginActivity](<app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>)与[OfficialLoginPolicy](<app/src/main/java/zone/yby/edgemusic/OfficialLoginPolicy.java>)已读取：顶层限制官网HTTPS，禁混合内容/file/content与自动新窗，拒绝权限请求；SSL错误直接取消。JavaScript为官网兼容开启，但没有JS bridge、脚本凭证提取或自动cookie轮询。**只有用户点击采用当前页会话**，且页面仍满足官网HTTPS策略时读取cookie，交回Main后仍identify/profile校验。子资源HTTPS许可不等同顶层官网白名单，不能泛称所有网页资源仅官方域名。真实页面尚未运行，兼容性/登录可用性无设备证据。

集成后补审覆盖固定music.163.com cookie读取、主框架POST拦截、加载/HTTP/TLS/安全浏览错误门控，以及系统WebView构造失败的关闭提示；页面设置FLAG_SECURE，[Manifest](<app/src/main/AndroidManifest.xml#L14-L16>)为不导出Activity。子帧导航回调做域名检查，但非主框架资源允许合法HTTPS443，不能称每个iframe/资源都做官网域白名单。[网页策略测试脚本](<tests/run-official-login-tests.sh>)仅覆盖纯URL策略，不验证真实官网/验证码界面。如果官网未提供网页登录，明确提示关闭并由用户去官方App处理验证，不能保证官网会在WebView提供可用入口。不得让用户反馈Cookie/密码/验证码。

[社区PR #6](https://github.com/iR4in/ncmp/pull/6)称其项目遇到的8821与“行为验证码”有关；这只是社区经验，**不是网易云官方码表，也不是本用户账号/IP/设备异常的证明**。不能把匿名801/发码成功外推成8821已解决；网页尚未实际打开，WebView真机兼容性及完成官网验证后的账号读取未知，源码入口不是端到端修复或UI验收。

### 0.2 六字段私有侧车：从纯codec推进到本地读取集成

[LyricFiles](<app/src/main/java/zone/yby/edgemusic/LyricFiles.java>) `readWords/writeWords/write` 已实际接入[LyricDocument](<app/src/main/java/zone/yby/edgemusic/LyricDocument.java>)，Main `fetchLyrics` 使用六字段本地对象。新 `.lyrics` 优先；现存空文件返回无歌词，损坏则报错、不退回旧 `.lrc`；只有新文件不存在才兼容旧.5文件并保留原文件，不自动迁移、不缩减旧版已接受的极限范围。手动附加LRC以normal对象覆盖整个版本，不残留旧译/音/逐词字段。

LRC新增写入同时受512KiB字节与canonical JSON 524288 UTF-16单元上限约束；JSON按字符校验，读取另有有界UTF-8字节保护，不能混为同一字节上限。Sources/Files扩展测试148项实际通过，最终统一测试与构建证据如下。**codec不再仅孤立类，但下载附件/offlineId完整链仍缺**，不能称原版离线附件全部迁移。

### 0.3 PCM/节律边界与待填证据

已阅读[Core Dynamics](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/playback/Dynamics.ets#L31-L78>)：原歌词节律是220/3000Hz低通分三带RMS与包络，**不依赖FFT**。本轮纯算法迁移不代表接入MediaCodec解码、真实PCM流或歌词/舞台UI；成熟FFT/EQ/MediaCodec实际仍pending，不扩大成完整DSP或实机音频验收。

已阅读冻结的[PcmDynamics](<app/src/main/java/zone/yby/edgemusic/PcmDynamics.java>)及[纯算法脚本](<tests/run-dynamics-tests.sh>)：`subscribe/capture/tick/bands` 对应原算法，无内建timer；Core格式1=PCM16LE、3=有符号PCM32LE，绝非Android float含义。4=float32LE明确为扩展，不能把它算作原Core行为。当前未接decoder/Main/UI，差分测试也不是实际音频管线。

**最终14169条Java检查通过**；另Dynamics432场景29376探针、歌词483例6519探针、文档150例原码直运行差分与Python6/990资源单列。见[最终回归](<test-round8-final.log>)、[构建](<build-round8-checked.log>)、[核验](<verify-round8.log>)及[.7专项验证](<OFFICIAL-LOGIN-VERIFICATION.md>)：debug/release/lint成功，0错误433警告，debug v1/v2签名通过；首次失败与修正过程有独立日志，未关闭lint。没有运行官方WebView，没有请求音乐/歌词/封面、未播放/试听，没有安装与视觉验收；原字体、属性渐变、浮窗/系统歌词bridge/转场等缺项仍有效，没有整页百分百、像素或动效一致结论。PCM库许可/输出时钟与下一步实现见[实施契约](<PCM-IMPLEMENTATION.md>)。

## 历史更新：3.5.0-android.6-dev / 30005006（后续用户实际反馈8821）

> 下方.6的“当前”与复测建议只指修订当时；用户后续8821与本轮官网入口以最前面的.7更新为准。历史报告不改写成已解决，旧“纯codec”状态以当前侧车集成为准。

本历史节Timeline `tree-1480cbf319019991` / tasks `round7-verify, netease-login-fix`，当时版本.6-dev/30005006并非当前[配置](<app/build.gradle#L9-L16>)；旧测试/构建不能用于本轮，也不能称用户登录故障已端到端修好。

### 历史.6-1 用户故障分支与当时源码边界

用户报告旧Main文案“登录失败，请重新生成二维码”，对应当时轮询结果非800–803的失败分支。**分支定位不是服务器根因证明。** 本节已读取[NetEaseAuth](<app/src/main/java/zone/yby/edgemusic/NetEaseAuth.java>)、[NetEaseClient](<app/src/main/java/zone/yby/edgemusic/NetEaseClient.java>)及[MainActivity](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)的 `startQrLogin/joinQrLogin/loginWithCredential/verifyToken`：

| 边界 | 本轮代码已改 | 不能推出的结论 |
|---|---|---|
| QR请求会话 | 每次QR新建空seed client及独立CookieManager，issue/poll同client保留匿名NMTID；仅官方HTTPS同源发送/接收，不用旧账号凭证启动新挑战，不安装全局CookieHandler。 | 没有用户真实803证据，不能称所有运营商/设备/账号可登录。 |
| key与cookie | 非空有效key才生成QR，UTF-8百分号编码；`sessionCookie/normalizeCredential/cookieManager` 处理合并、重复、空/删除cookie及属性，过滤控制字符并约束cookie域；会话保留与可保存凭证白名单是不同边界。 | 不记录或展示Cookie、token、key和原响应；匿名jar或旧MUSIC_U不能冒充新授权。 |
| 新授权与账号保存 | `qrCheck` 仅在本次803收到fresh MUSIC_U后构造凭证，`accountUid/accountId` 验证profile及有效正整数userId；Main只在账号验证通过且attempt仍当前时保存，失败保留原连接。 | 不绕过803/profile，手工Cookie入口的验证不等于QR流程可跳步；没实测用户授权/保存/重启恢复。 |
| HTTP与错误 | 禁cache、不自动重定向、finally断开；仅受限 `NCM_ISSUE_*/POLL_*/SESSION_*/ACCOUNT_*` 阶段码，正文/凭证不外泄。网络/timeout/5xx只在原180秒deadline内重试；未知API/4xx/无效响应停止，不以重试或协议绕路规避官方拒绝。 | 修订安全错误和重试不代表服务端已接受用户账号；不应自动切换接口以绕过风控。 |

### 历史.6-2 匿名探测、待验证状态与当时复测建议

据主代理提供的本轮匿名官方探测：**ISSUE HTTP200/code200/key非空；POLL HTTP200/code801，cookie仅报告名称NMTID；匿名account GET/POST均HTTP200/code200且profile=false。** 这只证明此次匿名发码/等待态可达。不能把匿名profile=false归因为“GET接口错误”，也不证明真实803、有效profile和凭证保存成功。未请求音乐/歌词/封面、未播放，未安装/视觉验证；不存在用户故障已端到端修好的证据。

**当前最终回归12682条Java检查通过**（原12383+认证215+文档codec84）；另原歌词483例/6519探针、新文档150例差分、Python6/990资源单列。见[本轮测试](<test-round7-final.log#L1-L29>)。debug/release构建与lint全部成功，0错误428警告，debug v1/v2签名通过，见[最终构建](<build-round7-checked.log>)、[包核验](<verify-round7.log>)与[认证专项](<AUTH-VERIFICATION.md>)。新增[认证脚本](<tests/run-netease-auth-tests.sh>)和[文档codec脚本](<tests/run-lyric-document-tests.sh>)均已实际运行；仍不是用户扫码成功证据。

用户拿到经主代理确认的新APK后应**重新生成二维码**，用网易云官方App扫码并确认；若失败，仅反馈 `NCM_*` 阶段码，不发送QR/key/Cookie/MUSIC_U/token或响应正文。此步骤必须由用户执行，不能用匿名探测代替。

### 历史.6-3 当时其他事实与旧残差纠正（codec当前已接侧车）

- [LyricDocument](<app/src/main/java/zone/yby/edgemusic/LyricDocument.java>)及测试已新增，属于纯Java六字段JSON codec；**未接磁盘/UI**，下载附带歌词/封面全链仍缺。现有手动LRC侧车不等于已接通原版 `.lyrics` 链路，不能据codec类存在宣称集成完成。
- [原Sidecars.embedded](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Sidecars.ets#L58-L71>)仅提取封面，不是嵌入歌词。[Offline旧迁移](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Offline.ets#L309-L318>)才尝试同名LRC，普通导入不自动读取同名LRC。旧.5残差若写“缺嵌入歌词/普通导入同名LRC”，应按本条纠正，不额外实现原版没有的功能充当还原。
- 用户许可的PCM路线为**pending成熟FFT+EQ+MediaCodec解码**，尚未实现/接入或做实际音频验收；不能把路线同意写成已有库、DSP或服务播放所有权完成。
- 原文字形、节律meter、属性渐变、浮窗/系统歌词bridge/转场以及账号scope、后台播放所有权等差距仍有效；没有任何整页百分百、像素或动效验收。

## 历史更新：3.5.0-android.5-dev / 30005005（保留歌词轮次事实）

> 下方.5章节中的“本轮”“当前”和构建成功仅指歌词轮次；本轮版本/认证修订与待验证边界以最前面的.7章节为准。历史专项报告不改写、不代表用户真实登录验收。

> **当前更新为 Timeline `tree-1480cbf319019991` / task `round6-verify`。** 下方.4响应式更新及S01–S31矩阵仍保留原历史；其中“词级模型/WordSweep/弹簧/手动浏览未实现”等旧描述已不代表.5源码。源码接入与离线差分并不是整页视觉/动效通过。

本历史节当时版本为 `.5-dev` / `30005005`，不是当前[版本配置](<app/build.gradle#L9-L16>)。当时已完整阅读新解析/数据源/侧车/扫光/面板/设置实现及弹簧类，并阅读主界面歌词相关方法；使用文件+方法名锚点，不把历史主Activity行号重新解释成当前定位。

### 历史.5-1 歌词链路：已接入与未验收分别记录

| 目标/历史项 | 当前源码事实与锚点 | 证据边界与剩余项 |
|---|---|---|
| S15/S16 数据模型与多格式 | [LyricParser](<app/src/main/java/zone/yby/edgemusic/LyricParser.java>)的 `parseCues/build/lineAt/heldCue/standardLyrics` 支持普通LRC、多标签/offset、增强绝对词时间、相对词时间、YRC词时长；有词起止模型、署名/元信息过滤、空cue界定前行、无效词时序降级、普通/逐词版本合并、译文/音译400ms最近对齐。 | 不再只有整行时间/文本。构造案例与原Core差分通过只覆盖所测输入；极端不可表示数值有显式安全拒绝，不许泛化为所有输入完全等价。 |
| S15 数据源与异步请求 | [LyricSources](<app/src/main/java/zone/yby/edgemusic/LyricSources.java>)的 `fields/netease` 保留六字段；网易云 `lrc/yrc/ytlrc/yromalrc/tlyric/romalrc.lyric` 映射为 `normal/wordforword/wordTranslation/wordTransliteration/translation/transliteration`。[主界面](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>) `playAt/fetchLyrics/lyricMap/sameLyricTrack` 缓存OMSP流返回 `meta.lyric`，用generation/request/完整曲目标识过滤旧回调。 | OMSP复用流详情附带缓存，不声称新增独立歌词协议或磁盘歌词缓存。未真实登录、执行服务歌词请求或播放音乐。 |
| S23 本地LRC关联 | 主界面 `pickLyrics/onActivityResult` 从本地歌曲菜单启动系统选择器；[LyricFiles](<app/src/main/java/zone/yby/edgemusic/LyricFiles.java>)的 `readLrc/read/write` 严格UTF-8（接受BOM）、最多512KiB、非空且有可解析时间行，文本保存私有侧车，以provider/owner/kind/id关联并原子替换。 | 不改原音频/歌词，不自动扫描同名文件，不是跨设备同步。真实选择器、权限/存储失败和导入后显示尚无设备证据。 |
| S15 固定歌词页与跟随 | [LyricsPane](<app/src/main/java/zone/yby/edgemusic/LyricsPane.java>)虚拟化ListView，固定标题、时间轴、播放/前后/队列区；`update/showState/updatePlaybackPhase` 区分加载/空/错误及播放失败。`setBrowsing/retryFollow/followActive/restore` 接手动浏览暂停、follow恢复、点击seek、重建位置恢复和活动行居中。[LyricFollow](<app/src/main/java/zone/yby/edgemusic/LyricFollow.java>)提供绝对时间解析弹簧。 | 不再全量挂TextView并无条件重建。原端字体、布局度量、spring位移曲线、长列表触控和空态画面仍未双端视觉/设备验收。 |
| S16 逐词排版与采样 | [WordSweepView](<app/src/main/java/zone/yby/edgemusic/WordSweepView.java>)的 `bind/measureWords/onDraw/sample/syncFrames` 按StaticLayout换行与Bidi方向分盒，复用实际shaped layout按词裁剪渐变；[SweepTiming](<app/src/main/java/zone/yby/edgemusic/SweepTiming.java>)限定最多300ms外推，主界面 `progressTicker/refreshPlaybackPosition/updateLyricsPane` 为250ms根采样，seek重置平滑。 | 已有词级渐变实现，但无逐帧录屏/字形对照，不声称原文排版或全部RTL/连字视觉已一致。300ms不是无限推断音频位置，也不是300ms网络轮询。 |
| S16/S17 静态、减少动效与生命周期 | `WordSweepView.bind/onDraw` 在still、reduceMotion或关闭sweep时走词起点离散高亮；`LyricsPane.followActive` 在still/减少动效时直接居中，不跑弹簧。连续扫光仅前台/可见/活动/播放且样本新鲜时续帧，离屏/回收/release停止；主界面 `onPause/onResume` 更新门控。 | 这些设置已有消费点，不再是无效布尔值。后台CPU/回收泄漏/恢复时序与原端降级画面仍需运行验证。 |
| S17 共享歌词设置 | [LyricOptionsView](<app/src/main/java/zone/yby/edgemusic/LyricOptionsView.java>)的 `rebuild/choices/toggle/slider` 接原/译/音、19/23/28字号、35/60/85行距、居中、still/sweep、三spring预设与高级参数；主界面 `lyricStyle/applyLyricStyle/showLyricOptions` 共享设置详情与底部对话框并保存。 | 原端SSheet/控件形态、字体与属性渐变/切换过渡、保存失败反馈仍未等价或无设备证据。 |

### 历史.5-2 离线证据与构建边界

已实际读取[最终离线日志](<test-round6-final.log#L1-L26>)：原.4的5774项仍通过，新增LyricParser **232**、LyricSources/LyricFiles/LyricPlaybackSample **53**、SweepTiming及段落方向 **2229**、LyricFollow **4095**，共 **12383条Java断言/检查**。另外原Core差分 **483个虚构案例、6519个位置探针匹配**，Python **6项**及 **990条资源roundtrip/check**仍通过。案例、探针、资源与测试方法是不同维度，不并入Java断言合计。十一脚本及资源命令见[README](<README.md>)。

[歌词差分脚本](<tests/run-lyrics-tests.sh>)本地读取Core歌词实现并经Node内置类型擦除运行，使用自行构造的非作品文本，不联网获取歌曲或歌词。未用差分覆盖全部输入，也未测试Android字形排版和真实音频时钟。**当前.5最终debug/release构建与lint全部成功，0错误、428警告；debug v1/v2签名通过，release未正式签名。** 真实结果见[歌词专项验证](<LYRICS-VERIFICATION.md>)、[最终构建日志](<build-round6-checked.log>)和[签名/版本核验](<verify-round6.log>)；.4验证报告不替代本轮结果。

### 历史.5-3 当时仍未完成或没有设备证据

- 原文字形/字体与baseline度量、词内渐变的像素位置、节律meter、音频驱动缩放/位移、字号/颜色等属性渐变、页面/sheet过渡仍未完成或未获设备证据，不能把“WordSweep已接入”写成视觉验收通过。
- 浮窗、系统歌词bridge、PiP和跨设备歌词仍不是已完成能力；Activity仍持有音频/媒体会话，服务所有权与完整账号scope等旧业务差距继续有效。
- 设备枚举仍为0，未安装/运行App，无双端截图/录屏，未请求网络音乐/歌词或封面、未播放/试听音乐。**没有任何整页通过百分百、像素或动效验收。**

## 历史更新：3.5.0-android.4-dev / 30005004（保留原响应式轮次事实）

> 以下.4小节中的“本轮”“当前”仅指响应式轮次；歌词当前状态以最前面的.5更新为准。保留.4构建与差距结论是历史记录，不是.5结果。

> **重要：第1–7节及S01–S31矩阵是上一轮源码审计历史，不是当前源码快照。** 其2398/2408行索引、SHA-256及旧构建引用仅用于识别当时的观察版本；后续源码行号已移动。尤其“固定14dp”“固定220封面”“没有宽高断点/设置双栏/唱片/邻曲”“队列全量挂列”“缺设备设置组”等结论已经过时，不能脱离本节继续引用。保留历史是为了跟踪差距和验收目标，不把代码修复直接改写成整页通过。

本历史节对应 Timeline `tree-1480cbf319019991` / task `round5-verify`。当时版本为 `3.5.0-android.4-dev` / `30005004`，不是当前[版本配置](<app/build.gradle#L9-L16>)。以下保留当时的**文件+方法名**锚点；仍须结合最前面的.5更新定位，不沿用旧行号。

### 历史.4-1 源码接入状态与仍需验收的边界

| 对应历史项 | 本轮源码事实与方法名锚点 | 尚不能据此宣称完成 |
|---|---|---|
| S01/S02 壳层、安全内容区 | [LayoutRules](<app/src/main/java/zone/yby/edgemusic/LayoutRules.java>)的 `rootWide/tall/musicWide/musicWidth/settingsWidth/playerWidth/dragRatio`，以及[主界面](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)的 `buildShell/applyPresentation/sizeSidePlayer` 已接音乐1160、设置1100最大宽度，安全内容宽高断点W720/W600/H520、20/28页边、设置菜单38%/间隔24、音乐侧栏/拖柄/取消恢复/重置/靠左。 | 不是“完全无响应式”；但系统栏/挖孔/键盘实际内容区域、尺寸切换和触摸冲突未设备验收。 |
| S03/S05/S20 首页、导航、设置 | [LibraryLandingView](<app/src/main/java/zone/yby/edgemusic/LibraryLandingView.java>)及主界面 `renderHome/renderLanding/renderMine/renderBottom/settingsGroup/settingsTitle` 已接离线Landing、图标Tab、导航最大550、五组14项设置。设备组 `windows/sync` 已可见，内容明确标为未迁移占位。 | 不得再说“设置缺设备组”，也不得把占位写成浮窗或同步已实现。[CoreIconView](<app/src/main/java/zone/yby/edgemusic/CoreIconView.java>)的Spark路径/次色仍近似，欢迎卡、控件和排版仍需对照。 |
| S09/S10/S20 呈现与返回状态 | [ShellPresentation](<app/src/main/java/zone/yby/edgemusic/ShellPresentation.java>)的 `derive` 接到主界面 `applyPresentation/renderContent/renderAuxiliaryPanes`，管理主pane/侧栏/mini/Tab/设置/沉浸显隐；[PanelState](<app/src/main/java/zone/yby/edgemusic/PanelState.java>)的 `toggleQueue/toggleLyrics` 接到 `toggleQueue/openLyrics/goBack`，实现歌词与队列互斥及队列返回歌词。 | ShellPresentation 是既有状态的呈现派生，不是完整统一、可持久化导航状态机；不能用规则测试代替全返回链实测。 |
| S06/S08/S09 搜索、详情上下文 | 主界面 `renderContent/paneContext/openDetail/goBack` 使用 `detailVisit/paneOffsets` 保存访问标识与对应滚动上下文，避免不同详情共享同一scroll visit；`renderSearch/renderContent` 保存 `searchDraft`、重建时焦点和选择区。 | 不能再沿用“完全没有详情滚动恢复”；筛选/排序全状态、键盘真实行为和多层详情恢复仍需专项验证。 |
| S11/S12/S13/S19 播放器、唱片 | 主界面 `renderPlayerExpanded` 已切独立非Scroll容器，封面 `weight=1` 使用剩余空间；[PlayerArtwork](<app/src/main/java/zone/yby/edgemusic/PlayerArtwork.java>)与[ArtworkRules](<app/src/main/java/zone/yby/edgemusic/ArtworkRules.java>)接自适应封面/邻曲/唱片，`syncMotor` 30秒线性旋转和可见性门控、暂停scale0.92；`neighbor/playRelative`、首末禁用与控制区限宽已接。 | “固定220/无唱片/无邻曲”已失效；阴影、字体、封面切换动效、暂停相位、所有手势冲突和后台生命周期仍无设备证据。 |
| S14 队列与顺序 | [QueuePane](<app/src/main/java/zone/yby/edgemusic/QueuePane.java>)固定头部+ListView虚拟化，`restore/locateCurrent` 支持位置恢复和定位；[PlaybackOrder](<app/src/main/java/zone/yby/edgemusic/PlaybackOrder.java>)的 `restore/target/playNext` 接稳定随机顺序及下一首插队，[QueueStore](<app/src/main/java/zone/yby/edgemusic/QueueStore.java>)的 `read/write` 保存 `order`。 | 不再是随机模式每次独立选曲或主队列全量挂列；长列表性能、持久化运行时、自动续播/错误恢复仍需额外证据。 |
| S11/S18 图片加载与主题 | [Ui](<app/src/main/java/zone/yby/edgemusic/Ui.java>)的 `loadImage` 处理HTTP(S)/本地URI，播放器主封面及邻曲已调用；不能因 `localCover` 辅助方法只解本地图就称整个播放器只支持本地图。 | **没有实际执行封面网络请求。** 封面主题取色、完整主题/reset、加载失败与串图运行验证仍未完成。 |
| 资源完整性 | [默认界面资源](<app/src/main/res/values/core_strings.xml>)和[英语界面资源](<app/src/main/res/values-en/core_strings.xml>)各495条，名称全为core_前缀；各25条格式资源经顺序占位核实。[生成器](<tools/import-core-strings.py>)可重现，壳层已消费。 | 资源目录完整不表示每页硬编码已全部替换，更不表示完整国际化/UI验收。 |

### 历史.4-2 已核对的离线证据、构建与设备边界

已读取[本轮最终离线日志](<test-round5-final.log#L1-L21>)：ListeningLedger 330 + Recommendation 215（33场景）+ PlaybackRules 18 + LayoutRules 237 + ShellPresentation 796 + PanelState 216 + PlaybackOrder 3909 + ArtworkRules 53 = **5774条Java断言/检查通过**；另**Python 6项通过**，两语言**990条资源逐条反解roundtrip、locale键/占位兼容、重复输出及 `--check` 一致通过**。完整七个脚本与Python复现命令见[README](<README.md>)。

**最终 `assembleDebug/assembleRelease/lintDebug` 已全部成功，lint为0错误、456警告，debug包v1/v2签名校验通过；具体证据见[本轮验证](<RESPONSIVE-VERIFICATION.md>)及[当前构建日志](<build-round5-checked.log>)。设备枚举为0，未安装、未运行App，没有截图/录屏，没有实际播放/试听音乐，也未执行封面网络请求。没有任何整页通过百分百、像素或动效验收。** 历史构建日志/旧验证记录不证明本轮构建结果。

### 历史.4-3 当时差距与下一步（歌词项目已由.5状态覆盖）

1. Spark图标路径/次色仍近似；字体、ripple、阴影、控件状态/尺寸、主题取色、页面/详情转场和motion token尚不等价。唱片已接不代表所有主题/动效完成。
2. 歌词专用时间轴、词级模型/WordSweep、spring居中跟随、手动浏览暂停/恢复等仍未完；普通播放器时间轴不能充当歌词页完成证明。
3. Activity仍持有音频和媒体会话，服务未取得完整播放所有权；账号scope、多来源、完整下载/备份恢复/DSP等仍未完或未验收。
4. 舞台/持续时钟仍有占位或未消费设置；windows/sync明确未迁移，折叠/浮窗/PiP/跨设备需各自适配和说明。
5. 原S01–S31仍可作为**目标与后续状态矩阵**，但复测应先结合本节更新当前差距，不能重复修复已接入能力。优先做设备尺寸/生命周期/状态恢复对照，再补剩余歌词、主题与业务链；不得用离线数字替代整页证据。

---

## 以下为历史审计快照（保留原矩阵与旧行号，不代表本轮现状）

## 1. 结论与证据边界

**当前 Android 实现不能称为与鸿蒙 3.5 功能、UI、布局、交互、动效百分百一致。** 能在源码中确认三种不同事实：

1. 部分基础颜色与若干设置默认数值确实相同。
2. 大多数页面存在同名入口或近似业务能力，但布局结构、状态转移、手势、绘制和生命周期不相同；“有控件”不代表其功能、视觉或交互已验收。
3. 系统媒体中心、系统选择器、鸿蒙分布式流转等存在平台边界；**页面内可以实现的效果不能笼统归为平台限制**。

**没有获取双端同条件截图、逐帧录屏、触控轨迹、字体/密度/系统版本信息，也没有运行 App、访问网络音乐、播放或收听音乐。因而没有任何页面获得“像素一致”或“动效一致”结论，也不提供虚假的还原百分比。** 编译成功和单元测试通过同样不能证明视觉一致。

历史审计初稿期间存在并发修改；当时已按lead通知重新复核。**本历史部分**索引以2398行的Android主Activity快照为准，后续2408行补充亦为旧版；本轮请以第0节文件+方法名更新为准。以下“源码已修”仅代表当时静态逻辑改变，不等于实机测试、整页视觉或动效验收。本文不修改应用源码。

### 覆盖范围

- **完整阅读的 Core UI/布局/主题/资源共 26 个文件**：
  - 入口与导航：[Index.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets>)、[MusicPage.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets>)、[SettingsMenu.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/SettingsMenu.ets>)。
  - 首页与列表：[LibraryLanding.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LibraryLanding.ets>)、[PlaylistTools.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/PlaylistTools.ets>)。
  - 播放器与歌词：[CoverArt.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/CoverArt.ets>)、[DiscArt.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/DiscArt.ets>)、[PlaybackTimeline.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/PlaybackTimeline.ets>)、[StageLayout.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageLayout.ets>)、[LyricsPanel.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets>)、[WordSweep.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/WordSweep.ets>)、[LyricOptions.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricOptions.ets>)。
  - 沉浸页：[RhythmStage.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/RhythmStage.ets>)、[NightClock.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/NightClock.ets>)、[Spectrum.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Spectrum.ets>)、[StageControls.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageControls.ets>)、[StageOptions.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageOptions.ets>)。
  - 主题：[Appearance.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/Appearance.ets>)、[PageMotion.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/PageMotion.ets>)、[Palette.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/Palette.ets>)、[PlayerStyle.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/PlayerStyle.ets>)、[浅色资源](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/resources/base/element/color.json>)、[深色资源](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/resources/dark/element/color.json>)。
  - 窗口：[WindowUtils.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/WindowUtils.ets>)、[Tabletop.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/Tabletop.ets>)、[SystemPanel.ets](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/SystemPanel.ets>)。
- **局部阅读**：[MusicModel.ets:180–254](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicModel.ets#L180-L254>)、[MusicModel.ets:450–574](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicModel.ets#L450-L574>)，用于导航、歌词/队列互斥和返回链证据。
- **Android 完整阅读**：[MainActivity.java](<app/src/main/java/zone/yby/edgemusic/MainActivity.java>)、[Ui.java](<app/src/main/java/zone/yby/edgemusic/Ui.java>)、[Palette.java](<app/src/main/java/zone/yby/edgemusic/Palette.java>)、[LyricParser.java](<app/src/main/java/zone/yby/edgemusic/LyricParser.java>)（最终复核覆盖本轮变动方法，不声称读取了未来改动）；另局部阅读[ListeningLedger.java:1–290](<app/src/main/java/zone/yby/edgemusic/ListeningLedger.java#L1-L290>)和主Activity的调用集成，仅确认新计量数据流，不替代统计专项审计。
- **未覆盖为完整实现审计**：其余业务文件、音频 DSP/PCM 链路、全部账号/云歌单/收藏实现、备份导入、迁移、分布式协议、全部资源与图标、SparkUI HAR 内部控件/字体/动效 token、可访问性树的实机结果。本文没有穷尽所谓全部 85 个文件，不把入口可见等价于其被引用实现正确。

### 状态定义

- **明确差异**：双端源码已出现可定位的结构/数值/逻辑不同，必须修改并回归。
- **部分实现**：Android 有一部分状态或交互，但尚不满足完整目标。
- **待实测**：源码不能证明渲染/时序一致；必须用双端证据验收。
- 下表所有项目的最终视觉/动效验收均为**未完成**。基础 token 的数值匹配只是子项证据。

### 历史轮次修复后的静态复核（非本轮最终结果）

冻结索引：主Activity SHA-256 `8fde977e9d16c0c75b53dc53a5cca023d9bec4bd67db63ea2dfc8c71e7686cac`（2398行）；仅用于识别本报告观察的源码，不是构建产物摘要。

交付前补充复核：主Activity最终为2408行，SHA-256 `36506796eeb78e477e78f1d5105003737581c127beffebe0c9f82d66f0711463`。相对上述审计快照，额外修复了顺序播放结束后重播应创建新收听票、以及完成态seek目标需要跨renderer重建保留两项边界。下面的Android方法名仍为主锚点；这些计数/恢复修复同样不构成真机或整页验收。最终构建和测试证据见[本轮验证记录](<ROUND-VERIFICATION.md>)。

以下不是“验收通过”清单，而是避免继续报告已消除旧缺陷的源码记录：

- **横向歌单滚动**：[renderHome:695–714](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L695-L714>) 已使用HorizontalScrollView；仍缺原版分区顺序、卡片度量和榜单横滑。
- **mini队列与播放器来源**：[renderMini:394–395](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L394-L395>) 调用openPlayer(true)；[openPlayer:1621–1630](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1621-L1630>) 保存playerOrigin、消费showQueue，不再沿用旧的标志覆盖结论。
- **返回和详情上下文**：[goBack/onBackPressed:604–635](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L604-L635>) 已有分层Back；[DetailFrame:1724–1728](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1724-L1728>) 保存来源entries等；没有等价于Core的完整filter/order/scroll状态栈。
- **歌词局部刷新**：[progressTicker:2017–2039](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L2017-L2039>) 换行更新lyricsBox/playerLyricLine，不再调用renderContent；[renderLyricLines:1468–1491](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1468-L1491>) 仍全量重建歌词行，没有spring跟随/词级绘制。
- **计量与推荐**：[recordListening:2127–2149](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L2127-L2149>) 消费renderer增量并调用ListeningLedger；[loadDiscovery/updateDiscoveryRanking:1805–1869](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1805-L1869>) 已接入daily/mix与历史排序。这里只确认数据流，不替代专项测试或全部业务等价证明。
- **扫码与异步回调**：[startQrLogin/joinQrLogin:1334–1408](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1334-L1408>) 已使用elapsedRealtime+180000ms有效期、attempt/endpoint校验和状态映射；[verifyToken:1410–1444](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1410-L1444>) 验证后保存；[preparePlayer:1955–2014](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1955-L2014>) 回调有实例+generation防旧请求。没有执行登录、网络音乐或播放测试。

## 2. 历史逐页验收矩阵（旧观察证据保留，当前状态先看第0节）

表中 `vp/fp` 是原 ArkUI 代码的逻辑单位，`dp/sp` 是 Android 单位；**不能未经密度、字体缩放与字体度量校准就称两者屏幕像素相等**。

| ID / 页面或状态 | Core 原码与可量化目标 | Android 观察证据与现状 | 差距与必须执行的验收 |
|---|---|---|---|
| S01 全局壳层/安全区 | [Index:410–465](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L410-L465>) 背景铺满系统/挖孔区，前景单独加四边 chrome inset；[WindowUtils:19–46](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/WindowUtils.ets#L19-L46>) 对重叠避让区取 max；[MusicPage:1184–1185](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1184-L1185>) 内边距窄20/宽28、顶12、底8、maxWidth1160。 | [buildShell:294–330](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L294-L330>) `buildShell` 固定14/10/14/6dp，额外48dp header、常驻 status 文本、全局 ScrollView/content底110dp。 | **明确差异**。不能只微调 margin：应重建背景/安全区/前景三层，移除源端没有的常驻状态占位；验证挖孔、手势导航、三键导航、横屏、键盘弹出后的可用内容矩形。 |
| S02 宽屏/矮窗/设置双栏 | [Index:456–459](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L456-L459>) wide=W≥720；tall=H≥520或W<600；[Index:374–407](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L374-L407>) 设置max1100，宽屏左38%、列距24；[MusicPage:1161–1170](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1161-L1170>) 常驻播放器双pane。 | `buildShell`/`renderContent` 仅单纵列，无对应尺寸断点、双pane、设置左右栏；[renderContent:418–438](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L418-L438>) 按字符串路由选择单内容。 | **明确差异**。验收W=599/600/719/720，H=519/520（使用原端内容区域口径）；例如W=650,H=500应启用音乐双pane，但设置仍不触发wide。验证最大宽度居中而非无限拉伸。 |
| S03 首页未连接/首次打开 | [MusicPage:608–615](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L608-L615>) 无连接且无加载/失败时显示Landing；[LibraryLanding:12–45](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LibraryLanding.ets#L12-L45>) 166唱片、minH164/r26欢迎卡、右侧唱片溢出；[LibraryLanding:122–143](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LibraryLanding.ets#L122-L143>) 两行两列快捷卡。 | [renderHome:658–733](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L658-L733>) `renderHome` 展示另一套欢迎卡，然后仍追加今日歌曲、推荐模式/空文案、常用入口、最近播放。 | **明确差异**。未连接/加载中/连接失败不能共用拼接式页面；核对卡片层次、唱片图形、四入口顺序/图标/色彩，不以“有连接按钮”通过。 |
| S04 首页已连接/推荐/局部失败 | [MusicPage:258–339](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L258-L339>) 顶部r22色调推荐卡+78封面+24标题；先3首，再歌单/榜单横向轮播，再余曲；轮播124宽、H200、最多40项；加载可保留旧内容、局部失败告警可重试。 | `renderHome` 先全部推荐歌曲；歌单104封面、最多6项，**本轮已改为HorizontalScrollView**；榜单仍最多8条纵排。推荐daily/mix原始集合、排序和独立discoveryLoading已接入，失败源汇总到status，尚非源端分区告警/重试布局。 | **明确差异**。验证连接但空、加载无旧数据、刷新有旧数据、单源失败、多源失败、全部成功六态；横滑歌单/榜单必须真能水平滚动且不压缩；内容顺序与可见项数量一致。 |
| S05 三Tab/我的页 | [MusicPage:642–651](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L642-L651>) icon21+label12、间距4、padding7、选中alpha0.1；[MusicPage:1175–1181](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1175-L1181>) 容器max550/r26/padding6；[LibraryLanding:87–118](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LibraryLanding.ets#L87-L118>) 我的页图标入口与44封面历史。 | [renderBottom:398–415](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L398-L415>) 底部仅文字14、固定H60/子项H50，无图标；[renderMine:735–755](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L735-L755>) 我的页重复内容标题、不同shortcut样式。 | **部分实现**。三Tab路由存在但图标、尺寸、选中语义/过渡不同；验证选中态、无障碍selected、内容返回后tab恢复、mini与nav间距，不能以Tab文字一致通过。 |
| S06 搜索初态/结果/来源筛选 | [MusicPage:706–730](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L706-L730>) 可清除输入、submit、空词清结果；有查询后才显示多选来源与四种类型；[MusicPage:747–807](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L747-L807>) 部分失败、历史清理、分页加载。 | [renderSearch:770–807](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L770-L807>) 类型常驻，原生EditText+搜索按钮、结果全量挂列；无等价多来源toggle UI、加载更多入口。 | **部分实现**。验收空输入/空记录/已有记录/提交/清空/返回详情、单源与多源筛选、分页失败重试；记录是否保留输入焦点及键盘状态。 |
| S07 歌曲行/不可播放态 | [MusicPage:155–203](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L155-L203>) 封面48/r8.64、gap12、padding上下9左右12，title16；来源11+副标题12、duration12+本地大小11；不可播opacity0.55、明确不可用文案。 | [songRow:1732–1760](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1732-L1760>) `songRow` 封面46/r12、title15、padding6/7、每行独立surface/r16，无同等来源/时长/大小/禁用视觉。 | **明确差异**。统一可复用行组件，验证超长中英文、缺图、当前曲、不可用、非歌曲行、时长/本地大小的截断优先级与点击禁用。 |
| S08 歌单详情/滚动收缩 | [MusicPage:73–81](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L73-L81>) 首可见index≥2折叠，回0展开；[MusicPage:343–368](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L343-L368>) 封面66→36、r16→10、标题19→16、内边距14→6；[PlaylistTools:63–110](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/PlaylistTools.ets#L63-L110>) 筛选、排序、随机、批量下载sheet。 | [renderLocalDetail:882–907](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L882-L907>) 本机详情和[renderLibraryDetail:1637–1646](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1637-L1646>) 云详情为文本header与播放全部；没有对应收缩封面头/工具条。 | **明确差异**。需保留首项/筛选/排序状态；验证阈值上下反向滚动无抖动，筛选改变后头部复位、歌曲菜单返回保留位置。 |
| S09 播放器展开/返回链 | [Index:140–150](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L140-L150>) 系统歌词→stage→clock→settings→操作→展开播放器逐层返回；[MusicModel:456–485](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicModel.ets#L456-L485>) 歌词/队列互斥并恢复歌词来源；[MusicModel:548–574](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicModel.ets#L548-L574>) 筛选/列表/访问栈恢复。 | [goBack/collapsePlayer/onBackPressed:604–635](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L604-L635>) **本轮已加入**`goBack/onBackPressed`分层处理，`collapsePlayer`恢复playerOrigin；`openPlayer(boolean)`保留播放器来源。详情使用DetailFrame保存route/title/back/playlist/kind和entries，返回不再只剩空壳；但不等于MusicModel完整访问状态。 | **基础返回缺陷源码已修，完整等价仍未验收**。DetailFrame未保存源端order/filter/filtering、滚动位置等，歌词/队列也无等价queueFromLyrics恢复链。仍须从搜索、歌单详情、历史分别进入播放器→歌词→队列→逐次Back，核对完整上下文；不能沿用“完全没有Back处理”的旧结论。 |
| S10 mini播放器/队列入口 | [MusicPage:655–683](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L655-L683>) 封面42、title16/sub13、padding10/r20、loading播放键、手势；[MusicPage:1172–1174](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1172-L1174>) 非wide且非player/lyrics时显示。 | [renderMini:372–395](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L372-L395>) 封面40、title14/sub12；**本轮mini队列已直接调用openPlayer(true)**，不再被openPlayer(false)覆盖；仍无同等loading、封面手势、宽屏规则。 | **部分实现；队列入口冲突源码已修**。需实测mini“队列”直接到队列，逐层返回mini所在页；测loading/失败/无曲、长标题、所有可见性组合，不能只验证mini出现。 |
| S11 完整播放器布局/封面 | [MusicPage:84–91](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L84-L91>) artSize=min(392,可用宽-102或16,可用高-16)；[MusicPage:811–844](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L811-L844>) cover/disc切换、阴影16/offset7、暂停scale0.92；[MusicPage:916–1000](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L916-L1000>) title23、邻曲38、码率、固定歌词预览24fp、H<440紧凑、控制max398/344。 | [renderPlayerExpanded:1512–1567](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1512-L1567>) 固定220封面、title22；全局header外又加“正在播放”header；无邻曲/码率/唱片/可用高度布局；当前固定创建15sp歌词预览并局部更新，仍不同于原版24fp/H36预览；一排堆6个文本控制。 | **明确差异**。需专用不依赖整页ScrollView的测量布局；验收前奏/无歌词/换曲无跳位、矮窗、长标题、加载失败、按钮不溢出、封面随空间缩放而非固定220。 |
| S12 播放器封面手势/左右分栏 | [StageLayout:14–19](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageLayout.ets#L14-L19>) 水平≥55且占优1.25倍切歌，竖直≥64且占优时展开/收起；[MusicPage:106–124](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L106-L124>) 24宽divider、拖4触发、取消还原、点击重置0.42；[StageLayout:1–11](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageLayout.ets#L1-L11>) split clamp0.30–0.65及两侧最小宽度。 | Android主UI未发现对应Pan/GestureDetector、封面触摸处理、双栏拖拽/左右互换设置。 | **明确差异，均可原应用内实现**。验收斜向临界角、阈值前后、手势取消、宽屏不竖滑收起、divider拖动与列表滚动互不抢事件；重启恢复split。 |
| S13 播放时间轴/边界控制 | [PlaybackTimeline:19–32](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/PlaybackTimeline.ets#L19-L32>) 两端11字时标+中间slider，拖动实时预览、commit seek；失败时替换为retry告警；[MusicPage:973–987](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L973-L987>) 顺序首/末曲prev/next禁用。 | `renderPlayerExpanded`使用原生SeekBar 0–1000，时标另起一行“当前/总长”；[progressTicker:2017–2039](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L2017-L2039>) 500ms ticker；上一首/下一首常可点，错误显示status。 | **部分实现**。对齐拖动预览、禁用状态、播放错误重试、剩余数据未加载、duration=0；不能只通过seek能改变位置验收布局。 |
| S14 队列 | [MusicPage:205–232](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L205-L232>) 定位当前曲scrollToIndex CENTER、initialIndex、列表虚拟化、续播忙碌/失败重试、当前行底色。 | [renderQueue:1494–1509](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1494-L1509>) 与`renderQueueBody`两套队列均整列添加，无定位当前曲与相同radio状态；选择后行为还随入口不同。 | **部分实现**。1000项离线fixture验证首次定位、选曲不重建/丢失queue、重复曲identity+index、歌词→队列→返回歌词、续播失败重试及长列表帧耗时。 |
| S15 歌词主体/手动浏览/空态 | [LyricsPanel:61–81](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L61-L81>) 活动行以spring居中跟随；[LyricsPanel:95–129](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L95-L129>) 字号size/size-3、非活动opacity0.72、间距size×gap/100、辅助0.68；[LyricsPanel:194–235](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L194-L235>) 虚拟List，手动Move暂停跟随，按钮恢复，时间轴/prev/next/queue；空/error/loading不同。 | [renderLyrics/renderLyricLines:1447–1491](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1447-L1491>) 本轮ticker已改为换行仅重建lyricsBox、直接更新playerLyricLine，不再调用renderContent；但歌词本体仍全量TextView重建，只变字号/色，未见居中scroll或浏览暂停/恢复；empty只有“播放后显示歌词”；辅助字号另设最小12；顶部常驻4按钮而源端是更多sheet。 | **明确差异**。字号/行距部分数值相近不代表布局一致；验证点击seek、跨多行跳转、手动滚动期间不抢滚、恢复跟随、无歌词/网络失败/暂停/前奏、译文换行和RTL文本。 |
| S16 逐字渐进/歌词律动 | [WordSweep:44–72](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/WordSweep.ets#L44-L72>) 按实际排版rect、RTL分盒；[WordSweep:75–121](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/WordSweep.ets#L75-L121>) 连续投影时钟+渐变前缘≤12；[LyricsPanel:23–49](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L23-L49>) 前台playing/有歌词/未浏览才50ms订阅；[LyricsPanel:121–125](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L121-L125>) pulse/bass缩放与mids上移。 | [LyricParser:12–16](<app/src/main/java/zone/yby/edgemusic/LyricParser.java#L12-L16>) Line无words时序；`lyricSweep`/`lyricStill`/`rhythm`有保存和按钮，但未接入歌词绘制；ticker为500ms整行切换。 | **明确未实现完整效果**。必须先有词级模型，再做测量裁剪/渐变；以自行构造的无版权词时序fixture录屏，对比词内进度、换行/RTL、暂停/seek/后台停止、still/reduceMotion降级，不得用随机闪烁冒充。 |
| S17 歌词设置/弹簧参数 | [LyricOptions:10–70](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricOptions.ets#L10-L70>) 原/译/音、居中、19/23/28、35/60/85、still、sweep、三spring预设+高级mass0.2–0.5/stiffness100–320/damping8–30；[PlayerStyle:128–166](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/PlayerStyle.ets#L128-L166>) reset/preset。 | [renderSettingsDetail:489–506](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L489-L506>) 纵向普通按钮，有前半参数但缺spring、reset、控件条件显隐；音译字段有模型但本次`fetchLyrics`只填lrc+tlyric。 | **部分实现**。所有设置须有可观察消费点、保存失败反馈及重启持久化；still开启时sweep不可假装仍生效；未拿到音译数据时正确空态，不以“音译按钮可点击”通过。 |
| S18 主题模式/取色/资源 | [Appearance:21–28](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/Appearance.ets#L21-L28>) mode/accent与取色override；[CoverArt:23–48](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/CoverArt.ets#L23-L48>) 图片ready后32ms取色、generation防串色；[Core Palette:24–50](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/Palette.ets#L24-L50>) 色差≥28、亮度阈值浅≤0.13/深≥0.36、主色/高饱和回退；[Index:68–85](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L68-L85>) 换曲清旧override并校验URL。 | [Android Palette:7–26](<app/src/main/java/zone/yby/edgemusic/Palette.java#L7-L26>) 基础canvas/surface/ink/muted/vinyl/groove与Core资源对应值相同，但只含固定accent；[preparePlayer:1983](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1983>) `matchCover`分支为空注释；预览是文字渐变卡，不是148唱片。 | **基础色数值子项相同；完整主题明确有差异**。8色×明/暗/系统测试，彩色/灰度/缺图封面、快速换曲取色不能串，关开取色恢复用户accent；SparkUI accent/card/border/chart等未核对，不能宣称整套token已镜像。 |
| S19 主题中的播放器选项/收藏反馈 | [Index:233–303](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L233-L303>) 粒子16–96步8/760ms、record/neighbors/playerLeft/rack、圆角0–64/blur0–120/opacity0–50、haptic/reduceMotion/reset/保存失败；[MusicPage:864–889](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L864-L889>) 12ms触觉、服务确认后粒子；[DiscArt:15–43](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/DiscArt.ets#L15-L43>) 30s线性旋转、可见且播放才运行。 | `renderSettingsDetail(theme)`仅模式、accent、取色、律动；无上述整组设置及其播放器实现；[Ui:101–138](<app/src/main/java/zone/yby/edgemusic/Ui.java#L101-L138>) art仅FrameLayout背景+ImageView，未见图片clipToOutline，圆背景不等于图片裁圆。 | **明确差异**。封面裁剪、唱片暂停/续转保相位、粒子成功/失败/切曲取消、reduceMotion、控件数值范围全部须验；系统触觉幅度可因硬件不同，但内部触发时机可统一。 |
| S20 设置菜单/详情/直接进入 | [SettingsMenu:72–123](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/SettingsMenu.ets#L72-L123>) 五组、icon+tint、separators，设备组含windows/sync；[Index:122–138](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L122-L138>) directSection区分直接进详情返回；[Index:374–407](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L374-L407>) 标题24、分栏与detailMotion。 | [renderSettings:1088–1130](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1088-L1130>) 缺设备组/行图标与分隔；详情始终单页，`settings-detail`返回固定settings；开关用普通文字按钮代替SSwitch。 | **部分实现**。分别从菜单、播放器直达theme/sound/lyrics进入，验返回目的地；行高/按压底色、开关语义、group间距24、宽屏选中态和详情切换过渡都需对齐。 |
| S21 全屏律动 | [RhythmStage:18–25](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/RhythmStage.ets#L18-L25>) 密集歌词间隔<1050时位移3/120ms，否则14/320ms；[RhythmStage:38–93](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/RhythmStage.ets#L38-L93>) 黑底舞台、矮H<480、controls叠层、长按设置/横滑64/轻触；[Spectrum:18–37](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Spectrum.ets#L18-L37>) 前台播放50ms绘制，样式bars/wave/ring/stars/plain。 | [renderStage:2198–2220](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L2198-L2220>) 全局滚动内容中固定16个heights，播放/暂停只换静态高度，样式按钮只是说明；并非响应音频的频谱或等价动画。 | **明确差异**。不能把“系统加速绘制”说明当已实现证据；先对齐五样式、歌词布局和controls，再确认与真实dynamics输入关联（本报告未审计其音频采样实现）；静音fixture可测绘制但不能证明音频响应。 |
| S22 息屏时钟 | [NightClock:57–68](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/NightClock.ets#L57-L68>) 前台wake lease/退出释放、60s四位置drift；[NightClock:80–155](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/NightClock.ets#L80-L155>) TextClock、字号受宽0.30/高0.22限制、H<460紧凑、调暗opacity0.32、下滑70退出；[StageControls:29–46](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/StageControls.ets#L29-L46>) 默认4s藏控件/12s调暗。 | [renderClock:2222–2241](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L2222-L2241>) 一次SimpleDateFormat生成TextView非持续时钟；常亮flag，布局仍壳层滚动页；night设置两个空lambda；无dim/hide/drift/滑动。 | **明确差异**。跨分钟观察持续更新，4/12s时序、轻触唤醒、后台/返回释放常亮、H459/460，设置每个开关须改变实际呈现；不允许以按钮和文案存在通过。 |
| S23 本地/下载页 | [MusicPage:440–527](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L440-L527>) 顶部导入/修复、query+play、任务进度/暂停/继续/取消及批量控制、本地LRC附加、删除确认且播放中阻止删除。 | [renderOffline:939–986](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L939-L986>) Android选择器导入、DownloadManager状态+取消、本地列表删除；无同等UI筛选/修图/附LRC/暂停继续/播放中删除保护。 | **部分实现**。系统选择器视觉是平台项，页内任务、保护与确认不是；本地fixture验空/加载/失败/删当前曲/取消删除/附LRC；下载网络行为由另行授权测试，不在本次执行。 |
| S24 听歌足迹/统计 | [MusicPage:530–600](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L530-L600>) recent/stats toggle、清除/单删确认在页内、playAll、读写错误/加载/空态、虚拟列表及tabs transition。 | [renderHistory/renderHistoryStats:1013–1077](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1013-L1077>) 基本历史/统计切换与原生AlertDialog确认；全量行，缺对应header播放键和内嵌确认；统计已接入ListeningLedger和基于renderer位置增量的recordListening，seek/pause/flush与持久化集成有源码证据；不再沿用“prepare即虚增次数/固定加5秒”的旧实现描述。 | **UI部分实现；计量链已更新但专项等价仍待复核**。本报告不为全部统计正确性背书；在清空、取消、单删、存储失败、无记录、1000条等状态验UI与动画，不能用“有统计卡”替代实际口径测试。 |
| S25 定时/窗口/流转设置 | [SystemPanel:30–51](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/SystemPanel.ets#L30-L51>) 1–180min与预设、倒计时/取消；[SystemPanel:53–104](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/SystemPanel.ets#L53-L104>) float/PiP/systemLyrics和publish/merge/withdraw状态。 | [sleepDialog:1180–1189](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1180-L1189>) 定时仅原生输入框+postDelayed，无同等倒计时/取消；设置目录缺windows/sync。 | **部分实现+平台项需分拆**。页内倒计时、取消、窗口设置UI可实现；系统PiP框架与鸿蒙分布式能力不能直接宣称复制，必须给支持条件/替代方案/不支持状态，不以隐藏菜单当完成。 |
| S26 半折叠桌面/唱片架 | [Tabletop:9–16](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/Tabletop.ets#L9-L16>) 上部≥112、下部≥152的折痕分区；[Tabletop:29–57](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/system/Tabletop.ets#L29-L57>) 自动半折+手动开启/关闭，320ms重新测；[MusicPage:1034–1077](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1034-L1077>) upperScreen与RecordRack分区。 | MainActivity未见折叠姿态、折痕inset、手动rack的对应布局/状态。 | **未实现等价内部布局；硬件事件属平台适配**。先实现可手动测试的上下分区/唱片架，再接Android折叠信息；本报告未读RecordRack内部，不为它的所有手势/图形列出虚假完备清单。 |
| S27 音乐服务/多来源管理 | [Index:310–330](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L310-L330>) 内置来源和动态slots逐卡呈现，支持alias、包含/隐藏、move、remove、saving/failed状态；本次未深入AccountCard内部扫码/登录布局。 | [renderServices:1218–1274](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1218-L1274>) `renderServices` 两张固定卡和一套endpoint/token；添加来源仅说明当前一个服务地址。本轮扫码已加入180秒deadline、状态映射/旧请求防护、验证后保存；这些是源码级修复，不是登录实测通过。 | **入口与来源管理明确有差异，卡内视觉待扩审**。可本地fixture验证多slot增删/排序/重命名/排除及保存失败；不得触发真实登录或用扫码按钮存在证明登录全链。 |
| S28 播放偏好 | [Index:331–344](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L331-L344>) autoFill、fadeAudio、mixAudio、resumeOnFocus为SSwitch卡，optionFailed保存失败提示。 | [renderSettingsDetail/play:507–511](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L507-L511>) `renderSettingsDetail(play)`为四个普通按钮；偏好值存在，但不据此认定各自音频行为完成。 | **控件/状态明确不同；音频行为未验收**。逐项建立偏好→消费点→保存失败→重启恢复检查，真实焦点中断/混音/淡入淡出属于另行授权的音频测试，本次不试听、不背书。 |
| S29 音质与音效 | [Index:345–346](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L345-L346>) 路由至SoundPanel；**该组件内部本次未读，不能填写其所有参数/布局数值**。 | [renderSettingsDetail/sound:512–521](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L512-L521>) `renderSettingsDetail(sound)`有5档播放音质及均衡器预设；Android设备band数量动态，文案自述5段映射十段，不证明源端音效等价。 | **覆盖仅入口+Android观察，待扩审/实测**。先补读源SoundPanel与音频参数映射再确定差距；不可把“十段均衡器”标题作为实际10段或等声学表现的证据。 |
| S30 备份与迁移 | [Index:353–362](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L353-L362>) 同页BackupPanel+LibraryCheck，存在恢复appearance mode回调；**两子组件内部格式/合并规则未完整审计**。 | [backupDialog:1192–1215](<app/src/main/java/zone/yby/edgemusic/MainActivity.java#L1192-L1215>) `backupDialog` 构造JSON并导出到externalFiles，当前对话框只有导出/关闭；没有同等可见恢复流程。 | **页面结构/恢复入口有差异，数据兼容待扩审**。应独立核对备份schema、歌单歌曲内容、历史统计、纯本地排除、预览/冲突/恢复/失败回滚；不能把写出JSON当迁移全链通过。 |
| S31 存储/隐私/关于信息页 | [Index:365–367](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L365-L367>) 路由至InfoPanel(tab=key)；**本次未读其内部布局和清理语义，因此不给出假定目标数值**。 | `renderSettingsDetail`的storage/privacy/about分支约531–556有缓存清理、历史记录偏好和关于文案；storage条件重复，后一个清队列分支在同一else-if链不可到达。 | **覆盖仅路由+Android观察，待扩审**。先核对源InfoPanel再做每页视觉矩阵；清理不得误删用户数据，隐私说明须与实际发送/保存行为一致。关于文字相近不构成整页验收。 |

## 3. 动效与主题的独立验收账本

### 3.1 不可漏掉的真实动效指标

| 类别 | 原码已确认的指标 | Android验收要求 / 当前证据 |
|---|---|---|
| 页面进出 | [PageMotion:4–18](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/PageMotion.ets#L4-L18>) 非对称enter/短leave；detail x窄入24/出12，宽入10/出-6；`duration=0`返回IDENTITY。 | 不能用瞬间removeAllViews替代。需同一触发点录制进/出、捕捉中间帧和旧内容消失时机。**SparkUI `fast/normal/slow`精确duration/easing本次没有解包核对，不填猜测值。** |
| 主pane切换 | [MusicPage:1162–1165](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L1162-L1165>) 固定order的`shared-axis-x`，reduceMotion为`none`。 | 需复现方向、叠放顺序、离场可点击性与取消；Android本次未见对应Animator/Transition。 |
| 列表头折叠/Tab反馈 | [MusicPage:78–81](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L78-L81>) `tabs/fast`；[MusicPage:647–650](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L647-L650>) tab颜色/底色动画。 | 验快速往返、滚动阈值边界与减少动效模式，不只截终态。 |
| 封面/唱片 | [MusicPage:830–841](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L830-L841>) 换封面scale0.94/rise8、暂停0.92；[DiscArt:20–27](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/DiscArt.ets#L20-L27>) 30000ms线性无限旋转、pause而非重新开始。 | 本轮已把ticker缩到歌词box/预览局部更新，应保留此修复；仍需拆分必要节点、避免每次换行重建全部歌词；测暂停/恢复相位、后台停止和重复进入无泄漏。 |
| 收藏/触觉 | [MusicPage:867](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L867>) 12ms触觉；[MusicPage:958–960](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/MusicPage.ets#L958-L960>) 760ms粒子。 | 服务失败不播成功粒子，切曲不得落到新曲；reduceMotion关闭粒子。触感“完全相同”需同硬件或承认硬件差异。 |
| 歌词spring | [PlayerStyle:128–156](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/theme/PlayerStyle.ets#L128-L156>) smooth(m0.4,k140,c20)、default(0.3,200,15)、snappy(0.22,280,12)。 | Spring物理参数在不同框架不是直接一比一常数；应以位移—时间曲线/超调和稳定时间验收，不能只复制数字。 |
| 逐字/律动 | [WordSweep:97–121](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/WordSweep.ets#L97-L121>) 按词时间连续渐变；[LyricsPanel:122–125](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/LyricsPanel.ets#L122-L125>) scale=1+pulse×0.02+bass×0.015，y=-mids×3。 | Android500ms整行着色不是逐字扫光；测试词内25/50/75%与停顿、seek、翻译切换。 |
| 生命周期/减弱动效 | [Index:109–115](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/pages/Index.ets#L109-L115>) 全局motion enabled；[Spectrum:18–37](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/Spectrum.ets#L18-L37>) 前台/播放/reduceMotion门控；[NightClock:57–68](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/ets/music/NightClock.ets#L57-L68>) 停timer/释放wake。 | 逐组件验证后台无帧订阅、返回后不重复注册；全局reduceMotion与歌词still是不同开关，不能合并成无消费的布尔值。 |

### 3.2 基础色相同不等于SparkUI控件相同

[Android Palette:9–14](<app/src/main/java/zone/yby/edgemusic/Palette.java#L9-L14>) 的canvas/surface/ink/muted/vinyl/groove可与[浅色资源:3–21](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/resources/base/element/color.json#L3-L21>)、[深色资源:3–21](<https://github.com/Edge-Music/Core/blob/60afdcfd587676d466b41a48debf280cf13637b9/entry/src/main/resources/dark/element/color.json#L3-L21>)等逐值对应，但下列仍未对齐或未核验：

- SparkUI `card/background/border/mutedForeground/chart1..4` 与不同variant、pressed/disabled/loading/focus的token。
- [Ui:62–86](<app/src/main/java/zone/yby/edgemusic/Ui.java#L62-L86>) 全局1.12行距、Typeface.DEFAULT、普通TextView按钮与源端SButton/SInput/SSwitch/SToggleGroup/SSheet并非同一组件度量。
- 字体fallback、汉字/拉丁字形、baseline、默认font padding、圆角裁剪、阴影扩散、原生SeekBar/AlertDialog系统主题均会影响像素。
- 图标不能用“⌄/♫/⋮/文字播放”随意替代SIcon/SymbolGlyph。需明确合法图标资产与统一矢量viewport；源端系统SymbolGlyph的原始字形/授权与跨平台替代需另核实。

## 4. 平台专有项与原应用内部可实现项

| 边界 | 必须在Android原应用内部完成，不能用“平台不同”搪塞 | 必须明确条件/差异，不可许诺跨系统逐像素相同 |
|---|---|---|
| 布局/动效 | 首页欢迎卡与快捷网格、三Tab图标/选中态、播放器封面与邻曲、响应式双pane、divider、歌词spring/逐字、自绘五样式、时钟持续更新/调暗/drift、页内sheet与确认、状态恢复。 | 系统字体渲染/抗锯齿存在差异时需固定字体或列出容差；具体系统栏、挖孔与导航指示器不由普通内容View完全控制。 |
| 窗口/姿态 | 内容避让、横竖屏断点、折痕区域留空、手动唱片架、PiP内部画面和失败提示。 | 鸿蒙window/display API不能照搬；Android需对应WindowInsets/折叠窗口API/PiP及版本/设备支持。系统PiP外框、大小调整手势和浮窗权限页属于OS。 |
| 系统媒体/悬浮歌词 | 应用内播放器、歌词桌面、浮层样式、设置与禁用/错误态；音频会话动作能映射的应明确映射。 | 鸿蒙系统歌词通道与媒体中心样式、Android通知/锁屏媒体面板、系统浮窗权限与后台限制并不相同；本次未审计服务全链，不能声称已等价。 |
| 文件/账号 | 页内导入入口/状态/附LRC/删除确认、账号多来源排序/改名/包含状态、备份内容与预览。 | 系统文件选择器、扫码确认应用界面、系统下载通知不可要求原应用绘成鸿蒙OS；不能据此省略页内功能。 |
| 分布式流转 | 同步页面、忙碌/错误/不支持态、用户可理解的能力说明。 | 鸿蒙分布式发布/合并/撤回、跨设备流转依赖生态服务；Android不能无实现地声称100%支持。替代协议必须另有明确需求/验收，不属于仅“UI还原”。 |
| 触觉与息屏 | 触发时机、时长配置、前台wake lease/退出释放、应用内深色时钟。 | 马达硬件/系统策略导致触觉不可完全相同；“息屏时钟”此处是保持屏幕亮的应用时钟，不等同系统AOD。 |

## 5. 历史优先级建议（部分能力本轮已接入，剩余工作先看第0节）

### P0-1：先重建响应式壳层和统一导航状态机

- 在本轮新增的playerOrigin、DetailFrame和goBack基础上，将仍由`currentScreen + expanded + queueOpen + returnScreen`拼接的判定，统一为可保存的`主Tab + 浏览栈 + 播放器展开 + lyrics/queue互斥panel + settings/directSection + stage/clock`状态模型；补齐filter/order/scroll等上下文与歌词来源恢复，避免多个入口各写一套清标志逻辑；不是重复声称本轮完全没有返回修复。
- 独立背景/安全区/前景；移除非原版常驻status占位；实现720宽、520高、600宽组合判定、1160/1100/550最大宽度和设置38%分栏；列表改RecyclerView或等价虚拟化容器。
- **最小完成证据**：纯状态转移测试覆盖搜索→详情→播放器→歌词→队列→Back全链；尺寸边界fixture生成可复核布局；mini队列openPlayer(true)、playerOrigin和DetailFrame修复不回归；窄/宽/矮三组截图对照。完成此项前继续补按钮会增加回归面。

### P0-2：拆出可测量播放器与歌词专用视图，接好真实时间轴

- PlayerPane按可用空间计算封面/邻曲/控制区，MiniPlayer、QueuePane、LyricsPane共享播放器状态但不整页销毁；实现source对应的固定歌词占位、timeline、禁用边界、封面手势。
- 歌词数据升级为行+词时序；实现布局测量、词级裁剪渐变、spring滚动、手动浏览暂停/恢复和前台订阅。先用自行构造的非作品fixture与可注入时钟验证，不访问网络音乐，不需要听歌。
- **最小完成证据**：保留本轮ticker不重建整个播放器的修复，并进一步消除全量歌词box重建；活动行稳定居中、暂停/seek无倒退、译文/RTL/长行正确；同一fixture与双端逐帧录屏比对，词内进度、弹簧位移与手势结果均有记录。

### P1-3：建立主题/控件/动效token层，再替换静态“律动/时钟”占位

- 明确基础色、SparkUI语义色、字体/line-height、icon viewport、按钮variant/size、SSwitch/SSheet等token；从依赖核对真实duration/easing后建立motion registry，不能自称“SparkUI风格”即完成。
- 把封面取色（对比度修正、灰度回退、generation校验）、圆角/blur/alpha、record旋转、粒子/reduceMotion接到实际渲染；实现五样式绘制、真实时钟调度和StageControls生命周期。
- **最小完成证据**：每个设置都有消费点+重启保存+reset+失败反馈测试；所有no-op按钮归零；8accent×模式token快照；舞台/时钟timer在后台和退出后停止，4/12s时序与60s漂移可用fake clock验证。真实音频响应仍须另行授权测试，不以静态柱图通过。

## 6. 真正的双端验收方案（后续执行，不是本次已完成结果）

1. **冻结基线**：记录两端commit/源码摘要、构建版本、设备/OS、内容区域W/H、density、字体缩放、语言、主题、系统导航方式、时间和测试fixture。确认比较的是用户指定的dev鸿蒙3.5实际构建，而不是任意截图。
2. **固定数据**：先使用相同的本地合法封面、虚构标题/歌词时序、空数据与注入失败状态；不抓取受保护音乐、不自动联网搜歌。需真实音频时只使用用户提供/授权库材料并另行确认测试范围。
3. **逐页状态矩阵**：每个S项至少覆盖初态、加载、成功、空、失败、部分失败、disabled、焦点/按压、返回恢复、减少动效。并非每页都有全部状态，但必须明确不适用原因。
4. **布局边界**：窄屏、W599/600/719/720、H439/440（播放器）、H459/460（时钟）、H479/480（舞台）、H519/520（根布局）；另测横屏/大字/多窗口/挖孔和折叠姿态。逻辑单位先换算成同一内容口径，不强行把不同设备物理像素叠在一起。
5. **截图比较**：同状态同尺寸对齐内容原点，输出叠图/差分图和关键组件bounding box/文字baseline/圆角/颜色测量。像素级门槛、字体/系统区域mask及容差应由验收双方预先批准；未批准前不得主张“100%”。
6. **交互/动效比较**：使用同一触控序列与时间戳，录制相同帧率/播放速度；对比开始/结束/中间帧、位移曲线、alpha、scale、方向、取消、中途切换与Back恢复。静态截图不能证明动效相同。
7. **生命周期/性能**：前后台、锁屏/解锁、旋转、快速换曲/连点、退出重进、1000项列表，记录活跃timer/订阅、掉帧与内存；不允许用页面每次重建掩盖状态不同。
8. **签署结果**：每行保存截图/录屏/测试日志链接、环境、实际结果、缺陷编号与复测版本。平台专有项单列“条件支持/不支持/替代方案”，不得混入已100%完成数。

## 7. 历史交付核对（以下“本次”指旧审计轮次）

- 仅创建本审计报告；没有修改应用、构建配置、README或其他代理文件。
- 没有访问网络音乐、运行App、生成/重建受保护音乐或试听。
- “有按钮无效果”、静态柱图、一次性时钟仍为差距；mini队列标志冲突、强制返回home等本轮已修的基础缺陷已更新为源码已修，没有继续列作未修，也没有将其粉饰成整页验收通过。
- 本报告描述的是静态源码事实与下一步标准；后续代码如已修复，必须标记复核版本和证据，不能直接把状态改成视觉/动效一致。
