package com.learn.rest.HelloApp.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.data.domain.Page;

/**
 * Paging metadata returned alongside list responses.
 *
 * @author viku.agent
 */
@Schema(description = "Paging metadata returned alongside list responses")
public record PageInfo(
        @Schema(description = "Zero-based page index", example = "0") int page,
        @Schema(description = "Page size", example = "20") int size,
        @Schema(description = "Total matching elements", example = "1") long totalElements,
        @Schema(description = "Total number of pages", example = "1") int totalPages,
        @Schema(description = "Applied sort, or null when unsorted", example = "id: ASC") String sort) {

    public static PageInfo from(Page<?> page) {
        return new PageInfo(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.getSort().isSorted() ? page.getSort().toString() : null);
    }
}
