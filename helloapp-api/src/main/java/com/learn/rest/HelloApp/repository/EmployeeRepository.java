package com.learn.rest.HelloApp.repository;

import com.learn.rest.HelloApp.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    /**
     * Find a page of active, non-deleted employees
     * @return Page of employees where isActive is true and status is not the given value
     */
    Page<Employee> findByIsActiveTrueAndStatusNot(String status, Pageable pageable);

    Page<Employee> findByIsActiveFalseAndStatusNot(String status, Pageable pageable);

    /**
     * Find an employee by id, excluding rows carrying the given status (e.g. soft-deleted)
     *
     * @author viku.agent
     */
    Optional<Employee> findByIdAndStatusNot(Long id, String status);

    /**
     * Check whether an employee with the given email already exists (case-insensitive)
     *
     * @author viku.agent
     */
    boolean existsByEmailIgnoreCase(String email);
}

