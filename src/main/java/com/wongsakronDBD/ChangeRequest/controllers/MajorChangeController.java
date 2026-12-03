package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorAnalysisDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorCancelDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorCloseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorDecisionDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorMeetingDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorMinutesDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorPlanDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorResultDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.MajorStateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.MajorChangeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Workflow การเปลี่ยนแปลงระดับ Major (ISMS-3FM-011)
 * ทุก endpoint จะถูกปฏิเสธถ้าคำร้องไม่ใช่ changeType = MAJOR (guard อยู่ใน MajorChangeService)
 */
@RestController
@RequestMapping("/change-requests/{id}/major")
public class MajorChangeController {

    private final MajorChangeService majorChangeService;
    private final UserRepository userRepository;

    public MajorChangeController(MajorChangeService majorChangeService, UserRepository userRepository) {
        this.majorChangeService = majorChangeService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<MajorStateDto> getState(@PathVariable UUID id,
                                                  @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.getState(id, currentUser(userDetails)));
    }

    @PostMapping("/meeting")
    public ResponseEntity<ChangeRequestResponseDto> scheduleMeeting(@PathVariable UUID id,
            @RequestBody MajorMeetingDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.scheduleMeeting(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/analysis")
    public ResponseEntity<ChangeRequestResponseDto> recordAnalysis(@PathVariable UUID id,
            @RequestBody MajorAnalysisDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.recordAnalysis(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/minutes")
    public ResponseEntity<ChangeRequestResponseDto> recordMinutes(@PathVariable UUID id,
            @RequestBody MajorMinutesDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.recordMinutes(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/plan")
    public ResponseEntity<ChangeRequestResponseDto> savePlan(@PathVariable UUID id,
            @RequestBody MajorPlanDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.savePlan(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/submit-review")
    public ResponseEntity<ChangeRequestResponseDto> submitForCabReview(@PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.submitForCabReview(id, currentUser(userDetails)));
    }

    @PostMapping("/cab-decision")
    public ResponseEntity<ChangeRequestResponseDto> cabDecision(@PathVariable UUID id,
            @RequestBody MajorDecisionDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.cabDecision(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/result")
    public ResponseEntity<ChangeRequestResponseDto> recordResult(@PathVariable UUID id,
            @RequestBody MajorResultDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.recordResult(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/revise")
    public ResponseEntity<ChangeRequestResponseDto> revisePlan(@PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.revisePlan(id, currentUser(userDetails)));
    }

    @PostMapping("/close")
    public ResponseEntity<ChangeRequestResponseDto> closeAfterMonitoring(@PathVariable UUID id,
            @RequestBody MajorCloseDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.closeAfterMonitoring(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/cab-ack")
    public ResponseEntity<ChangeRequestResponseDto> cabAcknowledge(@PathVariable UUID id,
            @RequestBody(required = false) MajorCloseDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.cabAcknowledge(id, dto, currentUser(userDetails)));
    }

    @PostMapping("/cancel")
    public ResponseEntity<ChangeRequestResponseDto> cancel(@PathVariable UUID id,
            @RequestBody MajorCancelDto dto, @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(majorChangeService.cancel(id, dto, currentUser(userDetails)));
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }
}
