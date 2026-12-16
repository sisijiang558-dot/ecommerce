package com.example.demo.service;
import com.example.demo.entity.User;
public interface UserService {
   void register(User user);
   User login(String username, String password);
   User getUserinfo(Long id);
   void updatePassword(Long userId, String oldPassword, String newPassword);
   void updateUserInfo(Long userId, User updateUser);
   void logout(Long userId);
 }