package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/** ขั้น 1: กำหนด/เชิญประชุม CAB (เฉพาะ Major) */
@Getter
@Setter
public class MajorMeetingDto {
    private LocalDate meetingDate;
    private LocalTime meetingTime;
    private String location;
    /** รายชื่อผู้เข้าประชุม CAB ที่เลือกเชิญ (คั่นด้วย ,) */
    private String cabAttendees;
    private String agenda;
}
