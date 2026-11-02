package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;

public interface StatusHistoryService {

    void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note);
}
