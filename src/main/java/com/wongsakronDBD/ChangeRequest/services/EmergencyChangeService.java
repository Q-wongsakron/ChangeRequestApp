package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyApproveDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyCancelDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyDeclareDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyPlanDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyResultDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyReviewDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.EmergencyStateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.util.UUID;

/**
 * Workflow การเปลี่ยนแปลงระดับ Emergency (ISMS 2569-V1.0)
 * ทุกเมธอดปฏิเสธทันทีถ้า CR ไม่ใช่ changeType = EMERGENCY
 */
public interface EmergencyChangeService {

    EmergencyStateDto getState(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto declare(UUID changeRequestId, EmergencyDeclareDto dto, User currentUser);

    ChangeRequestResponseDto startPlan(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto startImplement(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto savePlan(UUID changeRequestId, EmergencyPlanDto dto, User currentUser);

    ChangeRequestResponseDto beginImplement(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto recordResult(UUID changeRequestId, EmergencyResultDto dto, User currentUser);

    ChangeRequestResponseDto revisePlan(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto closeMonitoring(UUID changeRequestId, EmergencyReviewDto dto, User currentUser);

    ChangeRequestResponseDto logImpact(UUID changeRequestId, EmergencyReviewDto dto, User currentUser);

    ChangeRequestResponseDto approve(UUID changeRequestId, EmergencyApproveDto dto, User currentUser);

    ChangeRequestResponseDto svAcknowledge(UUID changeRequestId, EmergencyReviewDto dto, User currentUser);

    ChangeRequestResponseDto soReview(UUID changeRequestId, EmergencyReviewDto dto, User currentUser);

    ChangeRequestResponseDto cmReport(UUID changeRequestId, EmergencyReviewDto dto, User currentUser);

    ChangeRequestResponseDto cancel(UUID changeRequestId, EmergencyCancelDto dto, User currentUser);
}
