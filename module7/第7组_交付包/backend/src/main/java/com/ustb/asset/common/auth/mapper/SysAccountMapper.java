package com.ustb.asset.common.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ustb.asset.common.auth.entity.SysAccount;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录账号 Mapper
 */
@Mapper
public interface SysAccountMapper extends BaseMapper<SysAccount> {
}