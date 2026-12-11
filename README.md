# shop_mvc

基于 Spring MVC、JSP 和 ECharts 的实时数仓可视化项目，使用 Maven 打包为 WAR。下面记录本项目的本地运行配置及常见问题。

## 运行环境

| 项目 | 当前本地配置 | 注意事项 |
| --- | --- | --- |
| JDK | Java 8 | 项目编译版本、Maven 使用的 JDK、Tomcat 的 JRE 均使用 1.8 |
| Maven | 3.9.9 | 通过根目录 `pom.xml` 导入依赖 |
| Tomcat | 8.5.73 | 当前代码使用 Spring 5 和 `javax.servlet`，切换容器版本时需核对兼容性 |
| HTTP 端口 | 8080 | 当前运行配置使用此端口；被占用时选择空闲端口并同步修改访问地址 |
| JMX 端口 | 默认 1099 | IDEA 用于连接 Tomcat 的管理端口，与浏览器访问的 HTTP 端口不同 |
| 应用上下文 | `/` | 当前首页链接写为 `/hello`，按根路径部署可直接使用 |
| 文件编码 | UTF-8 | Java、XML、JSP 文件及响应编码应保持一致 |

Tomcat 10.1 要求 Java 11 及以上，不能用 JRE 1.8 启动；Tomcat 10 起 Servlet 包名改为 `jakarta.servlet`，当前项目也不能仅通过升级 JDK 直接切换过去。

本机 Tomcat 安装目录为 `D:\Java\apache-tomcat-8.5.73`，其他机器请使用自己的安装路径。

## 首次配置与启动顺序

本项目负责读取和展示数据，启动 Tomcat 不会自动启动 Redis、Druid、Canal、Kafka、Flink，也不会自动生成业务数据。

1. 确认服务器上的 Redis 和 Druid 已由管理员启动，SSH 用户可以登录，并能访问服务器本机的 `127.0.0.1:6379`、`127.0.0.1:8888`。隧道只能转发已有服务，不能修复服务端停机。
2. 准备 Windows OpenSSH 客户端、已授权的个人 SSH 密钥，以及经过可信渠道核验的服务器公钥。将可信主机记录保存到 `%USERPROFILE%\.shop_mvc\known_hosts`；不要跳过指纹核验或关闭 `StrictHostKeyChecking`。当前 hadoop-13 已禁用 root 密码 SSH，仅知道原共享密码无法连接。
3. 首次配置 Redis 时，在项目根目录执行下面的命令。已有私有配置时不要覆盖；复制后编辑私有文件，填写实际 Redis 密码。SSH 登录密钥与 Redis 密码是两种不同的认证。

   ```powershell
   $settingsDirectory = Join-Path $env:USERPROFILE '.shop_mvc'
   New-Item -ItemType Directory -Force -Path $settingsDirectory | Out-Null
   if (!(Test-Path (Join-Path $settingsDirectory 'redis.properties'))) {
       Copy-Item .\config\redis.properties.example (Join-Path $settingsDirectory 'redis.properties')
   }
   ```

   私有文件内容示例（将占位符替换为实际密码，不能直接使用占位符）：

   ```properties
   host=127.0.0.1
   port=16379
   timeout=10000
   password=<实际Redis密码>
   ```

4. 在项目根目录打开**两个独立 PowerShell 窗口**，分别执行下列脚本，并保持窗口开启。两个脚本默认连接 hadoop-13，其他服务器或账号可通过参数指定。首次连接请先完成上述可信主机配置。

   ```powershell
   # 窗口一：Redis
   .\scripts\start-redis-tunnel.ps1
   ```

   ```powershell
   # 窗口二：Druid
   .\scripts\start-druid-tunnel.ps1
   ```

   指定个人账号、密钥的示例：`.\scripts\start-druid-tunnel.ps1 -Server hadoop-13 -User youruser -IdentityFile "$env:USERPROFILE\.ssh\id_ed25519"`。Redis 脚本也支持这三个参数。新建隧道的窗口持续运行是正常现象，`Ctrl+C` 或关闭窗口会断开连接；如果脚本提示已有监听，则应保留原来的隧道进程。
