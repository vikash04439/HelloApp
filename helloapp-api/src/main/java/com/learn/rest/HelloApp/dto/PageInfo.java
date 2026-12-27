package com.learn.rest.HelloApp.dto;

import org.springframework.data.domain.Page;

/**
 * Paging metadata returned alongside list responses.
 *
 * @author viku.agent
 */
public record PageInfo(int page, int size, long totalElements, int totalPages, String sort) {

    public static PageInfo from(Page<?> page) {
        return new PageInfo(page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(),
                page.getSort().isSorted() ? page.getSort().toString() : null);
    }
}
