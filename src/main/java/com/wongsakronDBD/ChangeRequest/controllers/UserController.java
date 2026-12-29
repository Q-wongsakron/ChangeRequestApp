package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RegisterRequest;
import com.wongsakronDBD.ChangeRequest.domain.dtos.UserResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.UserUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.UserMapper;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.UserService;
import com.wongsakronDBD.ChangeRequest.services.UserSignatureService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserRepository userRepository;
    private final UserService userService;
    private final UserMapper userMapper;
    private final UserSignatureService userSignatureService;

    public UserController(UserRepository userRepository, UserService userService, UserMapper userMapper,
                          UserSignatureService userSignatureService) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.userMapper = userMapper;
        this.userSignatureService = userSignatureService;
    }

    private User current(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }

    private boolean isAdmin(User user) {
        return user.getRoles().stream().anyMatch(r -> r.getRole() == Role.ADMIN);
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(userMapper.toDto(current(userDetails.getUsername())));
    }

    /** แก้ไขข้อมูลส่วนตัวของตัวเอง (ไม่แก้ role/รหัสผ่าน) */
    @PutMapping("/me")
    public ResponseEntity<UserResponseDto> updateMe(@RequestBody UserUpdateDto dto,
                                                    @AuthenticationPrincipal UserDetails userDetails) {
        User user = current(userDetails.getUsername());
        if (dto.getFullName() != null && !dto.getFullName().isBlank()) user.setFullName(dto.getFullName().trim());
        if (dto.getEmail() != null && !dto.getEmail().isBlank()) user.setEmail(dto.getEmail().trim());
        if (dto.getPosition() != null) user.setPosition(dto.getPosition().trim());
        if (dto.getDepartment() != null) user.setDepartment(dto.getDepartment().trim());
        if (dto.getPhone() != null) user.setPhone(dto.getPhone().trim());
        if (dto.getLineUserId() != null) user.setLineUserId(dto.getLineUserId().isBlank() ? null : dto.getLineUserId().trim());
        if (dto.getDiscordUserId() != null) user.setDiscordUserId(dto.getDiscordUserId().isBlank() ? null : dto.getDiscordUserId().trim());
        userRepository.save(user);
        return ResponseEntity.ok(userMapper.toDto(user));
    }

    /* ---------- ลายเซ็นผู้ใช้ (ของตัวเองเท่านั้น) ---------- */
    @PostMapping(value = "/me/signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> uploadSignature(@RequestParam("file") MultipartFile file,
                                                              @AuthenticationPrincipal UserDetails userDetails) throws IOException {
        User user = current(userDetails.getUsername());
        userSignatureService.save(user, file);
        return ResponseEntity.ok(Map.of("hasSignature", true));
    }

    @GetMapping("/me/signature")
    public ResponseEntity<byte[]> getSignature(@AuthenticationPrincipal UserDetails userDetails) {
        User user = current(userDetails.getUsername());
        Optional<byte[]> bytes = userSignatureService.get(user);
        if (bytes.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(bytes.get());
    }

    @DeleteMapping("/me/signature")
    public ResponseEntity<Void> deleteSignature(@AuthenticationPrincipal UserDetails userDetails) {
        User user = current(userDetails.getUsername());
        userSignatureService.delete(user);
        return ResponseEntity.ok().build();
    }

    /**
     * รายชื่อผู้ใช้ — จำกัดเฉพาะบทบาทที่ต้องใช้เลือกผู้รับผิดชอบ/เจ้าของระบบ
     * และปิดบัง LINE User ID หากผู้เรียกไม่ใช่ ADMIN
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SYSTEM_OWNER','SERVICE_OWNER','CHANGE_MANAGER','CAB')")
    public ResponseEntity<Page<UserResponseDto>> list(@RequestParam(required = false) Role role,
                                                      @RequestParam(required = false) String q,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "10") int size,
                                                      @AuthenticationPrincipal UserDetails userDetails) {
        User caller = current(userDetails.getUsername());
        boolean admin = isAdmin(caller);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 1000),
                Sort.by(Sort.Direction.ASC, "fullName"));
        String query = (q == null) ? "" : q.trim();   // ส่ง "" แทน null เพื่อป้องกันปัญหา type ของพารามิเตอร์ใน SQL

        Page<UserResponseDto> result = userRepository.search(role, query, pageable).map(u -> {
            UserResponseDto dto = userMapper.toDto(u);
            if (!admin && !u.getId().equals(caller.getId())) {
                dto.setLineUserId(null);   // ไม่เปิดเผย LINE ID ของคนอื่นให้ผู้ที่ไม่ใช่ ADMIN
        dto.setDiscordUserId(null);
            }
            return dto;
        });

        return ResponseEntity.ok(result);
    }

    /** สร้างผู้ใช้ (เฉพาะ ADMIN) — กำหนดบทบาทได้ตามต้องการ */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponseDto> create(@RequestBody RegisterRequest request) {
        return ResponseEntity.ok(userService.create(request, request.getRoles()));
    }

    /** เปิด/ปิดใช้งานบัญชี (เฉพาะ ADMIN) */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponseDto> setStatus(@PathVariable UUID id, @RequestParam boolean active) {
        return ResponseEntity.ok(userService.setActive(id, active));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<UserResponseDto> update(@PathVariable UUID id, @RequestBody UserUpdateDto dto) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));

        if (dto.getUsername() != null && !dto.getUsername().isBlank()) {
            String newUsername = dto.getUsername().trim();
            if (!newUsername.equals(user.getUsername())) {
                if (userRepository.findByUsername(newUsername).isPresent()) {
                    throw new IllegalArgumentException("ชื่อผู้ใช้นี้ถูกใช้งานแล้ว");
                }
                user.setUsername(newUsername);
            }
        }
        if (dto.getActive() != null) user.setActive(dto.getActive());
        if (dto.getFullName() != null && !dto.getFullName().isBlank()) user.setFullName(dto.getFullName().trim());
        if (dto.getEmail() != null && !dto.getEmail().isBlank()) user.setEmail(dto.getEmail().trim());
        if (dto.getPosition() != null) user.setPosition(dto.getPosition());
        if (dto.getDepartment() != null) user.setDepartment(dto.getDepartment());
        if (dto.getPhone() != null) user.setPhone(dto.getPhone());
        if (dto.getLineUserId() != null) user.setLineUserId(dto.getLineUserId().isBlank() ? null : dto.getLineUserId().trim());
        if (dto.getDiscordUserId() != null) user.setDiscordUserId(dto.getDiscordUserId().isBlank() ? null : dto.getDiscordUserId().trim());

        if (dto.getRoles() != null && !dto.getRoles().isEmpty()) {
            user.getRoles().clear();
            List<UserRole> newRoles = new ArrayList<>();
            for (Role role : dto.getRoles()) {
                UserRole ur = new UserRole();
                ur.setUser(user);
                ur.setRole(role);
                newRoles.add(ur);
            }
            user.getRoles().addAll(newRoles);
        }

        return ResponseEntity.ok(userMapper.toDto(userRepository.save(user)));
    }

    /** ตั้ง/รีเซ็ตรหัสผ่านของผู้ใช้ (เฉพาะ ADMIN) */
    @PutMapping("/{id}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id, @RequestBody Map<String, String> body) {
        userService.resetPassword(id, body == null ? null : body.get("password"));
        return ResponseEntity.noContent().build();
    }

    /** ลบผู้ใช้ (เฉพาะ ADMIN) */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        userService.delete(id, current(userDetails.getUsername()));
        return ResponseEntity.noContent().build();
    }
}