5. 按下节配置 JDK、Maven 和 IDEA Tomcat，构建 WAR 并启动。访问 `http://localhost:8080/hello`；再按“启动后的检查”确认实际数据读取情况。
6. 停止开发时先停止 Tomcat，再关闭两个隧道。服务器重启、网络或代理切换后，先重新检查隧道，再刷新看板；无需为恢复连接开放公网数据库端口。

| 本机端口 | 用途 / 转发目标 | 注意事项 |
| --- | --- | --- |
| `8080` | Tomcat HTTP | 浏览器访问；可在 IDEA 改为空闲端口 |
| `1099` | IDEA 管理 Tomcat 的 JMX | 与 HTTP 端口不同，不需要对公网开放 |
| `16379` | SSH → 服务器回环地址 `6379` | Redis 私有配置必须使用同一端口 |
| `18888` | SSH → 服务器回环地址 `8888` | Druid 默认 JDBC 地址使用此端口 |

两个转发端口只监听 `127.0.0.1`。服务器 SSH 入口按成员出口 IP 限制，Redis、Druid 端口仅供回环或必要的集群内网访问。不要将 `6379`、`8888`、`8082` 或 JMX 向所有公网地址开放。

## IDEA 启动配置

1. 用 IDEA 打开项目根目录，将 `pom.xml` 导入为 Maven 项目并加载依赖。
2. 将项目 SDK、模块 SDK 和 Maven Runner 的 JRE 设置为 JDK 1.8。Maven Home 指向本机 Maven 安装目录。
3. 在“运行 → 编辑配置”中添加 **Tomcat Server → Local**，名称可设为 `shop_mvc`。
4. 在应用程序服务器中选择 Tomcat 8.5.73，运行 JRE 选择 1.8，HTTP 端口设为 **8080**。
5. 在 Deployment 中添加 `shop_mvc:war`，Application context 设为 **`/`**。确保启动前执行对应 Artifact 的构建。
6. 应用配置并启动，打开 `http://localhost:8080/`；点击“跳转”，或直接访问 `http://localhost:8080/hello` 进入看板。

`.idea/` 未上传到 GitHub，克隆项目后需要重新添加本机 Tomcat、JDK 和部署配置。直接修改 IDEA 配置文件后，应重启 IDEA 或在运行配置界面确认配置已重新加载。

### Maven 构建

配置 `JAVA_HOME` 指向 JDK 8，并把 JDK 和 Maven 的 `bin` 目录加入 `PATH` 后执行：

```shell
java -version
mvn -v
mvn test
mvn package
```

检查 `mvn -v` 显示的 Java 版本也为 1.8。打包产物为 `target/shop_mvc-1.0-SNAPSHOT.war`。

如果手动将 WAR 放入 Tomcat 的 `webapps`，默认上下文通常为 WAR 文件名；本项目当前按 `/` 部署。使用其他上下文时，需要同步调整首页的 `/hello` 链接和访问地址。

`user.home` 指的是 **Tomcat 运行账号**的主目录。本机 IDEA 启动时通常对应 `%USERPROFILE%`；换账号、作为系统服务启动或部署到 Linux 后，必须为实际运行账号准备配置文件。不要把 Windows 的 `127.0.0.1:16379/18888` 当作其他服务器可直接访问的地址。

在 IDEA 的 Tomcat 运行配置中设置环境变量或 VM options，才会传给应用。仅在另一个 PowerShell 窗口设置 `$env:REDIS_PASSWORD` 不会改变已经运行的 IDEA/Tomcat。Redis 配置在连接池初始化时加载，修改配置后应重启 Tomcat；Druid 配置在创建连接辅助对象时读取，修改 JVM 参数或环境变量也需要重启对应进程。

## Redis 和 Druid 配置

看板会在上一次 `dashboard/list` 请求结束后等待一秒再发起下一次请求，避免慢查询时请求重叠。页面能打开，并不代表 Redis、Druid 已连接或指标数据已准备好。

