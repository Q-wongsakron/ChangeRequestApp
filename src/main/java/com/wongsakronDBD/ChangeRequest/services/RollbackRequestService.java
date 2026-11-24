package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RollbackRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RollbackStatus;

import java.util.List;
import java.util.UUID;

public interface RollbackRequestService {

    RollbackRequestResponseDto create(RollbackRequestDto dto, User currentUser);

    RollbackRequestResponseDto updateStatus(UUID rollbackId, RollbackStatus newStatus, String resultNote, User currentUser);

    List<RollbackRequestResponseDto> getByChangeRequest(UUID changeRequestId, User currentUser);

}
