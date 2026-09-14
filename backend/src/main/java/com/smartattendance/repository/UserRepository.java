package com.smartattendance.repository;

import com.smartattendance.model.User;
import com.smartattendance.model.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByInviteToken(String inviteToken);

    List<User> findByRole(UserRole role);

    long countByRole(UserRole role);
}
