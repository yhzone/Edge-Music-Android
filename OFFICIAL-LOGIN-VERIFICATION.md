# .7-dev：8821 官方网页登录交接与本轮验证

版本 `3.5.0-android.7-dev / 30005007`，Core基线 `60afdcfd587676d466b41a48debf280cf13637b9`。

## 结论与复测步骤

用户实际反馈.6：`NCM_POLL_API_8821`。这定位到官方QR轮询业务拒绝，而非本地缺Cookie或profile校验；**.6没有解决这位用户的扫码问题**。[社区PR #6](https://github.com/iR4in/ncmp/pull/6)记录过扫码后8821并称需行为验证，但不是官方错误码表，不能证明本用户账号、IP或设备异常。

.7增加官方网页交接，而不是自动规避拒绝或改走另一套私有认证协议。**目前没有打开该网页、完成登录或设备验收；不能宣称8821已解决，官网也可能不给手机WebView提供可用的登录入口。**

请直接覆盖安装新包，不要先卸载/清数据。进入“音乐服务”→“官方网页登录 / 安全验证”：

1. 确认页面显示的是网易云官方站点，再自行选择官网提供的登录入口和验证方式。
2. **先核对网页当前账号**；本页可能保留此前的官方会话。应用内断开连接不会自动注销WebView内的官网会话，也不会登录/读取另一款浏览器或官方App的Cookie。
3. 完成后，由用户点击底部“使用此页登录状态”；本应用才读取官方会话并继续验证profile/账号ID，验证成功才保存本机连接。
4. 若官网没有提供登录入口或要求回官方App处理，请关闭网页并在官方App处理；这不是让应用自动填写验证码或跳过官方要求。
5. 如仍失败，只反馈页面上的非敏感提示/`NCM_*`阶段码，不发送Cookie、Token、密码、验证码、二维码或带查询参数的验证链接。

## 代码与安全边界

- [MainActivity](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/MainActivity.java>)增加独立入口和request1003结果处理；打开网页前取消旧QR代次。结果只在当前attempt有效时处理；取消或验证失败不覆盖旧连接。进程重建未恢复attempt时会安全丢弃返回，需重开页面，不是恢复已验收。
- [OfficialLoginActivity](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>)固定打开 `https://music.163.com/`，没有猜测登录路由，没有伪造官网页面、自动填凭证或自动轮询会话。官网所需JS/DOM storage开启，但**无JS bridge、无脚本注入取凭证**。
- 用户明确点击采用后，还要求当前主页面URL符合[策略](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialLoginPolicy.java>)且没有加载错误，才从固定 `music.163.com` 读取会话；不会按当前验证码子域读取、记录或显示凭证。返回后仍走现有normalize→accountUid/profile→正整数userId验证→当前attempt保存。
- 顶层HTTPS导航仅5个明确官方host，端口默认/443、无userinfo；主框架资源拦截也执行此规则，覆盖导航回调不会触发的POST。非官方onPageStarted会停止加载。
- **资源许可与顶层导航不同**：非主框架资源可以来自任意合法HTTPS443域，用于官网CDN/验证资源；子帧导航回调会额外检查官方域，但不能声称每个初始iframe/POST/redirect或全部资源都做了同样域白名单。
- 禁混合内容、file/content访问、自动新窗；网页摄像头/录音等权限请求拒绝，媒体播放要求用户手势。SSL错误一律cancel，不proceed；HTTP/加载/安全浏览失败阻止采用。API27安全浏览响应已按SDK门控，未忽略lint。
- 页面FLAG_SECURE，Activity不导出；WebView构造失败显示关闭提示。关闭时销毁WebView，不删除用户已有官网会话，不索取凭证发给助手。

## 其余实作范围

[LyricFiles](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/LyricFiles.java>)已把六字段[LyricDocument](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/LyricDocument.java>)接入真实私有JSON读写，Main本地读取用readWords。新.lyrics优先；空为无词、损坏报错不回退；仅新文件缺失时读旧.lrc且不改原文件。手动LRC整对象替换，新增LRC导入同时检查原始UTF8字节≤512KiB及canonical JSON≤524288 UTF16单元；旧版已存极限文件保留兼容。写入先验证再temp/fsync/rename。**这不是下载完成发布/offlineId/完整离线附件链已经迁完。**

[PcmDynamics](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmDynamics.java>)逐式移植原220/3000Hz低通三带RMS与包络，不是FFT，不伪造数据。仍未接解码器/AudioTrack/可见UI；成熟算法许可选型和实现顺序见[PCM实施契约](</root/workspace/EdgeMusic-Android/PCM-IMPLEMENTATION.md>)，未安装这些候选库或做音频benchmark。

## 实际测试与构建证据

[最终回归](</root/workspace/EdgeMusic-Android/test-round8-final.log>)包含15个脚本、16个Java测试类，**14169条Java断言/检查通过**：.6的12682 + Sources/Files净增95 + Dynamics1343 + 网页策略49。下列差分/探针单列，不能混成14169条独立UI测试：

- Core Dynamics：432个纯数值场景、29376个pulse/band探针，直接类型擦除运行原Dynamics类比较；
- Core Lyrics：483个虚构输入、6519个位置探针；
- Core cleanLyrics：150个虚构decode/encode输入；
- Python6项资源测试、990条目录round-trip/生成一致性检查；资源生成器--check保持两语言文件不变。

[最终构建](</root/workspace/EdgeMusic-Android/build-round8-checked.log>)：`assembleDebug assembleRelease lintDebug` 实际成功，25秒，76任务（17执行/59复用）；lintAnalyzeDebug实际执行。最终 **0错误/433警告**，没有关闭lint或新增baseline：原428 + 官网所需JS启用1 + 状态文本拼接4。

[包核验](</root/workspace/EdgeMusic-Android/verify-round8.log>)：debug v1/v2签名通过，仍是原debug证书SHA256 `b3056b9115c37822fcd9cf00883fd2422fe8a143eb9036421fd24be130e1f307`；AGP app-metadata.properties未被JAR签名覆盖的既有警告保留。release构建产物未签名，不作为正式发布安装包交付。min23/target33/compile34，APK DEX已核对含新增网页、策略和Dynamics类。

当前最终APK **782616字节**，SHA256：

```text
436c8b612b6fc71de47037de054ddca1baab6b6e3354f53feedc31d3629db67b
```

关键源码SHA256：

| 源码 | SHA256 |
|---|---|
| [MainActivity](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/MainActivity.java>) | `80fa06fd55ccd222f7b70744a7355893344d7d966d0fde9ea4a40d3bc322d464` |
| [OfficialLoginActivity](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialLoginActivity.java>) | `6c48324cd8b1f07005aef99b0020a3dc189656c1074e2fb6323326dfbdb08b2c` |
| [OfficialLoginPolicy](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/OfficialLoginPolicy.java>) | `6ff0c89344e12fdda0a5c68cfa03ea444623f2bbc4ec6d942d3fe4ea13acc793` |
| [LyricFiles](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/LyricFiles.java>) | `143bafaa70246002bac729cc3f3857d68e464aaab2cf28bc2cb95ac932d90bab` |
| [PcmDynamics](</root/workspace/EdgeMusic-Android/app/src/main/java/zone/yby/edgemusic/PcmDynamics.java>) | `f345dee994cffdd14cffa65d3d011f99a8f68dc08ab3610c6bc46e0741b640de` |

根已审阅相对.6源码ZIP的[接入差异](</root/workspace/EdgeMusic-Android/diff-round8.log>)，新类全文单独审阅，并有独立只读集成复核。没有Git仓库，不把ZIP源码对照称Git diff。

失败过程没有隐藏：[首次测试命令](</root/workspace/EdgeMusic-Android/test-round8-attempt1.log>)误写不存在的资源脚本名，已改为实际import-core-strings --check并重跑；[首次lint](</root/workspace/EdgeMusic-Android/build-round8-attempt1.log>)发现安全浏览API27调用缺门控，已修SDK条件后重跑全部回归/双构建/lint成功。旧失败日志不是最终结果。

## 尚未验收

ADB仍无设备；助手未安装、打开官方WebView或实际登录，未获取/播放音乐、歌词、封面。没有真实账号/profile/保存恢复成功记录，没有双端视觉或录屏。扫码8821的服务端具体触发原因未知；官方页是否支持当前设备、验证是否完整可用、官网既有会话与应用内断开连接的使用体验，均需用户实际复测。整项目还有后台播放所有权、PCM解码/DSP、完整离线下载附件、scope/多账号、页面与动效等缺项，目标保持进行中。
