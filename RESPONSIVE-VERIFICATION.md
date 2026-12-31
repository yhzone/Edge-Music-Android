# 3.5.0-android.4-dev：响应式壳层与播放器开发快照

日期：2026-12-30，Asia/Shanghai。版本 `30005004`。原版基线 `Edge-Music/Core dev`：`60afdcfd587676d466b41a48debf280cf13637b9`。

**这是可编译的开发进展，不是完整移植验收。设备枚举为空；没有安装或运行App，没有双端截图/录屏、触控和真实音频证据，没有执行封面网络请求或试听音乐。**

## 本轮实际变更

1. 根据原版Index/MusicPage/StageLayout，重建音乐1160、设置1100最大宽前景；W720、W600、H520断点，20/28页边、设置38%菜单及24间距、550导航。宽/矮窗播放器侧栏、24拖柄、取消回滚、点击恢复0.42及靠左设置已接。
2. 接入未连接首页及我的页：欢迎卡和17环静态唱片、两行两列入口、服务卡及最近5首。保留完整历史快照作为点击后的播放来源。
3. 设置目录为5组14项，中英文原码各495条界面字符串完整生成。浮窗/同步页仍明确标为未迁移，旧业务页仍有硬编码。
4. 播放器不再依赖整页ScrollView或固定220封面。封面按剩余高和原公式缩放，邻曲、65%唱片图、7环、中心孔、30秒线性旋转、暂停0.92及前台/可见性门控接入；空间不足使用4间距，否则12。固定24sp歌词预览、同排时间/滑条、398/344控制区限宽已接。
5. 歌词→队列→返回歌词按原互斥规则实现；详情访问标识/滚动偏移隔离，搜索草稿、焦点/选择区随重绘保留。队列固定标题、定位按钮及虚拟ListView，初次定位当前、重绘恢复位置。
6. 原来的每次跳转随机改为稳定随机排列，前后步及邻曲共用查询，保存/恢复order、插队重映射。单曲循环插队的一次性放行已接。暂停seek完成后无条件更新进度、歌词当前位置与高亮，不再依赖运行中的ticker。
7. 图片共享加载器增加有界解码、24MiB缓存、并发去重、弱引用回调及目标URL检查；支持本地URI和HTTP(S)封面代码。未执行联网图片或音乐测试。

## 离线回归

实测日志：[test-round5-final.log](</root/workspace/EdgeMusic-Android/test-round5-final.log>)。

| 测试类 | 断言/检查数 |
|---|---:|
| ListeningLedgerTest | 330 |
| RecommendationTest（33场景） | 215 |
| PlaybackRulesTest | 18 |
| LayoutRulesTest | 237 |
| ShellPresentationTest | 796 |
| PanelStateTest | 216 |
| PlaybackOrderTest | 3909 |
| ArtworkRulesTest | 53 |
| 合计 | **5774** |

另有Python unittest **6项通过**，逐条反解比对990条资源、参数类型/位置、中英键集合及生成字节一致。数字是纯逻辑与资源检查，不能折算为移植百分比。推荐测试使用Entry测试替身；没有Android存储、触摸、MediaPlayer或账号网络的运行覆盖。

复现命令与Core资源路径配置见[README](</root/workspace/EdgeMusic-Android/README.md#L25-L69>)。

## 构建与签名

- JDK17、Gradle8.2.1、AGP8.2.2；官方API34平台，arm64 AAPT2。compile34 / target33 / min23。
- 最终命令：`gradle --no-daemon assembleDebug assembleRelease lintDebug`。
- [最终日志](</root/workspace/EdgeMusic-Android/build-round5-checked.log>)：`BUILD SUCCESSFUL in 22s`，76任务，17执行/59最新。
- 前一次lint实际失败：API23不支持getContentLengthLong；英语目录缺app_name。已改兼容接口、补原版英语名称MusicEnjoy后重跑。保留[失败记录](</root/workspace/EdgeMusic-Android/build-round5-final.log>)，不以旧成功掩盖失败。
- 当前lint：**0错误、456警告**：UnusedResources433、PluralsCandidate13、ViewConstructor6、OldTargetApi1、UnusedAttribute1、IconLauncherShape1、ClickableViewAccessibility1。全部规则保留，未用baseline或ignore取消检查。
- 可安装debug包已用apksigner校验v1/v2签名。使用开发证书，不是正式发布签名。apksigner的AGP META-INF元数据签名覆盖提示仍存在。release为未签名构建，不作为可直接安装交付。
- 主Activity当前2890行，SHA-256：`9921888e3284e95d933e540669dec2f5711be4b8747d5574163b6edd2b65a836`。这是源码摘要，不是APK摘要。
- 对照上一开发版源码包，已复核本轮Main、Manifest、Ui、QueueStore及所有新增容器/规则文件；工程不是Git仓库，未声称有Git diff。

## 明确残差与下一步

- Spark图标path、次色、字体/ripple/阴影、完整组件状态仍有近似；封面取色、页面转场、缩放动画曲线、粒子未完整迁移。已有旋转不代表动效验收。
- 原生SeekBar尚非Spark滑条；播放器加载/失败态、码率标记、完整歌词专页、词级模型/WordSweep/spring跟随仍需继续。
- 历史及普通业务列表尚非统一虚拟列表；详情筛选/排序/折叠头未完整迁移；搜索来源与分页仍不足。
- 音频仍归Activity持有；服务所有权、焦点/混音/淡入淡出及DSP、账号scope/多OMSP slots、完整云歌单、下载/备份恢复仍未完成。
- QueuePane尚无radio状态输入、离线大小、来源别名；图片本地映射与封面快速切换仍需运行测试。configChanges保持方向/窗口状态，但不是进程死亡恢复，也未验证IME/分屏焦点。
- 舞台静态频谱、时钟/浮窗/PiP/同步与折叠姿态仍有未迁项。详见[差异审计当前补充及历史31项矩阵](</root/workspace/EdgeMusic-Android/PARITY-AUDIT.md>)。

后续必须按同数据、同主题、同语言、同字体缩放和有效内容尺寸取得双端截图/录屏，再逐页核验；不得把上述可在应用内实现的差距称为平台无法实现。

## 交付约定

`.4-dev` APK、源码ZIP与checksums写到下载目录，独立命名且拒绝覆盖已有文件。源码包包含当前全部Android源码、资源、库、测试/工具、文档和最终日志及lint副本，不包含构建缓存、机器SDK路径文件、凭证、用户数据或签名私钥。资源复现测试仍需要指定上述原版Core基线；源码归档与APK摘要以同名前缀checksums为准。
