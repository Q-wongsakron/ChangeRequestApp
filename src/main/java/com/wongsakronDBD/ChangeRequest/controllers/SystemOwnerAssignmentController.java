package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.SystemOwnerAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * จัดการการมอบหมาย System Owner (ระบบ + สาย Hardware/Application)
 * - การเพิ่ม/ลบ: ADMIN
 * - /me: ผู้ใช้ที่ล็อกอินดูของตัวเองได้
 */
@RestController
@RequestMapping("/system-owner-assignments")
public class SystemOwnerAssignmentController {

    private final SystemOwnerAssignmentService service;
    private final UserRepository userRepository;

    public SystemOwnerAssignmentController(SystemOwnerAssignmentService service, UserRepository userRepository) {
        this.service = service;
        this.userRepository = userRepository;
    }

    private User current(UserDetails ud) {
        return userRepository.findByUsername(ud.getUsername()).orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้"));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SystemOwnerAssignmentResponseDto>> list(@RequestParam UUID systemId) {
        return ResponseEntity.ok(service.listBySystem(systemId));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SystemOwnerAssignmentResponseDto>> all() {
        return ResponseEntity.ok(service.listAll());
    }

    @GetMapping("/me")
    public ResponseEntity<List<SystemOwnerAssignmentResponseDto>> mine(@AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.listMine(current(ud)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SystemOwnerAssignmentResponseDto> create(@Valid @RequestBody SystemOwnerAssignmentRequestDto dto) {
        return ResponseEntity.ok(service.create(dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok().build();
    }
}
