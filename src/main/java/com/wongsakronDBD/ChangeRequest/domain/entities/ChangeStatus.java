package com.wongsakronDBD.ChangeRequest.domain.entities;

public enum ChangeStatus {
    DRAFT, SUBMITTED, SCREENING,
    PENDING_APPROVAL, APPROVED, REJECTED,
    IN_PROGRESS, MONITORING, CLOSED_SUCCESS, CLOSED_FAILED
}
