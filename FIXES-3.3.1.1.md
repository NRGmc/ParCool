# ParCool 1.20.1 Forge 3.3.1.0 修复说明（3.3.1.1）

基线：`1.20.1` 分支，`3.3.1.0` 对应提交 `71061dbd`。本次以该提交为基线，不包含 3.4.x 的
新功能，只做兼容性修复、稳定性修复和可验证的测试补充。

## 一、TaCZ 趴下/滑铲抽搐

### 根因

1. `Crawl.canContinue` 原先只在 `!player.isVisuallyCrawling()` 时检查趴下键。TaCZ 用
   `Player#setForcedPose(Pose.SWIMMING)` 表示趴下，会让 `isVisuallyCrawling()` 恒为 true，
   于是 ParCool 永远跳过按键检查：松开 C 后仍保持趴下状态。
2. TaCZ 的 hold-to-crawl 每 tick 都会根据 C 键重新调用 `crawl(true)`，而 TaCZ 的
   `canCrawl()` 与按键处理器的条件并不完全一致（例如 Shift、离地、骑乘等）。当两者状态不一致时，
   TaCZ 会在“停止—重新开始”之间逐 tick 切换 forced pose，玩家表现为站立/趴下快速抽搐，
   同时因为 `Pose.SWIMMING` 会触发 `isMovingSlowly()`，移动速度仍像趴下一样慢。
3. ParCool 和 TaCZ 同时驱动同一个 `Pose.SWIMMING` 时，两边的状态机互相覆盖，死亡后因实体/
   capability 重建而暂时恢复，但重新趴下后会复发。

### 修复

- `Crawl.canContinue` 不再用 `isVisuallyCrawling()` 判断是否检查按键，改为：
  - 只有玩家**确实站不起来**（`Level#noCollision` + `Pose.STANDING` 尺寸检测失败）时才忽略松键；
  - 平地上松开按键立即结束趴下。
- `Crawl.canStart/canContinue` 接受 `forcedPose == Pose.SWIMMING`（TaCZ 趴下），拒绝其他强制姿态；
  避免和别的强制姿态冲突。
- 新增可选的 TaCZ 客户端 Mixin（`TaczCrawlInputMixin`）：
  - 当 ParCool 已经在趴下时，始终压制 TaCZ 的趴下输入；
  - 当 TaCZ 与 ParCool 的趴下键相同且 ParCool 允许趴下时，由 ParCool 独占该键，TaCZ 的
    hold-to-crawl 不会在每 tick 重新强制姿态；
  - Mixin 通过 `ParCoolMixinPlugin` 仅在检测到 `tacz` 模组时应用，并使用编译期桩类
    `libs/tacz-1.20.1-1.2.0-stub.jar`，最终 jar 不包含该桩。
- ParCool 开始趴下时，通过 TaCZ 的公开 API `IGunOperator#crawl(false)` 停止已经存在的
  TaCZ 趴下状态，避免残留的 forced pose。
- 新增客户端配置 `enable_tacz_crawl_compatibility`（默认 `true`）。关闭后不再压制/接管
  TaCZ 的趴下输入；如果两者键位不同，仍会在 ParCool 趴下期间压制 TaCZ，防止两个状态机同时
  驱动同一个姿态。

## 二、滑铲切断疾跑

### 根因

`Crawl.onWorkingTick` 和 `Slide.onWorkingTick` 每 tick 都调用 `player.setSprinting(false)`。
`Crawl` 在动作列表中先于 `Slide` 执行，因此滑铲刚开始的那一 tick 也会被取消疾跑。

### 修复（按“连铲”语义）

- `Slide` 不再清除疾跑。
- `Crawl` 的疾跑取消移动到客户端本地 tick，并且只在**不是滑铲、不会在本 tick 开始滑铲、也不在
  连铲窗口内**时执行。
- 第一次滑铲后记录一个“连铲窗口”：只要玩家仍在疾跑（`player.isSprinting()`），窗口就保持；
  此时：
  - 滑铲结束、继续趴下时不会立刻清除疾跑；
  - 玩家松开再按趴下键（C）时，不必等 FastRun 的 5 tick 冲刺计数恢复，就可以直接开始下一次滑铲。
- 连铲窗口只在**重新按下**趴下键时触发滑铲；一直按住 C 不会自动无限滑铲，仍由
  `sliding_continuable_tick`（客户端）与 `max_sliding_continuable_tick`（服务端上限）限制，
  到达配置时间后照常变成普通趴下。
- 玩家停止疾跑（松开疾跑键）时连铲窗口立即关闭；之后再滑铲需要重新满足 FastRun/冲刺条件。
- 滑铲期间疾跑状态保留；滑铲结束后如果不再满足连铲条件，仍按普通趴下规则取消疾跑。

## 三、Kinetic 适配

Kinetic 的 ParCool 兼容层已经存在，本次只做 ParCool 侧适配并验证，不修改 Kinetic 源码：

