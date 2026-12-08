package com.backend.repository;

import com.backend.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    @Query("SELECT COALESCE(MAX(u.id), 0) FROM AppUser u")
    Long findMaxId();

    boolean existsByUsernameIgnoreCase(String username);

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    List<AppUser> findAllByOrderByIdDesc();

    long countByStatusIgnoreCase(String status);
}
