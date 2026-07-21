package com.redbook.channel.interfaces.rest;

import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.channel.domain.ChannelCallbackLog;
import com.redbook.channel.infrastructure.mapper.ChannelCallbackLogMapper;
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
            String body = readBody(request);

            // 根据 bankCode 查找适配器
            ChannelAdapter adapter = adapters.values().stream()
                    .filter(a -> a.getBankCode().equalsIgnoreCase(bankCode))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown bank code: " + bankCode));

            // 验签
            String sign = request.getHeader("X-Sign");
            boolean verified = adapter.verifySignature(body, sign);

            // 解析业务数据
            Map<String, String> result = adapter.parseCallback(body);

            long orderId = Long.parseLong(result.getOrDefault("orderId", "0"));

            // 记录回调日志
            ChannelCallbackLog cbLog = new ChannelCallbackLog();
            cbLog.setOrderId(orderId);
            cbLog.setOrderNo(result.get("orderNo"));
            cbLog.setChannelId(1L); // TODO: 从 bankCode 映射 channelId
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
