package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.Notifications;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notifications, UUID> {

    @Query("select n from Notifications n where n.user = :user order by n.createdAt desc")
    List<Notifications> findMine(@Param("user") User user);

    @Query("select n from Notifications n where n.user = :user order by n.createdAt desc")
    Page<Notifications> findMine(@Param("user") User user, Pageable pageable);

    @Query("select n from Notifications n where n.user = :user and n.isRead = false order by n.createdAt desc")
    List<Notifications> findUnread(@Param("user") User user);

    @Query("select count(n) from Notifications n where n.user = :user and n.isRead = false")
    long countUnread(@Param("user") User user);
}
