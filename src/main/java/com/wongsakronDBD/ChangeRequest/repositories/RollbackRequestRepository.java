package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RollbackRequestRepository extends JpaRepository<RollbackRequest, UUID> {

    List<RollbackRequest> findByChangeRequest(ChangeRequest changeRequest);

    List<RollbackRequest> findByChangeRequestChangeId(UUID changeId);

}
