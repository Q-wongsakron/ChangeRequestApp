package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.EmergencyChangeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Workflow การเปลี่ยนแปลงระดับ Emergency (ISMS 2569-V1.0)
 * ทุก endpoint ถูกปฏิเสธถ้าคำร้องไม่ใช่ changeType = EMERGENCY (guard อยู่ใน EmergencyChangeService)
 */
@RestController
@RequestMapping("/change-requests/{id}/emergency")
public class EmergencyChangeController {

    private final EmergencyChangeService service;
    private final UserRepository userRepository;

    public EmergencyChangeController(EmergencyChangeService service, UserRepository userRepository) {
        this.service = service;
        this.userRepository = userRepository;
    }

    private User me(UserDetails ud) {
        return userRepository.findByUsername(ud.getUsername()).orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }

    @GetMapping
    public ResponseEntity<EmergencyStateDto> getState(@PathVariable UUID id, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.getState(id, me(ud)));
    }

    @PostMapping("/declare")
    public ResponseEntity<ChangeRequestResponseDto> declare(@PathVariable UUID id,
            @RequestBody EmergencyDeclareDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.declare(id, dto, me(ud)));
    }

    @PostMapping("/start-plan")
    public ResponseEntity<ChangeRequestResponseDto> startPlan(@PathVariable UUID id, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.startPlan(id, me(ud)));
    }

    @PostMapping("/start-implement")
    public ResponseEntity<ChangeRequestResponseDto> startImplement(@PathVariable UUID id, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.startImplement(id, me(ud)));
    }

    @PostMapping("/plan")
    public ResponseEntity<ChangeRequestResponseDto> savePlan(@PathVariable UUID id,
            @RequestBody EmergencyPlanDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.savePlan(id, dto, me(ud)));
    }

    @PostMapping("/begin-implement")
    public ResponseEntity<ChangeRequestResponseDto> beginImplement(@PathVariable UUID id, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.beginImplement(id, me(ud)));
    }

    @PostMapping("/result")
    public ResponseEntity<ChangeRequestResponseDto> recordResult(@PathVariable UUID id,
            @RequestBody EmergencyResultDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.recordResult(id, dto, me(ud)));
    }

    @PostMapping("/revise")
    public ResponseEntity<ChangeRequestResponseDto> revisePlan(@PathVariable UUID id, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.revisePlan(id, me(ud)));
    }

    @PostMapping("/close")
    public ResponseEntity<ChangeRequestResponseDto> closeMonitoring(@PathVariable UUID id,
            @RequestBody(required = false) EmergencyReviewDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.closeMonitoring(id, dto, me(ud)));
    }

    @PostMapping("/impact")
    public ResponseEntity<ChangeRequestResponseDto> logImpact(@PathVariable UUID id,
            @RequestBody EmergencyReviewDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.logImpact(id, dto, me(ud)));
    }

    @PostMapping("/approve")
    public ResponseEntity<ChangeRequestResponseDto> approve(@PathVariable UUID id,
            @RequestBody EmergencyApproveDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.approve(id, dto, me(ud)));
    }

    @PostMapping("/sv-ack")
    public ResponseEntity<ChangeRequestResponseDto> svAcknowledge(@PathVariable UUID id,
            @RequestBody(required = false) EmergencyReviewDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.svAcknowledge(id, dto, me(ud)));
    }

    @PostMapping("/so-review")
    public ResponseEntity<ChangeRequestResponseDto> soReview(@PathVariable UUID id,
            @RequestBody(required = false) EmergencyReviewDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.soReview(id, dto, me(ud)));
    }

    @PostMapping("/cm-report")
    public ResponseEntity<ChangeRequestResponseDto> cmReport(@PathVariable UUID id,
            @RequestBody(required = false) EmergencyReviewDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.cmReport(id, dto, me(ud)));
    }

    @PostMapping("/cancel")
    public ResponseEntity<ChangeRequestResponseDto> cancel(@PathVariable UUID id,
            @RequestBody EmergencyCancelDto dto, @AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(service.cancel(id, dto, me(ud)));
    }
}
