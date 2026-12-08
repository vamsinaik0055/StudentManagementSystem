package com.backend.repository;

import com.backend.entity.Student;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface StudentRepository
        extends JpaRepository<Student, Long> {

    @Query("SELECT COALESCE(MAX(s.id), 0) FROM Student s")
    Long findMaxId();

    List<Student> findByOwnerUsernameIgnoreCaseOrderByIdDesc(String ownerUsername);

    @Query("SELECT LOWER(s.ownerUsername), COUNT(s) FROM Student s " +
           "WHERE s.ownerUsername IS NOT NULL GROUP BY LOWER(s.ownerUsername)")
    List<Object[]> countStudentsGroupedByOwner();

    boolean existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCase(
            String email,
            String ownerUsername
    );

    boolean existsByEmailIgnoreCaseAndOwnerUsernameIgnoreCaseAndIdNot(
            String email,
            String ownerUsername,
            Long id
    );

    Optional<Student> findByIdAndOwnerUsernameIgnoreCase(Long id, String ownerUsername);

    Page<Student> findByOwnerUsernameIgnoreCase(String ownerUsername, Pageable pageable);

    @Query("SELECT s FROM Student s WHERE LOWER(s.ownerUsername) = LOWER(:owner) " +
           "AND (LOWER(s.firstName) LIKE LOWER(CONCAT('%', :kw, '%')) " +
           "OR LOWER(s.lastName) LIKE LOWER(CONCAT('%', :kw, '%')) " +
           "OR LOWER(s.email) LIKE LOWER(CONCAT('%', :kw, '%')))")
    Page<Student> searchByOwner(
            @Param("owner") String ownerUsername,
            @Param("kw") String keyword,
            Pageable pageable
    );

    @Query("SELECT s FROM Student s WHERE " +
           "LOWER(s.firstName) LIKE LOWER(CONCAT('%', :kw, '%')) " +
           "OR LOWER(s.lastName) LIKE LOWER(CONCAT('%', :kw, '%')) " +
           "OR LOWER(s.email) LIKE LOWER(CONCAT('%', :kw, '%')) " +
           "OR LOWER(COALESCE(s.ownerUsername, '')) LIKE LOWER(CONCAT('%', :kw, '%'))")
    Page<Student> searchAll(
            @Param("kw") String keyword,
            Pageable pageable
    );
}
