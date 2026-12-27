package com.learn.rest.HelloApp.Controller;

import com.learn.rest.HelloApp.dto.ApiResponse;
import com.learn.rest.HelloApp.dto.PageInfo;
import com.learn.rest.HelloApp.entity.Employee;
import com.learn.rest.HelloApp.service.DuplicateEmailException;
import com.learn.rest.HelloApp.service.EmployeeService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private static final Logger logger = LoggerFactory.getLogger(EmployeeController.class);
    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * GET /api/v1/employees?active=true|false&page=0&size=20&sort=name,asc - lists a page of
     * employees filtered by active flag (defaults to active employees).
     *
     * @author viku.agent
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<Employee>>> listEmployees(
            @RequestParam(name = "active", defaultValue = "true") boolean active,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return active ? getAllActiveEmployees(pageable) : getAllNotActiveEmployees(pageable);
    }

    /**
     * Get a page of active employees
     * @return Page of active employees
     */
    public ResponseEntity<ApiResponse<List<Employee>>> getAllActiveEmployees(Pageable pageable) {
        return pageResponse(employeeService.getAllActiveEmployees(pageable),
                "No active (is_active=true) employees found",
                "Active (is_active=true) employees fetched successfully");
    }

    /**
     * Get a page of not active employees
     * @return Page of inactive employees
     */
    public ResponseEntity<ApiResponse<List<Employee>>> getAllNotActiveEmployees(Pageable pageable) {
        return pageResponse(employeeService.getAllNotActiveEmployees(pageable),
                "No inactive (is_active=false) employees found",
                "Inactive (is_active=false) employees fetched successfully");
    }

    private ResponseEntity<ApiResponse<List<Employee>>> pageResponse(Page<Employee> page, String emptyMessage, String message) {
        return new ResponseEntity<>(
                new ApiResponse<>(page.isEmpty() ? emptyMessage : message, page.getContent(),
                        String.valueOf(HttpStatus.OK.value()), PageInfo.from(page)),
                HttpStatus.OK);
    }

    /**
     * REST API endpoint to add a new employee
     * @param employee Employee object with name, email, department, isActive, and optionally status
     * @return HTTP status code only
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Employee>> addEmployees(@Valid @RequestBody Employee employee) {
        try {
            Employee created = employeeService.createEmployee(employee);
            logger.info("Employee created successfully: {}", created);
            return new ResponseEntity<>(
                    new ApiResponse<>("Employee has been successfully created", created, String.valueOf(HttpStatus.CREATED.value())),
                    HttpStatus.CREATED);
        } catch (DuplicateEmailException e) {
            // Author: viku.agent - duplicate email returns 409
            logger.warn("Duplicate email on create: {}", e.getMessage());
            return new ResponseEntity<>(new ApiResponse<>(e.getMessage(), null, String.valueOf(HttpStatus.CONFLICT.value())), HttpStatus.CONFLICT);
        } catch (Exception e) {
            logger.error("Failed to create employee: {}", e.getMessage());
            return new ResponseEntity<>(
                    new ApiResponse<>("Employee could not be created: " + e.getMessage(), null, String.valueOf(HttpStatus.BAD_REQUEST.value())),
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * REST API endpoint to get a single employee by ID
     * @param id Employee ID
     * @return Employee if found, 404 otherwise
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Employee>> getEmployeeById(@PathVariable Long id) {
        return employeeService.getEmployeeById(id)
                .map(employee -> {
                    logger.info("Employee found: {}", employee);
                    return new ResponseEntity<>(
                            new ApiResponse<>("Employee found successfully", employee, String.valueOf(HttpStatus.OK.value())),
                            HttpStatus.OK);
                })
                .orElseGet(() -> {
                    logger.warn("Employee not found with id: {}", id);
                    return new ResponseEntity<>(
                            new ApiResponse<>("Employee not found with id: " + id, null, String.valueOf(HttpStatus.NOT_FOUND.value())),
                            HttpStatus.NOT_FOUND);
                });
    }

    /**
     * PUT/PATCH /api/v1/employees/{id} - updates an existing employee
     * Only provided (non-null) fields will be updated
     * @param id Employee ID to update
     * @param employee Employee object with fields to update
     * @return Updated employee if found, 404 otherwise
     */
    @RequestMapping(value = "/{id}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    public ResponseEntity<ApiResponse<Employee>> updateEmployee(@PathVariable Long id, @RequestBody Employee employee) {
        return employeeService.updateEmployee(id, employee)
                .map(updated -> {
                    logger.info("Employee updated successfully: {}", updated);
                    return new ResponseEntity<>(
                            new ApiResponse<>("Employee updated successfully", updated, String.valueOf(HttpStatus.OK.value())),
                            HttpStatus.OK);
                })
                .orElseGet(() -> {
                    logger.warn("Employee not found for update with id: {}", id);
                    return new ResponseEntity<>(
                            new ApiResponse<>("Employee not found with id: " + id, null, String.valueOf(HttpStatus.NOT_FOUND.value())),
                            HttpStatus.NOT_FOUND);
                });
    }

    /**
     * REST API endpoint to delete an employee by ID
     * @param id Employee ID to delete
     * @return 204 No Content if deleted, 404 if not found
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEmployee(@PathVariable Long id) {
        if (employeeService.deleteEmployee(id)) {
            logger.info("Employee deleted successfully with id: {}", id);
            return new ResponseEntity<>(
                    new ApiResponse<>("Employee deleted successfully", null, String.valueOf(HttpStatus.OK.value())),
                    HttpStatus.OK);
        } else {
            logger.warn("Employee not found for deletion with id: {}", id);
            return new ResponseEntity<>(
                    new ApiResponse<>("Employee not found with id: " + id, null, String.valueOf(HttpStatus.NOT_FOUND.value())),
                    HttpStatus.NOT_FOUND);
        }
    }
}
