package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnCreateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.SystemsOwnResponseDto;

import java.util.List;

public interface SystemOwnService {

    SystemsOwnResponseDto create(SystemsOwnCreateDto dto);
    List<SystemsOwnResponseDto> getAll();
}
