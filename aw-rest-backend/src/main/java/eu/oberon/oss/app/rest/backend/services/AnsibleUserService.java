package eu.oberon.oss.app.rest.backend.services;

import eu.oberon.oss.app.aw.errorhandling.exceptions.ResourceAlreadyExistsException;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.repository.AnsibleUserRepository;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AnsibleUserService {
    private final AnsibleUserRepository ansibleUserRepository;
    private final AnsibleUserMapper ansibleUserMapper;

    /**
     * Attempts to create a new Ansible user.
     *
     * @param ansibleUserDto The request body containing the Ansible user data
     *
     * @return The created Ansible user
     *
     * @throws ResourceAlreadyExistsException If an Ansible user with the same name already exists.
     * @since 1.0.0
     */
    public AnsibleUser createAnsibleUser(AnsibleUserDto ansibleUserDto) {
        Objects.requireNonNull(ansibleUserDto);

        if (ansibleUserRepository.existsByName(ansibleUserDto.getName())) {
            throw new ResourceAlreadyExistsException("Ansible user with name " + ansibleUserDto.getName() + " already exists");
        }

        return ansibleUserRepository.save(ansibleUserMapper.toEntity(ansibleUserDto));
    }
}
