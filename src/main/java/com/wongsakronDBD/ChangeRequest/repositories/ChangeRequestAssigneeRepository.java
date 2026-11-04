package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequestAssignee;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChangeRequestAssigneeRepository extends JpaRepository<ChangeRequestAssignee, UUID> {
    List<ChangeRequestAssignee> findByChangeRequestChangeId(UUID changeRequestChangeId);
    boolean existsByChangeRequestAndUser(ChangeRequest changeRequest, User user);
}
