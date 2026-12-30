# edgetunnel 对照实验结果

- 时间（UTC）：2026-12-30 04:09:11
- 上游：zizifn/edgetunnel src/worker-vless.js
- 部署名：edge-test（compatibility_date 2024-09-23）

## edge-test 的 /diag

```
error code: 1042
```

## gproxy 的 /diag 对照

```
colo: DFW
country: US
asn: 8075
password_set: 是（长度 32）
path: /gp
skew: 300
hmac: ok（32 字节）
handshake_selftest: 通过
fetch example.com: ok: 200
egress_ip: 2a06:98c0:3600::103
doh github.com: 140.82.114.3
connect+opened: 失败: proxy request failed, cannot connect to the specified address. It looks like you might be trying to connect to a HTTP-based service — consider using fetch instead
connect(ip literal): 失败: proxy request failed, cannot connect to the specified address. It looks like you might be trying to connect to a HTTP-based service — consider using fetch instead
```
