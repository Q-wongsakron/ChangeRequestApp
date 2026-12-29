package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RegisterRequest;
import com.wongsakronDBD.ChangeRequest.domain.dtos.UserResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.UserMapper;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.UserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional
    public UserResponseDto create(RegisterRequest request, List<Role> roles) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        if (username.isBlank()) {
            throw new IllegalArgumentException("กรุณาระบุชื่อผู้ใช้");
        }
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("ชื่อผู้ใช้นี้ถูกใช้งานแล้ว");
        }
        if (request.getPassword() == null || request.getPassword().length() < 8) {
            throw new IllegalArgumentException("รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร");
        }
        if (roles == null || roles.isEmpty()) {
            throw new IllegalArgumentException("ต้องระบุอย่างน้อย 1 บทบาท");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        if (request.getLineUserId() != null && !request.getLineUserId().isBlank()) {
            user.setLineUserId(request.getLineUserId().trim());
        }
        if (request.getDiscordUserId() != null && !request.getDiscordUserId().isBlank()) {
            user.setDiscordUserId(request.getDiscordUserId().trim());
        }
        user.setActive(true);

        List<UserRole> userRoles = roles.stream().map(role -> {
            UserRole ur = new UserRole();
            ur.setUser(user);
            ur.setRole(role);
            return ur;
        }).toList();
        user.setRoles(new java.util.ArrayList<>(userRoles));

        return userMapper.toDto(userRepository.save(user));
    }

    @Override
    @Transactional
    public UserResponseDto setActive(UUID userId, boolean active) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        user.setActive(active);
        return userMapper.toDto(userRepository.save(user));
    }

    @Override
    @Transactional
    public void resetPassword(UUID userId, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("รหัสผ่านต้องมีอย่างน้อย 8 ตัวอักษร");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void delete(UUID userId, User currentUser) {
        if (userId.equals(currentUser.getId())) {
            throw new IllegalArgumentException("ไม่สามารถลบบัญชีของตัวเองได้");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));

        boolean isAdmin = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(r -> r.getRole() == Role.ADMIN);
        if (isAdmin) {
            long adminCount = userRepository.search(Role.ADMIN, "", Pageable.unpaged()).getTotalElements();
            if (adminCount <= 1) {
                throw new IllegalStateException("ลบผู้ดูแลระบบคนสุดท้ายไม่ได้");
            }
        }

        try {
            userRepository.delete(user);
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException(
                    "ลบผู้ใช้นี้ไม่ได้ เพราะมีข้อมูลอ้างอิงในระบบ (คำร้อง/ประวัติการดำเนินการ/ระบบที่ดูแล) — แนะนำให้ใช้ \"ปิดใช้งาน\" แทน");
        }
    }

    @Override
    public boolean isBootstrap() {
        return userRepository.count() == 0;
    }
}
