package eu.oberon.oss.app.aw.pagination;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaginationPropertiesTest {

    private final PaginationProperties paginationProperties = new PaginationProperties();

    @Test
    void createsDefaultPageableWithConfiguredDefaultValues() {
        var pageable = paginationProperties.toPageable(null, null, Sort.unsorted());

        assertEquals(PageRequest.of(0, 20), pageable);
    }

    @Test
    void capsRequestedPageSizeAtConfiguredMaximum() {
        var pageable = paginationProperties.toPageable(2, 500, Sort.by("name"));

        assertEquals(2, pageable.getPageNumber());
        assertEquals(100, pageable.getPageSize());
        assertEquals(Sort.by("name"), pageable.getSort());
    }

    @Test
    void usesOverriddenDefaultSettings() {
        paginationProperties.setDefaultPageNumber(1);
        paginationProperties.setDefaultPageSize(5);
        paginationProperties.setMaxPageSize(10);

        var pageable = paginationProperties.toPageable(null, null, Sort.unsorted());

        assertEquals(PageRequest.of(1, 5), pageable);
    }

    @Test
    void rejectsNegativePageNumbersAndNonPositivePageSizes() {
        Sort sort = Sort.unsorted();

        assertThrows(IllegalArgumentException.class,
                () -> paginationProperties.toPageable(-1, 20, sort));
        assertThrows(IllegalArgumentException.class,
                () -> paginationProperties.toPageable(0, 0, sort));
    }
}