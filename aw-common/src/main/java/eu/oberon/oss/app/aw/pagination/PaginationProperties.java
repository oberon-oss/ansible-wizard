package eu.oberon.oss.app.aw.pagination;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ConfigurationProperties(prefix = "aw.pagination")
@Getter
@Setter
public class PaginationProperties {
    private int defaultPageNumber = 0;
    private int defaultPageSize = 20;
    private int maxPageSize = 100;

    public Pageable toPageable(Integer page, Integer size, Sort sort) {
        int pageNumber = page == null ? defaultPageNumber : page;
        int pageSize = size == null ? defaultPageSize : size;

        if (defaultPageNumber < 0 || defaultPageSize < 1 || maxPageSize < 1) {
            throw new IllegalStateException("Pagination defaults and maximum page size must be valid");
        }
        if (pageNumber < 0) {
            throw new IllegalArgumentException("Page number must not be negative");
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("Page size must be greater than zero");
        }

        return PageRequest.of(pageNumber, Math.min(pageSize, maxPageSize), sort == null ? Sort.unsorted() : sort);
    }

}