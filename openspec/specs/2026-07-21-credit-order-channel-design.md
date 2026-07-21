# 信贷订单模块 & 三方接口模块 — 设计文档

## 概述

面向农村的普惠金融信贷产品。用户通过 APP 申请信贷，经白名单审批、银行授信、开户、签约、风控、终审、银行签约、支付服务费、放款等流程，最终完成放款。核心对接**中国银行**，未来可扩展多家银行。

**两大核心模块**：

| 模块 | 定位 | 微服务 |
|------|------|--------|
| 订单模块 | 信贷订单全生命周期状态机、用户操作入口、APP 视图 | `order-svc` |
| 三方接口模块 | 可配置化多银行对接、H5 跳转组装、回调解析、渠道路由 | `channel-svc` |

辅助模块：风控模块（`risk-svc`），独立微服务。

---

## 1. 技术选型

| 层面 | 选型 |
|------|------|
| 微服务框架 | Spring Cloud |
| 注册/配置中心 | Consul |
| 网关 | Spring Cloud Gateway |
| 熔断/限流 | Resilience4j |
| 异步消息 | RabbitMQ |
| 数据库 | MySQL（共享实例，Schema 隔离） |
| 缓存 | Caffeine（本地缓存） |

**数据库隔离方案**：

| 微服务 | Schema |
|--------|--------|
| order-svc | `order_db` |
| channel-svc | `channel_db` |
| risk-svc | `risk_db` |

---

## 2. 整体架构

```
┌─────────────────────────────────────────────────────────┐
│                    Gateway (Spring Cloud)                 │
├─────────────────────────────────────────────────────────┤
│                                                          │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐   │
│  │  order-svc   │  │ channel-svc  │  │  risk-svc    │   │
│  │  (订单模块)   │  │ (三方接口模块) │  │  (风控模块)   │   │
│  │              │  │              │  │              │   │
│  │ CQRS 内部分层 │  │ 可配置化驱动   │  │ 规则引擎审批   │   │
│  │ - app-order  │  │ - 渠道路由    │  │              │   │
│  │ - biz-order  │  │ - 模板抽象    │  │              │   │
│  └──────┬───────┘  └──────┬───────┘  └──────┬───────┘   │
│         │                 │                 │            │
│  ┌──────┴─────────────────┴─────────────────┴───────┐    │
│  │                  RabbitMQ                         │    │
│  │  order.events | channel.events | risk.events     │    │
│  └──────┬─────────────────┬──────────────────┬──────┘    │
│         │                 │                  │           │
│  ┌──────┴──────┐  ┌───────┴──────┐  ┌───────┴──────┐    │
│  │   order_db  │  │  channel_db  │  │   risk_db    │    │
│  │   (MySQL)   │  │   (MySQL)    │  │   (MySQL)    │    │
│  └─────────────┘  └──────────────┘  └──────────────┘    │
│                                                          │
│  ┌──────────────────────────────────────────────────┐    │
│  │  Consul (注册/配置)  │  Resilience4j (熔断/限流)   │    │
│  └──────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────┘
```

**微服务职责边界**：

| 服务 | 核心职责 | 不负责 |
|------|---------|--------|
| order-svc | 订单状态机驱动、用户视图组装、操作入口计算 | 银行对接细节、风控判断逻辑 |
| channel-svc | 渠道路由、H5 URL 组装、银行回调解析验签、多银行适配扩展 | 订单业务逻辑、风控决策 |
| risk-svc | 白名单审批、风控审批、终审辅助 | 订单操作、银行接口调用 |

---

## 3. 订单状态机

### 3.1 主状态（12 个）

```
NEW                    新申请（人像比对+活体检测）
PENDING_INFO           待完善资料
PENDING_WHITELIST      白名单审批中
PENDING_CREDIT         待银行授信
PENDING_ACCOUNT        待开户
PENDING_SIGN           待签约
PENDING_RISK           风控审批中
PENDING_FINAL          待终审
PENDING_BANK_SIGN      待签约银行合同
PENDING_PAYMENT        待支付服务费
PENDING_DISBURSE       待放款
DISBURSED              已放款 → SETTLED（账单结清，终态）
```

