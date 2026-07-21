package com.redbook.order.interfaces.rest;

import com.redbook.common.dto.ApiResponse;
import com.redbook.common.dto.OrderDetailDTO;
import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.order.application.OrderApplicationService;
import com.redbook.order.domain.Order;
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
        orderService.transition(order, OrderStatus.PENDING_WHITELIST, TriggerSource.USER, "提交资料");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/sign")
    public ApiResponse<Void> sign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, OrderStatus.PENDING_RISK, TriggerSource.USER, "签署合同");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/reject-sign")
    public ApiResponse<Void> rejectSign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, OrderStatus.SIGN_REJECTED, TriggerSource.USER, "拒绝签署");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/pay-fee")
    public ApiResponse<Void> payFee(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, OrderStatus.PENDING_DISBURSE, TriggerSource.SYSTEM, "服务费支付成功");
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/disburse")
    public ApiResponse<Void> disburse(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.transition(order, OrderStatus.DISBURSED, TriggerSource.SYSTEM, "放款完成");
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
        orderService.transition(order, OrderStatus.TERMINATED, TriggerSource.SYSTEM, "提前终止授信");
        return ApiResponse.success(null);
    }
}
