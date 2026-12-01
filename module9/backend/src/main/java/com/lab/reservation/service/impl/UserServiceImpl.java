package com.lab.reservation.service.impl;

import com.lab.reservation.common.BusinessTime;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lab.reservation.common.BusinessException;
import com.lab.reservation.common.ErrorCode;
import com.lab.reservation.common.PageResult;
import com.lab.reservation.entity.Reservation;
import com.lab.reservation.entity.User;
import com.lab.reservation.entity.UserPasswordResetRecord;
import com.lab.reservation.mapper.ReservationMapper;
import com.lab.reservation.mapper.UserPasswordResetRecordMapper;
import com.lab.reservation.mapper.UserMapper;
import com.lab.reservation.service.UserService;
import com.lab.reservation.util.ConvertUtil;
import com.lab.reservation.vo.UserStatsVO;
import com.lab.reservation.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final ReservationMapper reservationMapper;
    private final UserPasswordResetRecordMapper userPasswordResetRecordMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public PageResult<UserVO> getUserList(int page, int size, String keyword, String role) {
        Page<User> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.ne(User::getStatus, "pending");

        if (keyword != null && !keyword.isEmpty()) {
            wrapper.and(w -> w.like(User::getUsername, keyword)
                    .or().like(User::getRealName, keyword));
        }
        if (role != null && !role.isEmpty()) {
            wrapper.eq(User::getRole, role);
        }
        wrapper.orderByDesc(User::getCreatedAt);

        Page<User> result = userMapper.selectPage(pageParam, wrapper);
        List<UserVO> records = result.getRecords().stream()
                .map(ConvertUtil::toUserVO)
                .collect(Collectors.toList());

        return new PageResult<>(records, result.getTotal(), result.getCurrent(),
                result.getSize(), result.getPages());
    }

    @Override
    public UserVO getUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return ConvertUtil.toUserVO(user);
    }

    @Override
    public UserVO updateUser(Long id, UserVO params) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        if (params.getGrade() != null) {
            if (params.getGrade() < 1 || params.getGrade() > 6) throw new BusinessException(ErrorCode.BAD_REQUEST);
            user.setGrade(params.getGrade());
        }
        if (params.getBookingPermission() != null) user.setBookingPermission(params.getBookingPermission());
        if (params.getRealName() != null) {
            user.setRealName(params.getRealName());
        }
        if (params.getEmail() != null) {
            user.setEmail(params.getEmail());
        }
        if (params.getPhone() != null) {
            user.setPhone(params.getPhone());
        }
        if (params.getRole() != null) {
            user.setRole(params.getRole());
        }
        if (params.getStatus() != null) {
            user.setStatus(params.getStatus());
        }
        if (params.getDepartment() != null) {
            user.setDepartment(params.getDepartment());
        }

        userMapper.updateById(user);
        return ConvertUtil.toUserVO(user);
    }

    @Override
    public UserVO updateProfile(Long userId, String realName, String email, String phone) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        if (realName != null) {
            user.setRealName(realName);
        }
        if (email != null) {
            user.setEmail(email);
        }
        if (phone != null) {
            user.setPhone(phone);
        }

        userMapper.updateById(user);
        return ConvertUtil.toUserVO(user);
    }

    @Override
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException(ErrorCode.USER_LOGIN_FAILED);
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    @Override
    public void resetPassword(Long adminId, Long userId, String newPassword, boolean temporary) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        if (newPassword == null || newPassword.trim().length() < 6) {
            throw new BusinessException(400, "新密码至少 6 个字符");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);

        UserPasswordResetRecord record = new UserPasswordResetRecord();
        record.setUserId(userId);
        record.setAdminId(adminId);
        record.setAction(temporary ? "generated-temp-password" : "manual-reset-password");
        record.setComment(temporary ? "管理员生成临时密码并重置用户密码" : "管理员手动设置新密码");
        userPasswordResetRecordMapper.insert(record);
    }

    @Override
    public UserVO updateAvatar(Long userId, String avatarUrl) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        user.setAvatar(avatarUrl);
        userMapper.updateById(user);
        return ConvertUtil.toUserVO(user);
    }

    @Override
    public UserStatsVO getUserStats(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        UserStatsVO stats = new UserStatsVO();

        LambdaQueryWrapper<Reservation> baseWrapper = new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId);
        stats.setTotalReservations(reservationMapper.selectCount(baseWrapper));

        stats.setPendingReservations(reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getUserId, userId)
                        .eq(Reservation::getStatus, "pending")));

        stats.setApprovedReservations(reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getUserId, userId)
                        .eq(Reservation::getStatus, "approved")));

        stats.setCompletedReservations(reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getUserId, userId)
                        .eq(Reservation::getStatus, "completed")));

        stats.setRejectedReservations(reservationMapper.selectCount(
                new LambdaQueryWrapper<Reservation>()
                        .eq(Reservation::getUserId, userId)
                        .eq(Reservation::getStatus, "rejected")));

        if (user.getCreatedAt() != null) {
            stats.setRegisteredDays(ChronoUnit.DAYS.between(user.getCreatedAt(), BusinessTime.now()));
        }

        return stats;
    }
}
