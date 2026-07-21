# 信贷订单模块 & 三方接口模块 — 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 构建普惠金融信贷系统的订单微服务和三方接口微服务，实现订单状态机全生命周期管理和中国银行H5对接。

**Architecture:** Spring Cloud 微服务架构，3 个独立服务（order-svc, channel-svc, risk-svc），通过 RabbitMQ 异步通信，MySQL Schema 隔离，Consul 注册发现，Resilience4j 熔断。

**Tech Stack:** Java 17, Spring Boot 3.2, Spring Cloud 2023.0, MyBatis-Plus 3.5, MySQL 8.0, RabbitMQ 3.12, Consul, Resilience4j, Maven 多模块

## Global Constraints

- Java 17+
- Spring Boot 3.2.x, Spring Cloud 2023.0.x
- MyBatis-Plus 3.5.x 作为 ORM
- 所有服务使用 Consul 注册和配置
- 消息持久化 + 消费幂等（order_id + event_key 唯一去重）
- RESTful API 设计，统一 JSON 响应
- 订单状态变更记录完整审计日志

---

## 文件结构

```
puhui-credit/
├── pom.xml                                    # 父 POM，管理依赖版本和子模块
├── puhui-credit-common/                            # 共享模块
│   ├── pom.xml
│   └── src/main/java/com/puhui-credit/common/
│       ├── enums/
│       │   ├── OrderStatus.java               # 订单状态枚举（12 主 + 5 终）
│       │   ├── TriggerSource.java             # 状态触发源枚举
│       │   ├── ChannelAction.java             # 银行动作枚举
│       │   └── DecisionType.java              # 风控决策类型
│       ├── event/
│       │   ├── OrderEvent.java                # 订单事件基类
│       │   ├── CreditApplyEvent.java          # 申请授信事件
│       │   ├── AccountOpenEvent.java          # 开户事件
│       │   ├── BankSignEvent.java             # 银行签约事件
│       │   ├── ChannelCallbackEvent.java      # 银行回调事件
│       │   ├── ChannelConfigChangedEvent.java # 渠道配置变更事件
│       │   └── RiskDecisionEvent.java         # 风控决策事件
│       ├── dto/
│       │   ├── ApiResponse.java               # 统一响应
│       │   ├── OrderDetailDTO.java            # 订单详情 DTO
│       │   ├── AvailableActionDTO.java        # 可用操作 DTO
│       │   ├── TimelineEntryDTO.java          # 时间线条目 DTO
│       │   └── RouteMatchRequest.java         # 路由匹配请求
│       └── exception/
│           ├── BizException.java              # 业务异常
│           └── ErrorCode.java                 # 错误码枚举
├── puhui-credit-order-svc/                         # 订单服务
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/puhui-credit/order/
│       │   ├── OrderApplication.java          # Spring Boot 启动类
│       │   ├── domain/
│       │   │   ├── Order.java                 # 订单聚合根
│       │   │   ├── OrderStateMachine.java     # 订单状态机
│       │   │   └── OrderRepository.java       # 订单仓储接口
│       │   ├── application/
│       │   │   ├── OrderApplicationService.java  # 订单应用服务
│       │   │   └── OrderEventPublisher.java      # 订单事件发布器
│       │   ├── infrastructure/
│       │   │   ├── mapper/
│       │   │   │   ├── OrderMapper.java           # t_order MyBatis 映射
│       │   │   │   ├── OrderStateLogMapper.java   # t_order_state_log 映射
│       │   │   │   └── OrderEventDedupMapper.java # t_order_event_dedup 映射
│       │   │   ├── repository/
│       │   │   │   └── OrderRepositoryImpl.java   # 仓储实现
│       │   │   ├── mq/
│       │   │   │   ├── RabbitMQConfig.java        # MQ 配置
│       │   │   │   └── ChannelCallbackConsumer.java # 银行回调消费者
│       │   │   └── config/
│       │   │       └── CacheConfig.java           # Caffeine 缓存配置
│       │   └── interfaces/
│       │       └── rest/
│       │           ├── OrderController.java       # APP 端订单接口
│       │           └── OrderAssembler.java        # DTO 组装器
│       └── resources/
│           ├── application.yml
│           └── db/
│               └── schema.sql                     # order_db DDL
├── puhui-credit-channel-svc/                       # 三方接口服务
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/puhui-credit/channel/
│       │   ├── ChannelApplication.java        # Spring Boot 启动类
│       │   ├── domain/
│       │   │   ├── ChannelConfig.java          # 渠道配置实体
│       │   │   ├── ChannelRouteRule.java       # 路由规则实体
│       │   │   ├── ChannelCallbackLog.java     # 回调日志实体
│       │   │   └── ChannelAdapter.java         # 渠道适配器接口
│       │   ├── adapter/
│       │   │   └── BOCAdapter.java             # 中国银行适配器
│       │   ├── routing/
│       │   │   ├── RouteMatcher.java           # 路由匹配器
│       │   │   └── RouteCacheManager.java      # 路由缓存管理
│       │   ├── infrastructure/
│       │   │   ├── mapper/
│       │   │   │   ├── ChannelConfigMapper.java
│       │   │   │   ├── ChannelRouteRuleMapper.java
│       │   │   │   └── ChannelCallbackLogMapper.java
│       │   │   ├── mq/
│       │   │   │   ├── RabbitMQConfig.java
│       │   │   │   └── OrderEventConsumer.java     # 订单事件消费者
│       │   │   └── sign/
│       │   │       └── SignService.java           # 签名/验签服务
│       │   └── interfaces/
│       │       └── rest/
│       │           ├── ChannelController.java      # H5 URL 生成接口
│       │           └── CallbackController.java     # 银行回调接口
│       └── resources/
│           ├── application.yml
│           └── db/
│               └── schema.sql                     # channel_db DDL
├── puhui-credit-risk-svc/                          # 风控服务（骨架）
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/puhui-credit/risk/
│       │   ├── RiskApplication.java
│       │   ├── domain/
│       │   │   └── RiskDecision.java
│       │   ├── infrastructure/
│       │   │   └── mapper/
│       │   │       └── RiskDecisionMapper.java
│       │   └── interfaces/
│       │       └── rest/
│       │           └── RiskController.java
│       └── resources/
│           ├── application.yml
│           └── db/
│               └── schema.sql                     # risk_db DDL
└── docker-compose.yml                         # 本地开发基础设施
```

---

### Task 1: 项目脚手架 — Maven 父 POM 和多模块结构

**Files:**
- Create: `pom.xml`
- Create: `puhui-credit-common/pom.xml`
- Create: `puhui-credit-order-svc/pom.xml`
- Create: `puhui-credit-channel-svc/pom.xml`
- Create: `puhui-credit-risk-svc/pom.xml`

**Interfaces:**
- Produces: 父 POM 定义版本号、依赖管理；子模块声明依赖

- [ ] **Step 1: 创建父 POM**

`pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.puhui</groupId>
    <artifactId>puhui-credit</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>
    <name>puhui-credit</name>
    <description>普惠金融信贷系统</description>

    <modules>
        <module>puhui-credit-common</module>
        <module>puhui-credit-order-svc</module>
        <module>puhui-credit-channel-svc</module>
        <module>puhui-credit-risk-svc</module>
    </modules>

    <properties>
        <java.version>17</java.version>
        <spring-boot.version>3.2.5</spring-boot.version>
        <spring-cloud.version>2023.0.1</spring-cloud.version>
        <mybatis-plus.version>3.5.6</mybatis-plus.version>
        <mysql.version>8.3.0</mysql.version>
        <caffeine.version>3.1.8</caffeine.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-dependencies</artifactId>
                <version>${spring-boot.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>com.baomidou</groupId>
                <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
                <version>${mybatis-plus.version}</version>
            </dependency>
            <dependency>
                <groupId>com.mysql</groupId>
                <artifactId>mysql-connector-j</artifactId>
                <version>${mysql.version}</version>
            </dependency>
            <dependency>
                <groupId>com.github.ben-manes.caffeine</groupId>
                <artifactId>caffeine</artifactId>
                <version>${caffeine.version}</version>
            </dependency>
            <dependency>
                <groupId>com.puhui</groupId>
                <artifactId>puhui-credit-common</artifactId>
                <version>${project.version}</version>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <version>${spring-boot.version}</version>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2: 创建子模块 POM（4 个）**

`puhui-credit-common/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.puhui</groupId>
        <artifactId>puhui-credit</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <artifactId>puhui-credit-common</artifactId>
    <name>puhui-credit-common</name>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>com.fasterxml.jackson.core</groupId>
            <artifactId>jackson-databind</artifactId>
        </dependency>
    </dependencies>
</project>
```

`puhui-credit-order-svc/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.puhui</groupId>
        <artifactId>puhui-credit</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <artifactId>puhui-credit-order-svc</artifactId>
    <name>puhui-credit-order-svc</name>

    <dependencies>
        <dependency>
            <groupId>com.puhui</groupId>
            <artifactId>puhui-credit-common</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-consul-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-amqp</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
        </dependency>
        <dependency>
            <groupId>com.github.ben-manes.caffeine</groupId>
            <artifactId>caffeine</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

`puhui-credit-channel-svc/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.puhui</groupId>
        <artifactId>puhui-credit</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <artifactId>puhui-credit-channel-svc</artifactId>
    <name>puhui-credit-channel-svc</name>

    <dependencies>
        <dependency>
            <groupId>com.puhui</groupId>
            <artifactId>puhui-credit-common</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-consul-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-amqp</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

`puhui-credit-risk-svc/pom.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>com.puhui</groupId>
        <artifactId>puhui-credit</artifactId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <artifactId>puhui-credit-risk-svc</artifactId>
    <name>puhui-credit-risk-svc</name>

    <dependencies>
        <dependency>
            <groupId>com.puhui</groupId>
            <artifactId>puhui-credit-common</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-consul-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-amqp</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>com.mysql</groupId>
            <artifactId>mysql-connector-j</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 3: 验证 Maven 编译**