### 3.2 终止状态（5 个）

```
WHITELIST_REJECTED     银行白名单拒绝
CREDIT_REJECTED        授信拒绝
SIGN_REJECTED          拒绝签署合同
FINAL_REJECTED         终审拒绝
TERMINATED             提前终止授信
```

### 3.3 状态流转图

```
                        ┌──────────────────────────────────────────┐
                        │              终 止 状 态                  │
                        │                                          │
    NEW                 │  PENDING_WHITELIST → WHITELIST_REJECTED  │
     ↓                  │  PENDING_CREDIT   → CREDIT_REJECTED      │
    PENDING_INFO        │  PENDING_SIGN     → SIGN_REJECTED        │
     ↓                  │  PENDING_FINAL    → FINAL_REJECTED       │
    PENDING_WHITELIST ──┤  DISBURSED        → TERMINATED           │
     ↓                  │  DISBURSED        → SETTLED              │
    PENDING_CREDIT      │                                          │
     ↓                  └──────────────────────────────────────────┘
    PENDING_ACCOUNT
     ↓
    PENDING_SIGN
     ↓
    PENDING_RISK
     ↓
    PENDING_FINAL
     ↓
    PENDING_BANK_SIGN
     ↓
    PENDING_PAYMENT
     ↓
    PENDING_DISBURSE
     ↓
    DISBURSED
```

### 3.4 状态转换触发源

| 状态转换 | 触发源 | 说明 |
|---------|--------|------|
| NEW → PENDING_INFO | USER | 人像比对+活体通过 |
| PENDING_INFO → PENDING_WHITELIST | USER | 完善资料提交 |
| PENDING_WHITELIST → PENDING_CREDIT | RISK | 白名单审批通过 |
| PENDING_WHITELIST → WHITELIST_REJECTED | RISK | 白名单拒绝 |
| PENDING_CREDIT → PENDING_ACCOUNT | CHANNEL_CALLBACK | 中行授信通过 |
| PENDING_CREDIT → CREDIT_REJECTED | CHANNEL_CALLBACK | 中行授信拒绝 |
| PENDING_ACCOUNT → PENDING_SIGN | CHANNEL_CALLBACK | 中行开户完成 |
| PENDING_SIGN → PENDING_RISK | USER | 签署完成 |
| PENDING_SIGN → SIGN_REJECTED | USER | 拒绝签署 |
| PENDING_RISK → PENDING_FINAL | RISK | 风控通过 |
| PENDING_RISK → SIGN_REJECTED | RISK | 风控拒绝 |
| PENDING_FINAL → PENDING_BANK_SIGN | SYSTEM | 终审通过 |
| PENDING_FINAL → FINAL_REJECTED | SYSTEM | 终审拒绝 |
| PENDING_BANK_SIGN → PENDING_PAYMENT | CHANNEL_CALLBACK | 中行签约完成 |
| PENDING_PAYMENT → PENDING_DISBURSE | SYSTEM | 服务费支付成功 |
| PENDING_DISBURSE → DISBURSED | SYSTEM | 放款完成 |
| DISBURSED → SETTLED | SYSTEM | 账单结清 |
| DISBURSED → TERMINATED | SYSTEM | 提前终止 |

---

## 4. 三方接口模块

### 4.1 核心设计：配置驱动的多银行抽象

