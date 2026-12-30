# Global Key 探测结果

## 1) secret 现状

- GLOBALAPIKEY 长度：0（不是 37 位，形态不符）
- CLOUDFLAREPAGEANDR2 长度：0，是否含 @：否
- CF_API_TOKEN 是否存在：是（长度 53）

## 2) Global Key：X-Auth-Email + X-Auth-Key

```
缺 KEY 或 MAIL，跳过
```

## 3) 同一 Key 换 Bearer

```
无 KEY
```

## 4) CF_API_TOKEN 对照

```
GET /accounts -> HTTP 200
{"result":[{"id":"c3cb522015549eba0158360d36da472d","name":"zhaoyatao","type":"standard","settings":{"enforce_twofactor":false,"api_access_enabled":null,"access_approval_expiry":null,"abuse_contact_email":null,"oauth_app_access_enabled":true,"enforce_twofactor_read_only":false,"enforce_twofactor_managed_by":null},"legacy_flags":{"enterprise_zone_quota":{"maximum":0,"current":0,"available":0}},"created_on":"2022-04-21T05:41:21.528265Z"}],"result_info":{"page":1,"per_page":5,"total_pages":1,"count":1,"total_count":1},"success":true,"errors":[],"messages":[]}

account：c3cb522015549eba0158360d36da472d
GET /workers/subdomain -> HTTP 200
{
  "result": {
    "subdomain": "zhaoyatao"
  },
  "success": true,
  "errors": [],
  "messages": []
}


GET /workers/scripts -> HTTP 200
{
  "result": [
    {
      "created_on": "2024-06-03T00:11:49.210872Z",
      "modified_on": "2024-06-03T05:56:03.754448Z",
      "id": "cf-worker-ws-dev",
      "tag": "6d0144217ef54fbf80c80bd4c323cdf6",
      "tags": [],
      "deployment_id": "",
      "tail_consumers": null,
      "logpush": false,
      "has_assets": false,
      "has_modules": true,
      "etag": "078530ca7c4a60206edef92e82ce333d7ac853a2af496f1e50d283194604b6e2",
      "handlers": [
        "fetch"
      ],
      "named_handlers": [
        {
          "name": "hashHex_f",
          "handlers": [
            "class"
          ]
        },
        {
          "name": "uuid_validator",
          "handlers": [
            "class"
          ]
        }
      ],
      "last_deployed_from": "dash",
      "compatibility_date": "2023-05-26",
      "usage_model": "standard",
      "routes": null
    },
    {
      "created_on": "2025-11-13T04:51:33.515134Z",
      "modified_on": "2025-11-13T04:52:07.88587Z",
      "id": "d1-template",
      "tag": "d70db39c960541948a525688ce2eb3ba",
      "tags": [],
      "deployment_id": "",
      "tail_consumers": null,
      "logpush": false,
      "observability": {
        "ena

GET /workers/scripts/gproxy/settings -> HTTP 200
{
  "result": {
    "placement": {},
    "compatibility_date": "2024-09-23",
    "compatibility_flags": [],
    "usage_model": "standard",
    "tags": [],
    "tail_consumers": [],
    "logpush": false,
    "annotations": {
      "workers/triggered_by": "version_upload"
    },
    "bindings": [
      {
        "name": "PASSWORD",
        "type": "secret_text"
      },
      {
        "name": "PATH",
        "text": "/gp",
        "type": "plain_text"
      },
      {
        "name": "SKEW_SEC",
        "text": "300",
        "type": "plain_text"
      }
    ]
  },
  "success": true,
  "errors": [],
  "messages": []
}


```