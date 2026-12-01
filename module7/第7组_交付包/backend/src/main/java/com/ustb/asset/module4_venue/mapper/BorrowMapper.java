package com.ustb.asset.module4_venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ustb.asset.module4_venue.entity.Borrow;
import org.apache.ibatis.annotations.Mapper;

/**
 * 教学场地借用表 Mapper
 */
@Mapper
public interface BorrowMapper extends BaseMapper<Borrow> {
}