```
                    ┌─────────────────────────────────┐
                    │       channel-routing            │
                    │   (渠道路由 — 暴露给 order-svc)    │
                    │                                  │
                    │  GET /routing/match              │
                    │  入参: {productId, userId, ...}   │
                    │  出参: {channelId, bankCode, ...} │
                    └──────────────┬──────────────────┘
                                   │
                    ┌──────────────┴──────────────────┐
                    │       channel-template           │
                    │   (标准化流程模板)                 │
                    │                                  │
                    │  每个银行实现 5 个标准动作：         │
                    │  ① creditApply()  申请授信        │
                    │  ② openAccount()  二类户开户       │
                    │  ③ signContract() 签约银行合同     │
                    │  ④ drawdown()     支用            │
                    │  ⑤ repay()        还款            │
                    │                                  │
                    │  对外暴露统一切口，bankCode 分发     │
                    └──────────────┬──────────────────┘
                                   │
          ┌────────────────────────┼────────────────────────┐
          │                        │                        │
  ┌───────┴───────┐    ┌───────────┴──────┐    ┌───────────┴──────┐
  │  BOC adapter  │    │  ABC adapter     │    │  ... adapter     │
  │  (中国银行)    │    │  (农业银行-未来)   │    │  (未来银行)       │
  │               │    │                  │    │                  │
  │ H5 URL 组装    │    │                  │    │                  │
  │ 回调签名验签    │    │                  │    │                  │
  │ 请求加解密      │    │                  │    │                  │
  └───────────────┘    └──────────────────┘    └──────────────────┘
```

### 4.2 标准流程模板

每个 bank action 的标准流程：

```
order-svc                    channel-svc                    Bank
    │                            │                          │
    │  POST /channel/credit/apply│                          │
    │  {orderId, productId}      │                          │
    │ ──────────────────────────→│                          │
    │                            │  签名 + 加密 + 组装参数    │
    │  返回: {redirectUrl}        │                          │
    │ ←──────────────────────────│                          │
    │                            │                          │
    │  用户跳转 H5 ──────────────────────────────────────────→│
    │                            │                          │
    │                            │    回调: POST /callback/{bankCode}/{action}
    │                            │    {orderNo, result, sign}│
    │                            │ ←─────────────────────────│
    │                            │                          │
    │                            │  验签 + 解密 + 解析         │
    │                            │                          │
    │       MQ: channel.callback │                          │
    │      {orderId,action,      │                          │
    │       result, channelData} │                          │
    │ ←──────────────────────────│                          │
    │                            │                          │
    │  状态机流转                  │                          │
```

### 4.3 渠道路由策略

- channel-svc 拥有路由规则主数据
- order-svc 通过 `GET /routing/match` 查询（传入 productId、userId 等上下文），或本地缓存热点映射
- 渠道配置变更时，channel-svc 通过 MQ `channel.config.changed` 广播，order-svc 刷新本地 Caffeine 缓存

---

## 5. RabbitMQ 事件设计

### 5.1 Exchange & Queue 拓扑

```
                    ┌───────────────────────────────────┐
                    │        topic: order.events         │
                    └──────────────┬────────────────────┘
                                   │
        ┌──────────────────────────┼──────────────────────────┐
        │                          │                          │
  ┌─────┴─────┐            ┌───────┴──────┐          ┌───────┴──────┐
  │ order.q   │            │ channel.q    │          │  risk.q      │
  └───────────┘            └──────────────┘          └──────────────┘
       消费:                    消费:                     消费:
  - order.*.app.*         - order.biz.credit.apply   - order.biz.whitelist.submit
                            - order.biz.account.open   - order.biz.risk.submit
                            - order.biz.banksign.submit

                    ┌───────────────────────────────────┐
                    │      topic: channel.events         │
                    └──────────────┬────────────────────┘
                                   │
                    ┌──────────────┴──────────────┐
                    │                             │
              ┌─────┴─────┐               ┌───────┴──────┐
              │ order.q   │               │ channel.q    │
              └───────────┘               └──────────────┘
                   消费:                      (自身)
              - channel.callback.*
              - channel.config.changed
```

### 5.2 核心事件

