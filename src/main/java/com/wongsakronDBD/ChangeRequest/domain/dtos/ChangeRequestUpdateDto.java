package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class ChangeRequestUpdateDto {

    @Size(max = 5000)
    private String changeDetails;

    private UrgencyLevel urgency;

    private UUID systemId;

    private LocalDate expectedCompletionDate;

}
