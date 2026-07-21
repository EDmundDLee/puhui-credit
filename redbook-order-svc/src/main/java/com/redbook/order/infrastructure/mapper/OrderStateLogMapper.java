package com.redbook.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface OrderStateLogMapper extends BaseMapper<OrderStateLogMapper.OrderStateLog> {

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
