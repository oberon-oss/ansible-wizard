package eu.oberon.oss.app.rest.backend.services;

import eu.oberon.oss.app.aw.errorhandling.exceptions.ResourceAlreadyExistsException;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.repository.AnsibleUserRepository;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnsibleUserServiceTest {

    @Mock
    private AnsibleUserRepository ansibleUserRepository;

    @Mock
    private AnsibleUserMapper ansibleUserMapper;

    @InjectMocks
    private AnsibleUserService ansibleUserService;

    @Test
    void createsAndReturnsAnsibleUserWhenNameDoesNotExist() {
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user-name");
        AnsibleUser mappedUser = AnsibleUser.builder().name("ansible-user").build();
        mappedUser.setSshUserPassword("password");
        AnsibleUser savedUser = AnsibleUser.builder().name("ansible-user").build();
        when(ansibleUserRepository.existsByName(ansibleUserDto.getName())).thenReturn(false);
        when(ansibleUserMapper.toEntity(ansibleUserDto)).thenReturn(mappedUser);
        when(ansibleUserRepository.save(mappedUser)).thenReturn(savedUser);

        AnsibleUser result = ansibleUserService.createAnsibleUser(ansibleUserDto);

        assertSame(savedUser, result);
        verify(ansibleUserRepository).existsByName(ansibleUserDto.getName());
        verify(ansibleUserMapper).toEntity(ansibleUserDto);
        verify(ansibleUserRepository).save(mappedUser);
    }

    @Test
    void rejectsAnsibleUserWithoutPasswordOrPrivateKey() {
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user-name");
        AnsibleUser mappedUser = AnsibleUser.builder().name("ansible-user").build();
        when(ansibleUserRepository.existsByName(ansibleUserDto.getName())).thenReturn(false);
        when(ansibleUserMapper.toEntity(ansibleUserDto)).thenReturn(mappedUser);

        var exception = assertThrows(ResponseStatusException.class,
                () -> ansibleUserService.createAnsibleUser(ansibleUserDto));

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, exception.getStatusCode());
        verify(ansibleUserMapper).toEntity(ansibleUserDto);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void rejectsAnsibleUserWhenNameAlreadyExists() {
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user", "ssh-user-name");
        when(ansibleUserRepository.existsByName(ansibleUserDto.getName())).thenReturn(true);

        assertThrows(ResourceAlreadyExistsException.class,
                () -> ansibleUserService.createAnsibleUser(ansibleUserDto));

        verify(ansibleUserRepository).existsByName(ansibleUserDto.getName());
        verifyNoInteractions(ansibleUserMapper);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void rejectsNullDto() {
        assertThrows(NullPointerException.class, () -> ansibleUserService.createAnsibleUser(null));

        verifyNoInteractions(ansibleUserRepository, ansibleUserMapper);
    }

    @Test
    void returnsMappedPageOfAnsibleUserSummaries() {
        var pageable = PageRequest.of(1, 2);
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        AnsibleUserSummaryDto summary = new AnsibleUserSummaryDto("ansible-user");
        when(ansibleUserRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(user), pageable, 3));
        when(ansibleUserMapper.toSummaryDTO(user)).thenReturn(summary);

        var result = ansibleUserService.getAnsibleUsers(pageable);

        assertEquals(List.of(summary), result.getContent());
        assertEquals(1, result.getNumber());
        assertEquals(2, result.getSize());
        assertEquals(3, result.getTotalElements());
        verify(ansibleUserRepository).findAll(pageable);
        verify(ansibleUserMapper).toSummaryDTO(user);
    }

    @Test
    void updatesExistingAnsibleUserById() {
        UUID id = UUID.randomUUID();
        AnsibleUserDto dto = new AnsibleUserDto("updated-user", "ssh-user");
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setSshPrivateKey("private-key");
        user.setId(id);
        user.setVersion(3L);
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));
        when(ansibleUserRepository.save(user)).thenReturn(user);

        var result = ansibleUserService.updateAnsibleUser(id, 3L, dto);

        assertSame(user, result.orElseThrow());
        verify(ansibleUserRepository).findById(id);
        verify(ansibleUserMapper).updateEntity(dto, user);
        verify(ansibleUserRepository).save(user);
    }

    @Test
    void rejectsUpdateWhenNameBelongsToAnotherActiveAnsibleUser() {
        UUID id = UUID.randomUUID();
        AnsibleUserDto dto = new AnsibleUserDto("existing-user", "ssh-user");
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setVersion(3L);
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));
        when(ansibleUserRepository.existsByName(dto.getName())).thenReturn(true);

        assertThrows(ResourceAlreadyExistsException.class,
                () -> ansibleUserService.updateAnsibleUser(id, 3L, dto));

        verify(ansibleUserRepository).existsByName(dto.getName());
        verifyNoInteractions(ansibleUserMapper);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void rejectsAnsibleUserUpdateWithoutPasswordOrPrivateKey() {
        UUID id = UUID.randomUUID();
        AnsibleUserDto dto = new AnsibleUserDto("updated-user", "ssh-user");
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setVersion(3L);
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));

        var exception = assertThrows(ResponseStatusException.class,
                () -> ansibleUserService.updateAnsibleUser(id, 3L, dto));

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, exception.getStatusCode());
        verify(ansibleUserMapper).updateEntity(dto, user);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void returnsEmptyWhenUpdatingAnUnknownAnsibleUser() {
        UUID id = UUID.randomUUID();
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.empty());

        var result = ansibleUserService.updateAnsibleUser(id, 3L,
                new AnsibleUserDto("ansible-user", "ssh-user"));

        assertEquals(Optional.empty(), result);
        verify(ansibleUserRepository).findById(id);
        verifyNoInteractions(ansibleUserMapper);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void rejectsAnsibleUserUpdateWhenVersionDoesNotMatch() {
        UUID id = UUID.randomUUID();
        AnsibleUserDto dto = new AnsibleUserDto("updated-user", "ssh-user");
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setSshPrivateKey("private-key");
        user.setVersion(4L);
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));

        var exception = assertThrows(ResponseStatusException.class,
                () -> ansibleUserService.updateAnsibleUser(id, 3L, dto));

        assertEquals(HttpStatus.PRECONDITION_FAILED, exception.getStatusCode());
        verifyNoInteractions(ansibleUserMapper);
        verify(ansibleUserRepository, never()).save(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }

    @Test
    void mapsConcurrentOptimisticLockFailureToPreconditionFailed() {
        UUID id = UUID.randomUUID();
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        user.setSshPrivateKey("private-key");
        user.setVersion(4L);
        AnsibleUserDto dto = new AnsibleUserDto("updated-user", "ssh-user");
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));
        when(ansibleUserRepository.save(user)).thenThrow(new OptimisticLockingFailureException("stale update"));

        var exception = assertThrows(ResponseStatusException.class,
                () -> ansibleUserService.updateAnsibleUser(id, 4L, dto));

        assertEquals(HttpStatus.PRECONDITION_FAILED, exception.getStatusCode());
    }

    @Test
    void deletesExistingAnsibleUser() {
        UUID id = UUID.randomUUID();
        AnsibleUser user = AnsibleUser.builder().name("ansible-user").build();
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.of(user));

        boolean deleted = ansibleUserService.deleteAnsibleUser(id);

        assertTrue(deleted);
        verify(ansibleUserRepository).delete(user);
    }

    @Test
    void returnsFalseWhenDeletingUnknownAnsibleUser() {
        UUID id = UUID.randomUUID();
        when(ansibleUserRepository.findById(id)).thenReturn(Optional.empty());

        boolean deleted = ansibleUserService.deleteAnsibleUser(id);

        assertFalse(deleted);
        verify(ansibleUserRepository, never()).delete(org.mockito.ArgumentMatchers.any(AnsibleUser.class));
    }
}
