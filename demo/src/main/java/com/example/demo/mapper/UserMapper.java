package com.example.demo.mapper;
import com.example.demo.entity.User;
import org.apache.ibatis.annotations.Mapper;
@Mapper
public interface UserMapper {
    void insert(User user);
    User selectByUsername(String username);
    User selectById(Long id);
    void updateUserInfo(User user);
    void updateLastLoginTime(Long id);
    void updatePassword(User user);
    void incrementTokenVersion(Long userId);
}