接口读取 Redis 指标后检查 Druid 连接；连接不可用时返回 `druidAvailable=false` 并保留可读取的 Redis 访客、漏斗指标，页面将订单和销售数据标记为暂不可用，数值显示 `—`。这与查询成功但没有当日记录的 `0` 不同。连接恢复后自动继续显示订单图表。此检查只判断连接可用性，具体 SQL 错误仍需查看服务端日志。

漏斗旁的数字与图形都来自接口返回值，并按数量从小到大对应显示，不再使用页面内写死的示例数字。Redis 中的演示漏斗值仍是演示数据，不能视为真实业务统计。

Avatica 1.12 默认 HTTP 客户端会为每个 JDBC 连接创建连接池。本项目通过 `DruidHelper` 的 `httpclient_impl` 属性使用 `DruidHttpClient`，每次 HTTP 请求都关闭流和连接，并设置 3 秒连接超时、10 秒读取超时。修改此配置后应重新构建并部署；若已有大量旧连接堆积，需重启 Tomcat 清理旧连接。

### Redis

Redis 地址和密码通过外部配置读取，不写入源码。默认读取当前用户目录下的 **`.shop_mvc/redis.properties`**，也可用 JVM 参数 `-Dredis.config.file=外部文件路径` 或环境变量 `REDIS_CONFIG_FILE` 指定文件。示例见 `config/redis.properties.example`。

- 配置键为 `host`、`port`、`timeout`（毫秒）、`password`。环境变量 `REDIS_HOST`、`REDIS_PORT`、`REDIS_TIMEOUT`、`REDIS_PASSWORD` 可覆盖对应配置键。
- `DashboardServiceImpl` 与 `RedisUtil.main` 均使用同一外部配置。显式指定了配置路径但文件不可读时会报错，不会静默回退。
- 本机开发建议连接 `127.0.0.1:16379`，先在 PowerShell 执行 `./scripts/start-redis-tunnel.ps1`，按提示完成 SSH 认证并保持窗口运行。脚本要求用户目录 `.shop_mvc/known_hosts` 中已保存经过可信渠道核验的服务器公钥，不会自动信任未知指纹。
- 若本机私有目录中存在 `hadoop-13-cleanup` SSH 密钥，连接默认 hadoop-13/root 时脚本会自动使用；也可通过 `-IdentityFile` 指定自己的密钥。服务器禁用 root 密码 SSH 后，每位成员需使用自己的已授权公钥或可信集群入口，私钥不要提交仓库或在成员之间共用。

配置文件和 SSH 私钥应放在仓库外并限制访问，不要提交到 Git。没有外部配置时默认地址仍为 `hadoop-13:6379`；启用认证的服务器必须配置密码。集群中的指标写入程序应使用内网地址和相同密码，不能为了修复客户端连接而重新开放公网 6379。

Redis 配置文件路径优先级：`-Dredis.config.file=...` → `REDIS_CONFIG_FILE` → `${user.home}/.shop_mvc/redis.properties`。每个配置项的值优先级：对应环境变量 → 配置文件 → 代码默认值。`host`、`port`、`timeout` 的默认值分别为 `hadoop-13`、`6379`、`10000`，密码默认未设置。通过隧道运行时应明确配置 `127.0.0.1:16379`，避免误连默认内网地址。

`RedisUtil` 的封装方法会为每次操作借用并归还 Jedis 连接，不能将单个 Jedis 实例共享给多个请求线程。若直接调用 `getClient()`，调用方需使用 `try-with-resources` 关闭连接并归还连接池。

当前读取的数据包括：

| Redis Key | 类型 | 用途 |
| --- | --- | --- |
| `shop:uv` | Hash | UV，field 为日期字符串 |
| `shop:ip` | Hash | IP 数，field 为日期字符串 |
| `shop:pv` | Hash | PV，field 为日期字符串 |
| `quota_convert` | String | 漏斗转化 JSON，使用 `bn`、`cn`、`on`、`pn` 字段 |

`DashboardServiceImpl.dau()` 按 **Asia/Shanghai 当天日期**读取 PV/UV/IP；当天尚无访问时三个指标均返回 0，不再读取固定演示日期。

