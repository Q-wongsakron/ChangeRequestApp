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

    ChangeRequestResponseDto clasify(UUID id, ChangeRequestClassifyDto dto, User currentUser);
}
