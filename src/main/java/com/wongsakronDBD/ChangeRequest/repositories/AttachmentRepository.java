package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachments, UUID> {
    List<Attachments> findByChangeRequest(ChangeRequest changeRequest);
    List<Attachments> findByRollbackRequest(RollbackRequest rollbackRequest);

    List<Attachments> findByChangeRequestChangeId(UUID changeId);
    List<Attachments> findByRollbackRequestRollbackId(UUID rollbackId);

}