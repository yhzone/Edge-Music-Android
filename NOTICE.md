# 上游与第三方说明

本仓库是 [`Edge-Music/Core`](https://github.com/Edge-Music/Core) 的 Android 移植分支，基线为 `dev` 提交 `60afdcfd587676d466b41a48debf280cf13637b9`。

截至该基线，上游仓库未声明许可证文件。本仓库不会把上游代码重新声明为其他许可证；上游权利人的权利仍归其所有。若你是上游权利人并希望补充许可证，请通过 Issue 联系维护者。

## 第三方组件

- **SparkUI v1.3.0**：MIT License，许可证文本见 [`app/src/main/assets/licenses/SparkUI.txt`](app/src/main/assets/licenses/SparkUI.txt)。
- **ZXing Core 3.4.1**：Apache License 2.0，二进制位于 [`app/libs/zxing-core-3.4.1.jar`](app/libs/zxing-core-3.4.1.jar)。
- **Android / Java 标准库**：遵循各自平台许可。

本仓库的 Android 适配代码不包含音乐服务账号、音频文件或第三方服务凭据。
