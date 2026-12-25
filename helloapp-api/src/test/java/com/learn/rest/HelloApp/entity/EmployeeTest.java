package com.learn.rest.HelloApp.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the Employee entity.
 *
 * @author vikash.k.prasad
 */
class EmployeeTest {

    @Test
    @DisplayName("Default constructor leaves all fields null")
    void defaultConstructor() {
        Employee e = new Employee();

        assertNull(e.getId());
        assertNull(e.getName());
        assertNull(e.getEmail());
        assertNull(e.getDepartment());
        assertNull(e.getIsActive());
        assertNull(e.getStatus());
        assertNull(e.getCreatedOn());
        assertNull(e.getModifiedOn());
    }

    @Test
    @DisplayName("Parameterized constructor sets fields")
    void parameterizedConstructor() {
        Employee e = new Employee("A", "a@b.c", "D", true, "Y");

        assertEquals("A", e.getName());
        assertEquals("a@b.c", e.getEmail());
        assertEquals("D", e.getDepartment());
        assertTrue(e.getIsActive());
        assertEquals("Y", e.getStatus());
        assertNull(e.getId());
    }

    @Test
    @DisplayName("Setters update all fields")
    void setters() {
        Employee e = new Employee();
        LocalDateTime now = LocalDateTime.now();
        e.setId(5L);
        e.setName("N");
        e.setEmail("e");
        e.setDepartment("d");
        e.setIsActive(false);
        e.setStatus("S");
        e.setCreatedOn(now);
        e.setModifiedOn(now);

        assertEquals(5L, e.getId());
        assertEquals("N", e.getName());
        assertEquals("e", e.getEmail());
        assertEquals("d", e.getDepartment());
        assertFalse(e.getIsActive());
        assertEquals("S", e.getStatus());
        assertEquals(now, e.getCreatedOn());
        assertEquals(now, e.getModifiedOn());
    }

    @Test
    @DisplayName("toString includes fields and tolerates nulls")
    void toStringContent() {
        assertDoesNotThrow(() -> new Employee().toString());

        Employee e = new Employee("A", "a@b.c", "D", true, "Y");
        e.setId(1L);
        String s = e.toString();

        assertTrue(s.contains("id=1"));
        assertTrue(s.contains("name='A'"));
        assertTrue(s.contains("email='a@b.c'"));
        assertTrue(s.contains("isActive=true"));
        assertTrue(s.contains("status='Y'"));
    }
}
