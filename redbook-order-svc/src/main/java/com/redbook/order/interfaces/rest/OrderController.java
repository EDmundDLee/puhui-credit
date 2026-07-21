package com.redbook.order.interfaces.rest;

import com.redbook.common.dto.ApiResponse;
import com.redbook.common.dto.OrderDetailDTO;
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
        return ApiResponse.success(List.of());
    }

    @GetMapping("/{orderId}")
    public ApiResponse<OrderDetailDTO> getOrder(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        return ApiResponse.success(assembler.toDetailDTO(order));
    }

    @GetMapping("/{orderId}/timeline")
    public ApiResponse<?> getTimeline(@PathVariable Long orderId) {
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
        orderService.submitInfo(order);
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/sign")
    public ApiResponse<Void> sign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.signContract(order);
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/reject-sign")
    public ApiResponse<Void> rejectSign(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.refuseSign(order);
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/pay-fee")
    public ApiResponse<Void> payFee(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.payFee(order);
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/disburse")
    public ApiResponse<Void> disburse(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.completeDisburse(order);
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/repay")
    public ApiResponse<Void> repay(@PathVariable Long orderId) {
        return ApiResponse.success(null);
    }

    @PostMapping("/{orderId}/terminate")
    public ApiResponse<Void> terminate(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        orderService.terminate(order);
        return ApiResponse.success(null);
    }

    // ======================== 逆向：撤销 ========================

    @PostMapping("/{orderId}/cancel")
    public ApiResponse<Void> cancel(@PathVariable Long orderId, @RequestParam String reason) {
        Order order = orderService.findById(orderId);
        orderService.cancel(order, reason);
        return ApiResponse.success(null);
    }

    // ======================== 逆向：复议 ========================

    @PostMapping("/{orderId}/resubmit")
    public ApiResponse<Void> resubmit(@PathVariable Long orderId) {
        Order order = orderService.findById(orderId);
        String status = order.getStatus();
        switch (com.redbook.common.enums.OrderStatus.valueOf(status)) {
            case WHITELIST_REJECTED -> orderService.resubmitWhitelist(order);
            case CREDIT_REJECTED    -> orderService.resubmitCredit(order);
            case SIGN_REJECTED      -> orderService.resubmitSign(order);
            case FINAL_REJECTED     -> orderService.resubmitFinal(order);
            default -> throw new IllegalArgumentException("当前状态不支持复议: " + status);
        }
        return ApiResponse.success(null);
    }

    // ======================== 逆向：退回 ========================

    @PostMapping("/{orderId}/return")
    public ApiResponse<Void> returnOrder(@PathVariable Long orderId, @RequestParam String reason) {
        Order order = orderService.findById(orderId);
        String status = order.getStatus();
        switch (com.redbook.common.enums.OrderStatus.valueOf(status)) {
            case PENDING_INFO      -> orderService.rejectInfo(order, reason);
            case PENDING_WHITELIST -> orderService.returnWhitelist(order, reason);
            case PENDING_SIGN      -> orderService.returnSign(order, reason);
            case PENDING_RISK      -> orderService.returnRisk(order, reason);
            case PENDING_FINAL     -> orderService.returnFinal(order, reason);
            case PENDING_BANK_SIGN -> orderService.returnBankSign(order, reason);
            default -> throw new IllegalArgumentException("当前状态不支持退回: " + status);
        }
        return ApiResponse.success(null);
    }
}
