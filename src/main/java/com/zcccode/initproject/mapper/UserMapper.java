package com.zcccode.initproject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zcccode.initproject.domain.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper // 注册接口
public interface UserMapper extends BaseMapper<User> {

}
