package com.redbook.channel.infrastructure.config;

import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 根据 channelId 解析对应的 ChannelAdapter 实例。
 * 通过 t_channel_config.adapter_class → Spring Bean 映射。
 */
@Component
public class AdapterResolver {

    private static final Logger log = LoggerFactory.getLogger(AdapterResolver.class);

    private final Map<String, ChannelAdapter> adapters;
    private final ChannelConfigMapper configMapper;

    public AdapterResolver(Map<String, ChannelAdapter> adapters, ChannelConfigMapper configMapper) {
        this.adapters = adapters;
        this.configMapper = configMapper;
    }

    /**
     * 根据 channelId 查找对应的适配器
     */
    public ChannelAdapter resolve(Long channelId) {
        ChannelConfig config = configMapper.selectById(channelId);
        if (config == null || config.getStatus() != 1) {
            throw new RuntimeException("Channel not found or disabled: channelId=" + channelId);
        }

        // 适配器以 bankCode 为 key 注册在 Spring 容器中
        // BOCAdapter.getBankCode() = "BOC" → bean name = "BOCAdapter" (Spring 默认)
        ChannelAdapter adapter = adapters.get(config.getBankCode());
        if (adapter == null) {
            // fallback: 遍历查找
            adapter = adapters.values().stream()
                    .filter(a -> a.getBankCode().equals(config.getBankCode()))
                    .findFirst()
                    .orElse(null);
        }

        if (adapter == null) {
            throw new RuntimeException("No adapter found for bankCode=" + config.getBankCode()
                    + ", expected bean implementing ChannelAdapter with getBankCode()='" + config.getBankCode() + "'");
        }

        log.info("Adapter resolved: channelId={}, bankCode={}, adapter={}",
                channelId, config.getBankCode(), adapter.getClass().getSimpleName());
        return adapter;
    }
}
