# 奥法枪匠（arcane_gunsmith）

给 TaCZ 的枪械接一条施法路线：12 种分级「枪匠吊坠」可镶入 Thaumaturge 的法杖核心，戴上后**每开一枪释放一次核心法术**，
魔力从吊坠自身的 `thaumaturge:wand_vis` 里扣——魔力不足时只普通开枪，不扣魔、不施法。

| 项 | 值 |
| --- | --- |
| modId / 版本 / 许可 | `arcane_gunsmith` / `2.1.0` / MIT |
| 游戏 / 加载器 | Minecraft `1.21.1` + NeoForge `21.1.267`（`[21.1,)` 兼容） |
| 硬性依赖 | `tacz` 1.2.0-hotfix、`thaumaturge` 1.1.0、`curios` 9.5.1（`lithostitched` 随 thaumaturge 生效） |
| 仓库 | <https://github.com/Furioso7281/arcane-gunsmith> |
| 兼容性 | **2.0.0 起**取消 1.x 的「杖端 + 杖柄自由搭配」，改为固定分级吊坠（2.0.0 为 11 种，2.1.0 起 12 种）；旧物品 `arcane_gunsmith:gunsmith_pendant` 已删除 |

## 下载与安装

1. 从 [Releases](https://github.com/Furioso7281/arcane-gunsmith/releases) 下载 `arcane_gunsmith-2.1.0.jar`；
2. 放进实例的 `mods/`；
3. 同时装好三个硬依赖：TaCZ `1.2.0-hotfix`、Thaumaturge `1.1.0`、Curios `9.5.1`；
4. 本模组声明 `side = "BOTH"`，单机/联机的客户端与服务端都要装。

## 从源码构建

本仓库**不包含**第三方依赖 jar：Thaumaturge 为 All Rights Reserved、TaCZ 为 GPL3 / CC BY-NC-ND 4.0，
重新分发其二进制需要上游授权。按 [`libs/README.md`](libs/README.md) 把 4 个 jar 放进 `libs/`，然后：

```bash
./gradlew build              # Windows: gradlew.bat build
# 产物：build/libs/arcane_gunsmith-2.1.0.jar
```

- 需要 JDK 21；Gradle 8.12.1 由 wrapper 提供，`distributionSha256Sum` 已锁定官方校验值。
- Windows 上也可用 `powershell -ExecutionPolicy Bypass -File tools\build.ps1 build`；复用本地 Gradle
  做纯离线构建时加 `-GradleHome <你的 Gradle 8.12.1 目录> --offline`。
- 构建可复现：`preserveFileTimestamps=false` + `reproducibleFileOrder=true`，同样输入产出的 jar 字节一致。
- 资源生成脚本在 `tools/`：`gen_resources.py`（模型/配方/Curios 标签）、`gen_supreme.py`（至尊吊坠的资源）、
  `make_pendant_art.py`（两张 16×16 贴图，需要 Pillow）。

## 1. 内容

### 1.1 分级吊坠与配方

3×3 工作台，`C` 放四角、`E` 放四边中点、`N` 放中心：

```
C E C
E N E
C E C
```

| 吊坠 | 中心 N | 四边中点 E ×4 | 四角 C ×4 | 外环颜色 | 容量/原质 | 通用消耗 | 回能系数 | 特殊要素消耗 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 粗制的吊坠 `crude_pendant` | 铁锭 | 铜锭 | 宏伟之木木板 | 铜色 | 5 | 125% | 50% | — |
| 常规的吊坠 `common_pendant` | 粗制的吊坠 | 金锭 | 水银 | 水银色 | 10 | 110% | 75% | — |
| 烈焰吊坠 `flame_pendant` | 末影之眼 | 烈焰棒 | 火要素水晶碎片 | 火要素色 | 10 | 125% | 75% | 火 50% |
| 大地吊坠 `earth_pendant` | 末影之眼 | 绿宝石 | 地要素水晶碎片 | 地要素色 | 10 | 125% | 75% | 地 50% |
| 旋风吊坠 `gale_pendant` | 末影之眼 | 羽毛 | 风要素水晶碎片 | 风要素色 | 10 | 125% | 75% | 风 50% |
| 源流吊坠 `tide_pendant` | 末影之眼 | 海带 | 水要素水晶碎片 | 水要素色 | 10 | 125% | 75% | 水 50% |
| 秩序吊坠 `order_pendant` | 末影之眼 | 石英 | 秩序要素水晶碎片 | 秩序要素色 | 10 | 125% | 80% | 秩序 60% |
| 混沌吊坠 `chaos_pendant` | 末影之眼 | 腐肉 | 混沌要素水晶碎片 | 混沌要素色 | 10 | 125% | 80% | 混沌 60% |
| 奥秘吊坠 `arcane_pendant` | 常规的吊坠 | 神秘锭 | 恶魂之泪 | 神秘锭色 | 20 | 90% | 100% | — |
| 虚无吊坠 `void_pendant` | 奥秘的吊坠 | 虚空种子 | 回响碎片 | 回响碎片色 | 40 | 80% | 125% | — |
| 始源吊坠 `origin_pendant` | 虚无的吊坠 | 邪术之眼 | 虚空金属锭 | 虚空金属锭色 | 50 | 60% | 150% | — |
| 至尊吊坠 `supreme_pendant` | 虚无的吊坠 | 下界之星 ×2（左右） | 六种要素吊坠（上排风/水/火，下排地/秩序/混沌） | 下界合金色 | 40 | 60% | 200% | — |

**至尊吊坠**（`supreme_pendant`，名字致敬魔戒）使用独特 3×3 布局 `GTF / SVS / EOC`：上排依次风、水、火吊坠，中间是 下界之星 / 虚无吊坠 / 下界之星，下排依次地、秩序、混沌吊坠；外环下界合金色，容量 40/原质、通用消耗 60%、回能 200%。

- 「容量/原质」= 每种元始要素各自的上限（单位 vis）。
- 通用消耗系数作用于所有要素；**特殊要素消耗系数覆盖该要素**（火吊坠的火系消耗 = 基础 ×50%，其余要素仍 ×125%）。
- 回能系数为乘算：`实际每秒回能 = 配置速率 × 系数`（默认配置 1/s → 粗制 0.5/s）。

### 1.2 专用 Curios 槽

沿用 `gunsmith_pendant` 槽（`data/arcane_gunsmith/curios/slots/gunsmith_pendant.json` +
`data/arcane_gunsmith/curios/entities/players.json` 挂到 `minecraft:player`），
`data/curios/tags/item/gunsmith_pendant.json` 收录全部 12 个吊坠；`canEquip` 只允许该槽。

### 1.3 镶嵌核心（同款 UI）

12 种吊坠都实现 Thaumaturge 的 `FocusCaster` 并使用 `thaumaturge:socketed_focus` 组件：

1. 手持吊坠；
2. 按「切换法杖核心」键（`key.thaumaturge.change_focus`）；
3. 出现与 `thaumaturge:wand` 相同的径向核心镶嵌 UI；
4. 核心写入后吊坠中心变为核心法术颜色；
5. 放入 `gunsmith_pendant` 饰品槽。

### 1.4 施法：消耗与门槛

每次成功开枪（TaCZ `GunFirePostEvent`，仅服务端）：

1. `Spells.tierOf(focus)` + `Spells.analyze(...)` 得到 `SpellSummary`；
2. `SpellEngine.firePre(...)` 先发 `SpellCastEvent.Pre`（真实 `visCost`，可被其它模组取消）；
3. `WandVisHelper.primalSplit(base × 100, FocusItems.aspects(...))` 把消耗拆成 6 原质；
4. 逐原质乘该吊坠的系数（特殊要素覆盖通用系数）；
5. **全部原质都够**才一次性扣除吊坠魔力并 `SpellEngine.execute`（`SpellTarget.origin(shooter)`，与法杖同参数）；
   **任一不足**则不扣、不施法，本次只执行普通开枪；
6. 创造模式跳过扣费；未嵌核心 / 核心无法术 / 核心无等级 → 静默不施法。

魔力存储在 Thaumaturge 的 `thaumaturge:wand_vis` 组件里（每原质 centivis，100 = 1 点），
通过 `WandVisHelper.getAllVis/setAllVis` 读写，因此与法杖 HUD 天然兼容。

### 1.5 自充能

- `ICurioItem#curioTick` 每 20 tick（1 秒）为 6 个原质各加
  `round(配置速率 × 回能系数 × 100)` centivis，封顶到该吊坠容量；
- 只在佩戴于 `gunsmith_pendant` 槽时进行；
- 速率：`config/arcane_gunsmith-common.toml` 的 `visRegenPerSecond`（默认 **1**，范围 0–1000），
  或 `/arcane_gunsmith config regen <n>`（写回文件，重启保留）。

### 1.6 美术

- 所有吊坠共用两张 16×16 白色贴图：`pendant_ring.png`（圆环，中心镂空）+ `pendant_center.png`（内圆盘）。
- 模型：`models/item/pendant_base.json`（`item/generated`，layer0=ring、layer1=center），
  12 个 `<tier>.json` 仅继承该父模型。
- 客户端 `ItemColor`：
  - tint 0 = 外环 → 该分级颜色（不透明）；
  - tint 1 = 中心 → 未嵌核心时返回完全透明（`0x00000000`，中间镂空可见），嵌入核心后返回核心法术颜色。
- 旧 `gunsmith_pendant.png` 与模型已删除。

### 1.7 HUD

- 佩戴吊坠且主副手都**不持法杖**时，复用 Thaumaturge 的施法者 HUD（左上角栏 / 底部表盘）显示吊坠魔力；
- 客户端 mixin `CasterHudMixin`：
  - `CasterHudOverlay#isVisible`：手无法杖但佩戴吊坠时也显示；
  - `renderDial` 主手查找 → 主手/副手法杖 → 佩戴吊坠；
  - `WandVisHelper.getMaxVis` 重定向到分级容量（否则会显示 starter 杖柄的 25）；
- 手持法杖时仍显示法杖数据；F1 隐藏 GUI 时不显示；`require = 0` 兜底（Thaumaturge 改私有成员只会丢 HUD，不崩）。

## 2. 实现要点

| 目标 | 实现 |
| --- | --- |
| 分级数据 | `content/PendantTier` 枚举（容量、通用/特殊系数、回能系数、外环色） |
| 物品 | `content/TieredPendantItem` × 12，`AGItems.PENDANTS` 注册 |
| 核心 | 复用 `TTDataComponents.SOCKETED_FOCUS` + `FocusCaster` |
| 魔力 | 复用 `thaumaturge:wand_vis`（`WandVisHelper.getAllVis/setAllVis/storeVis`） |
| 费用 | `SpellSummary.vis()` → `primalSplit` → 系数 → 自检/扣除（不经过 `WandCap`/`WandRod`） |
| 回能 | `curioTick` 每秒按系数加 centivis，封顶分级容量 |
| HUD | 客户端 mixin 复用 `CasterHudOverlay` |
| 美术 | 双层 `item/generated` + 双向 tint（外环分级色、中心核心色） |

已移除：`thaumaturge:wand_parts` 组件、`WandCap`/`WandRod` 装配与重铸配方、`PendantAssemblyRecipe`、`AGRecipes`、`parts`/`assemble` 指令。

## 3. 调试指令（权限 2）

| 指令 | 说明 |
| --- | --- |
| `/arcane_gunsmith info` | 手持/饰品槽吊坠的分级、核心与法术 |
| `/arcane_gunsmith vis` | 分级、容量、当前 6 原质、配置回能速率 |
| `/arcane_gunsmith tier` | 打印手中吊坠分级；无吊坠时列出全部 12 级 |
| `/arcane_gunsmith fillvis [vis]` | 把 6 原质填到指定值（默认满），按分级封顶 |
| `/arcane_gunsmith config` / `config regen <0-1000>` / `config reset` | 查看 / 设置 / 重置回能速率（默认 1，写回 toml） |
| `/arcane_gunsmith equip` | 把主手吊坠放入饰品槽（需玩家） |
| `/arcane_gunsmith cast` | 对当前吊坠触发一次施法 |
| `/arcane_gunsmith color <spell>` | 解析法术并打印颜色，例如 `fire` |
| `/arcane_gunsmith socket <spell>` | 构造测试吊坠（常规）并回读核心/法术/颜色 |
| `/arcane_gunsmith cost <tier> <spell>` | 打印该分级的逐原质费用与系数 |
| `/arcane_gunsmith castsim <tier> <spell>` | 以 `execute as` 实体施法，**先填满魔力**（成功路径） |
| `/arcane_gunsmith castsimempty <tier> <spell>` | 同上但魔力清 0（验证「不足不施法、不扣魔力」） |
| `/arcane_gunsmith testcast <spell>` | 对目标吊坠镶测试法术并施法，打印扣费前后 |
| `/arcane_gunsmith regensim <tier> <秒>` | 按当前配置模拟回能（含系数与封顶） |
| `/arcane_gunsmith gunfiresim` | 真发一次 `GunFirePostEvent`，验证监听接线 |
| `/arcane_gunsmith recipe` | 检查 12 个分级配方是否加载 |
| `/arcane_gunsmith checkrecipe <tier>` | 用标准 3×3 网格查配方匹配（含要素水晶 component 原料） |

法术串由 Thaumaturge 的 `SpellPartArguments.chain` 解析，例如 `fire`、`bolt fire`、`blink`。

## 4. 构建

```bash
./gradlew build                 # 产物：build/libs/arcane_gunsmith-2.1.0.jar
```

依赖 jar 的准备见 [libs/README.md](libs/README.md)。纯离线环境（Gradle 发行版已在本地）用
`tools\build.ps1 build -GradleHome <Gradle 8.12.1 目录> --offline`。

## 5. 安装

把 `build/libs/arcane_gunsmith-2.1.0.jar`（或 Release 里的同名 jar）放进实例 `mods\`；
`mods\` 里必须同时存在 `tacz`、`thaumaturge`、`curios`，否则启动即报缺失依赖。

## 6. 验证记录（dev 服务端 + 整包依赖）

| 检查项 | 结果 |
| --- | --- |
| 加载 | `奥法枪匠 (Arcane Gunsmith) 2.1.0 (arcane_gunsmith)`，无缺失依赖/无本模组配方错误 |
| 配方 | `recipe` → `12/12`；`checkrecipe` 12 级全部匹配（含 6 种要素水晶 component 原料与至尊吊坠的 9 格布局） |
| 分级数据 | `tier` 输出的容量/系数与表格一致（5/10×7/20/40/50/40；125/110/125…/60%） |
| 费用系数 | `cost crude_pendant bolt fire` = 200c（基础 160 × 1.25）；`flame_pendant` = 120c（火 107→54 = ×0.5 覆盖，秩序 53→66 = ×1.25）；`origin_pendant` = 96c（×0.6） |
| 扣费与施法 | 火焰吊坠填满后 `testcast bolt fire`：ignis 10→9、ordo 10→9，僵尸 20.0 → 16.064 |
| 魔力不足 | `fillvis 0` 后 `cast` = false，6 原质保持 0，僵尸仍 20.0 |
| 回能系数 | `regensim crude_pendant 30` → 每原质 5（0.5/s 封顶 5）；`common 30` → 10（0.75/s 封顶 10）；`origin 30` → 45（1.5/s 未到 50） |
| 配置 | `config` 默认 1，`config regen` 可改并写回 `config/arcane_gunsmith-common.toml` |
| 至尊吊坠 | `checkrecipe supreme_pendant` 匹配；`vis` → cap=40、cost=60%、regen=200%；`cost` = 96c（×0.6）；`regensim 10` → 各 20（2/s） |
| HUD/美术 | 服务端无法验证，见 §7 手工清单 |

## 7. 待客户端手工验证清单

- [ ] 未嵌核心：吊坠为圆环、中间透明；外环为该分级颜色
- [ ] 嵌入核心：外环颜色不变，中心变为核心法术颜色
- [ ] 12 个分级均可在工作台按图案合成（要素水晶需对应要素；至尊吊坠按 `GTF/SVS/EOC` 布局）
- [ ] 佩戴吊坠且主副手不持法杖时，左上角出现法杖同款魔力 HUD，容量条按分级（5~50）
- [ ] 主手/副手拿法杖时 HUD 切回法杖；F1 隐藏时不显示
- [ ] 实枪射击：魔力足够扣魔施法；不足只普通开枪
- [ ] 佩戴时按 `配置速率 × 系数` 回能（tooltip/HUD 数值增长），取出停止

## 8. 已知限制与设计取舍

- **特殊要素系数按「覆盖」实现**（火吊坠火系 50%，其余 125%）；若想改成叠乘（×0.625）只需改 `PendantTier.factorFor`。
- **HUD 的「法术消耗标记」仍显示基础消耗**，不套分级系数（容量/当前值正确）。
- **不再有杖端/杖柄组合**：原 6×10 组合过强已删除；`thaumaturge:wand_rod_*` 等物品与本模组无关。
- 旧 `gunsmith_pendant` 物品被删除，旧存档中的该物品会失效（测试世界重新合成即可）。
- 要素水晶配方用 `neoforge:components` + `thaumaturge:crystal_aspect`（`strict:false`），只校验 aspect 与 amount=1。
- 非要素分级的外环颜色（铜/银/神秘/回响/虚空）为材质近似色，如需可在 `PendantTier` 中微调。
- HUD mixin 依赖 Thaumaturge 私有成员，升级原模组若改名只会丢 HUD（`require = 0`），不崩游戏。

## 9. 变更记录

### 2.1.0（至尊吊坠）

- 新增 `supreme_pendant`（至尊吊坠）：独特配方 `GTF / SVS / EOC`——上排 风/水/火 吊坠，中间 下界之星/虚无吊坠/下界之星，
  下排 地/秩序/混沌 吊坠；外环下界合金色，容量 40/原质、通用消耗 60%、回能 200%、无特殊要素。
- `checkrecipe` 支持该分级的不对称 9 格布局；`recipe` 现为 12 个分级配方。

### 2.0.0（重做：固定分级 + 新美术）

- 删除 1.x 的杖端/杖柄自由搭配（`wand_parts`、重铸配方、装配指令），改为 11 个固定分级吊坠：
  容量 5/10/…/50、通用消耗 125%/110%/90%/80%/60%、回能系数 50%~150%、6 种要素吊坠带 50%~60% 特殊要素消耗。
- 美术重做：所有吊坠共用「圆环 + 中心」双层贴图；外环按分级着色，中心未嵌核心时透明、嵌入后变核心色。
- 施法门槛重写为逐原质「检查→扣除」；回能按分级系数计算，默认配置仍为 1/秒。
- 配方全部重做（3×3，中心/四边/四角按表），新增 `checkrecipe` 供无玩家验证（含要素水晶 component 原料）。
- 物品 id 变更：`crude_pendant` … `origin_pendant`，旧 `gunsmith_pendant` 移除。

### 1.1.1

- HUD：佩戴时复用 Thaumaturge 施法者 HUD（`CasterHudOverlay` mixin）；默认回能 10 → 1；
  杖柄 `onUpdate` 生效、staff 杖柄按权杖形态装配；核实杖柄本身没有法术消耗减免数据（减免只在杖端）。

### 1.1.0

- 改为魔力驱动施法（`SpellSummary` → `primalSplit` → `payCosts`），不足只普通开枪；自充能 + `config regen`；
  杖端/杖柄自由搭配（2.0.0 已删除）。

### 1.0.3

- 修复法术方向：`SpellTarget.originTowards` 第二参数是世界坐标点而非方向，改用 `SpellTarget.origin(caster)`。

### 1.0.2

- 修复玩家看不到专用槽：补充 `curios/entities/players.json` 实体槽位映射。

### 1.0.1

- 修复物品完全透明（tint alpha 被清零）；槽位改用独立紫色图标与显式 `size:1`。

### 1.0.0

- 首个版本：吊坠框架合成、FocusCaster 同款核心镶嵌 UI、专用 Curios 槽、开枪释放核心法术。
