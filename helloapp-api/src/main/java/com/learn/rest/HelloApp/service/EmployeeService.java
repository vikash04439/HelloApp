package com.learn.rest.HelloApp.service;

import com.learn.rest.HelloApp.entity.Employee;
import com.learn.rest.HelloApp.repository.EmployeeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

@Service
public class EmployeeService {

    private static final String DUPLICATE_EMAIL_MESSAGE = "Email id already belong to a user try with new email id";

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    /**
     * Get a page of active employees from database
     *
     * @param pageable paging and sorting request
     * @return Page of active employees
     */
    public Page<Employee> getAllActiveEmployees(Pageable pageable) {
        return employeeRepository.findByIsActiveTrueAndStatusNot(Employee.STATUS_DELETED, pageable);
    }

    /**
     * Get a page of not active employees from database
     *
     * @param pageable paging and sorting request
     * @return Page of inactive employees
     */
    public Page<Employee> getAllNotActiveEmployees(Pageable pageable) {
        return employeeRepository.findByIsActiveFalseAndStatusNot(Employee.STATUS_DELETED, pageable);
    }

    /**
     * Create a new employee in the database
     *
     * @param employee Employee object with name, email, department, isActive, and optionally status
     * @return The created employee
     */
    public Employee createEmployee(Employee employee) {
        // Normalize email, fast-path duplicate check; the DB unique constraint is the real guard - Author: viku.agent
        employee.setEmail(normalizeEmail(employee.getEmail()));
        if (employee.getEmail() != null && employeeRepository.existsByEmailIgnoreCase(employee.getEmail())) {
            throw new DuplicateEmailException(DUPLICATE_EMAIL_MESSAGE);
        }
        // Default status to 'Y' if not provided or empty
        if (employee.getStatus() == null || employee.getStatus().isBlank()) {
            employee.setStatus("Y");
        }
        rejectReservedStatus(employee.getStatus());
        return saveOrThrowDuplicate(employee);
    }

    /**
     * Get a single employee by ID
     *
     * @param id Employee ID
     * @return Optional containing the employee if found
     */
    public Optional<Employee> getEmployeeById(Long id) {
        return employeeRepository.findByIdAndStatusNot(id, Employee.STATUS_DELETED);
    }

    /**
     * Update an existing employee in the database.
     * Only updates fields that are provided (non-null).
     *
     * @param id Employee ID to update
     * @param updatedEmployee Employee object with updated fields
     * @return Optional containing the updated employee if found, empty otherwise
     */
    public Optional<Employee> updateEmployee(Long id, Employee updatedEmployee) {
        return employeeRepository.findByIdAndStatusNot(id, Employee.STATUS_DELETED).map(existing -> {
            if (updatedEmployee.getName() != null) {
                existing.setName(updatedEmployee.getName());
            }
            if (updatedEmployee.getEmail() != null) {
                String email = normalizeEmail(updatedEmployee.getEmail());
                if (!email.equals(existing.getEmail()) && employeeRepository.existsByEmailIgnoreCase(email)) {
                    throw new DuplicateEmailException(DUPLICATE_EMAIL_MESSAGE);
                }
                existing.setEmail(email);
            }
            if (updatedEmployee.getDepartment() != null) {
                existing.setDepartment(updatedEmployee.getDepartment());
            }
            if (updatedEmployee.getIsActive() != null) {
                existing.setIsActive(updatedEmployee.getIsActive());
            }
            if (updatedEmployee.getStatus() != null && !updatedEmployee.getStatus().isBlank()) {
                rejectReservedStatus(updatedEmployee.getStatus());
                existing.setStatus(updatedEmployee.getStatus());
            }
            return saveOrThrowDuplicate(existing);
        });
    }

    /**
     * Soft-delete an employee by ID: marks the row inactive with status 'D' instead of removing it.
     *
     * @param id Employee ID to delete
     * @return true if employee existed (and was not already deleted), false otherwise
     */
    public boolean deleteEmployee(Long id) {
        return employeeRepository.findByIdAndStatusNot(id, Employee.STATUS_DELETED)
                .map(existing -> {
                    existing.setIsActive(false);
                    existing.setStatus(Employee.STATUS_DELETED);
                    employeeRepository.save(existing);
                    return true;
                })
                .orElse(false);
    }

    // 'D' is reserved for soft-deleted rows and may only be set through deleteEmployee
    private static void rejectReservedStatus(String status) {
        if (Employee.STATUS_DELETED.equalsIgnoreCase(status)) {
            throw new InvalidStatusException("Status 'D' is reserved for deleted employees");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    // Flush so a unique-constraint violation from a concurrent insert surfaces here
    private Employee saveOrThrowDuplicate(Employee employee) {
        try {
            return employeeRepository.saveAndFlush(employee);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateEmailException(DUPLICATE_EMAIL_MESSAGE);
        }
    }
}
