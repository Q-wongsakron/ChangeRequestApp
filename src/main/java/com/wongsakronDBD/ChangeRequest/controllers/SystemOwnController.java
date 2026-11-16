package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;
import com.wongsakronDBD.ChangeRequest.services.SystemOwnService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/systems")
public class SystemOwnController {

    private final SystemOwnService systemOwnService;

    public SystemOwnController(SystemOwnService systemOwnService) {
        this.systemOwnService = systemOwnService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHANGE_MANAGER')")
    public ResponseEntity<SystemsOwnResponseDto> create(@Valid @RequestBody SystemsOwnCreateDto dto){
        return ResponseEntity.ok(systemOwnService.create(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHANGE_MANAGER')")
    public ResponseEntity<SystemsOwnResponseDto> update(@PathVariable UUID id, @RequestBody SystemsOwnCreateDto dto){
        return ResponseEntity.ok(systemOwnService.update(id, dto));
    }

    @GetMapping
    public ResponseEntity<List<SystemsOwnResponseDto>> getAll(){
        return ResponseEntity.ok(systemOwnService.getAll());
    }
}
