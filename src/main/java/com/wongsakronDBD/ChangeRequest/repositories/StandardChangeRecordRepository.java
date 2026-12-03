package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StandardChangeRecordRepository extends JpaRepository<StandardChangeRecord, UUID> {

    Optional<StandardChangeRecord> findByChangeRequestChangeId(UUID changeRequestId);

    List<StandardChangeRecord> findByRecordStatusIn(Collection<StandardRecordStatus> statuses);
}