```bash
mvn clean compile -pl puhui-credit-common
```

Expected: BUILD SUCCESS

- [ ] **Step 4: Commit**

```bash
git add pom.xml puhui-credit-common/pom.xml puhui-credit-order-svc/pom.xml puhui-credit-channel-svc/pom.xml puhui-credit-risk-svc/pom.xml
git commit -m "chore: Maven 多模块项目脚手架"
```

---

### Task 2: 公共模块 — 枚举和事件定义

**Files:**
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/enums/OrderStatus.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/enums/TriggerSource.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/enums/ChannelAction.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/enums/DecisionType.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/enums/DecisionResult.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/dto/ApiResponse.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/dto/OrderDetailDTO.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/dto/AvailableActionDTO.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/dto/TimelineEntryDTO.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/dto/RouteMatchRequest.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/OrderEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/CreditApplyEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/AccountOpenEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/BankSignEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/ChannelCallbackEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/ChannelConfigChangedEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/WhitelistSubmitEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/RiskSubmitEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/event/RiskDecisionEvent.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/exception/BizException.java`
- Create: `puhui-credit-common/src/main/java/com/puhui-credit/common/exception/ErrorCode.java`

**Interfaces:**
- Produces: `OrderStatus` 枚举（12 主状态 + 5 终态）、`TriggerSource` 枚举（USER/CHANNEL_CALLBACK/RISK/SYSTEM）、`ChannelAction` 枚举（CREDIT/ACCOUNT/BANKSIGN/DRAW/REPAY）、事件类（order-svc 和 channel-svc 共用）、DTO 类、统一响应和异常类

- [ ] **Step 1: 创建 OrderStatus 枚举**

`puhui-credit-common/src/main/java/com/puhui-credit/common/enums/OrderStatus.java`:

```java
package com.puhui.common.enums;

public enum OrderStatus {

    // 主状态（正向流程）
    NEW("NEW", "新申请"),
    PENDING_INFO("PENDING_INFO", "待完善资料"),
    PENDING_WHITELIST("PENDING_WHITELIST", "白名单审批中"),
    PENDING_CREDIT("PENDING_CREDIT", "待银行授信"),
    PENDING_ACCOUNT("PENDING_ACCOUNT", "待开户"),
    PENDING_SIGN("PENDING_SIGN", "待签约"),
    PENDING_RISK("PENDING_RISK", "风控审批中"),
    PENDING_FINAL("PENDING_FINAL", "待终审"),
    PENDING_BANK_SIGN("PENDING_BANK_SIGN", "待签约银行合同"),
    PENDING_PAYMENT("PENDING_PAYMENT", "待支付服务费"),
    PENDING_DISBURSE("PENDING_DISBURSE", "待放款"),
    DISBURSED("DISBURSED", "已放款"),

    // 终态
    WHITELIST_REJECTED("WHITELIST_REJECTED", "银行白名单拒绝"),
    CREDIT_REJECTED("CREDIT_REJECTED", "授信拒绝"),
    SIGN_REJECTED("SIGN_REJECTED", "拒绝签署合同"),
    FINAL_REJECTED("FINAL_REJECTED", "终审拒绝"),
    TERMINATED("TERMINATED", "提前终止授信"),
    SETTLED("SETTLED", "账单已结清");

    private final String code;
    private final String label;

    OrderStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() { return code; }
    public String getLabel() { return label; }

    public boolean isTerminal() {
        return this == WHITELIST_REJECTED
            || this == CREDIT_REJECTED
            || this == SIGN_REJECTED
            || this == FINAL_REJECTED
            || this == TERMINATED
            || this == SETTLED;
    }
}
```

- [ ] **Step 2: 创建 TriggerSource 枚举**

`puhui-credit-common/src/main/java/com/puhui-credit/common/enums/TriggerSource.java`:

```java
package com.puhui.common.enums;

public enum TriggerSource {
    USER("USER", "用户操作"),
    CHANNEL_CALLBACK("CHANNEL_CALLBACK", "银行回调"),
    RISK("RISK", "风控结果"),
    SYSTEM("SYSTEM", "系统内部");
    
    private final String code;
    private final String label;
    
