package com.example.demo.interceptor;
import com.example.demo.common.Result;
import com.example.demo.entity.User;
import com.example.demo.mapper.UserMapper;
import com.example.demo.utils.JwtUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;

    public AuthInterceptor(JwtUtils jwtUtils, UserMapper userMapper) {
        this.jwtUtils = jwtUtils;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equals(request.getMethod())) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return sendUnauthorizedResponse(response, "未登录或缺少凭证");
        }

        String token = authHeader.substring(7);

        try {
            Long userId = jwtUtils.getUserIdFromToken(token);
            Integer tokenVersion = jwtUtils.getTokenVersionFromToken(token);

            User user = userMapper.selectById(userId);
            if (user == null) {
                return sendUnauthorizedResponse(response, "账号不存在或已注销");
            }
            if (user.getStatus() == null || user.getStatus() != 1) {
                return sendUnauthorizedResponse(response, "账号已被禁用");
            }

            int dbVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
            if (dbVersion != tokenVersion) {
                return sendUnauthorizedResponse(response, "登录已失效，请重新登录");
            }

            request.setAttribute("userId", userId);
            request.setAttribute("token", token);
            return true;
        } catch (Exception e) {
            return sendUnauthorizedResponse(response, "登录已过期，请重新登录");
        }
    }

    private boolean sendUnauthorizedResponse(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(new ObjectMapper().writeValueAsString(Result.error(401, msg)));
        return false;
    }
}