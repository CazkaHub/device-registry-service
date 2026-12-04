package com.cazka.deviceregistry.common.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.data.domain.Page;

@Getter
@AllArgsConstructor
public class PageMeta {

    private final int page;
    private final int limit;
    private final long totalItems;
    private final int totalPages;

    public static PageMeta from(Page<?> result) {
        return new PageMeta(
                result.getNumber() + 1,
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }
}
