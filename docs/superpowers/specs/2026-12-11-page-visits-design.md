# 大屏页面访问统计

用户希望打开大屏时 UV、IP、PV 随真实访问更新，沿用此前说明的规则：页面打开或刷新计一次 PV，同一浏览器及 IP 当天各去重一次；自动查询不计数。

采用服务端 `/hello` GET 请求采集，使用长期、HttpOnly 的随机 UUID Cookie 识别浏览器；读取连接来源 IP，不信任客户端自行填写的转发头。Cookie 路径限定当前应用，HTTPS 时附加 Secure，SameSite=Lax。HEAD、静态文件及 `/dashboard/list` 不触发统计。

复用既有 Redis 私有配置及 `shop:pv`、`shop:uv`、`shop:ip` 三个 Hash，业务日期为 Asia/Shanghai 的 yyyyMMdd。Lua 脚本一次执行 PV 累计、访客集合及 IP 集合去重，避免多个请求并发重复增加 UV/IP。上游点击统计继续保留，因此当前展示的是页面访问和既有点击事件的合计，README 明确这个口径。

Redis 故障时记录日志并继续显示页面，不伪造计数。使用现有 Cookie 的刷新不会再次增加 UV，同 IP 的另一个浏览器只增加 UV/PV。Cookie 删除会形成新访客；后台轮询与重试不会增加访问数。

不增加 Kafka 依赖；目前大屏直接读取 Redis，页面访问可直接复用 Redis 写入。以单元测试验证请求和 Cookie 行为，使用独立测试日期字段验证实际 Redis Lua 去重及并发；验证结束仅清理本次创建的测试字段与集合。
