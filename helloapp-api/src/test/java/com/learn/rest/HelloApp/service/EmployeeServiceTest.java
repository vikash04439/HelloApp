package com.learn.rest.HelloApp.service;

import com.learn.rest.HelloApp.entity.Employee;
import com.learn.rest.HelloApp.repository.EmployeeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for EmployeeService using a mocked repository.
 *
 * @author vikash.k.prasad
 */
@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @InjectMocks
    private EmployeeService employeeService;

    private Employee existing() {
        Employee e = new Employee("Alice", "alice@example.com", "Engineering", true, "Y");
        e.setId(1L);
        return e;
    }

    // ---------- getAllActiveEmployees / getAllNotActiveEmployees ----------

    @Test
    @DisplayName("getAllActiveEmployees returns repository result")
    void getAllActiveEmployees_returnsList() {
        List<Employee> list = List.of(existing());
        when(employeeRepository.findByIsActiveTrue()).thenReturn(list);

        assertSame(list, employeeService.getAllActiveEmployees());
        verify(employeeRepository).findByIsActiveTrue();
        verifyNoMoreInteractions(employeeRepository);
    }

    @Test
    @DisplayName("getAllActiveEmployees returns empty list when none")
    void getAllActiveEmployees_empty() {
        when(employeeRepository.findByIsActiveTrue()).thenReturn(List.of());

        assertTrue(employeeService.getAllActiveEmployees().isEmpty());
    }

    @Test
    @DisplayName("getAllNotActiveEmployees returns repository result")
    void getAllNotActiveEmployees_returnsList() {
        List<Employee> list = List.of(existing());
        when(employeeRepository.findByIsActiveFalse()).thenReturn(list);

        assertSame(list, employeeService.getAllNotActiveEmployees());
        verify(employeeRepository).findByIsActiveFalse();
        verifyNoMoreInteractions(employeeRepository);
    }

    @Test
    @DisplayName("getAllNotActiveEmployees returns empty list when none")
    void getAllNotActiveEmployees_empty() {
        when(employeeRepository.findByIsActiveFalse()).thenReturn(List.of());

        assertTrue(employeeService.getAllNotActiveEmployees().isEmpty());
    }

    // ---------- createEmployee ----------

    @ParameterizedTest(name = "status [{0}] defaults to Y")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n"})
    void createEmployee_blankStatusDefaultsToY(String status) {
        Employee input = new Employee("Bob", "bob@example.com", "HR", true, status);
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee result = employeeService.createEmployee(input);

        assertEquals("Y", result.getStatus());
        verify(employeeRepository).save(input);
    }

    @ParameterizedTest(name = "status [{0}] is preserved")
    @ValueSource(strings = {"Y", "N", "S", "D"})
    void createEmployee_explicitStatusPreserved(String status) {
        Employee input = new Employee("Bob", "bob@example.com", "HR", true, status);
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(status, employeeService.createEmployee(input).getStatus());
    }

    @Test
    @DisplayName("createEmployee returns the entity returned by the repository")
    void createEmployee_returnsSavedEntity() {
        Employee input = new Employee("Bob", "bob@example.com", "HR", false, "Y");
        Employee saved = new Employee("Bob", "bob@example.com", "HR", false, "Y");
        saved.setId(99L);
        when(employeeRepository.save(input)).thenReturn(saved);

        Employee result = employeeService.createEmployee(input);

        assertSame(saved, result);
        assertEquals(99L, result.getId());
    }

    @Test
    @DisplayName("createEmployee with null department and isActive=false is passed through")
    void createEmployee_nullDepartmentAllowed() {
        Employee input = new Employee("Bob", "bob@example.com", null, false, "Y");
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee result = employeeService.createEmployee(input);

        assertNull(result.getDepartment());
        assertFalse(result.getIsActive());
    }

    @Test
    @DisplayName("createEmployee propagates repository exceptions")
    void createEmployee_repositoryThrows() {
        Employee input = new Employee(null, null, null, null, null);
        when(employeeRepository.save(any(Employee.class)))
                .thenThrow(new IllegalStateException("constraint violation"));

        assertThrows(IllegalStateException.class, () -> employeeService.createEmployee(input));
    }

    @Test
    @DisplayName("createEmployee with null employee throws NPE and never saves")
    void createEmployee_nullEmployee() {
        assertThrows(NullPointerException.class, () -> employeeService.createEmployee(null));
        verifyNoInteractions(employeeRepository);
    }

    // ---------- getEmployeeById ----------

    @Test
    @DisplayName("getEmployeeById returns employee when found")
    void getEmployeeById_found() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));

        assertEquals(Optional.of(e), employeeService.getEmployeeById(1L));
    }

    @Test
    @DisplayName("getEmployeeById returns empty when not found")
    void getEmployeeById_notFound() {
        when(employeeRepository.findById(404L)).thenReturn(Optional.empty());

        assertTrue(employeeService.getEmployeeById(404L).isEmpty());
    }

    // ---------- updateEmployee ----------

    @Test
    @DisplayName("updateEmployee updates all provided fields")
    void updateEmployee_allFields() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee("Alicia", "alicia@example.com", "Finance", false, "N");
        Optional<Employee> result = employeeService.updateEmployee(1L, update);

        assertTrue(result.isPresent());
        Employee r = result.get();
        assertEquals("Alicia", r.getName());
        assertEquals("alicia@example.com", r.getEmail());
        assertEquals("Finance", r.getDepartment());
        assertFalse(r.getIsActive());
        assertEquals("N", r.getStatus());
        assertEquals(1L, r.getId());
    }

    @Test
    @DisplayName("updateEmployee with all-null fields leaves entity unchanged but still saves")
    void updateEmployee_allNullFieldsNoChange() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Optional<Employee> result = employeeService.updateEmployee(1L, new Employee());

        assertTrue(result.isPresent());
        assertEquals("Alice", result.get().getName());
        assertEquals("alice@example.com", result.get().getEmail());
        assertEquals("Engineering", result.get().getDepartment());
        assertTrue(result.get().getIsActive());
        assertEquals("Y", result.get().getStatus());
        verify(employeeRepository).save(e);
    }

    @Test
    @DisplayName("updateEmployee partial update changes only provided fields")
    void updateEmployee_partial() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee();
        update.setDepartment("Sales");
        Employee r = employeeService.updateEmployee(1L, update).orElseThrow();

        assertEquals("Sales", r.getDepartment());
        assertEquals("Alice", r.getName());
        assertEquals("alice@example.com", r.getEmail());
    }

    @Test
    @DisplayName("updateEmployee can deactivate (isActive=false is non-null)")
    void updateEmployee_setIsActiveFalse() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee();
        update.setIsActive(false);

        assertFalse(employeeService.updateEmployee(1L, update).orElseThrow().getIsActive());
    }

    @ParameterizedTest(name = "blank status [{0}] is ignored on update")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void updateEmployee_blankStatusIgnored(String status) {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee();
        update.setStatus(status);

        assertEquals("Y", employeeService.updateEmployee(1L, update).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("updateEmployee allows empty-string name/email/department (only null is skipped)")
    void updateEmployee_emptyStringsAreApplied() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee();
        update.setName("");
        update.setEmail("");
        update.setDepartment("");
        Employee r = employeeService.updateEmployee(1L, update).orElseThrow();

        assertEquals("", r.getName());
        assertEquals("", r.getEmail());
        assertEquals("", r.getDepartment());
    }

    @Test
    @DisplayName("updateEmployee does not change the id from the payload")
    void updateEmployee_ignoresPayloadId() {
        Employee e = existing();
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(e));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> i.getArgument(0));

        Employee update = new Employee();
        update.setId(555L);
        update.setName("New");

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        employeeService.updateEmployee(1L, update);
        verify(employeeRepository).save(captor.capture());

        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    @DisplayName("updateEmployee returns empty and never saves when id not found")
    void updateEmployee_notFound() {
        when(employeeRepository.findById(404L)).thenReturn(Optional.empty());

        assertTrue(employeeService.updateEmployee(404L, new Employee("A", "a@b.c", "D", true, "Y")).isEmpty());
        verify(employeeRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateEmployee with null payload throws NPE")
    void updateEmployee_nullPayload() {
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(existing()));

        assertThrows(NullPointerException.class, () -> employeeService.updateEmployee(1L, null));
        verify(employeeRepository, never()).save(any());
    }

    // ---------- deleteEmployee ----------

    @Test
    @DisplayName("deleteEmployee deletes and returns true when exists")
    void deleteEmployee_exists() {
        when(employeeRepository.existsById(1L)).thenReturn(true);

        assertTrue(employeeService.deleteEmployee(1L));
        verify(employeeRepository).deleteById(1L);
    }

    @Test
    @DisplayName("deleteEmployee returns false and does not delete when missing")
    void deleteEmployee_missing() {
        when(employeeRepository.existsById(404L)).thenReturn(false);

        assertFalse(employeeService.deleteEmployee(404L));
        verify(employeeRepository, never()).deleteById(any());
    }
}
