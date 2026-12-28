package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemRequestApprover;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.SystemRequestApproverRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.SystemRequestApproverService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * จัดการ "ผู้อนุมัติคำร้อง" ประจำระบบ (เลือกได้หลายคน/ระบบ)
 * - ไม่จำกัด role ของผู้ใช้ (admin เลือก user คนไหนก็ได้)
 */
@Service
public class SystemRequestApproverServiceImpl implements SystemRequestApproverService {

    private final SystemRequestApproverRepository approverRepository;
    private final UserRepository userRepository;
    private final SystemsOwnRepository systemsOwnRepository;

    public SystemRequestApproverServiceImpl(SystemRequestApproverRepository approverRepository,
                                             UserRepository userRepository,
                                             SystemsOwnRepository systemsOwnRepository) {
        this.approverRepository = approverRepository;
        this.userRepository = userRepository;
        this.systemsOwnRepository = systemsOwnRepository;
    }

    @Override
    public List<SystemRequestApproverResponseDto> listBySystem(UUID systemId) {
        return approverRepository.findBySystemSystemId(systemId).stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public SystemRequestApproverResponseDto create(SystemRequestApproverRequestDto dto) {
        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId())
                .orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        if (approverRepository.existsByUserIdAndSystemSystemId(user.getId(), system.getSystemId())) {
            throw new IllegalArgumentException("มีผู้ใช้นี้เป็นผู้อนุมัติคำร้องของระบบนี้อยู่แล้ว");
        }

        SystemRequestApprover a = new SystemRequestApprover();
        a.setUser(user);
        a.setSystem(system);
        return toDto(approverRepository.save(a));
    }

    @Override
    @Transactional
    public void delete(UUID approverId) {
        approverRepository.deleteById(approverId);
    }

    @Override
    public boolean isApprover(UUID userId, UUID systemId) {
        if (userId == null || systemId == null) {
            return false;
        }
        return approverRepository.existsByUserIdAndSystemSystemId(userId, systemId);
    }

    @Override
    public boolean hasApprover(UUID systemId) {
        if (systemId == null) {
            return false;
        }
        return approverRepository.existsBySystemSystemId(systemId);
    }

    private SystemRequestApproverResponseDto toDto(SystemRequestApprover a) {
        SystemRequestApproverResponseDto dto = new SystemRequestApproverResponseDto();
        dto.setApproverId(a.getApproverId());
        if (a.getUser() != null) {
            dto.setUserId(a.getUser().getId());
            dto.setUserName(a.getUser().getFullName());
        }
        if (a.getSystem() != null) {
            dto.setSystemId(a.getSystem().getSystemId());
            dto.setSystemName(a.getSystem().getName());
        }
        dto.setCreatedAt(a.getCreatedAt());
        return dto;
    }
}
