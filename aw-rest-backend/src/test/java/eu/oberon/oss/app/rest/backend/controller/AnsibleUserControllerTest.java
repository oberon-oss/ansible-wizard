package eu.oberon.oss.app.rest.backend.controller;

import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.services.AnsibleUserService;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnsibleUserControllerTest {

    @Mock
    private AnsibleUserService ansibleUserService;

    @InjectMocks
    private AnsibleUserController ansibleUserController;

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void returnsCreatedStatusAndLocationForCreatedAnsibleUser() {
        UUID id = UUID.fromString("d2719b4e-9af0-4b1d-8a43-13cf1f398f5a");
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user");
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
}
