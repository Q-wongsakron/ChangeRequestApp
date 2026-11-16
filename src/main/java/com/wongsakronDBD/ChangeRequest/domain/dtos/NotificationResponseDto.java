package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class NotificationResponseDto {
    private UUID notificationId;
    private UUID changeRequestId;
    private String changeCode;
    private String message;
    private Boolean isRead;
    private LocalDateTime createdAt;
}