| 事件 | 发布者 | 路由 Key | 消费者 | 负载 |
|------|-------|---------|--------|------|
| 申请授信 | order-svc | `order.biz.credit.apply` | channel-svc | `{orderId, channelId, productId, amount}` |
| 发起开户 | order-svc | `order.biz.account.open` | channel-svc | `{orderId, channelId, creditResult}` |
| 发起签银行合同 | order-svc | `order.biz.banksign.submit` | channel-svc | `{orderId, channelId}` |
| 银行回调结果 | channel-svc | `channel.callback.{action}` | order-svc | `{orderId, action, result, channelData}` |
| 渠道配置变更 | channel-svc | `channel.config.changed` | order-svc | `{changedChannels[]}` |
| 提交白名单审批 | order-svc | `order.biz.whitelist.submit` | risk-svc | `{orderId, userId, productId}` |
| 提交风控审批 | order-svc | `order.biz.risk.submit` | risk-svc | `{orderId, signResult}` |
| 审批结果 | risk-svc | `risk.result.{type}` | order-svc | `{orderId, type, result, reason}` |

### 5.3 可靠性保障

- 所有消息 `persistent` + `mandatory`
- 消费端幂等：通过 `order_id + event_key` 去重
- 死信队列 + 人工告警（银行回调不自动重试）
- 消费失败写入死信，运维人工介入

---

## 6. 数据库设计

### 6.1 order_db — 订单核心

```sql
-- 订单主表（write model）
CREATE TABLE t_order (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no            VARCHAR(32)  NOT NULL UNIQUE COMMENT '订单号',
    user_id             BIGINT       NOT NULL COMMENT '用户ID',
    product_id          BIGINT       NOT NULL COMMENT '信贷产品ID',
    channel_id          BIGINT       NOT NULL COMMENT '渠道ID（银行）',
    
    status              VARCHAR(32)  NOT NULL DEFAULT 'NEW' COMMENT '当前状态',
    sub_status          VARCHAR(32)  COMMENT '子状态',
    
    apply_amount        DECIMAL(18,2) COMMENT '申请金额',
    approved_amount     DECIMAL(18,2) COMMENT '批复金额',
    credit_no           VARCHAR(64)  COMMENT '银行授信编号',
    account_no          VARCHAR(64)  COMMENT '银行二类户账号',
    
    credit_time         DATETIME COMMENT '授信通过时间',
    account_open_time   DATETIME COMMENT '开户完成时间',
    bank_sign_time      DATETIME COMMENT '银行签约时间',
    disburse_time       DATETIME COMMENT '放款时间',
    
    terminal_status     VARCHAR(32)  COMMENT '终态',
    terminal_time       DATETIME COMMENT '终态时间',
    terminal_reason     VARCHAR(512) COMMENT '终态原因',
    
    version             INT NOT NULL DEFAULT 0 COMMENT '乐观锁',
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    INDEX idx_channel (channel_id),
    INDEX idx_product (product_id)
) COMMENT '信贷订单主表';
```

```sql
-- 状态流转日志（审计追溯）
CREATE TABLE t_order_state_log (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    order_no        VARCHAR(32) NOT NULL,
    from_status     VARCHAR(32) COMMENT '变更前状态',
    to_status       VARCHAR(32) NOT NULL COMMENT '变更后状态',
    trigger_source  VARCHAR(32) NOT NULL COMMENT '触发: USER / CHANNEL_CALLBACK / RISK / SYSTEM',
    trigger_detail  JSON COMMENT '触发详情',
    operator        VARCHAR(64) COMMENT '操作人',
    remark          VARCHAR(256),
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    INDEX idx_order_id (order_id),
    INDEX idx_order_no (order_no),
    INDEX idx_created (created_at)
) COMMENT '状态流转日志';
```

```sql
-- 操作日志（C端追溯）
CREATE TABLE t_order_operation_log (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    operation       VARCHAR(32) NOT NULL COMMENT '操作类型',
    request_data    JSON COMMENT '请求参数',
    response_data   JSON COMMENT '响应',
    ip              VARCHAR(64),
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    INDEX idx_order_op (order_id, operation)
) COMMENT '操作日志';
```

```sql
-- 事件幂等去重
CREATE TABLE t_order_event_dedup (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    event_key       VARCHAR(128) NOT NULL COMMENT 'orderId + eventType',
    consumed_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE KEY uk_event_key (event_key)
) COMMENT '事件幂等去重';
```

