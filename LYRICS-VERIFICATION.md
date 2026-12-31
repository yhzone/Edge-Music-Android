# 3.5.0-android.5-dev：歌词引擎与逐词面板开发验证

原版基线：`Edge-Music/Core dev`，`60afdcfd587676d466b41a48debf280cf13637b9`。日期：2026-12-30，Asia/Shanghai。版本号：`30005005`。

**本文件记录源码、离线规则及构建证据，不是整页/动效合格证。未安装或运行App，没有双端截图/录屏；未联网取歌、取歌词、取封面或试听音乐。**

## 原码对应与实际接入

| 原码 | Android接入 | 尚未覆盖 |
|---|---|---|
| `Lyrics.ets` | LyricParser逐行/逐词模型；普通/多标签LRC、offset、增强绝对/相对词时间、YRC词时长、过滤署名、先用空cue封边界、普通/逐词版本合并、400ms择近译文音译、孤立零译文恢复 | 极端不安全整数作显式安全拒绝/清除词时序，不能称所有畸形输入都与JS完全一致 |
| `Libraries.ets` | LyricSources严格六字段字符串映射，网易云六track字段，OMSP直接缓存流详情meta.lyric，不重复请求虚构歌词端点 | 网易云公开传输层的lyricNew/v1请求形态未与真实认证服务联调；完整多账号scope仍待迁移 |
| `Sidecars.ets` / `Offline.attachLrc` | 系统选择器复制本地LRC至应用私有侧车，512KiB上限、严格UTF-8/BOM、有效时标、完整身份元组键、fsync与同文件系统rename替换 | Android URI适配，不是原端整个下载附件格式兼容；下载多字段JSON侧车/自动同名扫描/嵌入歌词提取尚未迁移 |
| `LyricsPanel.ets` | 固定标题/时间条/播放控制，虚拟ListView；可见行原位sample，活动变化只重绑受影响行；手动Move暂停跟随、follow恢复、行点击seek，未测量行jump/已测量行spring居中 | 原端节律meter与音频驱动变换、属性渐变和所有Spark控件形态尚未完成；真实触控和边界钳制待验 |
| `SweepTiming.ets` / `WordSweep.ets` | StaticLayout复用实际字形，词跨行及Bidi方向分盒；按词时长按宽分配、局部字形渐变；250ms样本、最多300ms外推；seek/大跳清旧绘制，小退避免抖动，可见/前台/播放/新鲜样本门控 | Android选择路径/字体/RTL/连字与ArkUI矩形度量未双端对照，纯时序检查不覆盖实际字形栅格 |
| `LyricOptions.ets` / `PlayerStyle` | 原文/翻译/音译，字号19/23/28、gap35/60/85、center/still/sweep、三弹簧预设及质量/刚度/阻尼；设置详情与52%底部对话框共用并持久化 | SSheet实际度量/过渡、保存失败提示、主题motion token仍未完整复现 |

静态、减少动效或关闭sweep实际切换至词起点离散着色；静态/减少动效的跟随直接定位，不是仅保存未消费的开关。词级帧与spring均会在离屏、回收、前后台变化或release时停止。浏览模式与同曲同歌词版本的列表位置在重建时保留；换曲或新歌词版本不沿用旧位置。

精确活动行与显示保持行分离：`lineAt`在end排除，`heldCue`允许封面/舞台预览保持前句，但不改变词时标或seek。自然播放结束按原Transport.ended发布精确duration，显式seek之后改为paused，不能再次强制钳到末尾。

## 代码复核发现并修正的问题

1. 首次Android编译误用当前Palette不存在的border字段；改为明确的近似分隔色，不冒充已取得Spark border token。
2. 首次双构建编译成功，但lint因API34注解要求LineBreaker常量而失败；改用同源编译期常量，未关闭规则或加baseline。
3. 独立复核发现软换行末offset的selection会跨下一物理行；求词box前先与当前行垂直带和视觉内容范围求交，防下一行缩进/行尾填充污染bounds。仍需设备字形对照，不把静态修复称为像素验收。
4. 独立复核发现自然结束缺最终sample，会停在最后ticker前0–250ms；补无条件完成刷新及结束/随后seek的纯规则回归。
5. 独立复核发现物理行单独构造Bidi会丢上一软换行的RLO/LRO/embedding；现先解析完整段落、再createLineBidi切行并按行缓存，新增258项方向/切分/换段检查。无歌词ended状态文案也已按原优先级校正。