打开或刷新 `/hello` 会记录一次真实页面访问：PV 每次加 1，同一浏览器当天 UV 只加一次，同一连接来源 IP 当天 IP 只加一次。浏览器通过 `shop_visitor` Cookie 标识，Cookie 保留一年并设为 HttpOnly、SameSite=Lax；清除 Cookie 或使用另一浏览器会视为新访客。后台 `/dashboard/list` 自动查询、静态文件和 HEAD 请求均不计数。

页面访问复用现有 Redis 配置，通过 Lua 原子执行累计和集合去重；当前指标包含大屏页面访问与原有上游点击事件。仅统计大屏页面访问时无需启动 FlinkActionTask。直接访问 localhost 时，所有本机浏览器通常使用同一回环 IP，因此换浏览器可能增加 UV 而不增加 IP，这是正常的。

IP 默认取 Tomcat 实际连接来源，不直接信任客户端提供的 `X-Forwarded-For`。经反向代理部署时，应由管理员配置可信代理的来源地址处理，否则 IP 会体现代理地址。Redis 不可用时页面仍可打开，需恢复 Redis/隧道后才能正常累计；不会用演示数字代替失败的访问统计。

### Druid

本机通过 SSH 隧道访问 Druid。先在另一个 PowerShell 窗口运行并保持窗口开启：

```powershell
.\scripts\start-druid-tunnel.ps1
```

脚本默认将 `127.0.0.1:18888` 转发到 hadoop-13 的 `127.0.0.1:8888`，仅监听本机回环地址；使用已核验的 `.shop_mvc/known_hosts` 和本机恢复密钥，不需要开放公网8888。支持 `-Server`、`-User`、`-IdentityFile`、`-LocalPort`、`-RemotePort` 参数。已有监听时会检查 SSH 进程和 Druid 健康状态，端口被其他程序占用时直接报错。Redis 隧道仍单独运行 `start-redis-tunnel.ps1`。

`DruidHelper` 默认 JDBC 地址已改为：

```text
jdbc:avatica:remote:url=http://127.0.0.1:18888/druid/v2/sql/avatica/
```

可选外部配置为用户目录 `.shop_mvc/druid.properties`，键为 `url`，示例见 `config/druid.properties.example`。默认隧道端口不变时可以不创建此文件。配置文件路径依次采用 JVM 参数 `-Ddruid.config.file=路径`、环境变量 `DRUID_CONFIG_FILE`、默认用户目录；读取到显式指定的文件不可读时直接报错。若已通过更高优先级的 JDBC 地址参数覆盖，则不读取文件。

地址优先级为 JVM 参数 `-Ddruid.jdbc.url=...`、环境变量 `DRUID_JDBC_URL`、配置文件 `url`、默认隧道地址。使用其他本地端口时必须同步覆盖 JDBC 地址。修改代码后需要重新打包部署；隧道恢复后看板会在后续请求中重试连接。

此处连接的是 Apache Druid SQL 的 Avatica 接口。SSH 隧道不负责启动 Druid：服务器端 Router/Broker 必须已运行。健康接口为 `http://127.0.0.1:18888/status/health`。若健康检查正常但 SQL 为空，应继续核对数据源及查询日期；目前的历史数据不会自动成为今天的数据。

业务 SQL 使用 `dws_od` 数据源，并引用 `__time`、`count`、`totalMoney`、`areaId` 等字段。实际数据源、字段名和时间范围应与 `DashboardServiceImpl.java` 中的查询一致；地区 ID 应与 `AreaUtil.java` 中的地区映射对应。

## 启动后的检查

在隧道已开启且 Tomcat 启动后，可用第三个 PowerShell 窗口检查（如果修改了 HTTP 端口，请同步调整地址）：

```powershell
# 应返回 true；只证明 Druid HTTP 健康，不能代替 SQL 查询验证
Invoke-RestMethod -Uri 'http://127.0.0.1:18888/status/health' -TimeoutSec 10

# 检查看板接口的实际返回值
$data = Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/dashboard/list' -TimeoutSec 120
$data.druidAvailable
$data.visitor | Format-Table
$data.convert | Format-Table
$data.orderNum
```

