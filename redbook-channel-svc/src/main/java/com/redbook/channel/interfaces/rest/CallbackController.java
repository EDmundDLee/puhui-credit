package com.redbook.channel.interfaces.rest;

import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.channel.domain.ChannelCallbackLog;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.infrastructure.config.AdapterResolver;
import com.redbook.channel.infrastructure.config.ChannelConfigService;
import com.redbook.channel.infrastructure.mapper.ChannelCallbackLogMapper;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import com.redbook.channel.infrastructure.mq.RabbitMQConfig;
import com.redbook.common.event.ChannelCallbackEvent;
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

    private final AdapterResolver adapterResolver;
    private final ChannelConfigService configService;
    private final ChannelConfigMapper configMapper;
    private final ChannelCallbackLogMapper callbackLogMapper;
    private final RabbitTemplate rabbitTemplate;

    public CallbackController(AdapterResolver adapterResolver,
                               ChannelConfigService configService,
                               ChannelConfigMapper configMapper,
                               ChannelCallbackLogMapper callbackLogMapper,
                               RabbitTemplate rabbitTemplate) {
        this.adapterResolver = adapterResolver;
        this.configService = configService;
        this.configMapper = configMapper;
        this.callbackLogMapper = callbackLogMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @PostMapping("/{bankCode}/{action}")
    public String handleCallback(@PathVariable String bankCode,
                                  @PathVariable String action,
                                  HttpServletRequest request) {
        long start = System.currentTimeMillis();

        try {
            String body = readBody(request);

            // 从 DB 获取渠道 ID 和配置
            ChannelConfig channelConfig = configMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ChannelConfig>()
                            .eq(ChannelConfig::getBankCode, bankCode)
                            .eq(ChannelConfig::getStatus, 1));
            if (channelConfig == null) {
                log.error("Unknown bank code: {}", bankCode);
                return "FAIL";
            }

            // 查找适配器
            ChannelAdapter adapter = adapterResolver.resolve(channelConfig.getId());

            // 从 DB 配置读取签名头名称（不再硬编码 "X-Sign"）
            com.redbook.channel.infrastructure.config.ChannelApiConfig apiConfig =
                    configService.getByBankCode(bankCode);
            String signHeaderName = apiConfig.getCallback() != null
                    ? apiConfig.getCallback().getSignHeaderName() : "X-Sign";
            String sign = request.getHeader(signHeaderName);

            // 验签
            boolean verified = adapter.verifySignature(body, sign);

            // 解析业务数据
            Map<String, String> result = adapter.parseCallback(body);

            long orderId = Long.parseLong(result.getOrDefault("orderId", "0"));

            // 记录回调日志（channelId 从 DB 获取）
            ChannelCallbackLog cbLog = new ChannelCallbackLog();
            cbLog.setOrderId(orderId);
            cbLog.setOrderNo(result.get("orderNo"));
            cbLog.setChannelId(channelConfig.getId());
            cbLog.setAction(action);
            cbLog.setRequestBody(body);
            cbLog.setSignStatus(verified ? 1 : 2);
            cbLog.setStatus(1);
            cbLog.setCostMs((int) (System.currentTimeMillis() - start));
            cbLog.setCreatedAt(LocalDateTime.now());
            callbackLogMapper.insert(cbLog);

            if (!verified) {
                log.error("Callback signature verification FAILED: bank={}, action={}", bankCode, action);
                return "FAIL";
            }

            // 发布回调事件到 MQ → order-svc 消费
            ChannelCallbackEvent event = new ChannelCallbackEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setOrderId(orderId);
            event.setOrderNo(result.get("orderNo"));
            event.setAction(action);
            event.setResult(result.getOrDefault("result", "FAIL"));
            event.setChannelData(body);

            rabbitTemplate.convertAndSend(RabbitMQConfig.CHANNEL_EXCHANGE,
                    event.getRoutingKey(), event);

            log.info("Callback processed: bank={}, action={}, orderId={}, costMs={}",
                    bankCode, action, orderId, cbLog.getCostMs());

            return "SUCCESS";

        } catch (Exception e) {
            log.error("Callback processing error: bank={}, action={}", bankCode, action, e);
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