- 保留 `Animation.animator`、`Parkourability`、`CrawlAnimator` 特判、`parcool:sliding` 动画名、
  `Pose.SWIMMING` 语义，以及 Kinetic accessor 使用的 7 个 animator 字段：
  `DodgeAnimator.direction`、`ExaggeratedSideDodgeAnimator.direction`、`FlippingAnimator.direction`、
  `HorizontalWallRunAnimator.wallIsRightSide`、`RollAnimator.direction`、`SpeedVaultAnimator.type`、
  `WallJumpAnimator.wallRightSide`。
- Kinetic 的 `ParCoolCompat.MIN_VERSION` 为 `3.3.1`，本 jar 版本 `3.3.1.1` 满足要求。
- 本次修复没有改变 Kinetic 依赖的姿态语义：ParCool 趴下仍设置 `Pose.SWIMMING`，滑铲仍由
  `SlidingAnimator` 报出 `parcool:sliding`，Kinetic 的 SlideLock/爬行动画仍可正常判定。
- `scripts/verify_compat.py` 会对上述类与字段做签名核对。

## 四、其他修复

- 修复 1.20.1 基线编译错误：
  - `StaminaHUDController` 的 `ParCoolHUDEvent.RenderEvent` 使用了不存在的 `poseStack`，改为
    `graphics.pose()`；
  - `WallJump` 仍使用 1.19 风格的 `player.level` 私有字段，改为 `player.level()`。
- `ActionProcessor.onRenderTick`：某个玩家缺少 capability 时原先 `return` 会跳过后续所有玩家，
  改为 `continue`。
- 网络包健壮性/防伪造：
  - `SyncActionStateMessage`、`SyncStaminaMessage`、`SyncClientInformationMessage` 在服务端
    广播前把发送者 UUID 覆盖为真实发送者，避免客户端伪造他人状态；
  - `SyncActionStateMessage` 解码限制总长度、检查 Decoder 剩余长度、负长度和非法枚举；
  - `SyncClientInformationMessage`/`SyncLimitationMessage` 增加缓冲区溢出检查；
  - `SyncStaminaMessage` 对非法 `staminaType` 做边界检查。
- `Crawl`/`Slide` 增加 `player.isAlive()` 检查，死亡后不再继续趴下/滑铲。
- 版本号提升为 `3.3.1.1`，网络协议版本同步为 `3.3.1.1`（客户端配置同步结构新增了一个布尔项，
  不同版本客户端/服务端不应混连）。

## 五、验证

| 验证 | 结果 |
|---|---|
| `gradle test` | 11 tests / 0 failures / 0 errors |
| `gradle jar reobfJar` | 成功，`ParCool-1.20.1-3.3.1.1.jar`（SHA-256 `7c2c17dafb44ee3f031f774450b3a26e752631ca1cae8bbf5e55273087259a49`） |
| `scripts/verify_compat.py` | PASS：jar 打包、TaCZ Mixin 目标签名、Kinetic 所需 ParCool API 均通过 |
| Forge 47.4.16 专用服务器 headless | ParCool + TaCZ 1.2.0 启动成功；再加入 Kinetic + Patchouli 后 `Done (3.846s)`，无 ParCool 相关异常 |
| 真实客户端画面/操作 | **未验证**：本机无法启动 Minecraft 客户端，且性能不足；需在目标客户端按下方清单人工验收 |

### 人工验收清单（目标客户端）

1. 只装 ParCool 时：平地按 C 趴下/松开 C 站起；低矮空间内松开 C 仍保持趴下，离开后自动站起。
2. 同时装 TaCZ 且两者趴下键都是 C：按 C 趴下、松开站起；不再出现站立/趴下快速抽搐；速度不再
   停留在趴下速度；死亡重生后重复上述操作不复发。
3. 同时装 TaCZ 但键位不同：分别测试两个键；ParCool 趴下期间 TaCZ 趴下不抢占姿态。
4. 连铲：疾跑 + FastRun 状态下按 C 滑铲；滑铲到配置时间后变成趴下（按住 C 不会自动再次滑铲）。在仍疾跑时松开再按 C，应能立刻开始下一次滑铲，不需要等待疾跑恢复；松开疾跑键后连铲窗口关闭。
5. 关闭 `enable_tacz_crawl_compatibility` 后：确认 TaCZ 趴下行为恢复（作为对照）。
6. 同时装 Kinetic：确认趴下/滑铲动画仍由 Kinetic 的 ParCool 兼容层播放，不出现双份动画或姿态翻转。
7. 多人：观察其他玩家的趴下/滑铲状态同步是否正常。

## 六、构建

环境：JDK 17；Gradle 8.8+（本工作区验证使用 Gradle 8.12，Forge 47.2.20 编译环境）。

```bash
./gradlew test jar reobfJar
# 产物：build/libs/ParCool-1.20.1-3.3.1.1.jar
```

`libs/tacz-1.20.1-1.2.0-stub.jar` 只是可选的编译期桩，用于让 Mixin 注解处理器解析
TaCZ 的 `CrawlKey` 目标；它不会被打进最终 jar，也不会在运行时加载。