- `druidAvailable=false`：先检查本机 `18888` 隧道、服务器 Druid 服务和 Tomcat 控制台的连接错误。
- `druidAvailable=true`：连接检查成功；仍需确认业务 SQL 无异常、数据源存在、查询时间范围内有记录。服务层部分查询会捕获异常后返回零值，不能仅凭这个字段判断所有指标正确。
- 访客缺失或不全：检查 Redis 密码、`16379` 隧道、Hash 类型及 当天 `yyyyMMdd` 字段。Redis 隧道脚本提示 SSH 已监听，只证明端口有 SSH 进程，不代表 Redis 已认证或键存在。
- 漏斗存在不代表 Redis 一定连接成功：当前 `convert()` 在键不存在或读取失败时会返回演示数据。真实业务必须核验 `quota_convert` 的写入来源。

如需单独检查 Redis，可在装有 `redis-cli` 的可信终端使用支持隐藏输入的认证方式；不要把密码写在命令行、截图或仓库中。浏览器 Network 中还应确认 `/dashboard/list` 返回 JSON、`/res/` 下脚本和样式没有 404。

## 中文编码

含中文的 JSP 应保存为 UTF-8，并在文件顶部声明源码编码和响应编码：

```jsp
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
```

`EncodingFilter` 设置请求和响应为 UTF-8，并在 `WEB-INF/web.xml` 中映射到 `/*`。过滤器负责请求与响应编码；JSP 的 `pageEncoding` 负责源码解码，不能省略后仅依赖过滤器。

如果出现 `è·³è½¬` 这样的文字，检查 JSP 文件实际编码及页面指令，重新构建、部署后刷新浏览器。

## Spring MVC 和资源路径

| 配置项 | 当前值 | 说明 |
| --- | --- | --- |
| Spring MVC 配置 | `src/main/resources/spring-mvc.xml` | `web.xml` 中通过 `classpath:spring-mvc.xml` 加载 |
| DispatcherServlet 映射 | `/` | 保持为 `/`，避免改为 `/*` 后影响 JSP 转发 |
| 视图前缀和后缀 | `/WEB-INF/pages/`、`.jsp` | 控制器返回 `index` 时转发到 `/WEB-INF/pages/index.jsp` |
| 静态资源映射 | `/res/**` → `/WEB-INF/` | CSS、JS 和图片通过 `/res/css/...`、`/res/js/...` 等路径访问 |
| 看板入口 | `/hello` | 由 `HelloController` 返回看板视图 |
| 指标接口 | `/dashboard/list` | 页面通过 POST 请求获取 JSON |

`WEB-INF` 下的页面不能通过浏览器直接访问，应通过控制器转发。地图脚本使用项目自带的 `/res/js/china.js`，地图不显示时，检查浏览器 Network 中该本地脚本是否加载成功。

## 数据范围与验证

访客数据使用 Asia/Shanghai 当天的 `yyyyMMdd` 日期字段。打开或刷新大屏会直接记录真实页面访问；需要接入课程点击日志时，另行启动 FlinkActionTask 并向 click_log 写入当天事件。订单生成器不会产生访问事件，历史演示日期的数据不会作为当天访客显示。

访客三项均为 0 时，图表显示“今日暂无访客记录”及数值标签；打开大屏后仍然为 0，应核对 Redis 连接、日期字段及服务端访问统计日志。地图每个地区只显示一个固定 10 像素圆点，不显示涟漪，也不按订单量放大。色阶上限随接口数据变化，按订单数量着色，包含香港、澳门坐标，避免数量超过固定上限后标点消失。

周曲线按固定日期轴对齐，无记录的日期补 0；上周没有记录时返回 7 个零值。小时销售额查询上海业务日期对应的一整天，并返回 24 个小时点。Top4 销售额保留 SQL 返回的排名顺序。

今日订单、今日销售、小时销售、地区订单、Top8 地区及 Top4 销售统一查询上海业务日期当天 00:00 到次日 00:00，包含起点、排除终点。周订单数仍取近 7 天，月订单数取近 30 天，月销售额取近 1 个月，它们不等同于自然周、自然月。当前摄取将无时区的本地 `createTime` 文本按 UTC 墙上时间保存，因此 JDBC 显式使用 UTC，并由 Java 生成上海日期的文本边界。后续若改为真实 UTC 时间戳，必须同步调整查询边界。排查跨日数据时应核对摄取格式、SQL 会话时区及 `__time`，不能将历史记录日期改成今天来填图。

