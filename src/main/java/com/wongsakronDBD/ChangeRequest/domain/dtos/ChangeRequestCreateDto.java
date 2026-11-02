package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangeRequestCreateDto {

    @Size(max = 5000, message = "รายละเอียดการเปลี่ยนแปลงยาวเกินไป")
    private String changeDetails;

    private UrgencyLevel urgency;
}
