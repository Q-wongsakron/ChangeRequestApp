package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class StatusHistoryResponseDto {
    private UUID statusHistoryId;
    private ChangeStatus oldStatus;
    private ChangeStatus newStatus;
    private String note;
    private String changedByName;
    private LocalDateTime changedAt;
}
