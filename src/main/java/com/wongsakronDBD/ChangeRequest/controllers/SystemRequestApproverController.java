package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverResponseDto;
import com.wongsakronDBD.ChangeRequest.services.SystemRequestApproverService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * จัดการ "ผู้อนุมัติคำร้อง" ประจำระบบ (ADMIN)
 */
@RestController
@RequestMapping("/system-request-approvers")
public class SystemRequestApproverController {

    private final SystemRequestApproverService service;

    public SystemRequestApproverController(SystemRequestApproverService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SystemRequestApproverResponseDto>> list(@RequestParam UUID systemId) {
        return ResponseEntity.ok(service.listBySystem(systemId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SystemRequestApproverResponseDto> create(@Valid @RequestBody SystemRequestApproverRequestDto dto) {
        return ResponseEntity.ok(service.create(dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.ok().build();
    }
}
