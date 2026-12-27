package com.learn.rest.HelloApp.service;

/**
 * Thrown when a request tries to use a reserved status value.
 *
 * @author viku.agent
 */
public class InvalidStatusException extends RuntimeException {

    public InvalidStatusException(String message) {
        super(message);
    }
}