    TriggerSource(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
```

- [ ] **Step 3: 创建 ChannelAction 枚举**

`puhui-credit-common/src/main/java/com/puhui-credit/common/enums/ChannelAction.java`:

```java
package com.puhui.common.enums;

public enum ChannelAction {
    CREDIT("CREDIT", "申请授信"),
    ACCOUNT("ACCOUNT", "开户"),
    BANKSIGN("BANKSIGN", "签约银行合同"),
    DRAW("DRAW", "支用"),
    REPAY("REPAY", "还款");

    private final String code;
    private final String label;

    ChannelAction(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
```

- [ ] **Step 4: 创建 DecisionType 和 DecisionResult 枚举**

`puhui-credit-common/src/main/java/com/puhui-credit/common/enums/DecisionType.java`:

```java
package com.puhui.common.enums;

public enum DecisionType {
    WHITELIST("WHITELIST", "白名单审批"),
    RISK("RISK", "风控审批"),
    FINAL("FINAL", "终审");
    
    private final String code;
    private final String label;
    
    DecisionType(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/enums/DecisionResult.java`:

```java
package com.puhui.common.enums;

public enum DecisionResult {
    PASS("PASS", "通过"),
    REJECT("REJECT", "拒绝");

    private final String code;
    private final String label;
    
    DecisionResult(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
```

- [ ] **Step 5: 创建统一响应类 ApiResponse**

`puhui-credit-common/src/main/java/com/puhui-credit/common/dto/ApiResponse.java`:

```java
package com.puhui.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {
    private int code;
    private String message;
    private T data;

    private ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
    public T getData() { return data; }
}
```

- [ ] **Step 6: 创建 DTO 类**

`puhui-credit-common/src/main/java/com/puhui-credit/common/dto/AvailableActionDTO.java`:

```java
package com.puhui.common.dto;

public class AvailableActionDTO {
    private String action;
    private String label;
    private String type; // H5_REDIRECT, INTERNAL, VIEW_DETAIL
    private String url;

    public AvailableActionDTO() {}
    public AvailableActionDTO(String action, String label, String type, String url) {
        this.action = action; this.label = label; this.type = type; this.url = url;
    }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/dto/TimelineEntryDTO.java`:

```java
package com.puhui.common.dto;

import java.time.LocalDateTime;

public class TimelineEntryDTO {
    private String status;
    private String label;
    private LocalDateTime time;
    private boolean active;

    public TimelineEntryDTO() {}
    public TimelineEntryDTO(String status, String label, LocalDateTime time, boolean active) {
        this.status = status; this.label = label; this.time = time; this.active = active;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public LocalDateTime getTime() { return time; }
    public void setTime(LocalDateTime time) { this.time = time; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/dto/OrderDetailDTO.java`:

```java
package com.puhui.common.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderDetailDTO {
    private Long orderId;
    private String orderNo;
    private String status;
    private String statusLabel;
    private String productName;
    private String bankName;
    private BigDecimal applyAmount;
    private BigDecimal approvedAmount;
    private List<AvailableActionDTO> availableActions;
    private List<TimelineEntryDTO> timeline;

    // Getters and Setters
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public BigDecimal getApplyAmount() { return applyAmount; }
    public void setApplyAmount(BigDecimal applyAmount) { this.applyAmount = applyAmount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public List<AvailableActionDTO> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<AvailableActionDTO> availableActions) { this.availableActions = availableActions; }
    public List<TimelineEntryDTO> getTimeline() { return timeline; }
    public void setTimeline(List<TimelineEntryDTO> timeline) { this.timeline = timeline; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/dto/RouteMatchRequest.java`:

```java
package com.puhui.common.dto;

import java.math.BigDecimal;

public class RouteMatchRequest {
    private Long productId;
    private Long userId;
    private BigDecimal amount;

    public RouteMatchRequest() {}
    public RouteMatchRequest(Long productId, Long userId, BigDecimal amount) {
        this.productId = productId; this.userId = userId; this.amount = amount;
    }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
```

- [ ] **Step 7: 创建事件类**

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/OrderEvent.java`:

```java
package com.puhui.common.event;

import java.io.Serializable;
import java.time.LocalDateTime;

public abstract class OrderEvent implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String eventId;
    private Long orderId;
    private String orderNo;
    private LocalDateTime timestamp;

    public OrderEvent() { this.timestamp = LocalDateTime.now(); }
    
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public abstract String getRoutingKey();
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/CreditApplyEvent.java`:

```java
package com.puhui.common.event;

import java.math.BigDecimal;

public class CreditApplyEvent extends OrderEvent {
    private Long channelId;
    private Long productId;
    private BigDecimal amount;

    @Override
    public String getRoutingKey() { return "order.biz.credit.apply"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/AccountOpenEvent.java`:

```java
package com.puhui.common.event;

public class AccountOpenEvent extends OrderEvent {
    private Long channelId;
    private String creditResult;

    @Override
    public String getRoutingKey() { return "order.biz.account.open"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getCreditResult() { return creditResult; }
    public void setCreditResult(String creditResult) { this.creditResult = creditResult; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/BankSignEvent.java`:

```java
package com.puhui.common.event;

public class BankSignEvent extends OrderEvent {
    private Long channelId;

    @Override
    public String getRoutingKey() { return "order.biz.banksign.submit"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/ChannelCallbackEvent.java`:

```java
package com.puhui.common.event;

public class ChannelCallbackEvent extends OrderEvent {
    private String action;
    private String result;
    private String channelData;

    @Override
    public String getRoutingKey() { return "channel.callback." + action; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getChannelData() { return channelData; }
    public void setChannelData(String channelData) { this.channelData = channelData; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/ChannelConfigChangedEvent.java`:

```java
package com.puhui.common.event;

import java.io.Serializable;
import java.util.List;

public class ChannelConfigChangedEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<Long> changedChannelIds;

    public String getRoutingKey() { return "channel.config.changed"; }

    public List<Long> getChangedChannelIds() { return changedChannelIds; }
    public void setChangedChannelIds(List<Long> changedChannelIds) { this.changedChannelIds = changedChannelIds; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/WhitelistSubmitEvent.java`:

```java
package com.puhui.common.event;

public class WhitelistSubmitEvent extends OrderEvent {
    private Long userId;
    private Long productId;

    @Override
    public String getRoutingKey() { return "order.biz.whitelist.submit"; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/RiskSubmitEvent.java`:

```java
package com.puhui.common.event;

public class RiskSubmitEvent extends OrderEvent {
    private String signResult;

    @Override
    public String getRoutingKey() { return "order.biz.risk.submit"; }

    public String getSignResult() { return signResult; }
    public void setSignResult(String signResult) { this.signResult = signResult; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/event/RiskDecisionEvent.java`:

```java
package com.puhui.common.event;

import java.io.Serializable;

public class RiskDecisionEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long orderId;
    private String orderNo;
    private String type;
    private String result;
    private String reason;

    public String getRoutingKey() { return "risk.result." + type; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
```

- [ ] **Step 8: 创建异常类**

`puhui-credit-common/src/main/java/com/puhui-credit/common/exception/ErrorCode.java`:

```java
package com.puhui.common.exception;

public enum ErrorCode {
    ORDER_NOT_FOUND(10001, "订单不存在"),
    INVALID_STATUS_TRANSITION(10002, "非法的状态流转"),
    DUPLICATE_EVENT(10003, "重复事件"),
    CHANNEL_CONFIG_NOT_FOUND(20001, "渠道配置未找到"),
    ROUTE_NOT_MATCHED(20002, "渠道路由未匹配"),
    CALLBACK_SIGN_FAILED(20003, "回调签名验证失败"),
    RISK_DECISION_FAILED(30001, "风控决策失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) { this.code = code; this.message = message; }
    public int getCode() { return code; }
    public String getMessage() { return message; }
}
```

`puhui-credit-common/src/main/java/com/puhui-credit/common/exception/BizException.java`:

```java
package com.puhui.common.exception;

public class BizException extends RuntimeException {
    private final int code;
    
    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }
    
    public BizException(ErrorCode errorCode, String detail) {
        super(errorCode.getMessage() + ": " + detail);
        this.code = errorCode.getCode();
    }
    
    public int getCode() { return code; }
}
```

- [ ] **Step 9: 验证编译**

```bash
mvn clean compile -pl puhui-credit-common
```

Expected: BUILD SUCCESS

- [ ] **Step 10: Commit**

```bash
git add puhui-credit-common/
git commit -m "feat: 公共模块 — 枚举、事件、DTO、异常定义"
```

---

### Task 3: 订单服务 — 领域模型和状态机

**Files:**
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/OrderApplication.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/Order.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/OrderStateMachine.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/OrderRepository.java`

**Interfaces:**
- Consumes: `OrderStatus`, `TriggerSource` (from Task 2)
- Produces: `Order` 聚合根（字段映射 t_order 表）、`OrderStateMachine.transition(Order, OrderStatus, TriggerSource)` 返回新状态或抛异常、`OrderRepository` 接口（findById, save, updateStatus）

- [ ] **Step 1: 创建启动类**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/OrderApplication.java`:

```java
package com.puhui.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class OrderApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
```

- [ ] **Step 2: 创建 Order 聚合根**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/Order.java`:

```java
package com.puhui.order.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("t_order")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long productId;
    private Long channelId;

    private String status;
    private String subStatus;

    private BigDecimal applyAmount;
    private BigDecimal approvedAmount;
    private String creditNo;
    private String accountNo;

    private LocalDateTime creditTime;
    private LocalDateTime accountOpenTime;
    private LocalDateTime bankSignTime;
    private LocalDateTime disburseTime;

    private String terminalStatus;
    private LocalDateTime terminalTime;
    private String terminalReason;

    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // -- domain methods --

    public void changeStatus(String newStatus) {
        this.status = newStatus;
    }

    public void terminate(String terminalStatus, String reason) {
        this.terminalStatus = terminalStatus;
        this.terminalReason = reason;
        this.terminalTime = LocalDateTime.now();
    }

    public boolean isTerminal() {
        return terminalStatus != null;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubStatus() { return subStatus; }
    public void setSubStatus(String subStatus) { this.subStatus = subStatus; }
    public BigDecimal getApplyAmount() { return applyAmount; }
    public void setApplyAmount(BigDecimal applyAmount) { this.applyAmount = applyAmount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public String getCreditNo() { return creditNo; }
    public void setCreditNo(String creditNo) { this.creditNo = creditNo; }
    public String getAccountNo() { return accountNo; }
    public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
    public LocalDateTime getCreditTime() { return creditTime; }
    public void setCreditTime(LocalDateTime creditTime) { this.creditTime = creditTime; }
    public LocalDateTime getAccountOpenTime() { return accountOpenTime; }
    public void setAccountOpenTime(LocalDateTime accountOpenTime) { this.accountOpenTime = accountOpenTime; }
    public LocalDateTime getBankSignTime() { return bankSignTime; }
    public void setBankSignTime(LocalDateTime bankSignTime) { this.bankSignTime = bankSignTime; }
    public LocalDateTime getDisburseTime() { return disburseTime; }
    public void setDisburseTime(LocalDateTime disburseTime) { this.disburseTime = disburseTime; }
    public String getTerminalStatus() { return terminalStatus; }
    public void setTerminalStatus(String terminalStatus) { this.terminalStatus = terminalStatus; }
    public LocalDateTime getTerminalTime() { return terminalTime; }
    public void setTerminalTime(LocalDateTime terminalTime) { this.terminalTime = terminalTime; }
    public String getTerminalReason() { return terminalReason; }
    public void setTerminalReason(String terminalReason) { this.terminalReason = terminalReason; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
```

- [ ] **Step 3: 创建 OrderStateMachine**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/OrderStateMachine.java`:

```java
package com.puhui.order.domain;

import com.puhui.common.enums.OrderStatus;
import com.puhui.common.enums.TriggerSource;
import com.puhui.common.exception.BizException;
import com.puhui.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.ofEntries(
        // 正向流程
        entry(OrderStatus.NEW,             Set.of(OrderStatus.PENDING_INFO)),
        entry(OrderStatus.PENDING_INFO,    Set.of(OrderStatus.PENDING_WHITELIST)),
        entry(OrderStatus.PENDING_WHITELIST, Set.of(OrderStatus.PENDING_CREDIT, OrderStatus.WHITELIST_REJECTED)),
        entry(OrderStatus.PENDING_CREDIT,  Set.of(OrderStatus.PENDING_ACCOUNT, OrderStatus.CREDIT_REJECTED)),
        entry(OrderStatus.PENDING_ACCOUNT, Set.of(OrderStatus.PENDING_SIGN)),
        entry(OrderStatus.PENDING_SIGN,    Set.of(OrderStatus.PENDING_RISK, OrderStatus.SIGN_REJECTED)),
        entry(OrderStatus.PENDING_RISK,    Set.of(OrderStatus.PENDING_FINAL, OrderStatus.SIGN_REJECTED)),
        entry(OrderStatus.PENDING_FINAL,   Set.of(OrderStatus.PENDING_BANK_SIGN, OrderStatus.FINAL_REJECTED)),
        entry(OrderStatus.PENDING_BANK_SIGN, Set.of(OrderStatus.PENDING_PAYMENT)),
        entry(OrderStatus.PENDING_PAYMENT, Set.of(OrderStatus.PENDING_DISBURSE)),
        entry(OrderStatus.PENDING_DISBURSE, Set.of(OrderStatus.DISBURSED)),
        entry(OrderStatus.DISBURSED,       Set.of(OrderStatus.SETTLED, OrderStatus.TERMINATED))
    );

    public void transition(Order order, OrderStatus targetStatus, TriggerSource source) {
        OrderStatus current = OrderStatus.valueOf(order.getStatus());
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.get(current);

        if (allowed == null || !allowed.contains(targetStatus)) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                String.format("%s -> %s (source: %s)", current, targetStatus, source));
        }

        String oldStatus = order.getStatus();
        order.changeStatus(targetStatus.getCode());

        if (targetStatus.isTerminal()) {
            order.terminate(targetStatus.getCode(), "trigger by " + source.getCode());
        }
    }

    // helper
    private static Map.Entry<OrderStatus, Set<OrderStatus>> entry(OrderStatus k, Set<OrderStatus> v) {
        return Map.entry(k, v);
    }
}
```

- [ ] **Step 4: 创建 OrderRepository 接口**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/domain/OrderRepository.java`:

```java
package com.puhui.order.domain;

import java.util.Optional;

public interface OrderRepository {
    Optional<Order> findById(Long id);
    Optional<Order> findByOrderNo(String orderNo);
    void save(Order order);
    void updateStatus(Order order, String fromStatus);
}
```

- [ ] **Step 5: 验证编译**

```bash
mvn clean compile -pl puhui-credit-order-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 6: Commit**

```bash
git add puhui-credit-order-svc/src/main/java/com/puhui-credit/order/
git commit -m "feat: 订单服务 — 领域模型和状态机"
```

---

### Task 4: 订单服务 — 基础设施层（MyBatis、MQ、缓存）

**Files:**
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderMapper.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderStateLogMapper.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderEventDedupMapper.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/repository/OrderRepositoryImpl.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mq/RabbitMQConfig.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mq/ChannelCallbackConsumer.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/config/CacheConfig.java`

**Interfaces:**
- Consumes: `Order`, `OrderRepository`, `OrderStateMachine` (Task 3), `OrderStatus`, `ChannelCallbackEvent`, `RiskDecisionEvent` (Task 2)
- Produces: MyBatis-Plus Mapper 实现 CRUD、Repository 实现、RabbitMQ 配置和消费者、Caffeine 缓存配置

- [ ] **Step 1: 创建 MyBatis Mapper**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderMapper.java`:

```java
package com.puhui.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.puhui.order.domain.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    @Update("UPDATE t_order SET status = #{newStatus}, version = version + 1 " +
            "WHERE id = #{orderId} AND status = #{fromStatus}")
    int updateStatus(@Param("orderId") Long orderId,
                      @Param("fromStatus") String fromStatus,
                      @Param("newStatus") String newStatus);
}
```

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderStateLogMapper.java`:

```java
package com.puhui.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import java.time.LocalDateTime;

@Mapper
public interface OrderStateLogMapper extends BaseMapper<OrderStateLog> {

    @Insert("INSERT INTO t_order_state_log (order_id, order_no, from_status, to_status, trigger_source, trigger_detail, operator, created_at) " +
            "VALUES (#{orderId}, #{orderNo}, #{fromStatus}, #{toStatus}, #{triggerSource}, #{triggerDetail}, #{operator}, #{createdAt})")
    void insertLog(@Param("orderId") Long orderId,
                   @Param("orderNo") String orderNo,
                   @Param("fromStatus") String fromStatus,
                   @Param("toStatus") String toStatus,
                   @Param("triggerSource") String triggerSource,
                   @Param("triggerDetail") String triggerDetail,
                   @Param("operator") String operator,
                   @Param("createdAt") LocalDateTime createdAt);

    // inline entity — used only here
    class OrderStateLog {
        private Long id;
        private Long orderId;
        private String orderNo;
        private String fromStatus;
        private String toStatus;
        private String triggerSource;
        private String triggerDetail;
        private String operator;
        private LocalDateTime createdAt;
    }
}
```

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mapper/OrderEventDedupMapper.java`:

```java
package com.puhui.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderEventDedupMapper extends BaseMapper<OrderEventDedup> {

    @Insert("INSERT IGNORE INTO t_order_event_dedup (order_id, event_key, consumed_at) " +
            "VALUES (#{orderId}, #{eventKey}, NOW())")
    int insertIgnore(@Param("orderId") Long orderId, @Param("eventKey") String eventKey);

    // inline entity
    class OrderEventDedup {
        private Long id;
        private Long orderId;
        private String eventKey;
        private java.time.LocalDateTime consumedAt;
    }
}
```

- [ ] **Step 2: 创建 OrderRepositoryImpl**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/repository/OrderRepositoryImpl.java`:

```java
package com.puhui.order.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.puhui.order.domain.Order;
import com.puhui.order.domain.OrderRepository;
import com.puhui.order.infrastructure.mapper.OrderMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class OrderRepositoryImpl implements OrderRepository {

    private final OrderMapper orderMapper;

    public OrderRepositoryImpl(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    @Override
    public Optional<Order> findById(Long id) {
        return Optional.ofNullable(orderMapper.selectById(id));
    }

    @Override
    public Optional<Order> findByOrderNo(String orderNo) {
        return Optional.ofNullable(
            orderMapper.selectOne(new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo))
        );
    }

    @Override
    public void save(Order order) {
        if (order.getId() == null) {
            orderMapper.insert(order);
        } else {
            orderMapper.updateById(order);
        }
    }

    @Override
    public void updateStatus(Order order, String fromStatus) {
        int rows = orderMapper.updateStatus(order.getId(), fromStatus, order.getStatus());
        if (rows == 0) {
            throw new RuntimeException("Status update conflict, order may have been modified: " + order.getId());
        }
    }
}
```

- [ ] **Step 3: 创建 RabbitMQ 配置**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mq/RabbitMQConfig.java`:

```java
package com.puhui.order.infrastructure.mq;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String ORDER_EXCHANGE = "order.events";
    public static final String CHANNEL_EXCHANGE = "channel.events";
    public static final String RISK_EXCHANGE = "risk.events";

    public static final String ORDER_QUEUE = "order.q";
    public static final String CHANNEL_QUEUE = "channel.q";
    public static final String RISK_QUEUE = "risk.q";

    public static final String ORDER_DLQ = "order.q.dlq";
    public static final String DLX = "dead.letter.exchange";

    // Dead Letter Exchange
    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange(DLX);
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(ORDER_DLQ).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with("order.q");
    }

    // Business Exchanges
    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(ORDER_EXCHANGE);
    }

    @Bean
    public TopicExchange channelExchange() {
        return new TopicExchange(CHANNEL_EXCHANGE);
    }

    @Bean
    public TopicExchange riskExchange() {
        return new TopicExchange(RISK_EXCHANGE);
    }

    // Order Queue (消费 channel.callback.* 和 channel.config.changed 和 risk.result.*)
    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(ORDER_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", "order.q")
                .build();
    }

    @Bean
    public Binding orderQueueToChannel() {
        return BindingBuilder.bind(orderQueue()).to(channelExchange()).with("channel.callback.*");
    }

    @Bean
    public Binding orderQueueToChannelConfig() {
        return BindingBuilder.bind(orderQueue()).to(channelExchange()).with("channel.config.changed");
    }

    @Bean
    public Binding orderQueueToRisk() {
        return BindingBuilder.bind(orderQueue()).to(riskExchange()).with("risk.result.*");
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}
```

- [ ] **Step 4: 创建 ChannelCallbackConsumer**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/mq/ChannelCallbackConsumer.java`:

```java
package com.puhui.order.infrastructure.mq;

import com.puhui.common.enums.OrderStatus;
import com.puhui.common.enums.TriggerSource;
import com.puhui.common.event.ChannelCallbackEvent;
import com.puhui.common.event.RiskDecisionEvent;
import com.puhui.order.application.OrderApplicationService;
import com.puhui.order.domain.Order;
import com.puhui.order.domain.OrderRepository;
import com.puhui.order.infrastructure.mapper.OrderEventDedupMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ChannelCallbackConsumer {

    private static final Logger log = LoggerFactory.getLogger(ChannelCallbackConsumer.class);

    private final OrderApplicationService orderApplicationService;
    private final OrderRepository orderRepository;
    private final OrderEventDedupMapper dedupMapper;

    public ChannelCallbackConsumer(OrderApplicationService orderApplicationService,
                                   OrderRepository orderRepository,
                                   OrderEventDedupMapper dedupMapper) {
        this.orderApplicationService = orderApplicationService;
        this.orderRepository = orderRepository;
        this.dedupMapper = dedupMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void onChannelCallback(ChannelCallbackEvent event) {
        // 幂等去重
        String eventKey = event.getOrderId() + "_" + event.getRoutingKey();
        int inserted = dedupMapper.insertIgnore(event.getOrderId(), eventKey);
        if (inserted == 0) {
            log.warn("Duplicate event ignored: {}", eventKey);
            return;
        }

        Order order = orderRepository.findById(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + event.getOrderId()));

        // 根据银行回调结果映射状态
        OrderStatus targetStatus = switch (event.getAction()) {
            case "CREDIT" -> "PASS".equals(event.getResult())
                    ? OrderStatus.PENDING_ACCOUNT : OrderStatus.CREDIT_REJECTED;
            case "ACCOUNT" -> OrderStatus.PENDING_SIGN;
            case "BANKSIGN" -> OrderStatus.PENDING_PAYMENT;
            default -> throw new IllegalArgumentException("Unknown action: " + event.getAction());
        };

        orderApplicationService.transition(order, targetStatus, TriggerSource.CHANNEL_CALLBACK, event.getChannelData());
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void onRiskDecision(RiskDecisionEvent event) {
        String eventKey = event.getOrderId() + "_risk_" + event.getType();
        int inserted = dedupMapper.insertIgnore(event.getOrderId(), eventKey);
        if (inserted == 0) {
            log.warn("Duplicate risk event ignored: {}", eventKey);
            return;
        }

        Order order = orderRepository.findById(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + event.getOrderId()));

        OrderStatus targetStatus = "PASS".equals(event.getResult())
                ? switch (event.getType()) {
                    case "WHITELIST" -> OrderStatus.PENDING_CREDIT;
                    case "RISK" -> OrderStatus.PENDING_FINAL;
                    default -> throw new IllegalArgumentException("Unknown decision type: " + event.getType());
                }
                : switch (event.getType()) {
                    case "WHITELIST" -> OrderStatus.WHITELIST_REJECTED;
                    case "RISK" -> OrderStatus.SIGN_REJECTED;
                    default -> throw new IllegalArgumentException("Unknown decision type: " + event.getType());
                };

        orderApplicationService.transition(order, targetStatus, TriggerSource.RISK, event.getReason());
    }
}
```

- [ ] **Step 5: 创建 Caffeine 缓存配置**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/infrastructure/config/CacheConfig.java`:

```java
package com.puhui.order.infrastructure.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    @Bean
    public Cache<String, Long> channelRouteCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .build();
    }
}
```

- [ ] **Step 6: 验证编译**

```bash
mvn clean compile -pl puhui-credit-order-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 7: Commit**

```bash
git add puhui-credit-order-svc/
git commit -m "feat: 订单服务 — 基础设施层（MyBatis、MQ、缓存）"
```

---

### Task 5: 订单服务 — 应用层和接口层

**Files:**
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/application/OrderEventPublisher.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/application/OrderApplicationService.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/interfaces/rest/OrderController.java`
- Create: `puhui-credit-order-svc/src/main/java/com/puhui-credit/order/interfaces/rest/OrderAssembler.java`

**Interfaces:**
- Consumes: `Order`, `OrderStateMachine`, `OrderRepository` (Task 3), `RabbitMQConfig` (Task 4), events/DTOs (Task 2)
- Produces: `OrderApplicationService` (创建订单、状态流转、查询)、`OrderEventPublisher`（MQ 发布）、REST 控制器（APP 端 10 个接口）

- [ ] **Step 1: 创建 OrderEventPublisher**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/application/OrderEventPublisher.java`:

```java
package com.puhui.order.application;

import com.puhui.common.event.*;
import com.puhui.order.infrastructure.mq.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCreditApply(Long orderId, String orderNo, Long channelId, Long productId, java.math.BigDecimal amount) {
        CreditApplyEvent event = new CreditApplyEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        event.setProductId(productId);
        event.setAmount(amount);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishAccountOpen(Long orderId, String orderNo, Long channelId, String creditResult) {
        AccountOpenEvent event = new AccountOpenEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        event.setCreditResult(creditResult);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishBankSign(Long orderId, String orderNo, Long channelId) {
        BankSignEvent event = new BankSignEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishWhitelistSubmit(Long orderId, String orderNo, Long userId, Long productId) {
        WhitelistSubmitEvent event = new WhitelistSubmitEvent();
        fill(event, orderId, orderNo);
        event.setUserId(userId);
        event.setProductId(productId);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishRiskSubmit(Long orderId, String orderNo, String signResult) {
        RiskSubmitEvent event = new RiskSubmitEvent();
        fill(event, orderId, orderNo);
        event.setSignResult(signResult);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    private void fill(OrderEvent event, Long orderId, String orderNo) {
        event.setEventId(UUID.randomUUID().toString());
        event.setOrderId(orderId);
        event.setOrderNo(orderNo);
    }
}
```

- [ ] **Step 2: 创建 OrderApplicationService**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/application/OrderApplicationService.java`:

```java
package com.puhui.order.application;

import com.puhui.common.enums.OrderStatus;
import com.puhui.common.enums.TriggerSource;
import com.puhui.common.exception.BizException;
import com.puhui.common.exception.ErrorCode;
import com.puhui.order.domain.Order;
import com.puhui.order.domain.OrderRepository;
import com.puhui.order.domain.OrderStateMachine;
import com.puhui.order.infrastructure.mapper.OrderStateLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class OrderApplicationService {

    private static final Logger log = LoggerFactory.getLogger(OrderApplicationService.class);

    private final OrderRepository orderRepository;
    private final OrderStateMachine stateMachine;
    private final OrderStateLogMapper stateLogMapper;
    private final OrderEventPublisher eventPublisher;

    public OrderApplicationService(OrderRepository orderRepository,
                                   OrderStateMachine stateMachine,
                                   OrderStateLogMapper stateLogMapper,
                                   OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.stateMachine = stateMachine;
        this.stateLogMapper = stateLogMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Order createOrder(Long userId, Long productId, Long channelId, BigDecimal amount) {
        Order order = new Order();
        order.setOrderNo("RB" + System.currentTimeMillis());
        order.setUserId(userId);
        order.setProductId(productId);
        order.setChannelId(channelId);
        order.setStatus(OrderStatus.NEW.getCode());
        order.setApplyAmount(amount);
        orderRepository.save(order);

        writeStateLog(order, null, OrderStatus.NEW.getCode(), TriggerSource.USER, "创建订单");
        log.info("Order created: {}", order.getOrderNo());
        return order;
    }

    @Transactional
    public void transition(Order order, OrderStatus targetStatus, TriggerSource source, String detail) {
        String fromStatus = order.getStatus();
        stateMachine.transition(order, targetStatus, source);
        orderRepository.updateStatus(order, fromStatus);

        writeStateLog(order, fromStatus, targetStatus.getCode(), source, detail);

        // 发布领域事件
        publishEventIfNeeded(order, targetStatus);
    }

    private void publishEventIfNeeded(Order order, OrderStatus targetStatus) {
        switch (targetStatus) {
            case PENDING_CREDIT:
                eventPublisher.publishCreditApply(order.getId(), order.getOrderNo(),
                        order.getChannelId(), order.getProductId(), order.getApplyAmount());
                break;
            case PENDING_ACCOUNT:
                eventPublisher.publishAccountOpen(order.getId(), order.getOrderNo(),
                        order.getChannelId(), order.getCreditNo());
                break;
            case PENDING_BANK_SIGN:
                eventPublisher.publishBankSign(order.getId(), order.getOrderNo(), order.getChannelId());
                break;
            case PENDING_RISK:
                eventPublisher.publishRiskSubmit(order.getId(), order.getOrderNo(), "SIGNED");
                break;
            case PENDING_WHITELIST:
                eventPublisher.publishWhitelistSubmit(order.getId(), order.getOrderNo(),
                        order.getUserId(), order.getProductId());
                break;
            default:
                break;
        }
    }

    public Order findById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
    }

    private void writeStateLog(Order order, String fromStatus, String toStatus,
                                TriggerSource source, String detail) {
        stateLogMapper.insertLog(order.getId(), order.getOrderNo(),
                fromStatus, toStatus, source.getCode(), detail, null, LocalDateTime.now());
    }
}
```

- [ ] **Step 3: 创建 OrderController**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/interfaces/rest/OrderController.java`:

```java
package com.puhui.order.interfaces.rest;

import com.puhui.common.dto.ApiResponse;
import com.puhui.common.dto.OrderDetailDTO;
import com.puhui.order.application.OrderApplicationService;
import com.puhui.order.domain.Order;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderApplicationService orderService;
    private final OrderAssembler assembler;

    public OrderController(OrderApplicationService orderService, OrderAssembler assembler) {
        this.orderService = orderService;
        this.assembler = assembler;
    }

    @GetMapping
    public ApiResponse<List<OrderDetailDTO>> listOrders(@RequestParam Long userId,
                                                         @RequestParam(defaultValue = "1") int page,
                                                         @RequestParam(defaultValue = "10") int size) {
        // TODO: 分页查询，当前返回空列表占位
        return ApiResponse.success(List.of());
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailDTO> getOrder(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        return ApiResponse.success(assembler.toDetailDTO(order));
    }

    @GetMapping("/{orderId}/timeline")
    public ApiResponse<?> getTimeline(@PathVariable Long orderId) {
        // TODO: 查询 t_order_state_log 组装时间线
        return ApiResponse.success(List.of());
    }

    @PostMapping
    public ApiResponse<OrderDetailDTO> createOrder(@RequestParam Long userId,
                                                    @RequestParam Long productId,
                                                    @RequestParam Long channelId,
                                                    @RequestParam BigDecimal amount) {
        Order order = orderService.createOrder(userId, productId, channelId, amount);
        return ApiResponse.success(assembler.toDetailDTO(order));
    }

    @PostMapping("/{orderId}/submit-info")
    public ApiResponse<Void> submitInfo(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.PENDING_WHITELIST,
                com.puhui.common.enums.TriggerSource.USER, "提交资料");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/sign")
    public ApiResponse<Void> sign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.PENDING_RISK,
                com.puhui.common.enums.TriggerSource.USER, "签署合同");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/reject-sign")
    public ApiResponse<Void> rejectSign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.SIGN_REJECTED,
                com.puhui.common.enums.TriggerSource.USER, "拒绝签署");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/pay-fee")
    public ApiResponse<Void> payFee(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.PENDING_DISBURSE,
                com.puhui.common.enums.TriggerSource.SYSTEM, "服务费支付成功");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/disburse")
    public ApiResponse<Void> disburse(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.DISBURSED,
                com.puhui.common.enums.TriggerSource.SYSTEM, "放款完成");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/repay")
    public ApiResponse<Void> repay(@PathVariable Long orderId) {
        // 归还跳转给 channel-svc 处理，此处占位
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/terminate")
    public ApiResponse<Void> terminate(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, com.puhui.common.enums.OrderStatus.TERMINATED,
                com.puhui.common.enums.TriggerSource.SYSTEM, "提前终止授信");
        return ApiResponse.success(null);
    }
}
```

- [ ] **Step 4: 创建 OrderAssembler**

`puhui-credit-order-svc/src/main/java/com/puhui-credit/order/interfaces/rest/OrderAssembler.java`:

```java
package com.puhui.order.interfaces.rest;

import com.puhui.common.dto.AvailableActionDTO;
import com.puhui.common.dto.OrderDetailDTO;
import com.puhui.common.enums.OrderStatus;
import com.puhui.order.domain.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class OrderAssembler {

    public OrderDetailDTO toDetailDTO(Order order) {
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setOrderId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setStatus(order.getStatus());
        dto.setStatusLabel(OrderStatus.valueOf(order.getStatus()).getLabel());
        dto.setApplyAmount(order.getApplyAmount());
        dto.setApprovedAmount(order.getApprovedAmount());

        // 计算当前状态可用的操作
        dto.setAvailableActions(buildActions(order));
        dto.setTimeline(List.of()); // TODO: 从 state log 表查询

        return dto;
    }

    private List<AvailableActionDTO> buildActions(Order order) {
        List<AvailableActionDTO> actions = new ArrayList<>();
        OrderStatus status = OrderStatus.valueOf(order.getStatus());

        switch (status) {
            case PENDING_CREDIT -> actions.add(
                    new AvailableActionDTO("GO_CREDIT", "申请授信", "H5_REDIRECT",
                            "/api/v1/channel/credit/apply/" + order.getId()));
            case PENDING_ACCOUNT -> actions.add(
                    new AvailableActionDTO("GO_ACCOUNT", "去开户", "H5_REDIRECT",
                            "/api/v1/channel/account/open/" + order.getId()));
            case PENDING_BANK_SIGN -> actions.add(
                    new AvailableActionDTO("GO_BANK_SIGN", "去签字", "H5_REDIRECT",
                            "/api/v1/channel/banksign/submit/" + order.getId()));
            case PENDING_DISBURSE -> {
                actions.add(new AvailableActionDTO("GO_DRAW", "去支用", "H5_REDIRECT",
                        "/api/v1/channel/drawdown/apply/" + order.getId()));
                actions.add(new AvailableActionDTO("GO_REPAY", "去还款", "H5_REDIRECT",
                        "/api/v1/channel/repay/apply/" + order.getId()));
            }
            case DISBURSED -> {
                actions.add(new AvailableActionDTO("GO_DRAW", "去支用", "H5_REDIRECT",
                        "/api/v1/channel/drawdown/apply/" + order.getId()));
                actions.add(new AvailableActionDTO("GO_REPAY", "去还款", "H5_REDIRECT",
                        "/api/v1/channel/repay/apply/" + order.getId()));
            }
            case WHITELIST_REJECTED, CREDIT_REJECTED, FINAL_REJECTED, TERMINATED ->
                    actions.add(new AvailableActionDTO("VIEW_DETAIL", "查看详情", "VIEW_DETAIL", null));
            default -> {}
        }

        return actions;
    }
}
```

- [ ] **Step 5: 验证编译**

```bash
mvn clean compile -pl puhui-credit-order-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 6: Commit**

```bash
git add puhui-credit-order-svc/
git commit -m "feat: 订单服务 — 应用层和接口层"
```

---

### Task 6: 渠道服务 — 领域模型和基础设施

**Files:**
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/ChannelApplication.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelConfig.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelRouteRule.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelCallbackLog.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelAdapter.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/adapter/BOCAdapter.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/routing/RouteMatcher.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelConfigMapper.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelRouteRuleMapper.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelCallbackLogMapper.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/sign/SignService.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mq/RabbitMQConfig.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mq/OrderEventConsumer.java`

**Interfaces:**
- Consumes: `ChannelAction`, events (Task 2)
- Produces: 渠道实体、BOC 适配器（占位）、路由匹配器、MyBatis Mapper、签名服务（占位）、MQ 消费者

- [ ] **Step 1: 创建启动类和实体**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/ChannelApplication.java`:

```java
package com.puhui.channel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class ChannelApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChannelApplication.class, args);
    }
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelConfig.java`:

```java
package com.puhui.channel.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("t_channel_config")
public class ChannelConfig {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String bankCode;
    private String bankName;
    private Integer status;
    private Integer priority;
    private String adapterClass;
    private String configJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getBankCode() { return bankCode; }
    public void setBankCode(String bankCode) { this.bankCode = bankCode; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getAdapterClass() { return adapterClass; }
    public void setAdapterClass(String adapterClass) { this.adapterClass = adapterClass; }
    public String getConfigJson() { return configJson; }
    public void setConfigJson(String configJson) { this.configJson = configJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelRouteRule.java`:

```java
package com.puhui.channel.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("t_channel_route_rule")
public class ChannelRouteRule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long channelId;
    private String ruleName;
    private String ruleType;
    private String ruleExpr;
    private Integer priority;
    private Integer status;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getRuleExpr() { return ruleExpr; }
    public void setRuleExpr(String ruleExpr) { this.ruleExpr = ruleExpr; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelCallbackLog.java`:

```java
package com.puhui.channel.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("t_channel_callback_log")
public class ChannelCallbackLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String orderNo;
    private Long channelId;
    private String action;
    private String requestBody;
    private String responseBody;
    private Integer signStatus;
    private Integer status;
    private String errorMsg;
    private Integer costMs;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getRequestBody() { return requestBody; }
    public void setRequestBody(String requestBody) { this.requestBody = requestBody; }
    public String getResponseBody() { return responseBody; }
    public void setResponseBody(String responseBody) { this.responseBody = responseBody; }
    public Integer getSignStatus() { return signStatus; }
    public void setSignStatus(Integer signStatus) { this.signStatus = signStatus; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    public Integer getCostMs() { return costMs; }
    public void setCostMs(Integer costMs) { this.costMs = costMs; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
```

- [ ] **Step 2: 创建 ChannelAdapter 接口和 BOCAdapter 占位实现**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/domain/ChannelAdapter.java`:

```java
package com.puhui.channel.domain;

import java.util.Map;

public interface ChannelAdapter {

    String getBankCode();

    /**
     * 构建银行 H5 跳转 URL
     * @param action 动作: CREDIT / ACCOUNT / BANKSIGN / DRAW / REPAY
     * @param orderId 订单ID
     * @param params 业务参数
     * @return 银行 H5 跳转 URL
     */
    String buildRedirectUrl(String action, Long orderId, Map<String, Object> params);

    /**
     * 验证银行回调签名
     * @param body 回调报文体
     * @param sign 签名字符串
     * @return true=验签通过
     */
    boolean verifySignature(String body, String sign);

    /**
     * 解析回调业务数据
     * @param body 回调报文体
     * @return 解析后的结果 Map
     */
    Map<String, String> parseCallback(String body);
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/adapter/BOCAdapter.java`:

```java
package com.puhui.channel.adapter;

import com.puhui.channel.domain.ChannelAdapter;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class BOCAdapter implements ChannelAdapter {

    @Override
    public String getBankCode() { return "BOC"; }

    @Override
    public String buildRedirectUrl(String action, Long orderId, Map<String, Object> params) {
        // TODO: 根据中国银行 H5 接入文档组装跳转 URL
        // 实际需要：拼接 baseUrl + action path + 签名参数
        return "https://boc.example.com/h5/" + action.toLowerCase() + "?orderId=" + orderId;
    }

    @Override
    public boolean verifySignature(String body, String sign) {
        // TODO: 实现中国银行签名验证逻辑
        return true; // 占位
    }

    @Override
    public Map<String, String> parseCallback(String body) {
        // TODO: 解析中国银行回调报文
        return Map.of("result", "PASS", "orderNo", "placeholder");
    }
}
```

- [ ] **Step 3: 创建 RouteMatcher**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/routing/RouteMatcher.java`:

```java
package com.puhui.channel.routing;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.puhui.channel.domain.ChannelConfig;
import com.puhui.channel.domain.ChannelRouteRule;
import com.puhui.channel.infrastructure.mapper.ChannelConfigMapper;
import com.puhui.channel.infrastructure.mapper.ChannelRouteRuleMapper;
import com.puhui.common.dto.RouteMatchRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RouteMatcher {

    private final ChannelConfigMapper configMapper;
    private final ChannelRouteRuleMapper ruleMapper;

    public RouteMatcher(ChannelConfigMapper configMapper, ChannelRouteRuleMapper ruleMapper) {
        this.configMapper = configMapper;
        this.ruleMapper = ruleMapper;
    }

    /**
     * 根据上下文匹配渠道
     */
    public ChannelConfig match(RouteMatchRequest request) {
        // 查询所有启用的路由规则，按优先级排序
        List<ChannelRouteRule> rules = ruleMapper.selectList(
                new LambdaQueryWrapper<ChannelRouteRule>()
                        .eq(ChannelRouteRule::getStatus, 1)
                        .orderByAsc(ChannelRouteRule::getPriority)
        );

        for (ChannelRouteRule rule : rules) {
            if (matchRule(rule, request)) {
                return configMapper.selectById(rule.getChannelId());
            }
        }

        return null; // 未匹配到渠道
    }

    private boolean matchRule(ChannelRouteRule rule, RouteMatchRequest request) {
        // TODO: 根据 ruleType 和 ruleExpr 匹配
        // PRODUCT → 匹配 productId
        // AMOUNT_RANGE → 匹配金额区间
        return true; // 占位：默认匹配第一条
    }
}
```

- [ ] **Step 4: 创建 MyBatis Mapper（3 个）**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelConfigMapper.java`:

```java
package com.puhui.channel.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.puhui.channel.domain.ChannelConfig;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChannelConfigMapper extends BaseMapper<ChannelConfig> {
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelRouteRuleMapper.java`:

```java
package com.puhui.channel.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.puhui.channel.domain.ChannelRouteRule;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChannelRouteRuleMapper extends BaseMapper<ChannelRouteRule> {
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mapper/ChannelCallbackLogMapper.java`:

```java
package com.puhui.channel.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.puhui.channel.domain.ChannelCallbackLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChannelCallbackLogMapper extends BaseMapper<ChannelCallbackLog> {
}
```

- [ ] **Step 5: 创建签名服务（占位）**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/sign/SignService.java`:

```java
package com.puhui.channel.infrastructure.sign;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SignService {

    /**
     * 对请求参数进行签名
     */
    public String sign(Map<String, Object> params, String privateKey) {
        // TODO: 实现 RSA/SM2 签名逻辑
        return "PLACEHOLDER_SIGN";
    }

    /**
     * 验证回调签名
     */
    public boolean verify(String body, String signature, String publicKey) {
        // TODO: 实现验签逻辑
        return true;
    }
}
```

- [ ] **Step 6: 创建 MQ 配置和消费者**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mq/RabbitMQConfig.java`:

```java
package com.puhui.channel.infrastructure.mq;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String ORDER_EXCHANGE = "order.events";
    public static final String CHANNEL_EXCHANGE = "channel.events";
    public static final String ORDER_QUEUE = "order.q";
    public static final String CHANNEL_QUEUE = "channel.q";

    @Bean
    public TopicExchange orderExchange() { return new TopicExchange(ORDER_EXCHANGE); }

    @Bean
    public TopicExchange channelExchange() { return new TopicExchange(CHANNEL_EXCHANGE); }

    @Bean
    public Queue channelQueue() { return QueueBuilder.durable(CHANNEL_QUEUE).build(); }

    @Bean
    public Binding channelQueueToCreditApply() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.credit.apply");
    }

    @Bean
    public Binding channelQueueToAccountOpen() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.account.open");
    }

    @Bean
    public Binding channelQueueToBankSign() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.banksign.submit");
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}
```

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/infrastructure/mq/OrderEventConsumer.java`:

```java
package com.puhui.channel.infrastructure.mq;

import com.puhui.channel.domain.ChannelAdapter;
import com.puhui.common.event.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);
    private final Map<String, ChannelAdapter> adapters;

    public OrderEventConsumer(Map<String, ChannelAdapter> adapters) {
        this.adapters = adapters;
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onCreditApply(CreditApplyEvent event) {
        log.info("Received credit apply event: orderId={}", event.getOrderId());
        ChannelAdapter adapter = adapters.values().iterator().next(); // 简化：取第一个适配器
        String url = adapter.buildRedirectUrl("CREDIT", event.getOrderId(),
                Map.of("productId", event.getProductId(), "amount", event.getAmount()));
        log.info("Generated redirect URL: {}", url);
        // TODO: 将 URL 持久化或通过 WebSocket 推送给前端
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onAccountOpen(AccountOpenEvent event) {
        log.info("Received account open event: orderId={}", event.getOrderId());
        ChannelAdapter adapter = adapters.values().iterator().next();
        String url = adapter.buildRedirectUrl("ACCOUNT", event.getOrderId(), Map.of());
        log.info("Generated account open URL: {}", url);
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onBankSign(BankSignEvent event) {
        log.info("Received bank sign event: orderId={}", event.getOrderId());
        ChannelAdapter adapter = adapters.values().iterator().next();
        String url = adapter.buildRedirectUrl("BANKSIGN", event.getOrderId(), Map.of());
        log.info("Generated bank sign URL: {}", url);
    }
}
```

- [ ] **Step 7: 验证编译**

```bash
mvn clean compile -pl puhui-credit-channel-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 8: Commit**

```bash
git add puhui-credit-channel-svc/
git commit -m "feat: 渠道服务 — 领域模型、适配器、路由、基础设施"
```

---

### Task 7: 渠道服务 — 接口层

**Files:**
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/interfaces/rest/ChannelController.java`
- Create: `puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/interfaces/rest/CallbackController.java`

**Interfaces:**
- Consumes: `ChannelAdapter`, `RouteMatcher`, `SignService` (Task 6), `ChannelCallbackEvent` (Task 2), MQ Config (Task 6)
- Produces: REST 控制器（H5 URL 生成 + 银行回调接口）

- [ ] **Step 1: 创建 ChannelController**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/interfaces/rest/ChannelController.java`:

```java
package com.puhui.channel.interfaces.rest;

import com.puhui.channel.domain.ChannelAdapter;
import com.puhui.channel.domain.ChannelConfig;
import com.puhui.channel.routing.RouteMatcher;
import com.puhui.common.dto.ApiResponse;
import com.puhui.common.dto.RouteMatchRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/channel")
public class ChannelController {

    private final Map<String, ChannelAdapter> adapters;
    private final RouteMatcher routeMatcher;

    public ChannelController(Map<String, ChannelAdapter> adapters, RouteMatcher routeMatcher) {
        this.adapters = adapters;
        this.routeMatcher = routeMatcher;
    }

    @GetMapping("/routing/match")
    public ApiResponse<Map<String, Object>> matchRoute(@RequestBody RouteMatchRequest request) {
        ChannelConfig config = routeMatcher.match(request);
        if (config == null) {
            return ApiResponse.error(20002, "渠道路由未匹配");
        }
        return ApiResponse.success(Map.of(
                "channelId", config.getId(),
                "bankCode", config.getBankCode(),
                "bankName", config.getBankName()
        ));
    }

    @GetMapping("/credit/apply/{orderId}")
    public ApiResponse<Map<String, String>> creditApply(@PathVariable Long orderId) {
        ChannelAdapter adapter = getAdapter();
        String url = adapter.buildRedirectUrl("CREDIT", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/account/open/{orderId}")
    public ApiResponse<Map<String, String>> accountOpen(@PathVariable Long orderId) {
        ChannelAdapter adapter = getAdapter();
        String url = adapter.buildRedirectUrl("ACCOUNT", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/banksign/submit/{orderId}")
    public ApiResponse<Map<String, String>> bankSign(@PathVariable Long orderId) {
        ChannelAdapter adapter = getAdapter();
        String url = adapter.buildRedirectUrl("BANKSIGN", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/drawdown/apply/{orderId}")
    public ApiResponse<Map<String, String>> drawdown(@PathVariable Long orderId) {
        ChannelAdapter adapter = getAdapter();
        String url = adapter.buildRedirectUrl("DRAW", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/repay/apply/{orderId}")
    public ApiResponse<Map<String, String>> repay(@PathVariable Long orderId) {
        ChannelAdapter adapter = getAdapter();
        String url = adapter.buildRedirectUrl("REPAY", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    private ChannelAdapter getAdapter() {
        return adapters.values().stream().findFirst()
                .orElseThrow(() -> new RuntimeException("No channel adapter found"));
    }
}
```

- [ ] **Step 2: 创建 CallbackController**

`puhui-credit-channel-svc/src/main/java/com/puhui-credit/channel/interfaces/rest/CallbackController.java`:

```java
package com.puhui.channel.interfaces.rest;

import com.puhui.channel.domain.ChannelAdapter;
import com.puhui.channel.domain.ChannelCallbackLog;
import com.puhui.channel.infrastructure.mapper.ChannelCallbackLogMapper;
import com.puhui.channel.infrastructure.mq.RabbitMQConfig;
import com.puhui.channel.infrastructure.sign.SignService;
import com.puhui.common.event.ChannelCallbackEvent;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/callback")
public class CallbackController {

    private static final Logger log = LoggerFactory.getLogger(CallbackController.class);

    private final Map<String, ChannelAdapter> adapters;
    private final ChannelCallbackLogMapper callbackLogMapper;
    private final RabbitTemplate rabbitTemplate;

    public CallbackController(Map<String, ChannelAdapter> adapters,
                               ChannelCallbackLogMapper callbackLogMapper,
                               RabbitTemplate rabbitTemplate) {
        this.adapters = adapters;
        this.callbackLogMapper = callbackLogMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @PostMapping("/{bankCode}/{action}")
    public String handleCallback(@PathVariable String bankCode,
                                  @PathVariable String action,
                                  HttpServletRequest request) {
        long start = System.currentTimeMillis();

        try {
            // 读取原始报文
            String body = readBody(request);

            // 查找适配器
            ChannelAdapter adapter = adapters.values().stream()
                    .filter(a -> a.getBankCode().equalsIgnoreCase(bankCode))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown bank: " + bankCode));

            // 验签
            String sign = request.getHeader("X-Sign");
            boolean verified = adapter.verifySignature(body, sign);

            // 解析业务数据
            Map<String, String> result = adapter.parseCallback(body);

            // 记录回调日志
            ChannelCallbackLog cbLog = new ChannelCallbackLog();
            cbLog.setOrderId(Long.valueOf(result.getOrDefault("orderId", "0")));
            cbLog.setOrderNo(result.get("orderNo"));
            cbLog.setChannelId(1L); // TODO: 从银行 code 映射
            cbLog.setAction(action);
            cbLog.setRequestBody(body);
            cbLog.setSignStatus(verified ? 1 : 2);
            cbLog.setStatus(1);
            cbLog.setCostMs((int) (System.currentTimeMillis() - start));
            cbLog.setCreatedAt(LocalDateTime.now());
            callbackLogMapper.insert(cbLog);

            if (!verified) {
                log.error("Callback signature verification failed: bank={}, action={}", bankCode, action);
                return "FAIL";
            }

            // 发布回调事件
            ChannelCallbackEvent event = new ChannelCallbackEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setOrderId(Long.valueOf(result.getOrDefault("orderId", "0")));
            event.setOrderNo(result.get("orderNo"));
            event.setAction(action);
            event.setResult(result.getOrDefault("result", "FAIL"));
            event.setChannelData(body);

            rabbitTemplate.convertAndSend(RabbitMQConfig.CHANNEL_EXCHANGE,
                    event.getRoutingKey(), event);

            log.info("Callback processed: bank={}, action={}, orderId={}, costMs={}",
                    bankCode, action, event.getOrderId(), cbLog.getCostMs());

            return "SUCCESS";

        } catch (Exception e) {
            log.error("Callback error: bank={}, action={}", bankCode, action, e);
            return "FAIL";
        }
    }

    private String readBody(HttpServletRequest request) {
        try (BufferedReader reader = request.getReader()) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to read request body", e);
        }
    }
}
```

- [ ] **Step 3: 验证编译**

```bash
mvn clean compile -pl puhui-credit-channel-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 4: Commit**

```bash
git add puhui-credit-channel-svc/
git commit -m "feat: 渠道服务 — 接口层（H5 URL 生成 + 银行回调）"
```

---

### Task 8: 风控服务骨架

**Files:**
- Create: `puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/RiskApplication.java`
- Create: `puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/domain/RiskDecision.java`
- Create: `puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/infrastructure/mapper/RiskDecisionMapper.java`
- Create: `puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/interfaces/rest/RiskController.java`

**Interfaces:**
- Consumes: `DecisionType`, `DecisionResult`, `RiskDecisionEvent` (Task 2)
- Produces: 风控服务骨架（审批结果写入 + API 查询）

- [ ] **Step 1: 创建风控服务类**

`puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/RiskApplication.java`:

```java
package com.puhui.risk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class RiskApplication {
    public static void main(String[] args) {
        SpringApplication.run(RiskApplication.class, args);
    }
}
```

`puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/domain/RiskDecision.java`:

```java
package com.puhui.risk.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("t_risk_decision")
public class RiskDecision {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String orderNo;
    private String decisionType;
    private String result;
    private BigDecimal score;
    private String reason;
    private String ruleHits;
    private String decidedBy;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getDecisionType() { return decisionType; }
    public void setDecisionType(String decisionType) { this.decisionType = decisionType; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRuleHits() { return ruleHits; }
    public void setRuleHits(String ruleHits) { this.ruleHits = ruleHits; }
    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
```

`puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/infrastructure/mapper/RiskDecisionMapper.java`:

```java
package com.puhui.risk.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.puhui.risk.domain.RiskDecision;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RiskDecisionMapper extends BaseMapper<RiskDecision> {
}
```

`puhui-credit-risk-svc/src/main/java/com/puhui-credit/risk/interfaces/rest/RiskController.java`:

```java
package com.puhui.risk.interfaces.rest;

import com.puhui.common.dto.ApiResponse;
import com.puhui.risk.domain.RiskDecision;
import com.puhui.risk.infrastructure.mapper.RiskDecisionMapper;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {

    private final RiskDecisionMapper decisionMapper;

    public RiskController(RiskDecisionMapper decisionMapper) {
        this.decisionMapper = decisionMapper;
    }

    @PostMapping("/evaluate")
    public ApiResponse<Void> evaluate(@RequestParam Long orderId,
                                       @RequestParam String type) {
        // TODO: 风控规则引擎判定
        // 当前占位：直接写入 PASS
        RiskDecision decision = new RiskDecision();
        decision.setOrderId(orderId);
        decision.setDecisionType(type);
        decision.setResult("PASS");
        decisionMapper.insert(decision);
        return ApiResponse.success(null);
    }

    @GetMapping("/result/{orderId}")
    public ApiResponse<RiskDecision> getResult(@PathVariable Long orderId) {
        RiskDecision decision = decisionMapper.selectById(orderId);
        return ApiResponse.success(decision);
    }
}
```

- [ ] **Step 2: 验证编译**

```bash
mvn clean compile -pl puhui-credit-risk-svc
```

Expected: BUILD SUCCESS

- [ ] **Step 3: Commit**

```bash
git add puhui-credit-risk-svc/
git commit -m "feat: 风控服务骨架"
```

---

### Task 9: 配置文件和 Docker Compose

**Files:**
- Create: `docker-compose.yml`
- Create: `puhui-credit-order-svc/src/main/resources/application.yml`
- Create: `puhui-credit-channel-svc/src/main/resources/application.yml`
- Create: `puhui-credit-risk-svc/src/main/resources/application.yml`

**Interfaces:**
- Produces: 本地开发环境（MySQL + RabbitMQ + Consul）+ 各服务配置

- [ ] **Step 1: 创建 docker-compose.yml**

`docker-compose.yml`:

```yaml
version: '3.8'
services:
  mysql:
    image: mysql:8.0
    container_name: puhui-mysql
    environment:
      MYSQL_ROOT_PASSWORD: root123
      MYSQL_DATABASE: order_db
    ports:
      - "3306:3306"
    volumes:
      - ./puhui-credit-order-svc/src/main/resources/db/schema.sql:/docker-entrypoint-initdb.d/01-order.sql
      - ./puhui-credit-channel-svc/src/main/resources/db/schema.sql:/docker-entrypoint-initdb.d/02-channel.sql
      - ./puhui-credit-risk-svc/src/main/resources/db/schema.sql:/docker-entrypoint-initdb.d/03-risk.sql
    command: --default-authentication-plugin=mysql_native_password

  rabbitmq:
    image: rabbitmq:3.12-management
    container_name: puhui-rabbitmq
    environment:
      RABBITMQ_DEFAULT_USER: guest
      RABBITMQ_DEFAULT_PASS: guest
    ports:
      - "5672:5672"
      - "15672:15672"

  consul:
    image: consul:1.15
    container_name: puhui-consul
    ports:
      - "8500:8500"
      - "8600:8600"
    command: agent -dev -client=0.0.0.0
```

- [ ] **Step 2: 创建 order-svc application.yml**

`puhui-credit-order-svc/src/main/resources/application.yml`:

```yaml
server:
  port: 8081

spring:
  application:
    name: puhui-credit-order-svc
  datasource:
    url: jdbc:mysql://localhost:3306/order_db?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai
    username: root
    password: root123
    driver-class-name: com.mysql.cj.jdbc.Driver
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    listener:
      simple:
        acknowledge-mode: auto
        retry:
          enabled: false
  cloud:
    consul:
      host: localhost
      port: 8500
      discovery:
        service-name: ${spring.application.name}
    circuitbreaker:
      resilience4j:
        enabled: true

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
  global-config:
    db-config:
      id-type: auto
      logic-delete-field: deleted
```

- [ ] **Step 3: 创建 channel-svc application.yml**

`puhui-credit-channel-svc/src/main/resources/application.yml`:

```yaml
server:
  port: 8082

spring:
  application:
    name: puhui-credit-channel-svc
  datasource:
    url: jdbc:mysql://localhost:3306/channel_db?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai
    username: root
    password: root123
    driver-class-name: com.mysql.cj.jdbc.Driver
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
  cloud:
    consul:
      host: localhost
      port: 8500
      discovery:
        service-name: ${spring.application.name}

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
```

- [ ] **Step 4: 创建 risk-svc application.yml**

`puhui-credit-risk-svc/src/main/resources/application.yml`:

```yaml
server:
  port: 8083

spring:
  application:
    name: puhui-credit-risk-svc
  datasource:
    url: jdbc:mysql://localhost:3306/risk_db?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai
    username: root
    password: root123
    driver-class-name: com.mysql.cj.jdbc.Driver
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
  cloud:
    consul:
      host: localhost
      port: 8500
      discovery:
        service-name: ${spring.application.name}

mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl
```

- [ ] **Step 5: 创建 SQL 初始化脚本**

`puhui-credit-order-svc/src/main/resources/db/schema.sql`:

```sql
CREATE DATABASE IF NOT EXISTS order_db DEFAULT CHARSET utf8mb4;
USE order_db;

CREATE TABLE IF NOT EXISTS t_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no VARCHAR(32) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    channel_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    sub_status VARCHAR(32),
    apply_amount DECIMAL(18,2),
    approved_amount DECIMAL(18,2),
    credit_no VARCHAR(64),
    account_no VARCHAR(64),
    credit_time DATETIME,
    account_open_time DATETIME,
    bank_sign_time DATETIME,
    disburse_time DATETIME,
    terminal_status VARCHAR(32),
    terminal_time DATETIME,
    terminal_reason VARCHAR(512),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    INDEX idx_channel (channel_id),
    INDEX idx_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_order_state_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    trigger_source VARCHAR(32) NOT NULL,
    trigger_detail JSON,
    operator VARCHAR(64),
    remark VARCHAR(256),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_id (order_id),
    INDEX idx_order_no (order_no),
    INDEX idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_order_event_dedup (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    event_key VARCHAR(128) NOT NULL,
    consumed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_event_key (event_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_order_operation_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    operation VARCHAR(32) NOT NULL,
    request_data JSON,
    response_data JSON,
    ip VARCHAR(64),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_op (order_id, operation)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

`puhui-credit-channel-svc/src/main/resources/db/schema.sql`:

```sql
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
```

`puhui-credit-risk-svc/src/main/resources/db/schema.sql`:

```sql
CREATE DATABASE IF NOT EXISTS risk_db DEFAULT CHARSET utf8mb4;
USE risk_db;

CREATE TABLE IF NOT EXISTS t_risk_decision (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    order_no VARCHAR(32) NOT NULL,
    decision_type VARCHAR(32) NOT NULL,
    result VARCHAR(16) NOT NULL,
    score DECIMAL(5,2),
    reason VARCHAR(512),
    rule_hits JSON,
    decided_by VARCHAR(64),
    decided_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

- [ ] **Step 6: 整体编译验证**

```bash
mvn clean compile
```

Expected: BUILD SUCCESS for all 4 modules

- [ ] **Step 7: Commit**

```bash
git add docker-compose.yml puhui-credit-order-svc/src/main/resources/ puhui-credit-channel-svc/src/main/resources/ puhui-credit-risk-svc/src/main/resources/
git commit -m "chore: 配置文件、SQL 初始化脚本、Docker Compose"
```

---

## 验证清单

- [ ] `mvn clean compile` 全模块通过
- [ ] `docker-compose up -d` MySQL / RabbitMQ / Consul 启动成功
- [ ] order-svc 启动，注册到 Consul
- [ ] channel-svc 启动，注册到 Consul
- [ ] risk-svc 启动，注册到 Consul
- [ ] `POST /api/v1/orders` 创建订单成功
- [ ] 订单状态流转到 PENDING_CREDIT 后，MQ 消息发送到 channel-svc
- [ ] `POST /api/v1/callback/BOC/CREDIT` 模拟银行回调 → order-svc 状态变更
