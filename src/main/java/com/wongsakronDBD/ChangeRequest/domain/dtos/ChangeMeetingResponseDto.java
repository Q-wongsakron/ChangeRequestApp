package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
public class ChangeMeetingResponseDto {
    private UUID meetingId;
    private UUID changeId;
    private LocalDate meetingDate;
    private LocalTime meetingTime;
    private String location;
    private String otherNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
