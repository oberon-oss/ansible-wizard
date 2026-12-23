package eu.oberon.oss.app.rest.backend.services;

import eu.oberon.oss.app.aw.errorhandling.exceptions.ResourceAlreadyExistsException;
import eu.oberon.oss.app.rest.backend.entity.AnsibleUser;
import eu.oberon.oss.app.rest.backend.mappers.AnsibleUserMapper;
import eu.oberon.oss.app.rest.backend.repository.AnsibleUserRepository;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserDto;
import generated.eu.oberon.oss.app.rest.backend.model.AnsibleUserSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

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
        AnsibleUser ansibleUser = ansibleUserMapper.toEntity(ansibleUserDto);
        check(ansibleUser);
        return ansibleUserRepository.save(ansibleUser);
    }

    /**
     * Retrieves a paginated list of Ansible users.
     *
     * @param pageable The pagination information
     *
     * @return A page of Ansible user summaries
     *
     * @since 1.0.0
     */
    public Page<AnsibleUserSummaryDto> getAnsibleUsers(Pageable pageable) {
        Objects.requireNonNull(pageable);
        return ansibleUserRepository.findAll(pageable).map(ansibleUserMapper::toSummaryDTO);
    }

    /**
     * Retrieves an Ansible user by its ID.
     *
     * @param id The ID of the Ansible user
     *
     * @return An optional containing the Ansible user if found, or an empty optional if not found
     *
     * @throws NullPointerException if the ID is null
     * @since 1.0.0
     */
    public Optional<AnsibleUser> getAnsibleUserById(UUID id) {
        Objects.requireNonNull(id);
        return ansibleUserRepository.findById(id);
    }

    /**
     * Deletes an Ansible user by its ID.
     *
     * @param id The ID of the Ansible user
     *
     * @return true if the Ansible user was deleted, false if not found
     *
     * @throws NullPointerException if the ID is null
     * @since 1.0.0
     */
    public boolean deleteAnsibleUser(UUID id) {
        Objects.requireNonNull(id);
        return ansibleUserRepository.findById(id).map(ansibleUser -> {
            ansibleUserRepository.delete(ansibleUser);
            return true;
        }).orElse(false);
    }

    /**
     * Updates an ansible user record
     *
     * @param id              The ID of the Ansible user
     * @param expectedVersion the expected version of the Ansible user
     * @param ansibleUserDto  the Ansible user data to update
     *
     * @return an optional containing the updated Ansible user if successful, or an empty optional if not found
     *
     * @throws NullPointerException if the ID or Ansible user data is null
     * @since 1.0.0
     */
    public Optional<AnsibleUser> updateAnsibleUser(UUID id, long expectedVersion, AnsibleUserDto ansibleUserDto) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(ansibleUserDto);

        return ansibleUserRepository.findById(id).map(ansibleUser -> {
            if (!Objects.equals(ansibleUser.getVersion(), expectedVersion)) {
                throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED,
                        "Ansible user has changed since it was retrieved");
            }

            if (!Objects.equals(ansibleUser.getName(), ansibleUserDto.getName())
                    && ansibleUserRepository.existsByName(ansibleUserDto.getName())) {
                throw new ResourceAlreadyExistsException(
                        "Ansible user with name " + ansibleUserDto.getName() + " already exists");
            }

            ansibleUserMapper.updateEntity(ansibleUserDto, ansibleUser);
            check(ansibleUser);

            try {
                return ansibleUserRepository.save(ansibleUser);
            } catch (OptimisticLockingFailureException exception) {
                throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED,
                        "Ansible user was concurrently modified", exception);
            }
        });
    }

    private void check(AnsibleUser ansibleUser) {

        // User exists
        if (isNullOrBlank(ansibleUser.getSshUserPassword()) && isNullOrBlank(ansibleUser.getSshPrivateKey())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Ansible user has no password or private key");
        }

    }

    private boolean isNullOrBlank(String s) {
        return s == null || s.isBlank();
    }
}
