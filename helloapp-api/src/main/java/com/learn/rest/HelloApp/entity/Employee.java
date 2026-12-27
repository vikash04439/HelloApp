package com.learn.rest.HelloApp.entity;

import io.swagger.v3.oas.annotations.media.Schema;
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

    // Author: viku.agent - @Schema annotations feed the generated OpenAPI spec / Swagger UI
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Auto-generated primary key", accessMode = Schema.AccessMode.READ_ONLY, example = "1")
    private Long id;

    // Author: viku.agent - request validation
    @NotBlank(message = "name must not be blank")
    @Column(nullable = false)
    @Schema(description = "Employee name", example = "Jane Doe")
    private String name;

    @NotBlank(message = "email must not be blank")
    @Email(message = "email must be a valid email address")
    @Column(nullable = false, unique = true)
    @Schema(description = "Unique email address (trimmed and lower-cased on save). A soft-deleted employee keeps its email reserved.",
            example = "jane.doe@example.com")
    private String email;

    @Column
    @Schema(description = "Department name", example = "Engineering")
    private String department;

    @Column(name = "is_active", nullable = false)
    @Schema(description = "Active flag; list endpoints filter on it", example = "true")
    private Boolean isActive;

    @Column(name = "status", length = 1, nullable = false)
    @Schema(description = "Single-character status. Defaults to \"Y\" on create when omitted or blank. "
            + "\"D\" is reserved for soft-deleted employees and is rejected with 400.",
            example = "Y", maxLength = 1)
    private String status;

    @CreationTimestamp
    @Column(name = "created_on", updatable = false)
    @Schema(description = "Set automatically on creation", accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdOn;

    @UpdateTimestamp
    @Column(name = "modified_on")
    @Schema(description = "Updated automatically on modification", accessMode = Schema.AccessMode.READ_ONLY)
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
