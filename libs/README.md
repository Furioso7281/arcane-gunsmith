# libs/ — 编译期依赖（不随仓库分发）

`build.gradle` 以 `compileOnly` 引用本目录下的 4 个 jar 来编译；**它们不会被打进本模组的 jar**，
也不提交到 Git（原因见下表「许可」列）。克隆仓库后请按下表自行下载并放进本目录，再执行
`./gradlew build`。

| 文件（放进 libs/ 时的名字） | 模组 | 版本 | 字节数 | SHA-1 | 许可 |
| --- | --- | --- | --- | --- | --- |
| `tacz-1.2.0-hotfix.jar` | Timeless & Classics Guns: Zero（TaCZ） | 1.2.0-hotfix | 68,558,038 | `760CFBBD52783213567D4D7B167CAAFD1654854B` | GPL3 / CC BY-NC-ND 4.0 |
| `thaumaturge-1.1.0.jar` | Thaumaturge | 1.1.0 | 33,840,402 | `89C6320F8DC0B50B72EE1E6D38314E7573BEB316` | All Rights Reserved |
| `curios-9.5.1.jar` | Curios API | 9.5.1 | 410,690 | `418FCD42E3A7844C9BDC71C9B6401FDB3894E0C4` | LGPL-3.0-or-later |
| `lithostitched-1.8.1.jar` | Lithostitched（`thaumaturge` 的前置） | 1.8.1 | 1,023,751 | `88CDDED5B617E19B4D2676948B5550699DE23578` | MIT |

下载来源：TaCZ 与 Thaumaturge 在 Modrinth / CurseForge 的对应版本页面或官方发布渠道，Curios 与
Lithostitched 同理。任选来源即可，但请核对上表的**文件名与 SHA-1**——`build.gradle` 按文件名匹配，
版本不符会静默不参与编译。

## 为什么不在仓库里

- Thaumaturge 是 **All Rights Reserved**，TaCZ 是 **GPL3 / CC BY-NC-ND 4.0**：重新分发它们的二进制
  需要上游授权，本仓库不这么做。
- 两个文件合计约 100 MB，也不适合进 Git 历史。

`build.gradle` 在 `compileJava` 前会检查 `tacz` / `thaumaturge` / `curios` 三个 jar 是否存在；缺失时会
直接失败并提示回到本文件。`lithostitched` 不参与编译引用，缺失只会影响它的传递依赖解析。
