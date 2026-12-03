package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.StandardChangeRecordDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.util.UUID;

/**
 * แบบบันทึก ISMS-3FM-012 (Standard Change) — fill / submit-for-ack / acknowledge
 * ผู้กรอก = ผู้ร้องขอ (requester) ; ผู้รับทราบ = System Owner สายตรง หรือ Change Manager
 */
public interface StandardChangeRecordService {

    StandardChangeRecordDto get(UUID changeRequestId, User currentUser);

    StandardChangeRecordDto save(UUID changeRequestId, StandardChangeRecordDto dto, User currentUser);

    StandardChangeRecordDto submitForAcknowledgement(UUID changeRequestId, User currentUser);

    StandardChangeRecordDto acknowledge(UUID changeRequestId, User currentUser);
}
