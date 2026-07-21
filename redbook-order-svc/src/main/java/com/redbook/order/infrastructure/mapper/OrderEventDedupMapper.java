package com.redbook.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface OrderEventDedupMapper extends BaseMapper<OrderEventDedupMapper.OrderEventDedup> {

    @Insert("INSERT IGNORE INTO t_order_event_dedup (order_id, event_key, consumed_at) " +
            "VALUES (#{orderId}, #{eventKey}, NOW())")
    int insertIgnore(@Param("orderId") Long orderId, @Param("eventKey") String eventKey);

    class OrderEventDedup {
        private Long id;
        private Long orderId;
        private String eventKey;
        private LocalDateTime consumedAt;
    }
}
