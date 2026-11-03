package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public interface ChangeRequestService {

    ChangeRequestResponseDto createDraft(ChangeRequestCreateDto dto, User currentUser);

    ChangeRequestResponseDto getById(UUID id);

    ChangeRequestResponseDto update(UUID id, ChangeRequestUpdateDto dto);

    ChangeRequestResponseDto submit(UUID id, ChangeRequestSubmitDto dto,User currentUser);

    ChangeRequestResponseDto classify(UUID id, ChangeRequestClassifyDto dto, User currentUser);

    ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser);

    ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId);

    ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser);
}
