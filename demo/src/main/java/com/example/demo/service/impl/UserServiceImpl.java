package com.example.demo.service.impl;
import com.example.demo.common.NotFoundException;
import com.example.demo.entity.User;
import com.example.demo.mapper.UserMapper;
import com.example.demo.service.UserService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class UserServiceImpl implements UserService{
   private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    UserServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }
    @Override
    @Transactional
    public void register(User user) { 
        String username = user.getUsername();
        String password = user.getPassword();
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空");}
        if (password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("密码不能为空");}
         if (password.length()<=5||password.length() >=20) {
            throw new IllegalArgumentException("密码长度需为 6-19 位");}
        if(username.length() > 10) {
            throw new IllegalArgumentException("用户名长度不能大于10");}
        if(userMapper.selectByUsername(user.getUsername()) != null) {
            throw new IllegalArgumentException("用户名已存在");}
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setNickname(user.getUsername());
        user.setDeleted(0);
        user.setStatus(1);
        userMapper.insert(user);
    }
    @Override
    public User login(String username, String password) {
        User user = userMapper.selectByUsername(username);
        if (user == null || password == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new SecurityException("账号已被禁用");
        }
        userMapper.updateLastLoginTime(user.getId());
        user.setPassword(null);
        return user;
    }
    @Override
    public void updateUserInfo(Long userId, User updateUser) {
    User user = userMapper.selectById(userId);
    if (user == null) {
        throw new NotFoundException("用户不存在");
    }

    // 只处理前端传了的昵称
    if (updateUser.getNickname() != null) {
        updateUser.setNickname(updateUser.getNickname().strip());
        if (updateUser.getNickname().isEmpty()) {
            throw new IllegalArgumentException("昵称不能为空");
        }
    }
    // 强制使用当前登录用户 id，防止前端篡改
    updateUser.setId(userId);
    // 动态更新：只更新非空字段
    userMapper.updateUserInfo(updateUser);
}
    @Override
    public void updatePassword(Long userId, String oldPassword, String newPassword) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new NotFoundException("用户不存在");
        }
        if (oldPassword == null || !passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new IllegalArgumentException("原密码错误");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            throw new IllegalArgumentException("新密码不能为空");
        }
        if (newPassword.length() <= 5 || newPassword.length() >= 20) {
            throw new IllegalArgumentException("新密码长度需为 6-19 位");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updatePassword(user);
    }
    @Override
    public User getUserinfo(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new NotFoundException("用户不存在");
        }
        // 不把密码哈希返回给前端
        user.setPassword(null);
        return user;
    }
    @Override
    public void logout(Long userId) {
    User user = userMapper.selectById(userId);
    if (user == null) {
        throw new NotFoundException("用户不存在");
    }
    userMapper.incrementTokenVersion(userId);
}
}