package com.learn.rest.hellogui.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.io.IOException;

/**
 * Backend-for-Frontend (BFF) proxy.
 *
 * The browser keeps calling the Employee endpoints using same-origin relative
 * URLs (e.g. {@code /api/v1/employees}); this controller forwards each call to the
 * Employee API microservice over HTTP, passing the incoming {@code Authorization}
 * header through so the same Basic-Auth credentials authorize the downstream call.
 * The API response (status, content-type and body) is returned unchanged.
 */
@RestController
public class ApiProxyController {

    private final RestClient apiRestClient;

    public ApiProxyController(RestClient apiRestClient) {
        this.apiRestClient = apiRestClient;
    }

    @GetMapping("/api/v1/employees")
    public ResponseEntity<byte[]> listEmployees(HttpServletRequest request) {
        return forward(HttpMethod.GET, request, null);
    }

    @PostMapping("/api/v1/employees")
    public ResponseEntity<byte[]> addEmployee(HttpServletRequest request,
                                              @RequestBody(required = false) byte[] body) {
        return forward(HttpMethod.POST, request, body);
    }

    @GetMapping("/api/v1/employees/{id}")
    public ResponseEntity<byte[]> getEmployee(HttpServletRequest request) {
        return forward(HttpMethod.GET, request, null);
    }

    @PutMapping("/api/v1/employees/{id}")
    public ResponseEntity<byte[]> replaceEmployee(HttpServletRequest request,
                                                  @RequestBody(required = false) byte[] body) {
        return forward(HttpMethod.PUT, request, body);
    }

    @PatchMapping("/api/v1/employees/{id}")
    public ResponseEntity<byte[]> updateEmployee(HttpServletRequest request,
                                                 @RequestBody(required = false) byte[] body) {
        return forward(HttpMethod.PATCH, request, body);
    }

    @DeleteMapping("/api/v1/employees/{id}")
    public ResponseEntity<byte[]> deleteEmployee(HttpServletRequest request) {
        return forward(HttpMethod.DELETE, request, null);
    }
    /**
     * Forwards the current request (same path) to the Employee API and relays the response.
     */
    private ResponseEntity<byte[]> forward(HttpMethod method, HttpServletRequest request, byte[] body) {
        String path = request.getRequestURI();
        if (request.getQueryString() != null) {
            path += "?" + request.getQueryString();
        }

        return apiRestClient.method(method)
                .uri(path)
                .headers(headers -> {
                    String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
                    if (auth != null) {
                        headers.set(HttpHeaders.AUTHORIZATION, auth);
                    }
                    if (body != null && body.length > 0 && request.getContentType() != null) {
                        headers.set(HttpHeaders.CONTENT_TYPE, request.getContentType());
                    }
                })
                .body(body != null ? body : new byte[0])
                .exchange((req, res) -> {
                    byte[] respBody = readBody(res.getBody());
                    ResponseEntity.BodyBuilder builder = ResponseEntity.status(res.getStatusCode());
                    MediaType contentType = res.getHeaders().getContentType();
                    if (contentType != null) {
                        builder.contentType(contentType);
                    }
                    return builder.body(respBody);
                });
    }

    private byte[] readBody(java.io.InputStream in) {
        if (in == null) {
            return new byte[0];
        }
        try {
            return StreamUtils.copyToByteArray(in);
        } catch (IOException e) {
            return new byte[0];
        }
    }
}