### 6.2 channel_db — 三方接口配置

```sql
-- 渠道（银行）定义
CREATE TABLE t_channel_config (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    bank_code       VARCHAR(16) NOT NULL UNIQUE COMMENT 'BOC / ABC / ICBC',
    bank_name       VARCHAR(64) NOT NULL COMMENT '银行名称',
    status          TINYINT NOT NULL DEFAULT 1 COMMENT '0-禁用 1-启用',
    priority        INT NOT NULL DEFAULT 0 COMMENT '优先级',
    adapter_class   VARCHAR(256) NOT NULL COMMENT '适配器全类名',
    config_json     JSON NOT NULL COMMENT '银行配置',
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '渠道定义';
```

```sql
-- 路由规则（可配置）
CREATE TABLE t_channel_route_rule (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    channel_id      BIGINT NOT NULL,
    rule_name       VARCHAR(64) NOT NULL COMMENT '规则名称',
    rule_type       VARCHAR(32) NOT NULL COMMENT 'PRODUCT / REGION / AMOUNT_RANGE / USER_TAG',
    rule_expr       JSON NOT NULL COMMENT '规则表达式',
    priority        INT NOT NULL DEFAULT 0 COMMENT '优先级',
    status          TINYINT NOT NULL DEFAULT 1,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    INDEX idx_channel (channel_id),
    INDEX idx_type_priority (rule_type, priority)
) COMMENT '路由规则';
```

```sql
-- 回调日志（对账用）
CREATE TABLE t_channel_callback_log (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    order_no        VARCHAR(32) NOT NULL,
    channel_id      BIGINT NOT NULL,
    action          VARCHAR(32) NOT NULL COMMENT 'CREDIT / ACCOUNT / BANKSIGN / DRAW / REPAY',
    request_body    TEXT COMMENT '原始回调报文',
    response_body   TEXT COMMENT '处理响应',
    sign_status     TINYINT NOT NULL DEFAULT 0 COMMENT '0-未验签 1-通过 2-失败',
    status          TINYINT NOT NULL DEFAULT 0 COMMENT '0-接收 1-成功 2-失败',
    error_msg       VARCHAR(512),
    cost_ms         INT COMMENT '处理耗时ms',
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    INDEX idx_order_action (order_id, action),
    INDEX idx_channel_time (channel_id, created_at)
) COMMENT '银行回调日志';
```

### 6.3 risk_db — 风控

```sql
CREATE TABLE t_risk_decision (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    order_no        VARCHAR(32) NOT NULL,
    decision_type   VARCHAR(32) NOT NULL COMMENT 'WHITELIST / RISK / FINAL',
    result          VARCHAR(16) NOT NULL COMMENT 'PASS / REJECT',
    score           DECIMAL(5,2) COMMENT '风控分数',
    reason          VARCHAR(512),
    rule_hits       JSON COMMENT '命中规则列表',
    decided_by      VARCHAR(64) COMMENT '审批人',
    decided_at      DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '风控决策记录';
```

---

## 7. API 设计

### 7.1 order-svc — APP 端接口

```
GET    /api/v1/orders                         # 用户订单列表（分页）
GET    /api/v1/orders/{orderId}               # 订单详情（含可用操作）
GET    /api/v1/orders/{orderId}/timeline      # 状态流转时间线
POST   /api/v1/orders                         # 创建新申请（进件）
POST   /api/v1/orders/{orderId}/submit-info   # 提交完善资料
POST   /api/v1/orders/{orderId}/sign          # 签署内部合同
POST   /api/v1/orders/{orderId}/reject-sign   # 拒绝签署
POST   /api/v1/orders/{orderId}/pay-fee       # 支付融资服务费
POST   /api/v1/orders/{orderId}/disburse      # 发起支用
POST   /api/v1/orders/{orderId}/repay         # 发起还款
POST   /api/v1/orders/{orderId}/terminate     # 提前终止授信
```

### 7.2 channel-svc — 内部接口

