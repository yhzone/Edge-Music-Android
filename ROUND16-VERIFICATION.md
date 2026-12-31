# .15-dev 回归清单

## 用户反馈

- `OMSP_URL_RESPONSE · 播放失败`
- 重新登录后仍提示 `OMSP_URL_SOURCE · 请从当前服务重新选歌`
- 封面左右两侧出现上一首/下一首小封面

## 根因与修订

### 1. `OMSP_URL_RESPONSE`

`StreamRequest.reason` 把 `NetEaseAuth.safeCode` 的 `INVALID_RESPONSE` 显示为 `RESPONSE`。`OmspClient.detailRow` 原本直接用 `new JSONObject(...)` 解析 `/song/detail` 的 `data`；当服务返回数组、`{songs:[...]}`、嵌套 `{data:...}` 或字符串 `meta` 时会抛 JSON 异常。

现在 `OmspClient` 按上述常见形状解析，非法 JSON 返回 `INVALID_JSON`，不支持的结构返回 `INVALID_DETAIL`；`StreamResolver` 的 trial、空 URL、UID、HTTPS/HTTP 边界未放宽。`InterruptedException` 映射为 `CANCELLED`。

### 2. `OMSP_URL_SOURCE`

Core `DeviceSession` 每次登录生成新 scope，`MusicModel.changed` 在队列含旧 scope 条目时清空 transport 并返回首页。Android 之前只清 `currentList`，旧队列和旧历史仍会触发 `INVALID_SOURCE`。

现在 `SessionScope` 规则与 `MainActivity` 接入：

- 队列含对应 provider 旧 scope（包括 `.10` 的空 owner）时清空队列、当前曲目、进度和队列存储。
- 历史、歌单只保留当前 scope 的远程条目，本地和其他 provider 保留。
- 启动恢复队列时，任一远程条目不再匹配当前连接 scope 则拒绝整个快照并清理队列存储。
- 旧 scope 的 listening 记录随历史清理。

### 3. 封面两侧小封面

按用户明确要求，`PlayerArtwork` 删除 `Neighbor` 视图、上一首/下一首缩略图、布局和命中区；`ArtworkRules` 始终走无邻居的 16dp 边距。设置页移除“相邻封面预览”开关。

### 4. 同步修正

- 主题设置使用 SparkUI `chart1-4` 分组色；暗色开关轨道/拇指、卡片选中透明度、键盘/TalkBack 选中语义补齐。
- 服务页移除重复的返回/标题头；设置菜单图标改为 32/16dp 分组色块，服务行朗读包含副标题。
- shared-axis 新页透明度始终使用进入区间；沉浸舞台/时钟退出增加 150ms 淡出；按压缩放改为瞬时；背景渐变不再淡入淡出；模糊半径按实际显示尺寸计算。
- 收藏粒子只在服务确认成功后播放；队列定位动画使用歌词 `still`；旧 `auto`/未知外观值规范化为 `system`/`blue`。

## 离线验证

- `sh tests/run-stream-tests.sh`：StreamRequest 172 项、StreamTransport 310 项、31 个合成响应通过。
- `sh tests/run-player-effects-tests.sh`：441 项通过。
- `sh tests/run-artwork-tests.sh`：526 项通过。
- `sh tests/run-palette-tokens-tests.sh`：48 状态 × 22 令牌通过。
- `sh tests/run-appearance-tests.sh`：外观规范化通过。
- 生产 `MainActivity` Robolectric 布局测试 7 项通过；调试/发布构建成功，Lint 0 错误。
- 全量离线回归：290,380 项 Java 检查、11 个 Python 测试通过。

以上均为离线/合成验证，不等于真实 OMSP 服务或真机视觉验收。

## 真机复验步骤

1. 覆盖安装 `.15-dev`，不要先清数据。
2. 重新登录当前 OMSP 服务，确认旧队列/历史被清理或不再显示，随后从当前服务重新搜索并选歌。
3. 播放一首歌，确认不再出现 `OMSP_URL_RESPONSE` / `OMSP_URL_SOURCE`。若仍失败，只反馈新的完整阶段码，例如 `OMSP_URL_JSON`、`OMSP_URL_DETAIL`、`OMSP_URL_HTTP_403`，不要提供账号、Token、Cookie、二维码或播放链接。
4. 打开播放页，确认封面左右不再有上一首/下一首小封面，主封面居中且两排播控完整。
5. 试方图/唱片切换、暂停/恢复、歌词、队列、主题切换和宽屏分栏；如仍有问题，提供脱敏截图或静音短录屏并注明方向与模式。
