package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SystemsOwnRepository extends JpaRepository<SystemsOwn, UUID> {
}
