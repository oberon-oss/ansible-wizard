package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.model.AuthRole;
import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import generated.eu.oberon.oss.app.aw.auth.api.UserManagementApi;
import generated.eu.oberon.oss.app.aw.auth.model.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

@RestController
public class UserManagementController implements UserManagementApi {

    private final UserAccountService userAccountService;

    public UserManagementController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Override
    public ResponseEntity<List<UserResponseDto>> listUsers() {
        return ResponseEntity.ok(userAccountService.listUsers().stream()
                .map(UserManagementController::toDto)
                .toList());
    }

    @Override
    public ResponseEntity<UserResponseDto> createUser(String username, String password, CreateUserRequestDto request) {
        UserAccountService.UserResponse user = userAccountService.createUser(
                username, password,
                request == null ? null : request.getFirstName(),
                request == null ? null : request.getLastName(),
                request == null ? null : request.getEmail(),
                request == null ? null : request.getEnabled(),
                request == null ? null : createRoleNames(request.getRoles()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(user));
    }

    @Override
    public ResponseEntity<UserResponseDto> updateUser(String username, String password, UpdateUserRequestDto request) {
        UserAccountService.UserResponse user = userAccountService.updateUser(
                username, request == null ? null : updateRoleNames(request.getRoles()),
                request == null ? null : request.getEnabled(), password,
                request == null ? null : request.getFirstName(),
                request == null ? null : request.getLastName(),
                request == null ? null : request.getEmail());
        return ResponseEntity.ok(toDto(user));
    }

    @Override
    public ResponseEntity<Void> deleteUser(String username) {
        userAccountService.deleteUser(username);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> disableUser(String username) {
        userAccountService.disableUser(username);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<RoleResponseDto>> listRoles() {
        return ResponseEntity.ok(userAccountService.listRoles().stream()
                .map(UserManagementController::toDto)
                .toList());
    }

    @Override
    public ResponseEntity<RoleResponseDto> createRole(RoleRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(userAccountService.createRole(
                request == null ? null : request.getName(), request == null ? null : request.getDescription())));
    }

    @Override
    public ResponseEntity<RoleResponseDto> updateRole(String roleName, RoleRequestDto request) {
        return ResponseEntity.ok(toDto(userAccountService.updateRole(roleName,
                request == null ? null : request.getName(), request == null ? null : request.getDescription())));
    }

    @Override
    public ResponseEntity<Void> deleteRole(String roleName) {
        userAccountService.deleteRole(roleName);
        return ResponseEntity.noContent().build();
    }

    private static UserResponseDto toDto(UserAccountService.UserResponse user) {
        return new UserResponseDto()
                .username(user.username())
                .enabled(user.enabled())
                .mustChangePassword(user.mustChangePassword())
                .roles(user.roles())
                .firstName(user.firstName())
                .lastName(user.lastName())
                .email(user.email());
    }

    private static RoleResponseDto toDto(AuthRole role) {
        return new RoleResponseDto().name(role.name()).description(role.description()).userCount(role.userCount());
    }

    private static List<String> createRoleNames(Set<String> roles) {
        return roles == null ? null : roles.stream().toList();
    }

    private static List<String> updateRoleNames(Set<String> roles) {
        return roles == null ? null : roles.stream().toList();
    }
}