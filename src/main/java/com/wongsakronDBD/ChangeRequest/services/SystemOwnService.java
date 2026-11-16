package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;

import java.util.List;
import java.util.UUID;

public interface SystemOwnService {

    SystemsOwnResponseDto create(SystemsOwnCreateDto dto);
    SystemsOwnResponseDto update(UUID id, SystemsOwnCreateDto dto);
    List<SystemsOwnResponseDto> getAll();
}
