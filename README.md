# 奥法枪匠（arcane_gunsmith）

给 TaCZ 的枪械加一条施法路线：把 Thaumaturge 的法杖核心镶进「枪匠吊坠」，戴上后**每开一枪释放一次核心法术**，
魔力从吊坠自身的 `thaumaturge:wand_vis` 里扣——魔力不足时只普通开枪，不扣魔、不施法。

| 项 | 值 |
| --- | --- |
| modId / 版本 / 许可 | `arcane_gunsmith` / `1.1.1` / MIT |
| 游戏 / 加载器 | Minecraft `1.21.1` + NeoForge `21.1.267`（`[21.1,)` 兼容） |
| 硬性依赖 | `tacz` 1.2.0-hotfix、`thaumaturge` 1.1.0、`curios` 9.5.1（`lithostitched` 随 `thaumaturge` 生效） |
| 仓库 | <https://github.com/Furioso7281/arcane-gunsmith> |

## 下载与安装

1. 从 [Releases](https://github.com/Furioso7281/arcane-gunsmith/releases) 下载 `arcane_gunsmith-1.1.1.jar`；
2. 放进实例的 `mods/`；
3. 同时装好三个硬依赖：TaCZ `1.2.0-hotfix`、Thaumaturge `1.1.0`、Curios `9.5.1`；
4. 本模组声明 `side = "BOTH"`，单机/联机的客户端与服务端都要装。

## 从源码构建

本仓库**不包含**第三方依赖 jar：Thaumaturge 为 All Rights Reserved、TaCZ 为 GPL3 / CC BY-NC-ND 4.0，
重新分发其二进制需要上游授权。按 [`libs/README.md`](libs/README.md) 把 4 个 jar 放进 `libs/`，然后：

```bash
./gradlew build              # Windows: gradlew.bat build
# 产物：build/libs/arcane_gunsmith-1.1.1.jar
```

- 需要 JDK 21；Gradle 8.12.1 由 wrapper 提供，`distributionSha256Sum` 已锁定官方校验值。
- Windows 上也可用 `powershell -ExecutionPolicy Bypass -File tools\build.ps1 build`；复用本地 Gradle
  做纯离线构建时加 `-GradleHome <你的 Gradle 8.12.1 目录> --offline`。
- 构建可复现：`preserveFileTimestamps=false` + `reproducibleFileOrder=true`，同样输入产出的 jar 字节一致。

## 1. 内容

### 1.1 枪匠吊坠框架

工作台 3×3 合成（中间下界之星、四边中点虚空金属锭、四角邪术之眼）：

```
E V E
V N V
E V E
```

- `E` = `thaumaturge:eldritch_eye`（邪术之眼）
- `V` = `thaumaturge:ingot_void`（虚空金属锭）
- `N` = `minecraft:nether_star`（下界之星）
- 产物：`arcane_gunsmith:gunsmith_pendant`（未嵌核心时显示为「枪匠吊坠框架」）
- 合成结果自带 `thaumaturge:wand_parts = {cap: thaumaturge:iron, rod: thaumaturge:wood}`，即默认「铁杖端 + 木杖柄」；
  旧存档里没有该组件的吊坠会自动回落到同样的 starter 组合。
- 贴图：白色黏液球（由原版 `slime_ball` 去色重绘，保留明暗），最终颜色由核心法术颜色 tint

### 1.2 专用 Curios 槽

新增槽位 `gunsmith_pendant`（数据驱动，`data/arcane_gunsmith/curios/slots/gunsmith_pendant.json`，
图标为独立的紫色吊坠槽图标 `arcane_gunsmith:slot/empty_gunsmith_pendant_slot`，`size: 1`，校验器 `curios:tag`；`data/arcane_gunsmith/curios/entities/players.json` 把该槽挂到 `minecraft:player`），物品通过
`data/curios/tags/item/gunsmith_pendant.json` 进入该槽。物品的 `ICurioItem#canEquip` 也只允许这个槽。

### 1.3 镶嵌核心（同款 UI）

吊坠实现 Thaumaturge 的 `FocusCaster` 接口，并使用与 `thaumaturge:wand` **完全相同**的组件
`thaumaturge:socketed_focus` 存核心。因此：

1. 手持吊坠；
2. 按 Thaumaturge 的「切换法杖核心」键（`key.thaumaturge.change_focus`，默认键位随整合包）；
3. 出现与法杖相同的径向核心镶嵌 UI；
4. 选中核心后，核心写入吊坠，吊坠名称变为「枪匠吊坠」、贴图变为该核心法术的颜色；
5. 把吊坠放进 `gunsmith_pendant` 饰品槽。

UI、按键、网络包、核心手袋索引全部由 Thaumaturge 自己处理，本模组只提供「物品是 FocusCaster」与组件读写。

### 1.4 开枪施法（消耗吊坠魔力）

- 监听 TaCZ 的 `GunFirePostEvent`（仅服务端半边），每次成功开火查一次射手 Curios 里的吊坠；
- 取出嵌入的核心 → `Spells.spellOf(focus)`；
- 计算法术消耗（与法杖完全同一套管线）：
  - `Spells.tierOf(focus)` 取核心等级，`Spells.analyze(spell, tier, registryAccess, player)` 得到
    `SpellSummary`（含 `vis()` 基础消耗）；
  - `SpellEngine.firePre(caster, pendant, spell, 1.0F, summary.vis())` 先发 `SpellCastEvent.Pre`（真实 visCost，
    可被其它模组取消）；
  - `WandVisHelper.primalSplit(round(visCost*100), FocusItems.aspects(summary, provider))` 把消耗拆成 6 原质；
  - `WandVisHelper.payCosts(pendant, player, costs, commit=true, false)`：
    - **魔力足够** → 从吊坠自身的 `thaumaturge:wand_vis` 扣除（杖端的 `costModifier` 在这里自动生效），然后
      `SpellEngine.execute(...)` 释放法术；
    - **魔力不足** → 该方法直接返回 false 且不写回任何魔力，本次只执行普通开枪，不施法。
- 创造模式玩家跳过扣费（与法杖一致）。
- 未嵌核心 / 核心无法术 / 不在饰品槽 / 核心无等级 → 静默不施法。

### 1.5 魔力与自充能

- 魔力就是 Thaumaturge 的 `WandVis`（每原质独立，单位 centivis，100 = 1 点），存在吊坠物品组件里；
- 容量 = 所装杖柄的 `WandRod.capacity × 100`（每原质），默认木杖柄 = 25 点/原质，银树杖柄 = 100 点/原质；
- **自充能**：`ICurioItem#curioTick` 每 20 tick（1 秒）为 6 个原质各加 `visRegenPerSecond` 点（默认 **1**），
  由 `WandVisHelper.addVis` 负责封顶到容量；另外每 tick 调用所装杖柄的 `rod.onUpdate()`（与法杖一致），
  元素/元始杖柄会额外缓慢充能自己对应的原质；
- 只在佩戴于 `gunsmith_pendant` 饰品槽时充能；取出后不再回复，但已存魔力保留；
- 速率可通过 `config/arcane_gunsmith-common.toml` 的 `visRegenPerSecond` 或
  `/arcane_gunsmith config regen <0-1000>` 修改（指令会写回文件，重启保留）。

### 1.6 杖端 / 杖柄重铸（自由搭配）

- 吊坠可以像法杖一样组合 **杖端（cap）** 与 **杖柄（rod）**，直接复用 Thaumaturge 的全部现成物品与注册表：
  - 杖端：`thaumaturge:wand_cap_*`（铁/铜/金/银/神秘/虚空，含 inert 变体）
  - 杖柄：`thaumaturge:wand_rod_*`（木/宏伟之木/黑曜石/烈焰/寒霜/石英/白骨/甘蔗/银树等，含 staff 变体）
- 重铸配方（`arcane_gunsmith:pendant_assembly`，`CustomRecipe`）：工作台里放 **1 个枪匠吊坠 + 任意 1 个杖端 + 任意 1 个杖柄**
  （共 3 件物品），产出使用该组合的吊坠；
- 重铸会保留已镶嵌的核心与已存魔力（魔力按新容量 clamp），旧杖端/杖柄被消耗；
- 组合效果：
  - 杖柄 → 魔力容量；
  - 杖端 → 每原质的消耗修正（`WandCap.costModifier`，`payCosts` 内自动应用）；
  - 例如默认「铁端 + 木柄」容量 25/原质；「虚空端 + 银树柄」容量 100/原质且消耗更低；
  - staff 杖柄（`*_staff`）按法杖的权杖形态处理：容量 ×1.5、额外 0.1 消耗减免（`WandParts.sceptre = rod.staff()`）。

**杖端 / 杖柄功能对照（1.1.1 核实）**

| 功能 | Thaumaturge 数据来源 | 吊坠是否生效 |
| --- | --- | --- |
| 魔力容量 | `WandRod.capacity()`（`WandParts.maxCentivis`，权杖 ×1.5） | ✅ |
| 魔力存储实现 | `WandRod.visStorage()`（`WandVisHelper` 自动使用） | ✅ |
| 杖柄自充能 | `WandRod.onUpdate()`（元素/元始杖柄每 60/20 tick 充 1 点，封顶 10% 容量） | ✅ 每 tick 在 `curioTick` 调用 |
| 权杖形态 | `WandRod.staff()` | ✅ 作为 `sceptre`：容量 ×1.5、额外 −0.1 消耗 |
| 法术消耗减免 | **只在 `WandCap`**（`costModifier`/`aspectCostModifiers`），`WandRod` 没有 cost 字段 | ✅ 杖端减免由 `payCosts` 正确应用（实测铁端 3 点 vs 虚空端 2 点） |
| `onAssemble` | `WandRod.onAssemble()` | 原版没有杖柄使用它（`WandAssemblyHook` 装配时调用），吊坠忽略 |
| `glow`/`runes` 视觉 | `WandRod` 字段 | 仅法杖模型渲染用，吊坠不适用 |

> 说明：`thaumaturge:wand_rod_ice` 在 Thaumaturge 1.1.0 中**没有**“寒冰系法术减免”的数据（这是 Thaumcraft 4 的旧机制）；
> 本模组的消耗减免来自**杖端**。如果你希望杖柄也提供按要素的减免，可以在我们这边额外加一套自定义规则。

### 1.7 颜色

客户端 `RegisterColorHandlersEvent.Item`：`item/generated` 的 layer0 用 `Spells.color(registryAccess, spell)`
染色；无核心或无客户端世界时回退纯白。核心颜色完全来自 Thaumaturge 的 `Spells.color`（含单个法术部件自带的
`color` 与神秘要素亲和色）。

### 1.8 HUD：佩戴时显示吊坠魔力

- **完全复用 Thaumaturge 的施法者 HUD**（左上角的 `LeftHudStack` 栏位 / 底部表盘由 `dialBottom` 配置决定），
  只是数据来源换成 Curios 里的吊坠；
- 通过客户端 mixin 实现（`CasterHudMixin`，`require = 0` 兜底）：
  - `CasterHudOverlay#isVisible`：当主副手都没有 `FocusCaster`、但佩戴了吊坠时也返回 true；
  - `CasterHudOverlay#renderDial`：把主手查找重定向为「主手施法器 → 副手施法器 → 佩戴的吊坠 → 主手」，
    因此表盘/图标/法术消耗标记等全部沿用原版逻辑；
- 主副手仍然持有法杖时，显示的仍是法杖的 HUD（优先级不变）；隐藏 GUI（F1）或未佩戴时不显示。

## 2. 实现要点

| 目标 | 实现 |
| --- | --- |
| 与法杖同款镶嵌 | 实现 `com.leclowndu93150.thaumaturge.api.casters.FocusCaster`（`socketedFocus`/`socketFocus`/`visCostFactor`/`drawVis`/`rememberedBlock`） |
| 核心存储 | 复用 `TTDataComponents.SOCKETED_FOCUS`（`SocketedFocus` 记录），与法杖互通 |
| 法术读取 | `Spells.spellOf(focus)`；核心即任意 `thaumaturge:focus_*` 且带 `thaumaturge:spell` 组件 |
| 开火触发 | `com.tacz.guns.api.event.common.GunFirePostEvent`，过滤 `LogicalSide.SERVER` |
| Curios 查询 | `CuriosApi.getCuriosInventory(entity).findFirstCurio(stack -> stack.is(pendant))` |
| 魔力存储 | Thaumaturge 的 `thaumaturge:wand_vis` 组件（`WandVisHelper.getAllVis/setAllVis/storeVis`），每原质独立 |
| 魔力容量 / 折扣 | 复用 `thaumaturge:wand_parts`（`WandParts(cap, rod, sceptre=false)`）；容量 `WandParts.maxCentivis()`，折扣 `WandCap.costModifier` |
| 扣费 | `WandVisHelper.payCosts(reduce, commit=true)`，不足时不写回；与法杖 `SpellCasting#cast` 同管线 |
| 自充能 | `ICurioItem#curioTick` 每 20 tick 对 6 原质 `WandVisHelper.addVis(..., commit=true)`，封顶到容量；每 tick 调 `rod.onUpdate()` |
| HUD | 客户端 mixin `CasterHudOverlay#isVisible/renderDial`，复用 Thaumaturge 的施法者 HUD 显示吊坠魔力 |
| 杖端/杖柄重铸 | `PendantAssemblyRecipe extends CustomRecipe` + `SimpleCraftingRecipeSerializer`，配方 `arcane_gunsmith:pendant_assembly` |
| 物品染色 | `RegisterColorHandlersEvent.Item` + `Spells.color(...)` |
| Curios 槽 | 数据驱动槽位 JSON + `curios:<slot>` 物品标签 |

未新增网络包与数据组件；1.1.1 起有一个**客户端 HUD mixin**（`CasterHudMixin`，`require = 0` 兜底，
目标 `CasterHudOverlay` 的私有方法，Thaumaturge 改名只会丢 HUD，不会崩游戏）。

## 3. 调试指令（权限 2）

| 指令 | 说明 |
| --- | --- |
| `/arcane_gunsmith info` | 打印吊坠、嵌入核心与法术 |
| `/arcane_gunsmith vis` | 打印容量、6 原质当前值、自充能速率（玩家优先饰品槽，其它实体用手持） |
| `/arcane_gunsmith fillvis [vis]` | 把 6 原质填到指定值（默认满），用于验证扣费 |
| `/arcane_gunsmith parts` | 打印当前杖端/杖柄注册名与容量 |
| `/arcane_gunsmith assemble <capId> <rodId>` | 直接把吊坠设为该杖端/杖柄组合（如 `thaumaturge:void thaumaturge:silverwood`） |
| `/arcane_gunsmith config` | 显示 `visRegenPerSecond` 与配置文件路径 |
| `/arcane_gunsmith config regen <0-1000>` | 设置每秒每原质回魔量并写回 toml（默认 1） |
| `/arcane_gunsmith config reset` | 恢复默认 1 |
| `/arcane_gunsmith equip` | 把主手吊坠放进 `gunsmith_pendant` 槽（需玩家） |
| `/arcane_gunsmith cast` | 对当前吊坠触发一次施法（受魔力门槛约束） |
| `/arcane_gunsmith color <spell>` | 解析法术串并打印颜色，例如 `fire` |
| `/arcane_gunsmith socket <spell>` | 构造测试吊坠（核心=focus_1+法术）并回读核心/法术/颜色 |
| `/arcane_gunsmith castsim <spell>` | 以 `execute as` 的实体为施法者，**先填满魔力**再施法（无玩家也能验证成功路径） |
| `/arcane_gunsmith castsimempty <spell>` | 同上但魔力清 0，验证「魔力不足 → 不施法、不扣魔力」 |
| `/arcane_gunsmith testcast <spell>` | 对目标吊坠镶测试法术并施法，打印扣费前后魔力 |
| `/arcane_gunsmith regensim <秒>` | 用当前配置模拟 N 秒自充能（无玩家验证回复量与封顶） |
| `/arcane_gunsmith gunfiresim` | 以 `execute as` 的实体为射手，真发一次 `GunFirePostEvent`，验证监听接线 |
| `/arcane_gunsmith recipe` | 检查主配方与 `pendant_assembly` 配方是否加载 |

法术串由 Thaumaturge 的 `SpellPartArguments.chain` 解析，例如 `fire`、`blink`、`eldritch_nova`。

## 4. 构建

```bash
./gradlew build                 # 产物：build/libs/arcane_gunsmith-1.1.1.jar
```

依赖 jar 的准备见 [libs/README.md](libs/README.md)。纯离线环境（Gradle 发行版已在本地）用
`tools\build.ps1 build -GradleHome <Gradle 8.12.1 目录> --offline`。

## 5. 安装

把 `build/libs/arcane_gunsmith-1.1.1.jar`（或 Release 里的同名 jar）放进实例 `mods\`；
`mods\` 里必须同时存在 `tacz`、`thaumaturge`、`curios`，否则启动即报缺失依赖。

## 6. 验证记录（dev 服务端 + 整包依赖）

| 检查项 | 结果 |
| --- | --- |
| 加载 | `奥法枪匠 (Arcane Gunsmith) 1.1.1 (arcane_gunsmith)`，无缺失依赖 |
| 物品注册 | `/summon minecraft:item ... {Item:{id:"arcane_gunsmith:gunsmith_pendant"}}` 成功 |
| 配方 | `/arcane_gunsmith recipe` → `gunsmith_pendant=true pendant_assembly=true curiosTag=true playerSlot=true` |
| Curios 槽 | `/curios list` 出现 `gunsmith_pendant - arcane_gunsmith` |
| 镶嵌回读 | `/arcane_gunsmith socket fire`：`focus=thaumaturge:focus_1`，`spell=Spell[INSTANT, origin→fire]` |
| 颜色 | 同一法术 `color=#FF5A01`（Thaumaturge `Spells.color`）；物品 tint 强制 alpha=0xFF，避免整件物品透明 |
| 魔力扣费（有魔力） | `castsim bolt fire` 填满后施法：`ignis 25→23、ordo 25→24`（共 3 点），正前方 8 格僵尸 20.0 → 16.064 |
| 魔力不足 | `castsimempty bolt fire` → `cast=false`，6 原质保持 0，目标不再掉血（普通开枪逻辑不受影响） |
| 自充能（默认 1/s） | `/arcane_gunsmith config` → `visRegenPerSecond=1`；`regensim 5` → 各 5；`regensim 30` → 各 25（容量封顶） |
| 配置持久化 | `config regen 50` 写入 `config/arcane_gunsmith-common.toml`，重启后 `/arcane_gunsmith config` 仍为 50，`reset` 恢复 10 |
| 杖端/杖柄 | 默认 `cap=thaumaturge:iron rod=thaumaturge:wood capacity=25`；`assemble thaumaturge:void thaumaturge:silverwood` → `capacity=100`，已存 25 点被保留 |
| 杖端折扣 | 同一法术 `bolt fire`：铁端消耗 3 点；虚空端消耗 2 点（`WandCap.costModifier` 生效） |
| 权杖杖柄 | `assemble thaumaturge:void thaumaturge:greatwood_staff` → 容量 187/原质（125 × 1.5），`rod.staff()` 作为 sceptre 生效 |
| 开火事件接线 | `/execute as <僵尸> run arcane_gunsmith gunfiresim` → `Posted GunFirePostEvent`，无异常（无吊坠时静默跳过） |
| 异常 | 日志无 `arcane_gunsmith` 相关异常；Curios 启动时的 slot 警告均来自其它模组 |

## 7. 待客户端手工验证清单

以下是只能在客户端确认的观感项（服务端链路已用上面的指令验证）：

- [ ] 工作台按图案合成「枪匠吊坠框架」
- [ ] 手持框架按「切换法杖核心」键，出现与法杖一致的径向 UI
- [ ] 嵌入带法术的核心后，物品名变「枪匠吊坠」、贴图变核心颜色
- [ ] 饰品栏出现「枪匠吊坠」槽，只能放吊坠
- [ ] 佩戴后实枪射击：魔力足够时每发扣魔释放法术，魔力不足时只普通开枪
- [ ] 佩戴时每秒按配置恢复魔力（tooltip 数值随之增长），取出后停止回复
- [ ] 佩戴且主副手都不拿法杖时，左上角出现与法杖相同的魔力 HUD（图标/数值/法术消耗标记）
- [ ] 主手或副手拿法杖时，HUD 切回法杖数据；F1 隐藏 GUI 时不显示
- [ ] 工作台「吊坠 + 任意杖端 + 任意杖柄」重铸成功，tooltip 显示新组合与容量，核心与魔力保留
- [ ] 收起枪械/未佩戴时不施法

## 8. 已知限制与设计取舍

- **重铸是 special recipe**：`CustomRecipe` 不会出现在原版配方书里；用 tooltip / 本文档 / `/arcane_gunsmith assemble` 兜底。
- **自充能只在佩戴时**：`curioTick` 只在饰品槽里跑，背包/手持不回复。
- **旧杖端/杖柄不返还**：重铸时被消耗，核心与魔力保留。
- **默认数值**：铁端+木柄容量 25/原质、10 点/秒/原质；想更持久可换银树柄或调低回魔。

- **每次开枪都施法**：全自动武器（600–1200 RPM）会以每发一次触发 `Spells.cast`，法术粒子/射线多时可能掉帧；
  如需限制可后续加冷却配置项（本次未加，按需求字面实现）。
- **施法方向**：从射手眼睛沿视线方向（`SpellTarget.originTowards(shooter, look)`），不是子弹命中点；
  核心自身的投送方式（射线/自身/区域）仍由核心决定。
- **仅服务端施法**：`GunFirePostEvent` 双端都会发，客户端半边直接忽略，避免重复施法。
- **镶嵌必须在手持时进行**：与法杖一致（Thaumaturge 的按键处理只认手持的 `FocusCaster`）；放进饰品槽后
  不能再打开镶嵌 UI，需取出再改。
- **硬依赖**：三个模组缺一启动即报错（需求要求硬依赖）。
- **HUD 依赖 Thaumaturge 私有成员**：mixin 目标为 `CasterHudOverlay` 的私有方法，升级 Thaumaturge 若改名会导致 HUD 失效
  （`require = 0` 只丢 HUD，不会崩游戏）。
- **杖柄没有法术减免数据**：1.1.0 的 `WandRod` 无 cost 字段，减免只来自杖端；`wand_rod_ice` 没有冰系折扣。
- 颜色 tint 依赖客户端 `level.registryAccess()`，界面/创造栏里通常可用；异常时回退白色。
## 9. 变更记录

### 1.1.1（HUD 复用 + 杖芯功能 + 默认回能）

- **HUD**：新增客户端 mixin，佩戴吊坠且主副手都没有法杖时，左上角（或底部表盘）复用 Thaumaturge 的施法者 HUD 显示吊坠魔力；
  手持法杖时仍显示法杖。
- **默认回能**：`visRegenPerSecond` 默认 10 → **1**（每原质每秒 1 点），指令/配置范围不变。
- **杖柄功能补全**：`curioTick` 每 tick 调用 `rod.onUpdate()`（元素杖柄的自充能生效）；
  staff 杖柄按权杖形态装配（`sceptre = rod.staff()`：容量 ×1.5、额外 −0.1 消耗）。
- 核实结论：杖柄贡献容量/存储/自充能/权杖形态；**法术消耗减免只来自杖端**（`WandCap`），
  `WandRod` 在 Thaumaturge 1.1.0 中没有任何 cost 字段，`wand_rod_ice` 也没有冰系减免数据；杖端减免已被 `payCosts` 正确应用。
- 验证：`config` 默认 1、`regensim 5`→5、`regensim 30`→25；`greatwood_staff` 装配后容量 187（125×1.5）。
- 发布整理：仓库改为独立可公开构建（Gradle wrapper + `libs/README.md` 依赖说明 + `LICENSE`），
  Maven `group` 与 `authors` 改为 `io.github.furioso7281` / `Furioso7281`；代码行为无变化。

### 1.1.0（魔力消耗 · 自充能 · 杖端/杖柄）

- **改为魔力驱动**：每次开枪先算 `SpellSummary.vis()`，按 `WandVisHelper.primalSplit` 拆原质，用
  `WandVisHelper.payCosts(commit=true)` 从吊坠自身的 `thaumaturge:wand_vis` 扣除；不足时不扣、不施法，
  只执行普通开枪。创造模式跳过扣费。
- **自充能**：`curioTick` 每 20 tick 给 6 原质各回 `visRegenPerSecond` 点（默认 10，范围 0–1000），
  `config/arcane_gunsmith-common.toml` + `/arcane_gunsmith config regen` 可改并写回。
- **杖端/杖柄自由搭配**：复用 Thaumaturge 的 `WandCap`/`WandRod` 与 `thaumaturge:wand_parts` 组件；
  合成结果默认铁端+木柄；新增 `arcane_gunsmith:pendant_assembly` 重铸配方（吊坠 + 任意杖端 + 任意杖柄），
  容量随杖柄、消耗折扣随杖端，核心与魔力保留。
- **新增 tooltip**：杖端/杖柄、容量、6 原质当前值、自充能速率。
- **调试指令**：`vis / fillvis / parts / assemble / config regen / castsimempty / regensim`，并为无玩家环境提供
  `execute as <实体>` 手持吊坠路径。

### 1.0.3（修复法术方向与准星不一致）

- **根因**：`SpellTarget.originTowards(entity, Vec3)` 的第二个参数是**世界坐标点**，不是方向向量。
  之前传 `caster.getLookAngle()`，它内部会算 `normalize(lookVec - eyePos)`，于是法术朝「视线向量所代表的
  那个世界坐标点」飞（几乎总是朝向世界原点方向），与准星完全不同。
- 修复：改用 `SpellTarget.origin(caster)`（position = 眼睛，direction = `getLookAngle()`），
  与 Thaumaturge 法杖本体 `SpellCasting` 的施法参数一致。
- 验证（固定朝向的盔甲架 + 正前方 8 格僵尸，法术 `origin→bolt→fire` 射线）：
  - 面朝 +Z 时命中，僵尸 20.0 → 16.064；
  - 面朝 +X（yaw -90）且目标在 +X 时命中；
  - 目标在背后时不命中。

### 1.0.2（修复玩家看不到专用槽）

- **根因**：Curios 9 的槽位分成两层——`curios/slots/<id>.json` 只注册「槽位类型」，**还需要
  `curios/entities/<file>.json` 把槽位分配给实体类型**。之前只做了前者，所以 `/curios list` 能看到槽位，
  但玩家的 Curios 面板里永远没有这个槽（玩家槽位集合来自实体映射）。
- 修复：新增 `data/arcane_gunsmith/curios/entities/players.json`：
  ```json
  { "entities": ["minecraft:player"], "slots": ["gunsmith_pendant"] }
  ```
- 验证：`/arcane_gunsmith recipe` → `playerSlot=true`，`/curios list` 中 `players` 一行的来源变为
  `players - thaumaturge, arcane_gunsmith, create`。

### 1.0.1（修复贴图透明 / 槽位不易辨认）

- **修复物品完全透明**：`ItemColor` 返回的是 ARGB，之前 `Spells.color(...) & 0xFFFFFF` 把 alpha 清成 0，
  导致物品在背包/手中/饰品槽里整件不可见。现改为 `(... & 0xFFFFFF) | 0xFF000000`，无核心时回退 `0xFFFFFFFF`（不透明白）。
- **专用槽位更醒目**：给 `gunsmith_pendant` 槽生成独立图标 `arcane_gunsmith:slot/empty_gunsmith_pendant_slot`
  （紫色吊坠图形，与灰色 charm 槽区分），槽 JSON 显式写 `"size": 1`；物品 tooltip 增加「可佩戴在「枪匠吊坠」饰品槽」提示。
- 验证：`/arcane_gunsmith recipe` 现在同时输出 `curiosTag=true`，确认物品已被 `curios:gunsmith_pendant` 标签收录；
  `/curios list` 仍显示 `gunsmith_pendant - arcane_gunsmith`。

### 1.0.0

- 首个版本：吊坠框架合成、FocusCaster 同款核心镶嵌 UI、专用 Curios 槽、开枪释放核心法术（不耗魔力）。