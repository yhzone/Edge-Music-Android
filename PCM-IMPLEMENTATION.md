# Android PCM 内核实施契约

**.8 更新**：[独立输出适配](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/AndroidPcmOutput.java>)已接入 [PcmClock](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmClock.java>)、[PcmFrames](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmFrames.java>) 及 Dynamics。使用 playback head，不含 AudioTimestamp。当前只接受本地 URI、单/双声道 16 位或浮点 PCM；不支持的显式格式及中途格式改变会报错。未切换主播放器，未接后台所有权、UI 订阅或 DSP；详见[本轮范围](</root/workspace/EdgeMusic-Android/ROUND9-VERIFICATION.md>)。

## .7 设计基线（以下“当前”指该版本）

原Core基线：`60afdcfd587676d466b41a48debf280cf13637b9`。本轮按用户明确许可，不再依赖未开源FreePCM内部实现；采用Android解码与成熟FFT/EQ路径。**目前未安装FFT/EQ第三方依赖，未接PCM解码/AudioTrack输出，未运行或播放任何音频。此文件是可实施契约，不是音频验收结论。**

## 1. 保真优先：原版可见节律并不是FFT

[Core Dynamics](</root/workspace/EdgeMusic-Core/entry/src/main/ets/playback/Dynamics.ets#L31-L79>)逐声道运行220Hz与3000Hz一阶低通，以low、upper-low、sample-upper计算三带RMS和峰值。可见订阅者每50ms调用tick，三带衰减0.68，包络衰减0.72、基线跟随0.12；最后一位订阅者离开即reset。

[Android PcmDynamics](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmDynamics.java>)已逐式移植，包含同步capture/tick/订阅、只读bands快照与ByteBuffer边界。格式常量1=Core PCM16LE、3=Core PCM32LE；它们**不是Android AudioFormat枚举**。额外4为本类floatLE扩展，非有限值→静音、有限值钳[-1,1]，明确不当成原整数路径。capture不改变调用者buffer的position/limit/mark/order，支持direct/slice/readOnly。

纯数值测试实测1343条检查，直接运行原Dynamics类型擦除后432场景/29376个pulse-band探针匹配。全部输入是静音、冲激、虚构单频数字或交错数字数组；没有输出音频文件或播放。**该类尚未接解码器和可见歌词，不代表当前应用已有真实音频节律。**

原Spectrum把三带画为bars/ring/wave/stars；忠实还原应接这组三带，不用另一套FFT bins替换原公式后声称等价。FFT作为独立分析支路。

## 2. 需要保留的输出与音效契约

[Core PcmOutput](</root/workspace/EdgeMusic-Core/entry/src/main/ets/playback/PcmOutput.ets>)要求start/cancelPreparation/close/pause(smooth)/resume/seek，progress/ended/interrupted/focusReturned/focusLost/failed信号及代次取消。ready最多20秒，250ms从renderer已播放头报告进度；decoder.done只代表PCM生成完，不代表耳机已播完。淡入320ms，平滑暂停160ms降音后165ms暂停；close先停输出再关decoder，seek后清节律。

[Core Sound](</root/workspace/EdgeMusic-Core/entry/src/main/ets/playback/Sound.ets#L5-L78>)固定10频31/62/125/250/500/1000/2000/4000/8000/16000Hz、各±12dB，左右音量0–100，8套DRC五参数（threshold/ratio/attack/release/makeup）。能力缺失必须显示limited。原接口并不公开内部DSP系数，替代库即使参数相同也不能证明逐样本声学等价。

当前Android仍由Activity持有MediaPlayer/MediaSession，PlaybackService只是通知与命令转发。新PCM内核必须同步迁入服务所有权，不能仅替换播放器对象而遗留Activity生命周期问题。

## 3. 成熟算法选型及许可证证据

以下只是已核对的候选，不是已安装依赖或已通过Android benchmark：

- **首选FFT：Commons Math 3.6.1，Apache-2.0**。[发布POM](https://repo.maven.apache.org/maven2/org/apache/commons/commons-math3/3.6.1/commons-math3-3.6.1.pom)、[官方FFT API](https://commons.apache.org/proper/commons-math/javadocs/api-3.6.1/org/apache/commons/math3/transform/FastFourierTransformer.html)。长度须为2次幂，可用transformInPlace双数组复用而不每帧造Complex数组。纯Java无ABI动态库；仍需Android实测，先1024/2048窗与有界20Hz分析，不在实时写音频回调里无界分配。
- **软件EQ基础候选：iirj 1.7，Apache-2.0**。[发布POM](https://repo.maven.apache.org/maven2/uk/me/berndporr/iirj/1.7/iirj-1.7.pom)。Java8，依赖Math3.6.1，提供Biquad/SOS/Cascade执行；不是现成完整十段EQ/DRC。仍要定义peaking系数、Q、per-channel state、增益平滑和压缩包络，不把Butterworth带通当音乐均衡器。
- **受限平台备选**：[Equalizer](https://developer.android.google.cn/reference/android/media/audiofx/Equalizer?hl=en)可用频段由设备引擎决定，不固定十段；中心频率为milliHz、增益为milliBel。API28起的[ DynamicsProcessing](https://developer.android.google.cn/reference/android/media/audiofx/DynamicsProcessing?hl=en)有EQ/MBC/limiter，min23–27需fallback；与原单组五参DRC也不是天然一一对应。能力不足须显示limited，不静默伪映射为已对齐。
- **FFT备选而非优先引入：JTransforms 3.1，BSD-2-Clause**。[发布POM](https://repo.maven.apache.org/maven2/com/github/wendykierp/JTransforms/3.1/JTransforms-3.1.pom)依赖[JLargeArrays1.5](https://repo.maven.apache.org/maven2/pl/edu/icm/JLargeArrays/1.5/JLargeArrays-1.5.pom)和Math3.5；源码有sun.misc Cleaner/Unsafe/allocateMemory路径，不能凭“纯Java”断言min23稳定。小窗谱先用Math避免不必要兼容风险。

正式引入时固定版本、保留LICENSE/NOTICE与版权声明，审核传递依赖，不从移动master或SNAPSHOT取未经验证的版本。

## 4. 解码、输出与时钟红线

1. MediaExtractor给压缩sample，MediaCodec解出PCM，尊重BufferInfo.offset/size/PTS、FORMAT_CHANGED/EOS和帧边界。按实际output sample-rate/channel-count/KEY_PCM_ENCODING重配，不假定48k立体声；float只能请求且输出确认，未知格式不得冒认。见[MediaCodec](https://developer.android.google.cn/reference/android/media/MediaCodec?hl=en)。
2. 软件处理后的PCM送AudioTrack；成功写入多少才累计多少帧，正确处理0/short write/DEAD_OBJECT，不能阻塞UI线程。参考[AudioTrack](https://developer.android.google.cn/reference/android/media/AudioTrack?hl=en)。
3. 音频时钟来自**已播放帧**而不是decoder PTS、已写入帧或墙钟。优先AudioTimestamp，启动/路由暂不可用时用getPlaybackHeadPosition无符号32位展开。timestamp为System.nanoTime时基，不能混elapsedRealtimeNanos；见[AOSP AudioTimestamp](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/media/java/android/media/AudioTimestamp.java)。
4. decoder EOS后仍要drain writtenFrames-playedFrames，不能立刻ended；暂停冻结、seek暂停/flush/extractor+codec seek并重建anchor、32位回绕须纯规则测试。旧generation回调与旧音频写入不能影响新曲目。
5. 真正接上PCM后才让LyricsPane/Spectrum订阅真实Dynamics；不可从MediaPlayer进度或随机数伪造能量。FFT支路用有界ring buffer/分析线程，与播放不互相阻塞。

## 5. 后续顺序与验收边界

1. 服务所有权+串行Output+Extractor/Codec/Track基本暂停/seek/drain。
2. 将已测Dynamics接入处理后PCM和可见订阅；验证离屏/后台不多占CPU。
3. 迁Sound profile规范化/持久化、LR与ramp，再接选定EQ；能力不足标limited。
4. FFT额外分析、DRC、焦点/拔耳机/路由与恢复，保留具体误差和性能测量。

可先做纯数字转换/时钟回绕/short-write/drain/滤波/EQ响应和DRC包络测试；真实解码覆盖、延迟、CPU、路由和听感需要设备及用户提供或授权的本地音频。不得抓取受保护音乐作为测试，不用数值测试冒充整页动效或听感验收。
