package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ChangeRequestSubmitDto {

    @NotBlank(message = "กรุณาระบุรายละเอียดการเปลี่ยนแปลง")
    @Size(max = 5000, message = "รายละเอียดการเปลี่ยนแปลงยาวเกินไป")
    private String changeDetails;

    @NotBlank(message = "กรุณาระบุความเร่งด่วน")
    private UrgencyLevel urgency;

    @NotBlank(message = "กรุณาระบุระบบที่เกี่ยวข้อง")
    private UUID systemId;
}
