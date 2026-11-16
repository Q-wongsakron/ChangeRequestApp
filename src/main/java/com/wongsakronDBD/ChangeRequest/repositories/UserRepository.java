package com.wongsakronDBD.ChangeRequest.repositories;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);

    // ค้นหา/กรองผู้ใช้แบบแบ่งหน้า (role = null คือทุกบทบาท, q = "" คือไม่ค้นหา)
    @Query("select u from User u where " +
            "(:role is null or exists (select 1 from UserRole r where r.user = u and r.role = :role)) and " +
            "(:q = '' or lower(u.username) like lower(concat('%', :q, '%')) " +
            " or lower(u.fullName) like lower(concat('%', :q, '%')) " +
            " or lower(u.email) like lower(concat('%', :q, '%')))")
    Page<User> search(@Param("role") Role role, @Param("q") String q, Pageable pageable);
}
