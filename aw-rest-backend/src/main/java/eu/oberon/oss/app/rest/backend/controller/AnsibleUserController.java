package eu.oberon.oss.app.rest.backend.controller;

import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.services.AnsibleUserService;
import generated.eu.oberon.oss.app.rest.backend.api.AnsibleUserApi;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RequiredArgsConstructor
@RestController
public class AnsibleUserController implements AnsibleUserApi {
    private final AnsibleUserService ansibleUserService;

    @Override
    public ResponseEntity<Void> createAnsibleUser(AnsibleUserDto ansibleUserDto) {
        AnsibleUser ansibleUser = ansibleUserService.createAnsibleUser(ansibleUserDto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(ansibleUser.getId())
                .toUri();
        return ResponseEntity.created(location).build();
    }
}