数据生成和写入属于单独的数仓工程，主要链路为：

| 指标 | 上游链路 | 本项目读取位置 |
| --- | --- | --- |
| 订单、销售额、地区排名 | 订单生成器 → MySQL binlog → Canal → Kafka → Flink 宽表 → Kafka `dws_od` → Druid 摄取 | Druid `dws_od` |
| PV / UV / IP | 大屏 GET `/hello` → Redis；课程点击日志另经 Flume / Kafka `click_log` → Flink | Redis `shop:pv`、`shop:uv`、`shop:ip` |
| 漏斗 | 当前尚未确认完整业务写入任务；现有值及兜底可能是演示值 | Redis `quota_convert` |

完整展示当天数据需要上游任务运行并写入当天时间戳。重复同一 GUID/IP 的日志可以增加 PV，但不会相应增加 UV/IP；只启动订单生成器也不会生成点击日志。本仓库不包含一键启动全部集群或生成全部指标的脚本。

### 从生成数据到大屏自动更新

1. 先确认 MySQL、Canal Server、Kafka、HBase、Redis、Druid 服务和维度数据已准备好；开启本机 Redis/Druid 隧道。
2. 在数仓工程运行 `com.cn.tz16.warehouse.canal.ClusterCanalClient` 和 `com.cn.tz16.warehouse.realtime.apps.FlinkWideTest`，并确认 Druid 的 `dws_od` supervisor 为 `RUNNING`。需要课程点击日志的访客指标时另外运行 `com.cn.tz16.warehouse.realtime.apps.FlinkActionTask`；大屏自身的访问统计只需要 Redis。同一条链路只保留一份预期任务，已有任务运行时不要重复启动。
3. 启动本项目 Tomcat，打开 `http://localhost:8080/hello` 并保持页面开启。
4. 最后运行订单生成器。下面是本机 PowerShell 示例，使用 JDK 8，在数仓工程根目录执行；参数 `3` 最多尝试插入 2 条订单及各自明细，会实际写入数据库。

   ```powershell
   Set-Location D:\IDEA_project\warehouse_root
   java -cp .\shop_realtime\target\shop_realtime-1.0-SNAPSHOT.jar com.cn.tz16.warehouse.realtime.utils.DataGenerator 3
   ```

5. 新订单经 Canal → Kafka `canal_test` → Flink → Kafka `dws_od` → Druid 后，由指标接口读取。浏览器在每次 `/dashboard/list` 请求完成后等待 1 秒，再请求下一次并更新图表；端到端延迟还包含 Flink 窗口、Druid 摄取和接口查询耗时。

生成器是有限条数任务，结束后不会继续产生新订单。订单生成器不产生点击日志；访问或刷新大屏会增加页面 PV，UV 和 IP 按当天去重规则增加。后台自动查询不会增加访问计数。

检查自动更新时，在浏览器开发者工具 Network 中筛选 `dashboard/list`，应看到页面持续发起请求。若接口返回值变化而图表不动，检查 Console 的脚本异常；若接口也不变化，检查生成器和上游任务。页面主脚本带文件修改时间版本参数，部署更新后重新加载页面会获取对应版本。

Java 回归测试通过 `mvn test` 执行；页面轮询的防重叠测试需要 Node.js：

```shell
node src/test/js/dashboard-polling.test.js
node src/test/js/dashboard-data.test.js
node src/test/js/dashboard-availability.test.js
node src/test/js/dashboard-map.test.js
node src/test/js/dashboard-map-render.test.js
node src/test/js/dashboard-taiwan-map.test.js
```

可选的实际 Redis 并发测试执行 `mvn -Dtest=RedisPageVisitIntegrationTest -Dredis.visit.integration=true test`。它使用现有私有 Redis 配置，在唯一测试日期字段上验证去重、并发与跨日，最后只清理该测试的字段和集合；普通 `mvn test` 不连接服务器执行此项集成测试。

