package com.guitarcare.backend.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class Pages {
    public static final int MAX_SIZE = 50;
    private Pages() {}

    /** Clamps client-supplied paging values so a request can never ask for an unbounded page. */
    public static PageRequest of(int page, int size, Sort sort) {
        if (page < 0) throw ApiException.badRequest("Page number cannot be negative.");
        if (size < 1 || size > MAX_SIZE) throw ApiException.badRequest("Page size must be between 1 and " + MAX_SIZE + ".");
        return PageRequest.of(page, size, sort);
    }
}
