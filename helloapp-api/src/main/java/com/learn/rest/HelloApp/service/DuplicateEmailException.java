package com.learn.rest.HelloApp.service;

/**
 * Thrown when an employee is created with an email that already belongs to another employee.
 *
 * @author viku.agent
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
