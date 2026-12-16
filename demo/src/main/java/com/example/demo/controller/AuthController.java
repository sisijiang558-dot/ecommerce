package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.LoginRequest;
import com.example.demo.entity.User;
import com.example.demo.service.UserService;
import com.example.demo.utils.JwtUtils;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtUtils jwtUtils;

    AuthController(UserService userService, JwtUtils jwtUtils) {
        this.userService = userService;
        this.jwtUtils = jwtUtils;
    }

    @PostMapping("/register")
    public Result<?> register(@RequestBody User user) {
        userService.register(user);
        return Result.success("注册成功");
    }

    @PostMapping("/login")
public Result<?> login(@RequestBody LoginRequest req) {
    User user = userService.login(req.getUsername(), req.getPassword());

    Map<String, Object> data = new HashMap<>();
    data.put("token", jwtUtils.generateToken(
            user.getId(),
            user.getUsername(),
            user.getTokenVersion()
    ));
    data.put("username", user.getUsername());
    data.put("nickname", user.getNickname());
    return Result.success(data);
}

    @PostMapping("/logout")
public Result<?> logout(HttpServletRequest request) {
    Long userId = (Long) request.getAttribute("userId");
    userService.logout(userId);
    return Result.success("退出登录成功");
}
}