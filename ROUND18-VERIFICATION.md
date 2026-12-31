# .17-dev 回归清单

## 用户反馈

“一开始是可以正常播放的，过段时间就提示 `OMSP_URL_RESPONSE · 播放失败`。”

## 根因

OMSP 会话过期或服务端返回负数错误码时，`OmspClient.request` 原先把错误码拼成 `API_-1`。`NetEaseAuth.Failure` 只接受 `API_数字` 或 `API_NEG_数字`，因此 `API_-1` 被改写成 `INVALID_RESPONSE`，最终界面显示 `OMSP_URL_RESPONSE`，掩盖了真实的登录过期/服务端错误。

## 修订

- 负数错误码改为 `API_NEG_...`，保留真实阶段码。
- `failPlayback` 对 `API_NEG_`、`API_401`、`API_403`、`HTTP_401`、`HTTP_403` 提示“登录可能已过期，请重新登录”。
- 保留 `/song/detail` 多形状解析、旧 scope 队列清理和 OMSP 响应边界。

## 验证

- `sh tests/run-stream-tests.sh`：StreamRequest 172 项、StreamTransport 319 项、32 个合成响应通过。
- 新增负数错误码合成响应断言。
- 调试/发布构建、Lint 和完整回归以最终日志为准。

## 真机复验

1. 覆盖安装 `.17-dev`，不要先清数据。
2. 播放一段时间或服务端会话过期后再次选歌；若仍失败，应显示 `OMSP_URL_API_NEG_...` 或“登录可能已过期，请重新登录”，而不是笼统的 `OMSP_URL_RESPONSE`。
3. 按提示重新登录当前 OMSP 服务，再从当前服务重新选歌；确认能播放。
4. 若仍失败，请只反馈新的完整阶段码；不要发送账号、Token、Cookie、二维码或播放链接。
