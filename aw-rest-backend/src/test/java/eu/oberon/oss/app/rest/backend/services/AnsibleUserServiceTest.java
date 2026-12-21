package eu.oberon.oss.app.rest.backend.services;

import eu.oberon.oss.app.aw.errorhandling.exceptions.ResourceAlreadyExistsException;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.repository.AnsibleUserRepository;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user");
        AnsibleUser mappedUser = AnsibleUser.builder().name("ansible-user").build();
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
    void rejectsAnsibleUserWhenNameAlreadyExists() {
        AnsibleUserDto ansibleUserDto = new AnsibleUserDto("ansible-user");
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
}
