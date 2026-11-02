package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.springframework.stereotype.Service;

@Service
public class StatusHistoryServiceImpl implements StatusHistoryService {

    private final StatusHistoryRepository statusHistoryRepository;

    public StatusHistoryServiceImpl(StatusHistoryRepository statusHistoryRepository) {
        this.statusHistoryRepository = statusHistoryRepository;
    }

    @Override
    public void record(ChangeRequest cr, ChangeStatus oldStatus, ChangeStatus newStatus, User changedBy, String note) {
        StatusHistory history = new StatusHistory();
        history.setChangeRequest(cr);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setNote(note);
        statusHistoryRepository.save(history);
    }
}
