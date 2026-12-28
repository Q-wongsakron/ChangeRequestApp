package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.SystemsOwnMapper;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.SystemOwnService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SystemOwnServiceImpl implements SystemOwnService {
    private final UserRepository userRepository;
    private final SystemsOwnRepository systemsOwnRepository;
    private final SystemsOwnMapper systemsOwnMapper;

    public SystemOwnServiceImpl(UserRepository userRepository, SystemsOwnRepository systemsOwnRepository, SystemsOwnMapper systemsOwnMapper) {
        this.userRepository = userRepository;
        this.systemsOwnRepository = systemsOwnRepository;
        this.systemsOwnMapper = systemsOwnMapper;
    }

    @Override
    public SystemsOwnResponseDto create(SystemsOwnCreateDto dto) {
        User serviceOwner = userRepository.findById(dto.getServiceOwnerId())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน (Service Owner)"));
        if (serviceOwner.getRoles().stream().noneMatch(r -> r.getRole() == Role.SERVICE_OWNER)) {
            throw new IllegalArgumentException("ผู้ใช้งานที่เลือกไม่มีสิทธิ์ Service Owner");
        }

        User systemOwner = null;
        if (dto.getSystemOwnerId() != null) {
            systemOwner = userRepository.findById(dto.getSystemOwnerId())
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน (System Owner)"));
            if (systemOwner.getRoles().stream().noneMatch(r -> r.getRole() == Role.SYSTEM_OWNER)) {
                throw new IllegalArgumentException("ผู้ใช้งานที่เลือกไม่มีสิทธิ์ System Owner");
            }
        }

        SystemsOwn system = new SystemsOwn();
        system.setName(dto.getName());
        system.setDescription(dto.getDescription());
        system.setSystemOwn(systemOwner);
        system.setServiceOwn(serviceOwner);
        system.setInScope(dto.getInScope() == null ? Boolean.TRUE : dto.getInScope());

        SystemsOwn saved = systemsOwnRepository.save(system);

        return systemsOwnMapper.toDto(saved);
    }

    public List<SystemsOwnResponseDto> getAll() {
        return systemsOwnRepository.findAll().stream().map(systemsOwnMapper::toDto).toList();
    }

    @Override
    public SystemsOwnResponseDto update(java.util.UUID id, SystemsOwnCreateDto dto) {
        SystemsOwn system = systemsOwnRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            system.setName(dto.getName().trim());
        }
        if (dto.getDescription() != null) {
            system.setDescription(dto.getDescription());
        }
        if (dto.getSystemOwnerId() != null) {
            User systemOwner = userRepository.findById(dto.getSystemOwnerId())
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน (System Owner)"));
            if (systemOwner.getRoles().stream().noneMatch(r -> r.getRole() == Role.SYSTEM_OWNER)) {
                throw new IllegalArgumentException("ผู้ใช้งานที่เลือกไม่มีสิทธิ์ System Owner");
            }
            system.setSystemOwn(systemOwner);
        }
        if (dto.getServiceOwnerId() != null) {
            User serviceOwner = userRepository.findById(dto.getServiceOwnerId())
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน (Service Owner)"));
            if (serviceOwner.getRoles().stream().noneMatch(r -> r.getRole() == Role.SERVICE_OWNER)) {
                throw new IllegalArgumentException("ผู้ใช้งานที่เลือกไม่มีสิทธิ์ Service Owner");
            }
            system.setServiceOwn(serviceOwner);
        }
        if (dto.getInScope() != null) {
            system.setInScope(dto.getInScope());
        }

        return systemsOwnMapper.toDto(systemsOwnRepository.save(system));
    }
}
