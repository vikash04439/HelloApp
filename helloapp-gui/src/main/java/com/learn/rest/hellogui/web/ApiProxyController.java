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
 * URLs (e.g. {@code /allemployee}); this controller forwards each call to the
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

    @GetMapping("/allemployee")
    public ResponseEntity<byte[]> allEmployee(HttpServletRequest request) {
        return forward(HttpMethod.GET, request, null);
    }

    @GetMapping("/allemployee-notactive")
    public ResponseEntity<byte[]> allEmployeeNotActive(HttpServletRequest request) {
        return forward(HttpMethod.GET, request, null);
    }

    @PostMapping("/addemployee")
    public ResponseEntity<byte[]> addEmployee(HttpServletRequest request,
                                              @RequestBody(required = false) byte[] body) {
        return forward(HttpMethod.POST, request, body);
    }

    @GetMapping("/employee/{id}")
    public ResponseEntity<byte[]> getEmployee(HttpServletRequest request) {
        return forward(HttpMethod.GET, request, null);
    }

    @PutMapping("/employee/{id}")
    public ResponseEntity<byte[]> updateEmployee(HttpServletRequest request,
                                                 @RequestBody(required = false) byte[] body) {
        return forward(HttpMethod.PUT, request, body);
    }

    @DeleteMapping("/employee/{id}")
    public ResponseEntity<byte[]> deleteEmployee(HttpServletRequest request) {
        return forward(HttpMethod.DELETE, request, null);
    }

    /**
     * Forwards the current request (same path) to the Employee API and relays the response.
     */
    private ResponseEntity<byte[]> forward(HttpMethod method, HttpServletRequest request, byte[] body) {
        String path = request.getRequestURI();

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
