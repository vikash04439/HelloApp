package com.learn.rest.HelloApp.config;

import com.learn.rest.HelloApp.dto.ApiResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for transaction context, ID generation and ApiResponse.
 *
 * @author viku.agent
 */
class TransactionSupportTest {

    @AfterEach
    void tearDown() {
        TransactionContext.clear();
    }

    @Test
    @DisplayName("TransactionContext get returns null when nothing set")
    void context_defaultNull() {
        assertNull(TransactionContext.get());
    }

    @Test
    @DisplayName("TransactionContext set/get/clear lifecycle")
    void context_lifecycle() {
        TransactionContext.set("abc");
        assertEquals("abc", TransactionContext.get());
        TransactionContext.clear();
        assertNull(TransactionContext.get());
    }

    @Test
    @DisplayName("TransactionContext is isolated per thread")
    void context_threadIsolation() throws InterruptedException {
        TransactionContext.set("main");
        AtomicReference<String> other = new AtomicReference<>("unset");
        Thread t = new Thread(() -> other.set(TransactionContext.get()));
        t.start();
        t.join();

        assertNull(other.get());
        assertEquals("main", TransactionContext.get());
    }

    @Test
    @DisplayName("ApiResponse picks up transaction id, message, data and timestamp")
    void apiResponse_populatesFields() {
        TransactionContext.set("TX-1");
        LocalDateTime before = LocalDateTime.now();

        ApiResponse<String> r = new ApiResponse<>("msg", "payload", "200");

        assertEquals("TX-1", r.getTransactionId());
        assertEquals("msg", r.getMessage());
        assertEquals("payload", r.getData());
        assertFalse(r.getTimestamp().isBefore(before));
    }

    @Test
    @DisplayName("ApiResponse has null transaction id and allows null data when no context")
    void apiResponse_noContextNullData() {
        ApiResponse<Void> r = new ApiResponse<>("msg", null, "200");

        assertNull(r.getTransactionId());
        assertNull(r.getData());
    }

    @Test
    @DisplayName("ApiResponse setters update values")
    void apiResponse_setters() {
        ApiResponse<Integer> r = new ApiResponse<>("a", 1, "200");
        LocalDateTime ts = LocalDateTime.of(2020, 1, 1, 0, 0);
        r.setTransactionId("T");
        r.setMessage("b");
        r.setData(2);
        r.setTimestamp(ts);

        assertEquals("T", r.getTransactionId());
        assertEquals("b", r.getMessage());
        assertEquals(2, r.getData());
        assertEquals(ts, r.getTimestamp());
    }

    @Test
    @DisplayName("TransactionIdGenerator format is DDMMYYYY-HHMM-<node>NNNNNN")
    void generator_format() {
        assertTrue(TransactionIdGenerator.generate("API").matches("\\d{8}-\\d{4}-API\\d{6}"));
    }

    @Test
    @DisplayName("TransactionIdGenerator omits node for null or empty node")
    void generator_nullOrEmptyNode() {
        assertTrue(TransactionIdGenerator.generate(null).matches("\\d{8}-\\d{4}-\\d{6}"));
        assertTrue(TransactionIdGenerator.generate("").matches("\\d{8}-\\d{4}-\\d{6}"));
    }

    @Test
    @DisplayName("TransactionIdGenerator produces unique ids across rapid calls")
    void generator_unique() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            ids.add(TransactionIdGenerator.generate("N"));
        }
        assertEquals(1000, ids.size());
    }
}
