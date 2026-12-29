package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.StandardChangeRecordDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.StandardChangeRecordService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * แบบบันทึกรายการเปลี่ยนแปลง (Standard Change) + แบบบันทึกแผนกู้คืนระบบ — ISMS-3FM-012
 * เฉพาะ CR ที่เป็น Standard (Pre-Approved)
 */
@RestController
@RequestMapping("/change-requests/{id}/standard-record")
public class StandardChangeRecordController {

    private final StandardChangeRecordService standardChangeRecordService;
    private final UserRepository userRepository;

    public StandardChangeRecordController(StandardChangeRecordService standardChangeRecordService,
                                          UserRepository userRepository) {
        this.standardChangeRecordService = standardChangeRecordService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<StandardChangeRecordDto> get(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(standardChangeRecordService.get(id, currentUser(userDetails)));
    }

    @PutMapping
    public ResponseEntity<StandardChangeRecordDto> save(
            @PathVariable UUID id,
            @RequestBody StandardChangeRecordDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(standardChangeRecordService.save(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/submit")
    public ResponseEntity<StandardChangeRecordDto> submitForAcknowledgement(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(standardChangeRecordService.submitForAcknowledgement(id, currentUser(userDetails)));
    }

    @PostMapping("/acknowledge")
    @PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER','ADMIN')")
    public ResponseEntity<StandardChangeRecordDto> acknowledge(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(standardChangeRecordService.acknowledge(id, currentUser(userDetails)));
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }
}
