package cn.net.hbl.ai.translation.controller;

import cn.net.hbl.ai.translation.dto.ApiResponse;
import cn.net.hbl.ai.translation.entity.User;
import cn.net.hbl.ai.translation.entity.UserMembership;
import cn.net.hbl.ai.translation.repository.UserMembershipRepository;
import cn.net.hbl.ai.translation.repository.UserRepository;
import cn.net.hbl.ai.translation.security.UserContext;
import cn.net.hbl.ai.translation.util.PasswordUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 当前登录用户的个人资料与密码管理接口
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@Validated
public class UserController {

    private final UserRepository userRepository;
    private final UserMembershipRepository userMembershipRepository;

    /**
     * 获取当前登录用户的真实资料
     */
    @GetMapping("/profile")
    public ApiResponse<Map<String, Object>> profile() {
        return ApiResponse.success(buildProfile(requireUser()));
    }

    /**
     * 更新昵称与邮箱
     */
    @PutMapping("/profile")
    public ApiResponse<Map<String, Object>> updateProfile(@RequestBody Map<String, Object> body) {
        User user = requireUser();
        String nickname = body.get("nickname") == null ? null : String.valueOf(body.get("nickname")).trim();
        String email = body.get("email") == null ? null : String.valueOf(body.get("email")).trim();
        if (nickname == null || nickname.isEmpty()) {
            throw new IllegalArgumentException("昵称不能为空");
        }
        if (nickname.length() > 100) {
            throw new IllegalArgumentException("昵称长度不能超过100个字符");
        }
        if (email == null || email.isEmpty()) {
            throw new IllegalArgumentException("邮箱不能为空");
        }
        if (email.length() > 100 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("邮箱格式不正确");
        }
        userRepository.findByEmail(email)
                .filter(other -> !other.getId().equals(user.getId()))
                .ifPresent(other -> {
                    throw new IllegalArgumentException("该邮箱已被其他账号使用");
                });
        user.setNickname(nickname);
        user.setEmail(email);
        User saved = userRepository.save(user);
        return ApiResponse.success("资料已更新", buildProfile(saved));
    }

    /**
     * 修改密码（需校验当前密码）
     */
    @PutMapping("/password")
    public ApiResponse<String> changePassword(@RequestBody Map<String, Object> body) {
        String oldPassword = body.get("oldPassword") == null ? "" : String.valueOf(body.get("oldPassword"));
        String newPassword = body.get("newPassword") == null ? "" : String.valueOf(body.get("newPassword"));
        if (oldPassword.isEmpty()) {
            throw new IllegalArgumentException("请输入当前密码");
        }
        if (newPassword.length() < 6 || newPassword.length() > 64) {
            throw new IllegalArgumentException("新密码长度需在6-64位之间");
        }
        User user = requireUser();
        if (!PasswordUtils.verifyPassword(oldPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("当前密码不正确");
        }
        user.setPasswordHash(PasswordUtils.hashPassword(newPassword, PasswordUtils.generateSalt()));
        userRepository.save(user);
        return ApiResponse.success("密码修改成功", "ok");
    }

    private User requireUser() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new IllegalArgumentException("未登录");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));
    }

    private Map<String, Object> buildProfile(User user) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("email", user.getEmail());
        data.put("phone", user.getPhone());
        data.put("nickname", user.getNickname());
        data.put("avatarUrl", user.getAvatarUrl());
        data.put("role", user.getRole() == null ? null : user.getRole().name());
        data.put("status", user.getStatus() == null ? null : user.getStatus().name());
        data.put("createdAt", user.getCreatedAt());
        data.put("lastLoginTime", user.getLastLoginTime());

        UserMembership membership = userMembershipRepository.findTopByUserIdOrderByEndAtDesc(user.getId()).orElse(null);
        boolean active = membership != null && membership.getEndAt() != null
                && membership.getEndAt().isAfter(LocalDateTime.now())
                && membership.getStatus() != null && "ACTIVE".equalsIgnoreCase(membership.getStatus().name());
        data.put("membershipActive", active);
        if (membership != null) {
            Map<String, Object> mi = new LinkedHashMap<>();
            mi.put("type", membership.getType() == null ? null : membership.getType().name());
            mi.put("status", membership.getStatus() == null ? null : membership.getStatus().name());
            mi.put("startAt", membership.getStartAt());
            mi.put("endAt", membership.getEndAt());
            mi.put("periodQuota", membership.getPeriodQuota());
            mi.put("periodUsed", membership.getPeriodUsed());
            mi.put("active", active);
            data.put("membership", mi);
        } else {
            data.put("membership", null);
        }
        return data;
    }
}
