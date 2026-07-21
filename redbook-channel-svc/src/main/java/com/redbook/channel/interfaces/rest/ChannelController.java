package com.redbook.channel.interfaces.rest;

import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.infrastructure.config.AdapterResolver;
import com.redbook.channel.routing.RouteMatcher;
import com.redbook.common.dto.ApiResponse;
import com.redbook.common.dto.RouteMatchRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/channel")
public class ChannelController {

    private final AdapterResolver adapterResolver;
    private final RouteMatcher routeMatcher;

    public ChannelController(AdapterResolver adapterResolver, RouteMatcher routeMatcher) {
        this.adapterResolver = adapterResolver;
        this.routeMatcher = routeMatcher;
    }

    @PostMapping("/routing/match")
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
    public ApiResponse<Map<String, String>> creditApply(@PathVariable Long orderId,
                                                         @RequestParam(defaultValue = "1") Long channelId) {
        ChannelAdapter adapter = adapterResolver.resolve(channelId);
        String url = adapter.buildRedirectUrl("CREDIT", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/account/open/{orderId}")
    public ApiResponse<Map<String, String>> accountOpen(@PathVariable Long orderId,
                                                         @RequestParam(defaultValue = "1") Long channelId) {
        ChannelAdapter adapter = adapterResolver.resolve(channelId);
        String url = adapter.buildRedirectUrl("ACCOUNT", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/banksign/submit/{orderId}")
    public ApiResponse<Map<String, String>> bankSign(@PathVariable Long orderId,
                                                      @RequestParam(defaultValue = "1") Long channelId) {
        ChannelAdapter adapter = adapterResolver.resolve(channelId);
        String url = adapter.buildRedirectUrl("BANKSIGN", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/drawdown/apply/{orderId}")
    public ApiResponse<Map<String, String>> drawdown(@PathVariable Long orderId,
                                                      @RequestParam(defaultValue = "1") Long channelId) {
        ChannelAdapter adapter = adapterResolver.resolve(channelId);
        String url = adapter.buildRedirectUrl("DRAW", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }

    @GetMapping("/repay/apply/{orderId}")
    public ApiResponse<Map<String, String>> repay(@PathVariable Long orderId,
                                                   @RequestParam(defaultValue = "1") Long channelId) {
        ChannelAdapter adapter = adapterResolver.resolve(channelId);
        String url = adapter.buildRedirectUrl("REPAY", orderId, Map.of());
        return ApiResponse.success(Map.of("redirectUrl", url));
    }
}
