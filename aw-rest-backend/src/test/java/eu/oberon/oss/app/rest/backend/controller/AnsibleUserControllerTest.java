package eu.oberon.oss.app.rest.backend.controller;

import eu.oberon.oss.app.aw.pagination.PaginationProperties;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.services.AnsibleUserService;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnsibleUserControllerTest {

    @Mock
    private AnsibleUserService ansibleUserService;

    @Mock
    private AnsibleUserMapper ansibleUserMapper;

    @Mock
    private PaginationProperties paginationProperties;

    @InjectMocks
    private AnsibleUserController ansibleUserController;

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void returnsCreatedStatusAndLocationForCreatedAnsibleUser() {
        UUID id = UUID.fromString("d2719b4e-9af0-4b1d-8a43-13cf1f398f5a");
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user-name");
        AnsibleUser ansibleUser = AnsibleUser.builder().name("ansible-user").build();
        ansibleUser.setId(id);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("https");
        request.setServerName("example.test");
        request.setServerPort(8443);
        request.setRequestURI("/api/v1/ansible-user");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        when(ansibleUserService.createAnsibleUser(ansibleUserDto)).thenReturn(ansibleUser);

        var response = ansibleUserController.createAnsibleUser(ansibleUserDto);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(URI.create("https://example.test:8443/api/v1/ansible-user/" + id),
                response.getHeaders().getLocation());
        assertNull(response.getBody());
        verify(ansibleUserService).createAnsibleUser(ansibleUserDto);
    }

    @Test
    void returnsPaginatedAnsibleUserSummaries() {
        Sort sort = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
        var pageable = PageRequest.of(1, 1, sort);
        AnsibleUserSummaryDto summary = new AnsibleUserSummaryDto("ansible-user");
        when(paginationProperties.toPageable(1, 1, sort)).thenReturn(pageable);
        when(ansibleUserService.getAnsibleUsers(pageable))
                .thenReturn(new PageImpl<>(List.of(summary), pageable, 2));

        var response = ansibleUserController.getAnsibleUsers(1, 1);
        var body = Objects.requireNonNull(response.getBody());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(summary), body.getContent());
        assertEquals(1, body.getPage());
        assertEquals(1, body.getSize());
        assertEquals(2, body.getTotalElements());
        assertEquals(2, body.getTotalPages());
        assertFalse(body.getFirst());
        assertTrue(body.getLast());
    }

    @Test
    void updatesAnsibleUserUsingPathIdAndIgnoresBodyId() {
        UUID pathId = UUID.randomUUID();
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("updated-user", "ssh-user")
                .id(UUID.randomUUID());
        AnsibleUser updatedUser = AnsibleUser.builder().name("updated-user").build();
        updatedUser.setVersion(5L);
        when(ansibleUserService.updateAnsibleUser(pathId, 4L, ansibleUserDto)).thenReturn(Optional.of(updatedUser));

        var response = ansibleUserController.updateAnsibleUser(pathId, "\"4\"", ansibleUserDto);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertEquals("\"5\"", response.getHeaders().getETag());
        verify(ansibleUserService).updateAnsibleUser(pathId, 4L, ansibleUserDto);
    }

    @Test
    void returnsNotFoundWhenUpdatingUnknownAnsibleUser() {
        UUID pathId = UUID.randomUUID();
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user");
        when(ansibleUserService.updateAnsibleUser(pathId, 2L, ansibleUserDto)).thenReturn(Optional.empty());

        var response = ansibleUserController.updateAnsibleUser(pathId, "\"2\"", ansibleUserDto);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void rejectsMalformedIfMatchHeader() {
        UUID id = UUID.randomUUID();
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user");
        var exception = org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
                () -> ansibleUserController.updateAnsibleUser(id, "*", ansibleUserDto));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void returnsAnsibleUserAndVersionEtag() {
        UUID id = UUID.randomUUID();
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setId(id);
        user.setVersion(3L);
        AnsibleUserDto dto = new AnsibleUserDto("ansible-user", "ssh-user");
        when(ansibleUserService.getAnsibleUserById(id)).thenReturn(Optional.of(user));
        when(ansibleUserMapper.toDTO(user)).thenReturn(dto);

        var response = ansibleUserController.getAnsibleUserById(id);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("\"3\"", response.getHeaders().getETag());
        assertEquals(dto, response.getBody());
    }

    @Test
    void returnsNotFoundWhenGettingUnknownAnsibleUser() {
        UUID id = UUID.randomUUID();
        when(ansibleUserService.getAnsibleUserById(id)).thenReturn(Optional.empty());

        var response = ansibleUserController.getAnsibleUserById(id);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void deletesExistingAnsibleUser() {
        UUID id = UUID.randomUUID();
        when(ansibleUserService.deleteAnsibleUser(id)).thenReturn(true);

        var response = ansibleUserController.deleteAnsibleUser(id);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(ansibleUserService).deleteAnsibleUser(id);
    }

    @Test
    void returnsNotFoundWhenDeletingUnknownAnsibleUser() {
        UUID id = UUID.randomUUID();
        when(ansibleUserService.deleteAnsibleUser(id)).thenReturn(false);

        var response = ansibleUserController.deleteAnsibleUser(id);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }
}
