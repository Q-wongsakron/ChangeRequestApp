package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public interface ChangeRequestService {

    ChangeRequestResponseDto createDraft(ChangeRequestCreateDto dto, User currentUser);
    ChangeRequestResponseDto getById(UUID id, User currentUser);
    ChangeRequestResponseDto update(UUID id, ChangeRequestUpdateDto dto, User currentUser);
    ChangeRequestResponseDto submit(UUID id, ChangeRequestSubmitDto dto,User currentUser);
    ChangeRequestResponseDto classify(UUID id, ChangeRequestClassifyDto dto, User currentUser);

    List<ChangeRequestResponseDto> getByRequester(User requester);
    List<ChangeRequestResponseDto> getMyTasks(User currentUser);

    ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser);
    ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId);

    ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser);

    ApprovalResponseDto decide(UUID id, ApprovalDecisionDto dto, User currentUser);
    List<ApprovalResponseDto> getApprovalHistory(UUID id);

    ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser);
    List<ExecutionResultResponseDto> getExecutionHistory(UUID id);

    ChangeRequestResponseDto close(UUID id, ChangeRequestCloseDto dto, User currentUser);
    ChangeRequestResponseDto cancel(UUID id, User currentUser);

    ChangeRequestResponseDto acknowledge(UUID id, User CurrentUser);

    ChangeRequestResponseDto retry(UUID id, User currentUser);


    ChangeRequestResponseDto resubmit(UUID id, ChangeRequestSubmitDto dto, User currentUser);
}
