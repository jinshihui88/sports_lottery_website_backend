package com.sports.lottery.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.sports.lottery.dto.LoginRequest;
import com.sports.lottery.dto.LoginResult;
import com.sports.lottery.dto.RegisterRequest;
import com.sports.lottery.entity.User;

/**
 * 用户服务接口
 * 
 * @author CodeBuddy
 * @since 2024-01-01
 */
public interface UserService extends IService<User> {
    
    /**
     * 用户注册
     * 
     * @param request 注册请求
     * @return 注册结果
     */
    boolean register(RegisterRequest request);
    
    /**
     * 用户登录
     * 
     * @param request 登录请求
     * @return 登录结果，包含JWT Token和用户信息
     */
    LoginResult login(LoginRequest request);
    
    /**
     * 根据用户名查询用户
     * 
     * @param username 用户名
     * @return 用户信息
     */
    User getUserByUsername(String username);
    
    /**
     * 更新用户信息
     * 
     * @param user 用户信息
     * @return 更新结果
     */
    boolean updateUserInfo(User user);
    
    /**
     * 修改密码
     * 
     * @param userId 用户ID
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     * @return 修改结果
     */
    boolean changePassword(Long userId, String oldPassword, String newPassword);

    /**
     * 当用户最后登录时间为空时补写当前时间（用于沿用有效 Token 但库中时间缺失的场景）
     *
     * @param userId 用户ID
     */
    void ensureLastLoginTime(Long userId);
}