package com.aislp.core.api;

import java.util.List;

/**
 * 分页数据结构（API Design 3.2）：records / page / size / total / pages。
 */
public record PageResult<T>(List<T> records, int page, int size, long total, int pages) {

    public static <T> PageResult<T> of(List<T> records, int page, int size, long total) {
        int safeSize = size <= 0 ? 20 : size;
        int pages = (int) ((total + safeSize - 1) / safeSize);
        return new PageResult<>(records, page, size, total, pages);
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return new PageResult<>(List.of(), page, size, 0, 0);
    }
}