## 常见问题

| 现象 | 检查与处理 |
| --- | --- |
| 无法在 `localhost:1099` ping 服务器 | 查看 Tomcat 控制台最早的异常，先确认容器成功启动；曾出现的原因是使用 JRE 1.8 启动 Tomcat 10.1 |
| `localhost:8080` 已在使用中 | 用 `Get-NetTCPConnection -LocalPort 8080 -State Listen` 查 PID，确认进程用途；停止自己确认可以关闭的程序，或修改 Tomcat HTTP 端口并同步访问地址 |
| `127.0.0.1:16379/18888` 拒绝连接 | 本机隧道未启动或已退出；重开对应脚本，并保留运行窗口。若 SSH 提示远端连接拒绝，还需检查服务器服务是否启动 |
| SSH 指纹不匹配 / `Permission denied (publickey)` | 通过可信控制台核对主机指纹；确认个人公钥已授权、账号和 `-IdentityFile` 正确，不要绕过主机验证或改回共享密码登录 |
| Redis `NOAUTH` / `WRONGPASS` | 在 Tomcat 实际读取的私有配置中填写正确密码，核对环境变量覆盖后重启；写入端也必须使用相同服务的有效认证 |
| Druid 健康但订单图为零 | 查看 SQL 错误、`dws_od` 时间范围和上游摄取状态；历史数据不会自动进入当天窗口 |
| 首页中文乱码 | 检查 UTF-8 文件编码、JSP `pageEncoding` 和响应编码，重新部署后刷新 |
| CSS 或 JS 返回 404 | 检查 `/res/**` 映射、应用上下文和 WAR 中是否包含资源文件 |
| 看板为空或接口报错 | 检查 Redis/Druid 地址、网络、数据结构和查询日期，并查看服务端日志及浏览器 Network/Console |
| 修改 JSP 后仍显示旧内容 | 重新执行 Artifact 构建并更新部署；Maven 打包后需要让 Tomcat 加载新的 WAR |

源码和资源位于 `src/`，构建输出位于 `target/`。`.idea/` 和 `target/` 已加入 `.gitignore`，本机服务器配置和构建产物不会随源码提交。`config/*.example` 仅为模板；实际 Redis 密码、SSH 私钥和服务器备份均应留在仓库外。

## 2026-12-08 今日指标恢复

今日订单、日销售、小时销售及地区今日指标统一按 Asia/Shanghai 当天 00:00 到次日 00:00 查询，排除昨天的数据。当前 Druid 将 createTime 本地文本按 UTC 墙上时间解析，JDBC 显式使用 UTC，并由 Java 生成上海业务日期边界；若调整摄取时间格式或时区，需要同步修改查询。

遇到页面不更新，除检查 dashboard/list 是否成功，还要确认 Druid supervisor 处于 RUNNING；连接可用但采集 SUSPENDED 时，只会显示旧数据。订单 Flink 作业退出也会阻断后续数据。恢复后已验证接口持续增长，回归测试覆盖日期边界、访客读取、地区映射、排行保留、地图标点和前端轮询。历史积压存在重复累计，当前数量尚未完成按订单号去重对账。

### Top4 地区条目不足

Top4 保留按销售额排序后的四项。地区ID缺少 AreaUtil 名称映射时保留该项及金额，显示为“未知地区（ID）”，避免排行条目被跳过后只剩三项。已按 MySQL shop.areas 修正全部业务编号，34 为澳门特别行政区，35 为台湾省，36 为安庆市（父级 3 为安徽省）；1 在数据库中没有记录。新造数使用省级 ID 2–35；历史无效 ID 保留未知标识。不能将行政区划代码、业务ID和展示列表序号混用。

### 地图与资源更新

地图颜色范围随实际订单数调整，订单量由低到高依次为绿色、青色、紫红色、橙色、红色；右侧图例由上方红色“高”排列到下方绿色“低”，与标点实际含义一致。香港、澳门、台湾省均有对应坐标；异常地区数据会被过滤。访客全部为 0 时明确显示暂无记录，JavaScript 资源版本号随打包产物更新，部署后刷新页面以加载新脚本。
