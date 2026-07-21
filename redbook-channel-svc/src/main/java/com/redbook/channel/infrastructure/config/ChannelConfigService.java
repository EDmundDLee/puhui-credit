package com.redbook.channel.infrastructure.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 渠道配置服务 —— 从 t_channel_config 加载 API 参数，
 * Caffeine 本地缓存，支持按 bankCode 和 channelId 查询。
 */
@Service
public class ChannelConfigService {

    private static final Logger log = LoggerFactory.getLogger(ChannelConfigService.class);

    private final ChannelConfigMapper configMapper;
    private final ObjectMapper objectMapper;

    /** channelId → ChannelApiConfig */
    private final Cache<Long, ChannelApiConfig> cacheById;

    /** bankCode → ChannelApiConfig */
    private final Cache<String, ChannelApiConfig> cacheByCode;

    public ChannelConfigService(ChannelConfigMapper configMapper, ObjectMapper objectMapper) {
        this.configMapper = configMapper;
        this.objectMapper = objectMapper;
        this.cacheById = Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();
        this.cacheByCode = Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();
    }

    /**
     * 根据渠道 ID 加载配置（带缓存）
     */
    public ChannelApiConfig getByChannelId(Long channelId) {
        return cacheById.get(channelId, this::loadByChannelId);
    }

    /**
     * 根据银行代码加载配置（带缓存）
     */
    public ChannelApiConfig getByBankCode(String bankCode) {
        return cacheByCode.get(bankCode, this::loadByBankCode);
    }

    /**
     * 刷新单个渠道缓存（配置变更后调用）
     */
    public void refresh(Long channelId, String bankCode) {
        cacheById.invalidate(channelId);
        cacheByCode.invalidate(bankCode);
        log.info("Channel config cache refreshed: channelId={}, bankCode={}", channelId, bankCode);
    }

    private ChannelApiConfig loadByChannelId(Long channelId) {
        ChannelConfig entity = configMapper.selectById(channelId);
        if (entity == null || entity.getStatus() != 1) {
            throw new RuntimeException("Channel config not found or disabled: channelId=" + channelId);
        }
        return parseConfig(entity);
    }

    private ChannelApiConfig loadByBankCode(String bankCode) {
        ChannelConfig entity = configMapper.selectOne(
                new LambdaQueryWrapper<ChannelConfig>()
                        .eq(ChannelConfig::getBankCode, bankCode)
                        .eq(ChannelConfig::getStatus, 1)
        );
        if (entity == null) {
            throw new RuntimeException("Channel config not found: bankCode=" + bankCode);
        }
        return parseConfig(entity);
    }

    private ChannelApiConfig parseConfig(ChannelConfig entity) {
        try {
            ChannelApiConfig config = objectMapper.readValue(entity.getConfigJson(), ChannelApiConfig.class);
            log.info("Channel config loaded: bankCode={}, baseUrl={}", entity.getBankCode(), config.getApiBaseUrl());
            return config;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse channel config JSON for bankCode=" + entity.getBankCode(), e);
        }
    }
}
