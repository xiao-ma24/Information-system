package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.CreditRecord;
import com.lab.reservation.entity.User;
import com.lab.reservation.mapper.CreditRecordMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.service.CreditService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.CreditRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CreditServiceImpl implements CreditService {

    private final CreditRecordMapper creditRecordMapper;
    private final UserMapper userMapper;

    @Override
    public PageResult<CreditRecordVO> getCreditRecords(Long userId, int page, int size) {
        Page<CreditRecord> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<CreditRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CreditRecord::getUserId, userId)
                .orderByDesc(CreditRecord::getCreatedAt);

        Page<CreditRecord> result = creditRecordMapper.selectPage(pageParam, wrapper);
        List<CreditRecordVO> records = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    @Transactional
    public void adjustCredit(Long userId, int change, String reason) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        CreditRecord record = new CreditRecord();
        record.setUserId(userId);
        record.setChange(change);
        record.setReason(reason);
        creditRecordMapper.insert(record);

        int rows = userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId).setSql("credit_score = GREATEST(0, credit_score + {0})", change));
        if (rows == 0) throw new BusinessException(ErrorCode.NOT_FOUND);
    }

    private CreditRecordVO toVO(CreditRecord record) {
        CreditRecordVO vo = new CreditRecordVO();
        vo.setId(record.getId());
        vo.setUserId(record.getUserId());
        vo.setChange(record.getChange());
        vo.setReason(record.getReason());
        vo.setCreatedAt(ConvertUtil.formatDateTime(record.getCreatedAt()));
        return vo;
    }
}
