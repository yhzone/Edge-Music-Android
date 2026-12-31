# .6-dev：网易云二维码认证修订与复测说明

版本：`3.5.0-android.6-dev / 30005006`。原Core基线：`60afdcfd587676d466b41a48debf280cf13637b9`。日期：2026-12-30（Asia/Shanghai）。

**已修订认证请求链并通过离线回归/构建，不表示用户实际登录故障已经端到端解决。仍需要用户在新版本重新生成二维码并确认登录。** 未获取用户密码、验证码、Cookie或完整二维码；没有执行用户真实账号授权，没有请求音乐/歌词/封面或播放内容。

## 这次究竟定位到了哪里

用户确认旧提示为“登录失败，请重新生成二维码”。旧主界面把扫码轮询API的所有非800–803状态统一压成这句话，因此只能确定它在轮询失败分支，**不能从这句话反推出具体服务code、网络风控或Cookie根因**。不是已经定位到账号profile验证失败，也不能跳过身份验证来伪造成功。

本轮查到并修正的真实代码偏差：

1. 旧流程签发二维码后每次轮询都新建空client，丢弃服务器匿名NMTID等HTTP上下文；现在每个新挑战使用独立空seed client，同一次issue和poll共享它，不把旧账号Cookie带入新挑战。
2. key现在必须为有效非空字符串，二维码URL按UTF-8/RFC3986编码；与原Core `encodeURIComponent` 的特殊字符回归一致，不把未编码key直接拼入URL。
3. HTTP cookie使用每实例标准CookieManager，限制到官方HTTPS同源；不会安装全局CookieHandler或向其他域发送。通过原ORIGINAL_SERVER策略的Domain仅窄化至官方主机，解决标准CookieStore把带点/无点域当成两份旧凭证的问题，保持Path/Expires/Max-Age等属性。
4. 可持久化凭证只保留MUSIC_U、__csrf、NMTID，处理分头/合并Set-Cookie、Expires逗号、重复更新与删除。只有本次803响应**新下发有效MUSIC_U**才进入账号验证，旧jar不是授权证据。
5. 原连接仅在profile和有效正安全整数userId通过、登录attempt仍当前时覆盖。QR和手工Cookie入口都统一规范化凭证；失败不清除旧连接，不把803本身当最终成功。
6. HTTP禁cache、不自动跳转并在finally断开；网络/timeout/5xx按原180秒deadline重试，未知API/4xx/无效响应停止。错误显示受限的阶段码，不泄露响应正文、key或凭证。

集成已由另一代理只读复核请求会话、fresh803、身份保存与旧attempt门控；纯测试和Android构建由主代理实际运行，二者不是设备登录验收。

## 用户复测步骤

1. 安装本次`.6-dev`开发APK；建议直接覆盖安装，**不要先卸载或清除数据**。同包名、同开发证书、versionCode递增，但不承诺所有系统安装策略均相同。
2. 在新版本**重新生成二维码**，不要沿用旧版本的二维码；用网易云官方App扫描并完成其确认步骤。
3. 若仍失败，只反馈完整`NCM_*`错误码及简短提示，不要发送QR/key、Cookie、MUSIC_U、Token、密码、验证码或完整HTTP响应。

| 阶段码 | 表明的阶段 |
|---|---|
| `NCM_ISSUE_*` | 获取挑战/key或生成二维码之前 |
| `NCM_POLL_API_*` / `NCM_POLL_HTTP_*` | 扫码状态接口的业务拒绝/HTTP失败；末尾数字保留定位信息 |
| `NCM_POLL_NETWORK` / `NCM_POLL_TIMEOUT` | 暂时网络失败，原期限内重试 |
| `NCM_SESSION_MISSING_SESSION` | 收到803但未取得有效新会话凭证 |
| `NCM_ACCOUNT_*` | 凭证收到后，账号profile/身份验证未通过 |

不建议为了登录成功绕过官方确认、忽略风控或跳过profile验证。服务要求额外验证时应在官方App由用户完成。

## 实际测试证据及边界

[最终离线日志](</root/workspace/EdgeMusic-Android/test-round7-final.log#L1-L29>)：**12682条Java断言/检查通过**，其中原.5为12383、认证215、六字段文档codec84。额外单列：原Core歌词483组虚构案例/6519位置探针匹配；新Sidecars.cleanLyrics文档150组虚构编解码差分匹配；Python6项与990资源检查仍通过。案例、探针、资源和测试方法不混算Java断言数量。

认证215项包括：800–803与未知状态/无效类型，key编码，六类Cookie分隔/更新/删除，NMTID issue→poll→fresh803模拟，带点域切换，非同源/HTTP/子域不发送，精确安全整数ID，错误码不透传原异常文本。测试使用虚构凭证，不包含真实用户会话；它们没有运行Android网络栈或完成真实扫码。

匿名官方认证接口的实际探测仅有：
- 无登录凭证的issue：HTTP200、code200、key非空（不记录值）。
- 同匿名上下文poll：HTTP200、code801，cookie仅记录名称NMTID。
- 匿名account GET/POST：均HTTP200、code200、profile=false。

这些只能证明当次匿名发码/等待态可达；**不能证明GET方法是故障根因、用户803已成功、账号已验证或存储可恢复**。探测未携带用户Cookie，没有访问音乐/歌词/封面接口。

## 构建与包核验

[最终构建](</root/workspace/EdgeMusic-Android/build-round7-checked.log#L95-L114>)退出码0：`assembleDebug assembleRelease lintDebug`全部成功，25秒、76任务（29执行/47最新）。lint分析执行，报告内容未变而复用输出；实际XML为**0错误、428警告**，没有加baseline或关规则。警告包括400条未消费资源，其他构造器/可访问性/绘制分配/内联常量/目标版本提示仍待处理。

[包、签名与摘要核验](</root/workspace/EdgeMusic-Android/verify-round7.log>)：debug v1/v2签名通过，开发证书SHA-256 `b3056b9115c37822fcd9cf00883fd2422fe8a143eb9036421fd24be130e1f307`，和旧版一致；包名`zone.yby.edgemusic`，min23/target33/compile34。AGP META-INF元数据的签名覆盖警告仍存在；release只构建未签名版本，不作为正式安装版交付。

APK 580265字节，SHA-256 `ebfc198e24496035d6563f3ef70d2adf3cdb18005570238e386b7985e9fd4543`。MainActivity为3069行，SHA-256 `3410112d9f3c1eddfb263ea7019a167f94a929892ac359f969bea0bcadf34a02`。源码ZIP及独立交付摘要以同前缀checksums为准，旧.5/.4文件不覆盖。

设备枚举仍为0，未安装/运行App，无双端截图/录屏；没有任何整页完成百分百、像素或动效验收。

## 非本次扫码修复的工作

六字段LyricDocument仅新增纯codec与84项回归/150例原码差分，尚未接磁盘/UI，不能称下载附件链完成。原Core的embedded仅封面，普通导入不自动读同名LRC；同名LRC仅旧版迁移，此处纠正.5残差中误列的“嵌入歌词”范围，不在本轮增加原版没有的功能。

用户许可的PCM解码+成熟FFT/EQ替代FreePCM路线已列计划，尚未实现；认证、后台服务所有权、完整账号scope、下载附件、节律/过渡和实际音频/视觉仍需继续。
