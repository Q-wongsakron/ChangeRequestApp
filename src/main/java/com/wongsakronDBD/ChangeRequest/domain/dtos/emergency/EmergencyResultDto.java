package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** ผลการดำเนินการเปลี่ยนแปลงของ Emergency */
@Getter
@Setter
public class EmergencyResultDto {
    private Boolean success;
    private String failureReason;
    private Boolean rollbackPerformed;
    private String rollbackNotes;
    private LocalDate executionDate;
    private String notes;
}
