CREATE DATABASE IF NOT EXISTS channel_db DEFAULT CHARSET utf8mb4;
USE channel_db;

CREATE TABLE IF NOT EXISTS t_channel_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    bank_code VARCHAR(16) NOT NULL UNIQUE,
    bank_name VARCHAR(64) NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    priority INT NOT NULL DEFAULT 0,
    adapter_class VARCHAR(256) NOT NULL,
    config_json JSON NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 初始化中国银行渠道（config_json 包含完整的 API 参数，零硬编码）
INSERT INTO t_channel_config (bank_code, bank_name, status, priority, adapter_class, config_json)
VALUES ('BOC', '中国银行', 1, 0, 'com.redbook.channel.adapter.BOCAdapter',
        '{
          "apiBaseUrl": "https://boc.example.com",
          "appId": "redbook-app",
          "merchantNo": "M123456",
          "signType": "RSA",
          "publicKey": "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...",
          "privateKey": "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQ...",
          "actions": {
            "CREDIT": {
              "path": "/h5/credit/apply",
              "method": "GET",
              "paramMapping": {
                "productId": "prodId",
                "amount": "applyAmt"
              }
            },
            "ACCOUNT": {
              "path": "/h5/account/open",
              "method": "GET",
              "paramMapping": {}
            },
            "BANKSIGN": {
              "path": "/h5/contract/sign",
              "method": "GET",
              "paramMapping": {}
            },
            "DRAW": {
              "path": "/h5/loan/drawdown",
              "method": "GET",
              "paramMapping": {}
            },
            "REPAY": {
              "path": "/h5/loan/repay",
              "method": "GET",
              "paramMapping": {}
            }
          },
          "callback": {
            "signHeaderName": "X-Sign",
            "responseFields": {
              "outOrderNo": "orderNo",
              "outOrderId": "orderId",
              "resultCode": "result"
            }
          }
        }');

CREATE TABLE IF NOT EXISTS t_channel_route_rule (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    channel_id BIGINT NOT NULL,
    rule_name VARCHAR(64) NOT NULL,
    rule_type VARCHAR(32) NOT NULL,
    rule_expr JSON NOT NULL,
    priority INT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_channel (channel_id),
    INDEX idx_type_priority (rule_type, priority)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 初始化默认路由规则
INSERT INTO t_channel_route_rule (channel_id, rule_name, rule_type, rule_expr, priority, status)
VALUES (1, '默认路由-中行', 'PRODUCT', '{"productId": "*"}', 0, 1);

CREATE TABLE IF NOT EXISTS t_channel_callback_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    channel_id BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    request_body TEXT,
    response_body TEXT,
    sign_status TINYINT NOT NULL DEFAULT 0,
    status TINYINT NOT NULL DEFAULT 0,
    error_msg VARCHAR(512),
    cost_ms INT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_action (order_id, action),
    INDEX idx_channel_time (channel_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
