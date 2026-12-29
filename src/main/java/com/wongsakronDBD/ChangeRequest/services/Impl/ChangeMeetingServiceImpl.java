package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeMeetingDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeMeetingResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeMeeting;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeMeetingRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeMeetingService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class ChangeMeetingServiceImpl implements ChangeMeetingService {

    private final ChangeRequestRepository changeRequestRepository;
    private final ChangeMeetingRepository changeMeetingRepository;
    private final ChangeRequestService changeRequestService;

    public ChangeMeetingServiceImpl(ChangeRequestRepository changeRequestRepository,
                                    ChangeMeetingRepository changeMeetingRepository,
                                    ChangeRequestService changeRequestService) {
        this.changeRequestRepository = changeRequestRepository;
        this.changeMeetingRepository = changeMeetingRepository;
        this.changeRequestService = changeRequestService;
    }

    @Override
    public ChangeMeetingResponseDto upsert(UUID changeRequestId, ChangeMeetingDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // จัดการประชุมได้โดย Service Owner ของ "ระบบที่คำร้องนี้สังกัด" เท่านั้น (หรือ Change Manager / Admin)
        // ต้องตรวจระดับ object ไม่ใช่แค่ role กัน SERVICE_OWNER ของระบบอื่นเข้ามาแก้ข้อมูลข้ามระบบ
        if (currentUser == null) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์บันทึกข้อมูลการจัดประชุมของคำร้องนี้");
        }
        boolean isServiceOwner = cr.getSystem() != null && cr.getSystem().getServiceOwn() != null
                && cr.getSystem().getServiceOwn().getId().equals(currentUser.getId());
        boolean privileged = hasAnyRole(currentUser, Role.CHANGE_MANAGER, Role.ADMIN);
        if (!isServiceOwner && !privileged) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์บันทึกข้อมูลการจัดประชุมของคำร้องนี้");
        }

        ChangeMeeting meeting = changeMeetingRepository.findByChangeRequestChangeId(changeRequestId)
                .orElseGet(ChangeMeeting::new);
        meeting.setChangeRequest(cr);
        meeting.setMeetingDate(dto.getMeetingDate());
        meeting.setMeetingTime(dto.getMeetingTime());
        meeting.setLocation(dto.getLocation());
        meeting.setOtherNote(dto.getOtherNote());

        ChangeMeeting saved = changeMeetingRepository.save(meeting);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ChangeMeetingResponseDto get(UUID changeRequestId, User currentUser) {
        if (currentUser == null || !changeRequestService.canView(changeRequestId, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูข้อมูลการจัดประชุมของคำร้องนี้");
        }
        ChangeMeeting meeting = changeMeetingRepository.findByChangeRequestChangeId(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ยังไม่มีการจัดประชุมสำหรับคำร้องนี้"));
        return toDto(meeting);
    }

    private boolean hasAnyRole(User user, Role... roles) {
        if (user == null || user.getRoles() == null) {
            return false;
        }
        return user.getRoles().stream()
                .map(UserRole::getRole)
                .anyMatch(r -> {
                    for (Role role : roles) {
                        if (r == role) return true;
                    }
                    return false;
                });
    }

    private ChangeMeetingResponseDto toDto(ChangeMeeting entity) {
        ChangeMeetingResponseDto dto = new ChangeMeetingResponseDto();
        dto.setMeetingId(entity.getMeetingId());
        if (entity.getChangeRequest() != null) {
            dto.setChangeId(entity.getChangeRequest().getChangeId());
        }
        dto.setMeetingDate(entity.getMeetingDate());
        dto.setMeetingTime(entity.getMeetingTime());
        dto.setLocation(entity.getLocation());
        dto.setOtherNote(entity.getOtherNote());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setUpdatedAt(entity.getUpdatedAt());
        return dto;
    }
}