## 离线证据

最终日志：[test-round6-final.log](</root/workspace/EdgeMusic-Android/test-round6-final.log>)。

| 规则模块 | Java断言/检查 |
|---|---:|
| 原.4八个测试类合计 | 5774 |
| LyricParser手写断言 | 232 |
| LyricSources / LyricFiles / LyricPlaybackSample | 53 |
| SweepTiming与完整段落双向方向 | 2229 |
| LyricFollow（解析spring） | 4095 |
| 合计 | **12383** |

另外单列而不混加：原Core **483组虚构输入、6519个lineAt/heldCue位置探针匹配**，同时深比行/词/译文/音译/标准LRC输出；Python **6项**及中英 **990资源**反解/生成一致。差分直接通过本机Node内置类型擦除运行原Lyrics.ets，不是手抄一份JS预期。完整十一脚本和资源命令见[README](</root/workspace/EdgeMusic-Android/README.md>)；差分需要指定本地Core基线及支持stripTypeScriptTypes的Node。

所有输入为自行构造token/非作品文本，测试没有任何在线音乐或歌词请求。12383是断言/检查数，不是12383个独立业务场景，不覆盖Android触摸、文字布局或真实音频时钟。

## 构建与交付状态

最终 `assembleDebug assembleRelease lintDebug` 已收取退出码0；[本轮构建日志](</root/workspace/EdgeMusic-Android/build-round6-checked.log#L95-L117>)为 `BUILD SUCCESSFUL in 25s`，76任务（17执行、59最新）。环境JDK17 / Gradle8.2.1 / AGP8.2.2，compile34 / target33 / min23，未降级SDK规避问题。

lint XML实际统计为 **0错误、428警告**：UnusedResources400、PluralsCandidate13、ViewConstructor8、ClickableViewAccessibility2，其余InlinedApi/OldTargetApi/UnusedAttribute/DrawAllocation/IconLauncherShape各1。未关闭规则、未加baseline。内联常量提示来自API34注解要求的LineBreaker常量；每帧渐变对象分配等性能提示保留，仍需设备测量，不能称无性能问题。

[最终签名/包信息/源码基线核验](</root/workspace/EdgeMusic-Android/verify-round6.log>)确认debug v1/v2签名通过，开发证书SHA-256为 `b3056b9115c37822fcd9cf00883fd2422fe8a143eb9036421fd24be130e1f307`。AGP META-INF元数据的签名覆盖警告仍存在；release仅未签名构建，不当作正式可安装发布版。包名 `zone.yby.edgemusic`，版本 `3.5.0-android.5-dev / 30005005`，应用中文名云享社、英语MusicEnjoy。`adb devices -l`仍无设备。

当前MainActivity 3033行，SHA-256：`b704a03d08f06860559a5753f4c4f3fae893e7fbdca14e61de0a09636c11f628`。debug APK为744756字节，SHA-256：`23e97bdfb9d763bbbe82968b6c902a08f7ed13971ab54279f3a3d0e958729223`。源码归档摘要以交付checksums为准；本工程无Git元数据，独立复核使用当前源码与上一版ZIP，不伪称Git diff。

前两次失败保留在[首次编译日志](</root/workspace/EdgeMusic-Android/build-round6-first.log>)及[首次lint失败日志](</root/workspace/EdgeMusic-Android/build-round6-lint-failed.log>)。

## 明确未完成

没有整页通过双端验收。服务播放所有权、完整账号scope/动态OMSP、下载及歌词附件全链、完整备份恢复、系统歌词bridge/浮窗/PiP、音频焦点/混音/DSP、词级节律/属性渐变、页面/sheet转场、业务列表及主题细节仍需继续。可在Android应用内实现的效果不归因于平台限制。

`.5-dev`作为独立开发快照，不覆盖`.4-dev`文件。源码包含全部当前源码/资源、测试、工具、验证文档和日志，不包含构建缓存、local.properties、用户数据、凭证或签名私钥；打包工具拒绝覆盖，检查构建输入时间、ZIP CRC与逐文件字节一致，摘要以同前缀checksums为准。
