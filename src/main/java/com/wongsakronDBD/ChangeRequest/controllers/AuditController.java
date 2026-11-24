package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditPreviewDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * หน้า "รายงานย้อนหลัง / ออดิท" — read-only, ภาพรวมทั้งองค์กร
 * อนุญาตเฉพาะ 5 บทบาท (ไม่รวม Requester จึงเรียกตรงจะได้ 403)
 */
@RestController
@RequestMapping("/change-requests/audit")
@PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER','SERVICE_OWNER','ASSIGNEE','ADMIN')")
public class AuditController {

    private final ChangeRequestService changeRequestService;
    private final UserRepository userRepository;

    public AuditController(ChangeRequestService changeRequestService, UserRepository userRepository) {
        this.changeRequestService = changeRequestService;
        this.userRepository = userRepository;
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้"));
    }

    @GetMapping
    public ResponseEntity<Page<AuditItemDto>> list(
            @ModelAttribute AuditFilterDto filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserDetails userDetails) {
        PageRequest pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(changeRequestService.getAuditList(filter, pageable, currentUser(userDetails)));
    }

    @GetMapping("/groups")
    public ResponseEntity<List<AuditGroupDto>> groups(
            @ModelAttribute AuditFilterDto filter,
            @RequestParam(defaultValue = "system") String groupBy,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(changeRequestService.getAuditGroups(filter, groupBy, currentUser(userDetails)));
    }

    @GetMapping("/summary")
    public ResponseEntity<AuditSummaryDto> summary(
            @ModelAttribute AuditFilterDto filter,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(changeRequestService.getAuditSummary(filter, currentUser(userDetails)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuditPreviewDto> preview(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(changeRequestService.getAuditPreview(id, currentUser(userDetails)));
    }
}
