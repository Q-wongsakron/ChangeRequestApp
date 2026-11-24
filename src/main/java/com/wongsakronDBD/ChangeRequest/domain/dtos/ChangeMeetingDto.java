package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * คำขอสร้าง/แก้ไขการจัดประชุมสรุปผล (ฟอร์มหน้า 3 "ถ้ามี")
 */
@Getter
@Setter
public class ChangeMeetingDto {
    private LocalDate meetingDate;
    private LocalTime meetingTime;
    private String location;
    private String otherNote;
}
