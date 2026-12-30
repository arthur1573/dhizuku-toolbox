# KV 与 WS 握手诊断

```
config 键: TIME, HOST, HOSTS, UUID, PATH, 协议类型, 传输协议, gRPC模式, gRPCUserAgent, 跳过证书验证, 启用0RTT, TLS分片, 随机路径, ECH, ECHConfig, SS, Fingerprint, 优选订阅生成, 订阅转换配置, 反代, TG, CF, 完整节点路径, LINK, 加载时间
UUID 字段: '9f496361-f2b7-4bed-8945-4a3a633df2dc'
PATH='/' HOST='edgetunnel-2-dqj.pages.dev' OFF_LOG=None
日志条数: 24
  #18 -> {"TYPE": "Admin_Login", "IP": "183.198.6.151", "ASN": "AS24547 China Mobile Communications Corporation", "CC": "CN Shanghai", "URL": "https://edgetunnel-2-dqj.pages.dev/a
  #19 -> {"TYPE": "Admin_Login", "IP": "183.198.6.151", "ASN": "AS24547 China Mobile Communications Corporation", "CC": "CN Shanghai", "URL": "https://edt2.zhaoyatao.com/admin", "
  #20 -> {"TYPE": "Admin_Login", "IP": "183.198.6.151", "ASN": "AS24547 China Mobile Communications Corporation", "CC": "CN Shanghai", "URL": "https://edt2.zhaoyatao.com/admin", "
  #21 -> {"TYPE": "Admin_Login", "IP": "183.198.6.200", "ASN": "AS24547 China Mobile Communications Corporation", "CC": "CN Shanghai", "URL": "https://edt2.zhaoyatao.com/admin", "
  #22 -> {"TYPE": "Admin_Login", "IP": "183.198.6.206", "ASN": "AS24547 China Mobile Communications Corporation", "CC": "CN Shanghai", "URL": "https://edt2.zhaoyatao.com/admin", "
  #23 -> {"TYPE": "Admin_Login", "IP": "104.28.153.111", "ASN": "AS13335 Cloudflare, Inc.", "CC": "US East Los Angeles", "URL": "https://edgetunnel-2-dqj.pages.dev/admin", "UA": "
WS 握手响应首行: HTTP/1.1 101 Switching Protocols
（握手 101 后即可进入 VLESS 帧，若 200 说明未被识别为 WS）
```
