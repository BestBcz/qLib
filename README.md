# qLib · MicetSpigot 1.8.8

本分支使用 Java 17，要求服务端提供 MicetSpigot R3 的伪装 API 和已固定版本的 PacketEvents。加载顺序由 plugin.yml 的硬依赖保证。插件不再打包或加载 ProtocolLib。1.7 的客户端转换由后端 ViaVersion、ViaBackwards、ViaRewind 负责。

需要 MicetSpigot 的 0020 移动补丁。玩家加入时从 PacketEvents 取得原始协议号并传给当前连接。协议 4 和 5 使用 0.5 格台阶和 1.7 地毯碰撞，其余使用 R3 默认值。联测会在同一地毯上查询三名玩家的实际碰撞箱。

## 本地构建

只需拉取本仓库的 `main`，使用 JDK 17 和 Maven 3.9 运行以下命令。Maven 会从 [Micet-PotPvP 的 lib 分支](https://github.com/BestBcz/Micet-PotPvP/tree/lib) 的固定提交下载缺少的 MicetSpigot 和 PacketEvents，首次构建请关闭离线模式。

```powershell
mvn clean package
```

要将自己修改的 qLib 提供给本机其他项目，可改用 `mvn clean install`。

成品为 target/qLib.jar，供插件编译的坐标为 net.frozenorb:qLib:1.8.8-R0.1-SNAPSHOT。服务器只放一份 packetevents 提供者，与核心文档中的 Grim Lite 搭配。迁移原配置时保留生产环境两个 Redis 地址。测试模式会跳过 Redis 和 Tab 皮肤获取，禁止将临时服配置直接上线。

## 联测

已同意 EULA 且设置 JAVA_HOME 为 JDK 17 后运行。--core 指向已构建、准备好 Via 和 PacketEvents 的核心工作树。

```powershell
python -B tools/r3-test.py --core D:/IdeaProjects/MicetSpigot --eula-agreed
python -B tools/r3-test.py --core D:/IdeaProjects/MicetSpigot --eula-agreed --with-grim
```

测试检查产物中无 R4、旧协议库及内嵌的运行时类。临时插件在空目录建立独立测试配置，使用 Bukkit UUID 缓存。协议 4、5、47 在同一 R3 后端上分别收发 Tab、队伍、全息文字、Boss 血条、告示牌和背包数据包。长队伍名称触发一次截断提示是预期行为。第二组测试加入配套的 Grim Lite。

- 背包开关在主线程按接收顺序处理。保活回复需要同时匹配玩家、连接和消息 ID。
- 记分板、头顶标签和 Tab 的定期任务由 Bukkit 主线程调度。更新间隔按 tick 计算。高人数下的开销需要另测。
- 伪装后的命令查找、显示和标签采用公开名称，账号和 UUID 保留在核心中。
- 未验证真实客户端画面、Redis 跨服订阅、皮肤下载、生产负载和反作弊判断准确率。请使用独立测试环境验证。
