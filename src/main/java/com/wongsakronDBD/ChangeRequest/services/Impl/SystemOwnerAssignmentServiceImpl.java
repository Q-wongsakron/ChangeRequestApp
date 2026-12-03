package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemOwnerAssignmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemOwnerAssignment;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.SystemOwnerAssignmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.SystemOwnerAssignmentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SystemOwnerAssignmentServiceImpl implements SystemOwnerAssignmentService {

    private final SystemOwnerAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final SystemsOwnRepository systemsOwnRepository;

    public SystemOwnerAssignmentServiceImpl(SystemOwnerAssignmentRepository assignmentRepository,
                                            UserRepository userRepository,
                                            SystemsOwnRepository systemsOwnRepository) {
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.systemsOwnRepository = systemsOwnRepository;
    }

    @Override
    public List<SystemOwnerAssignmentResponseDto> listBySystem(UUID systemId) {
        return assignmentRepository.findBySystemSystemId(systemId).stream().map(this::toDto).toList();
    }

    @Override
    public List<SystemOwnerAssignmentResponseDto> listAll() {
        return assignmentRepository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    public List<SystemOwnerAssignmentResponseDto> listMine(User currentUser) {
        return assignmentRepository.findByUserId(currentUser.getId()).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public SystemOwnerAssignmentResponseDto create(SystemOwnerAssignmentRequestDto dto) {
        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        if (user.getRoles().stream().noneMatch(r -> r.getRole() == Role.SYSTEM_OWNER)) {
            throw new IllegalArgumentException("ผู้ใช้งานที่เลือกไม่มีบทบาท System Owner");
        }
        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId())
                .orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        if (assignmentRepository.existsByUserIdAndSystemSystemIdAndOwnershipType(
                user.getId(), system.getSystemId(), dto.getOwnershipType())) {
            throw new IllegalArgumentException("มีผู้ใช้นี้ในระบบ+สายนี้อยู่แล้ว");
        }

        SystemOwnerAssignment a = new SystemOwnerAssignment();
        a.setUser(user);
        a.setSystem(system);
        a.setOwnershipType(dto.getOwnershipType());
        return toDto(assignmentRepository.save(a));
    }

    @Override
    @Transactional
    public void delete(UUID assignmentId) {
        assignmentRepository.deleteById(assignmentId);
    }

    @Override
    public boolean isAssigned(UUID userId, UUID systemId, ChangeCategory ownershipType) {
        if (userId == null || systemId == null || ownershipType == null) {
            return false;
        }
        return assignmentRepository.existsByUserIdAndSystemSystemIdAndOwnershipType(userId, systemId, ownershipType);
    }

    @Override
    public boolean hasOwner(UUID systemId, ChangeCategory ownershipType) {
        if (systemId == null || ownershipType == null) {
            return false;
        }
        return assignmentRepository.existsBySystemSystemIdAndOwnershipType(systemId, ownershipType);
    }

    @Override
    public boolean isAssignedToSystem(UUID userId, UUID systemId) {
        if (userId == null || systemId == null) {
            return false;
        }
        return assignmentRepository.existsByUserIdAndSystemSystemId(userId, systemId);
    }

    @Override
    public List<UUID> assignedSystemIds(UUID userId) {
        return assignmentRepository.findByUserId(userId).stream()
                .map(a -> a.getSystem().getSystemId())
                .distinct()
                .toList();
    }

    private SystemOwnerAssignmentResponseDto toDto(SystemOwnerAssignment a) {
        SystemOwnerAssignmentResponseDto dto = new SystemOwnerAssignmentResponseDto();
        dto.setAssignmentId(a.getAssignmentId());
        if (a.getUser() != null) {
            dto.setUserId(a.getUser().getId());
            dto.setUserName(a.getUser().getFullName());
        }
        if (a.getSystem() != null) {
            dto.setSystemId(a.getSystem().getSystemId());
            dto.setSystemName(a.getSystem().getName());
        }
        dto.setOwnershipType(a.getOwnershipType());
        dto.setCreatedAt(a.getCreatedAt());
        return dto;
    }
}
