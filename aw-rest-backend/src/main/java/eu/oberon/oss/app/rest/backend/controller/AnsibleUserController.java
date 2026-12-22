package eu.oberon.oss.app.rest.backend.controller;

import eu.oberon.oss.app.aw.pagination.PaginationProperties;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.services.AnsibleUserService;
import generated.eu.oberon.oss.app.rest.backend.api.AnsibleUserApi;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserPageDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
public class AnsibleUserController implements AnsibleUserApi {
    private final AnsibleUserService ansibleUserService;
    private final AnsibleUserMapper ansibleUserMapper;
    private final PaginationProperties paginationProperties;

    @Override
    public ResponseEntity<AnsibleUserPageDto> getAnsibleUsers(Integer page, Integer size) {
        Sort sort = Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
        Pageable pageable = paginationProperties.toPageable(page, size, sort);
        Page<AnsibleUserSummaryDto> userPage = ansibleUserService.getAnsibleUsers(pageable);

        AnsibleUserPageDto response = new AnsibleUserPageDto()
                .content(userPage.getContent())
                .page(userPage.getNumber())
                .size(userPage.getSize())
                .totalElements(userPage.getTotalElements())
                .totalPages(userPage.getTotalPages())
                .first(userPage.isFirst())
                .last(userPage.isLast());
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<Void> createAnsibleUser(AnsibleUserDto ansibleUserDto) {
        AnsibleUser ansibleUser = ansibleUserService.createAnsibleUser(ansibleUserDto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(ansibleUser.getId())
                .toUri();
        return ResponseEntity.created(location).build();
    }

    @Override
    public ResponseEntity<Void> updateAnsibleUser(UUID id, String ifMatch, AnsibleUserDto ansibleUserDto) {
        long expectedVersion = parseVersionTag(ifMatch);
        Optional<AnsibleUser> updatedUser = ansibleUserService.updateAnsibleUser(id, expectedVersion, ansibleUserDto);
        if (updatedUser.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().eTag(toEtag(updatedUser.orElseThrow().getVersion())).build();
    }

    @Override
    public ResponseEntity<AnsibleUserDto> getAnsibleUserById(UUID id) {
        Optional<AnsibleUser> user = ansibleUserService.getAnsibleUserById(id);
        if (user.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        AnsibleUser ansibleUser = user.orElseThrow();
        return ResponseEntity.ok()
                .eTag(toEtag(ansibleUser.getVersion()))
                .body(ansibleUserMapper.toDTO(ansibleUser));
    }

    @Override
    public ResponseEntity<Void> deleteAnsibleUser(UUID id) {
        return ansibleUserService.deleteAnsibleUser(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    private static long parseVersionTag(String ifMatch) {
        if (ifMatch == null || !ifMatch.matches("\"\\d+\"")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "If-Match must contain a strong quoted version entity tag");
        }

        try {
            return Long.parseLong(ifMatch.substring(1, ifMatch.length() - 1));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "If-Match version is out of range", exception);
        }
    }

    private static String toEtag(Long version) {
        return "\"" + version + "\"";
    }
}
