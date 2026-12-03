package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** ขั้น 6-7: ผลการดำเนินการเปลี่ยนแปลงของ Assignee (เฉพาะ Major) */
@Getter
@Setter
public class MajorResultDto {
    private Boolean success;
    private String failureReason;
    private Boolean rollbackPerformed;
    private String rollbackNotes;
    private LocalDate executionDate;
    private String notes;
}