```
GET    /api/v1/channel/routing/match                 # 路由匹配
GET    /api/v1/channel/credit/apply/{orderId}        # 获取授信 H5 URL
GET    /api/v1/channel/account/open/{orderId}        # 获取开户 H5 URL
GET    /api/v1/channel/banksign/submit/{orderId}     # 获取银行签约 H5 URL
GET    /api/v1/channel/drawdown/apply/{orderId}      # 获取支用 H5 URL
GET    /api/v1/channel/repay/apply/{orderId}         # 获取还款 H5 URL
```

### 7.3 channel-svc — 银行回调接口（公网暴露）

```
POST   /api/v1/callback/{bankCode}/{action}
       # e.g. POST /api/v1/callback/BOC/CREDIT
       #       POST /api/v1/callback/BOC/ACCOUNT
       #       POST /api/v1/callback/BOC/BANKSIGN
```

### 7.4 risk-svc — 内部接口

```
POST   /api/v1/risk/evaluate                       # 提交审批
GET    /api/v1/risk/result/{orderId}               # 查询审批结果
```

### 7.5 订单详情响应结构（核心）

```json
{
  "orderId": 12345,
  "orderNo": "RB2026072100001",
  "status": "PENDING_CREDIT",
  "statusLabel": "待银行授信",
  "productName": "惠农贷",
  "bankName": "中国银行",
  "applyAmount": 50000.00,
  "approvedAmount": null,

  "availableActions": [
    {
      "action": "GO_CREDIT",
      "label": "申请授信",
      "type": "H5_REDIRECT",
      "url": "https://channel-svc/api/v1/channel/credit/apply/12345"
    }
  ],

  "timeline": [
    {"status": "NEW", "label": "提交申请", "time": "2026-07-20 10:00:00"},
    {"status": "PENDING_INFO", "label": "资料审核通过", "time": "2026-07-20 15:30:00"},
    {"status": "PENDING_CREDIT", "label": "等待银行授信", "time": "2026-07-21 09:00:00", "active": true}
  ]
}
```

**`availableActions` 由订单模块根据状态机计算**，APP 按 `type` 渲染：
- `H5_REDIRECT` → 跳转银行 H5
- `INTERNAL` → 内部操作
- `VIEW_DETAIL` → 查看详情

---

## 8. 风控流程

风控模块作为独立微服务，在订单流程中有两个介入点：

```
... → 待签约 → [风控审批] → 待终审 → ...
         ↑
    risk-svc 消费 MQ 消息
    审批结果通过 risk.result 事件回写订单状态
```

订单模块不直接耦合风控逻辑，仅通过事件驱动：
1. order-svc 发布 `order.biz.risk.submit` → risk-svc 消费
2. risk-svc 审批完成后发布 `risk.result.RISK` → order-svc 消费 → 驱动状态流转

---

## 9. 非功能需求

| 需求 | 方案 |
|------|------|
| 状态流转一致性 | 乐观锁（version 字段），更新时检查 |
| 银行回调幂等 | `t_order_event_dedup` 唯一索引去重 |
| 消息可靠性 | RabbitMQ 持久化 + 死信队列 + 人工告警 |
| 接口超时 | Resilience4j 熔断，银行 H5 调用不阻塞 |
| 审计追溯 | `t_order_state_log` 完整记录每次状态变更 |
| 渠道配置热刷新 | MQ 广播 + Caffeine 本地缓存刷新 |
| 新增银行 | 新增 adapter 实现类 + 写入 t_channel_config + 配置路由规则 |
```

---

## 10. 扩展点

- **新增银行**：实现 `ChannelAdapter` 接口 → 写入 `t_channel_config` 和 `t_channel_route_rule`
- **新增审批节点**：在状态机中插入新状态 → 添加转换规则 → risk-svc 新增决策类型
- **APP 新操作**：order-svc 在 `availableActions` 中新增按钮定义，无须 APP 发版
- **多渠道分流**：通过路由规则 `t_channel_route_rule` 配置即可，代码零改动
