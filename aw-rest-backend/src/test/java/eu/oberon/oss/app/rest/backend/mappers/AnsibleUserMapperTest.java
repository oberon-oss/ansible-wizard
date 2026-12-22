package eu.oberon.oss.app.rest.backend.mappers;

import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnsibleUserMapperTest {

    private final AnsibleUserMapper ansibleUserMapper = Mappers.getMapper(AnsibleUserMapper.class);

    @Test
    void ignoresDtoIdWhenUpdatingAnsibleUser() {
        UUID existingId = UUID.randomUUID();
        AnsibleUser ansibleUser = AnsibleUser.builder().name("old-name").sshUsername("old-user").build();
        ansibleUser.setId(existingId);
        AnsibleUserDto dto = new AnsibleUserDto("new-name", "new-user").id(UUID.randomUUID());

        ansibleUserMapper.updateEntity(dto, ansibleUser);

        assertEquals(existingId, ansibleUser.getId());
        assertEquals("new-name", ansibleUser.getName());
        assertEquals("new-user", ansibleUser.getSshUsername());
    }

    @Test
    void doesNotMapWriteOnlyCredentialsToResponseDto() {
        AnsibleUser user = AnsibleUser.builder()
                .name("ansible-user")
                .sshUserPassword("password")
                .sshPrivateKey("private-key")
                .sshPrivateKeyPassphrase("passphrase")
                .build();

        AnsibleUserDto dto = ansibleUserMapper.toDTO(user);

        org.junit.jupiter.api.Assertions.assertNull(dto.getSshUserPassword());
        org.junit.jupiter.api.Assertions.assertNull(dto.getSshPrivateKey());
        org.junit.jupiter.api.Assertions.assertNull(dto.getSshPrivateKeyPassphrase());
    }
}
