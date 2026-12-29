package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class ChangeRequestUpdateDto {

    private ChangeCategory changeCategory;
    private Boolean standardPreApproved;

    private ChangeCodePrefix codePrefix;

    @Size(max = 5000)
    private String changeDetails;

    @Size(max = 5000)
    private String changeReason;

    private UrgencyLevel urgency;

    private UUID systemId;

    private LocalDate expectedCompletionDate;

    @Size(max = 50)
    private String incidentId;

    // ----- ผู้ร้องขอเป็นบุคคลภายนอก -----
    private Boolean externalRequester;

    @Size(max = 150)
    private String externalRequesterName;

    @Size(max = 150)
    private String externalRequesterPosition;

    @Size(max = 50)
    private String externalRequesterPhone;

    @Email(message = "รูปแบบอีเมลไม่ถูกต้อง")
    @Size(max = 150)
    private String externalRequesterEmail;

    @Size(max = 150)
    private String externalRequesterDepartment;

    private UUID sponsorSystemAdminId;
}
