package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemRequestApproverResponseDto;

import java.util.List;
import java.util.UUID;

public interface SystemRequestApproverService {

    List<SystemRequestApproverResponseDto> listBySystem(UUID systemId);

    SystemRequestApproverResponseDto create(SystemRequestApproverRequestDto dto);

    void delete(UUID approverId);

    /** true ถ้า user ถูกกำหนดเป็น "ผู้อนุมัติคำร้อง" ของระบบนี้ */
    boolean isApprover(UUID userId, UUID systemId);

    /** true ถ้าระบบนี้มีการกำหนด "ผู้อนุมัติคำร้อง" ไว้อย่างน้อย 1 คน */
    boolean hasApprover(UUID systemId);
}
