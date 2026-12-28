package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.FormDraftDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.FormDraftService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ฉบับร่างของฟอร์มใน modal — บันทึก/อ่าน/ลบ draft แยกตามคำร้อง + ขั้นตอน + ผู้ใช้
 * (ไม่เปลี่ยนสถานะคำร้อง ไม่ trigger การแจ้งเตือนใด ๆ)
 */
@RestController
@RequestMapping("/change-requests/{id}/form-draft/{step}")
public class FormDraftController {

    private final FormDraftService formDraftService;
    private final ChangeRequestService changeRequestService;
    private final UserRepository userRepository;

    public FormDraftController(FormDraftService formDraftService, ChangeRequestService changeRequestService,
                               UserRepository userRepository) {
        this.formDraftService = formDraftService;
        this.changeRequestService = changeRequestService;
        this.userRepository = userRepository;
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้"));
    }

    private void requireView(UUID id, User user) {
        if (!changeRequestService.canView(id, user)) {
            throw new AccessDeniedException("ไม่มีสิทธิ์เข้าถึงคำร้องนี้");
        }
    }

    @GetMapping
    public ResponseEntity<Map<String, String>> get(@PathVariable UUID id, @PathVariable String step,
                                                   @AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUser(userDetails);
        requireView(id, user);
        String payload = formDraftService.getPayload(id, step, user.getId());
        Map<String, String> body = new LinkedHashMap<>();
        body.put("payload", payload == null ? "" : payload);
        return ResponseEntity.ok(body);
    }

    @PutMapping
    public ResponseEntity<Map<String, String>> save(@PathVariable UUID id, @PathVariable String step,
                                                    @RequestBody FormDraftDto dto,
                                                    @AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUser(userDetails);
        requireView(id, user);
        String saved = formDraftService.savePayload(id, step, user.getId(), dto.getPayload());
        Map<String, String> body = new LinkedHashMap<>();
        body.put("payload", saved == null ? "" : saved);
        return ResponseEntity.ok(body);
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable UUID id, @PathVariable String step,
                                       @AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUser(userDetails);
        requireView(id, user);
        formDraftService.delete(id, step, user.getId());
        return ResponseEntity.noContent().build();
    }
}
