package com.redbook.channel.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.redbook.channel.domain.ChannelCallbackLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChannelCallbackLogMapper extends BaseMapper<ChannelCallbackLog> {
}
