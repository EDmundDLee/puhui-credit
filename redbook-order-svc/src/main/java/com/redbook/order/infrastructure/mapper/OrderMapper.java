package com.redbook.order.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.redbook.order.domain.Order;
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
