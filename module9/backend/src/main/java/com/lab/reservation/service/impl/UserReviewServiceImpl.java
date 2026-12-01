package com.lab.reservation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.UserReviewDTO;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.UserReviewRecord;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.mapper.UserReviewRecordMapper;
import com.lab.reservation.service.UserReviewService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserReviewServiceImpl implements UserReviewService {

    private final UserMapper userMapper;
    private final UserReviewRecordMapper userReviewRecordMapper;

    @Override
    public PageResult<UserVO> getPendingUsers(int page, int size, String keyword, String role) {
        Page<User> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getStatus, "pending");
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(User::getUsername, keyword)
                    .or().like(User::getRealName, keyword)
                    .or().like(User::getEmail, keyword));
        }
        if (StringUtils.hasText(role)) {
            wrapper.eq(User::getRole, role.toLowerCase(Locale.ROOT));
        }
        wrapper.orderByAsc(User::getCreatedAt);

        Page<User> result = userMapper.selectPage(pageParam, wrapper);
        List<UserVO> records = result.getRecords().stream()
                .map(ConvertUtil::toUserVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    @Transactional
    public void submitReview(Long reviewerId, UserReviewDTO.ReviewRequest request) {
        User targetUser = userMapper.selectById(request.getUserId());
        if (targetUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        String action = request.getAction().toLowerCase(Locale.ROOT);
        if (!"approve".equals(action) && !"reject".equals(action)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }

        if ("reject".equals(action) && !StringUtils.hasText(request.getComment())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }

        if (!"pending".equals(targetUser.getStatus())) {
            throw new BusinessException(ErrorCode.USER_REVIEW_STATUS_INVALID);
        }

        int updatedRows = updateUserStatusWithPendingGuard(request.getUserId(), action);
        if (updatedRows == 0) {
            throw new BusinessException(ErrorCode.USER_REVIEW_STATUS_INVALID);
        }

        UserReviewRecord record = new UserReviewRecord();
        record.setUserId(request.getUserId());
        record.setReviewerId(reviewerId);
        record.setAction(action);
        record.setComment(request.getComment());
        userReviewRecordMapper.insert(record);
    }

    private int updateUserStatusWithPendingGuard(Long userId, String action) {
        UpdateWrapper<User> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", userId);
        updateWrapper.eq("status", "pending");

        if ("approve".equals(action)) {
            updateWrapper.set("status", "active");
        } else {
            updateWrapper.set("status", "disabled");
        }
        return userMapper.update(null, updateWrapper);
    }
}
