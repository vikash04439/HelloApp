package com.learn.rest.HelloApp.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

// Author: viku.agent - Lombok generates the getters/setters
@Getter
@Setter
@Entity
@Table(name = "employees")
public class Employee {

    // Author: viku.agent - status marker for soft-deleted rows (is_active is also set to false)
    public static final String STATUS_DELETED = "D";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Author: viku.agent - request validation
    @NotBlank(message = "name must not be blank")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "email must not be blank")
    @Email(message = "email must be a valid email address")
    @Column(nullable = false, unique = true)
    private String email;

    @Column
    private String department;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @Column(name = "status", length = 1, nullable = false)
    private String status;

    @CreationTimestamp
    @Column(name = "created_on", updatable = false)
    private LocalDateTime createdOn;

    @UpdateTimestamp
    @Column(name = "modified_on")
    private LocalDateTime modifiedOn;

    // Default constructor
    public Employee() {
    }

    // Parameterized constructor
    public Employee(String name, String email, String department, Boolean isActive, String status) {
        this.name = name;
        this.email = email;
        this.department = department;
        this.isActive = isActive;
        this.status = status;
    }

    @Override
    public String toString() {
        return "Employee{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", department='" + department + '\'' +
                ", isActive=" + isActive +
                ", status='" + status + '\'' +
                ", createdOn=" + createdOn +
                ", modifiedOn=" + modifiedOn +
                '}';
    }
}
