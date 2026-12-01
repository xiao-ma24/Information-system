package com.lab.reservation.service;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.vo.UserStatsVO;
import com.lab.reservation.vo.UserVO;

public interface UserService {
    PageResult<UserVO> getUserList(int page, int size, String keyword, String role);
    UserVO getUser(Long id);
    UserVO updateUser(Long id, UserVO params);
    UserVO updateProfile(Long userId, String realName, String email, String phone);
    void changePassword(Long userId, String oldPassword, String newPassword);
    void resetPassword(Long adminId, Long userId, String newPassword, boolean temporary);
    UserVO updateAvatar(Long userId, String avatarUrl);
    UserStatsVO getUserStats(Long userId);
}
