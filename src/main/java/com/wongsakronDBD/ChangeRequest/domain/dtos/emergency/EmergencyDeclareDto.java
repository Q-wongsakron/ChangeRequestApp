package com.wongsakronDBD.ChangeRequest.domain.dtos.emergency;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** จัดประเภท Emergency + กำหนดผู้รับผิดชอบ (Assignee) */
@Getter
@Setter
public class EmergencyDeclareDto {
    private String note;
    private List<Assignee> assignees = new ArrayList<>();

    @Getter
    @Setter
    public static class Assignee {
        private UUID userId;
        private String duty;
    }
}
