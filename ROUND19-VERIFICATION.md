# .18-dev 回归清单

## 用户反馈

歌单内无法正常显示小封面和播放器大封面。

## 修订

### 网易云直连歌单

- `NetEaseClient.playlistTracks` 现在读取 `trackIds` 顺序，对缺失曲目批量调用 `songDetail`，并由 `PlaylistRows.merge` 合并详情。
- 对已内联但封面为空的曲目，同样通过 `songDetail` 回填封面、艺人、专辑和时长。
- 保持 `trackIds` 顺序，跳过已删除/无详情的条目。

### OMSP 歌单

- `MainActivity.openDetail` 在 OMSP 歌单曲目缺少封面时，后台逐首调用 `OmspClient.artwork`（`/song/detail` 的封面）并写回列表条目。
- 每补 4 首刷新一次，不阻塞首次列表渲染；离开详情页或切换歌单后停止更新。

## 验证

- `sh tests/run-playlist-rows-tests.sh`：顺序保持、缺失详情合并、封面回填通过。
- `sh tests/run-cover-tests.sh`：180 项通过。
- `sh tests/run-stream-tests.sh`：StreamRequest 172 项、StreamTransport 319 项、32 个合成响应通过。
- 生产 `MainActivity` Robolectric 测试 16 项通过。
- 调试/发布构建和 Lint 以最终日志为准。

以上为合成数据/离线验证；真实歌单响应、封面 CDN 和真机显示仍需复验。

## 真机复验

1. 覆盖安装 `.18-dev`，不要先清数据。
2. 打开一个网易云直连歌单和一个 OMSP 歌单，等待几秒，确认列表小封面逐步出现。
3. 从歌单播放一首歌，确认播放器大封面和迷你栏封面出现；切歌后确认不会残留上一首封面。
4. 若仍缺图，请反馈服务类型（直连/OMSP）、歌单是否公开、歌曲是否刚加入，并附脱敏截图；不要发送账号、Token、Cookie、二维码或播放链接。
