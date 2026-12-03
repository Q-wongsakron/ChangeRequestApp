package com.wongsakronDBD.ChangeRequest.services;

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

import java.util.UUID;

/**
 * Workflow การเปลี่ยนแปลงระดับ Major (ISMS-3FM-011)
 * ทุกเมธอดปฏิเสธทันทีถ้า CR ไม่ใช่ changeType = MAJOR (ไม่กระทบ Minor/Standard/Emergency)
 */
public interface MajorChangeService {

    MajorStateDto getState(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto scheduleMeeting(UUID changeRequestId, MajorMeetingDto dto, User currentUser);

    ChangeRequestResponseDto recordAnalysis(UUID changeRequestId, MajorAnalysisDto dto, User currentUser);

    ChangeRequestResponseDto recordMinutes(UUID changeRequestId, MajorMinutesDto dto, User currentUser);

    ChangeRequestResponseDto savePlan(UUID changeRequestId, MajorPlanDto dto, User currentUser);

    ChangeRequestResponseDto submitForCabReview(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto cabDecision(UUID changeRequestId, MajorDecisionDto dto, User currentUser);

    ChangeRequestResponseDto recordResult(UUID changeRequestId, MajorResultDto dto, User currentUser);

    ChangeRequestResponseDto revisePlan(UUID changeRequestId, User currentUser);

    ChangeRequestResponseDto closeAfterMonitoring(UUID changeRequestId, MajorCloseDto dto, User currentUser);

    ChangeRequestResponseDto cabAcknowledge(UUID changeRequestId, MajorCloseDto dto, User currentUser);

    ChangeRequestResponseDto cancel(UUID changeRequestId, MajorCancelDto dto, User currentUser);
}
