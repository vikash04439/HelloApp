package com.learn.rest.HelloApp.Controller;

import com.learn.rest.HelloApp.config.TransactionContext;
import com.learn.rest.HelloApp.dto.ApiResponse;
import com.learn.rest.HelloApp.entity.Employee;
import com.learn.rest.HelloApp.service.EmployeeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for EmployeeController using a mocked service.
 *
 * @author viku.agent
 */
@ExtendWith(MockitoExtension.class)
class EmployeeControllerTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);

    @Mock
    private EmployeeService employeeService;

    @InjectMocks
    private EmployeeController controller;

    @BeforeEach
    void setUp() {
        TransactionContext.set("TX-TEST");
    }

    @AfterEach
    void tearDown() {
        TransactionContext.clear();
    }

    private Employee emp(long id) {
        Employee e = new Employee("Alice", "alice@example.com", "Eng", true, "Y");
        e.setId(id);
        return e;
    }

    // ---------- GET /api/v1/employees?active=true ----------

    @Test
    @DisplayName("GET /api/v1/employees?active=true returns 200 with data when employees exist")
    void getAllActive_nonEmpty() {
        when(employeeService.getAllActiveEmployees(PAGE)).thenReturn(new PageImpl<>(List.of(emp(1), emp(2))));

        ResponseEntity<ApiResponse<List<Employee>>> res = controller.getAllActiveEmployees(PAGE);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("Active (is_active=true) employees fetched successfully", res.getBody().getMessage());
        assertEquals(2, res.getBody().getData().size());
        assertEquals("TX-TEST", res.getBody().getTransactionId());
    }

    @Test
    @DisplayName("GET /api/v1/employees?active=true returns 200 with 'No active' message when empty")
    void getAllActive_empty() {
        when(employeeService.getAllActiveEmployees(PAGE)).thenReturn(new PageImpl<>(List.of()));

        ResponseEntity<ApiResponse<List<Employee>>> res = controller.getAllActiveEmployees(PAGE);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("No active (is_active=true) employees found", res.getBody().getMessage());
        assertTrue(res.getBody().getData().isEmpty());
    }

    @Test
    @DisplayName("GET /api/v1/employees?active=true propagates service exceptions")
    void getAllActive_serviceThrows() {
        when(employeeService.getAllActiveEmployees(PAGE)).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> controller.getAllActiveEmployees(PAGE));
    }

    // ---------- GET /api/v1/employees?active=false ----------

    @Test
    @DisplayName("GET /api/v1/employees?active=false returns 200 with data when employees exist")
    void getAllNotActive_nonEmpty() {
        when(employeeService.getAllNotActiveEmployees(PAGE)).thenReturn(new PageImpl<>(List.of(emp(3))));

        ResponseEntity<ApiResponse<List<Employee>>> res = controller.getAllNotActiveEmployees(PAGE);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("Inactive (is_active=false) employees fetched successfully", res.getBody().getMessage());
        assertEquals(1, res.getBody().getData().size());
    }

    @Test
    @DisplayName("GET /api/v1/employees?active=false returns 200 with 'No inactive' message when empty")
    void getAllNotActive_empty() {
        when(employeeService.getAllNotActiveEmployees(PAGE)).thenReturn(new PageImpl<>(List.of()));

        ResponseEntity<ApiResponse<List<Employee>>> res = controller.getAllNotActiveEmployees(PAGE);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("No inactive (is_active=false) employees found", res.getBody().getMessage());
    }

    // ---------- POST /api/v1/employees ----------

    @Test
    @DisplayName("POST /api/v1/employees returns 201 with created employee")
    void addEmployee_success() {
        Employee input = new Employee("Bob", "bob@example.com", "HR", true, null);
        Employee created = emp(10);
        when(employeeService.createEmployee(input)).thenReturn(created);

        ResponseEntity<ApiResponse<Employee>> res = controller.addEmployees(input);

        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        assertEquals("201", res.getBody().getStatusCode());
        assertEquals("Employee has been successfully created", res.getBody().getMessage());
        assertSame(created, res.getBody().getData());
    }

    @Test
    @DisplayName("POST /api/v1/employees returns 400 with error message when service throws")
    void addEmployee_failure() {
        when(employeeService.createEmployee(any(Employee.class)))
                .thenThrow(new RuntimeException("NOT NULL constraint"));

        ResponseEntity<ApiResponse<Employee>> res =
                controller.addEmployees(new Employee(null, null, null, null, null));

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("400", res.getBody().getStatusCode());
        assertEquals("Employee could not be created: NOT NULL constraint", res.getBody().getMessage());
        assertNull(res.getBody().getData());
    }

    @Test
    @DisplayName("POST /api/v1/employees with exception without message includes 'null' in message")
    void addEmployee_failureNullMessage() {
        when(employeeService.createEmployee(any(Employee.class))).thenThrow(new RuntimeException());

        ResponseEntity<ApiResponse<Employee>> res = controller.addEmployees(new Employee());

        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
        assertEquals("400", res.getBody().getStatusCode());
        assertEquals("Employee could not be created: null", res.getBody().getMessage());
    }

    // ---------- GET /api/v1/employees/{id} ----------

    @Test
    @DisplayName("GET /api/v1/employees/{id} returns 200 when found")
    void getById_found() {
        Employee e = emp(1);
        when(employeeService.getEmployeeById(1L)).thenReturn(Optional.of(e));

        ResponseEntity<ApiResponse<Employee>> res = controller.getEmployeeById(1L);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("Employee found successfully", res.getBody().getMessage());
        assertSame(e, res.getBody().getData());
    }

    @Test
    @DisplayName("GET /api/v1/employees/{id} returns 404 when not found")
    void getById_notFound() {
        when(employeeService.getEmployeeById(404L)).thenReturn(Optional.empty());

        ResponseEntity<ApiResponse<Employee>> res = controller.getEmployeeById(404L);

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("404", res.getBody().getStatusCode());
        assertEquals("Employee not found with id: 404", res.getBody().getMessage());
        assertNull(res.getBody().getData());
    }

    // ---------- PUT /api/v1/employees/{id} ----------

    @Test
    @DisplayName("PUT /api/v1/employees/{id} returns 200 with updated employee")
    void update_found() {
        Employee payload = new Employee();
        payload.setName("New");
        Employee updated = emp(1);
        updated.setName("New");
        when(employeeService.updateEmployee(1L, payload)).thenReturn(Optional.of(updated));

        ResponseEntity<ApiResponse<Employee>> res = controller.updateEmployee(1L, payload);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("Employee updated successfully", res.getBody().getMessage());
        assertEquals("New", res.getBody().getData().getName());
    }

    @Test
    @DisplayName("PUT /api/v1/employees/{id} returns 404 when not found")
    void update_notFound() {
        when(employeeService.updateEmployee(eq(404L), any(Employee.class))).thenReturn(Optional.empty());

        ResponseEntity<ApiResponse<Employee>> res = controller.updateEmployee(404L, new Employee());

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("404", res.getBody().getStatusCode());
        assertEquals("Employee not found with id: 404", res.getBody().getMessage());
        assertNull(res.getBody().getData());
    }

    // ---------- DELETE /api/v1/employees/{id} ----------

    @Test
    @DisplayName("DELETE /api/v1/employees/{id} returns 200 when deleted")
    void delete_success() {
        when(employeeService.deleteEmployee(1L)).thenReturn(true);

        ResponseEntity<ApiResponse<Void>> res = controller.deleteEmployee(1L);

        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("200", res.getBody().getStatusCode());
        assertEquals("Employee deleted successfully", res.getBody().getMessage());
        assertNull(res.getBody().getData());
    }

    @Test
    @DisplayName("DELETE /api/v1/employees/{id} returns 404 when not found")
    void delete_notFound() {
        when(employeeService.deleteEmployee(404L)).thenReturn(false);

        ResponseEntity<ApiResponse<Void>> res = controller.deleteEmployee(404L);

        assertEquals(HttpStatus.NOT_FOUND, res.getStatusCode());
        assertEquals("404", res.getBody().getStatusCode());
        assertEquals("Employee not found with id: 404", res.getBody().getMessage());
    }
}
