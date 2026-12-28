package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class SystemRequestApproverResponseDto {
    private UUID approverId;
    private UUID userId;
    private String userName;
    private UUID systemId;
    private String systemName;
    private LocalDateTime createdAt;
}
