package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.entity.BaseEntity;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.Arrays;
import java.util.Collection;

/**
 * Generic mapper interface for mapping between entity and DTO objects.
 *
 * @param <E> the entity type
 * @param <D> the DTO type
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public interface GenericMapper<E extends BaseEntity, D> {
    /**
     * Converts an entity to a DTO.
     *
     * @param entity the entity to convert
     *
     * @return the converted DTO
     *
     * @since 1.0.0
     */
    D toDTO(E entity);

    /**
     * Converts a DTO to an entity.
     *
     * @param dto the DTO to convert
     *
     * @return the converted entity
     *
     * @since 1.0.0
     */
    E toEntity(D dto);

    /**
     * Converts an array of DTOs to a collection of entities.
     *
     * @param dtoArray the array of DTOs to convert
     *
     * @return the converted collection of entities
     *
     * @since 1.0.0
     */
    default Collection<E> toEntities(D[] dtoArray) {
        return toEntities(Arrays.asList(dtoArray));
    }

    /**
     * Converts an array of entities to a collection of DTOs.
     *
     * @param entityArray the array of entities to convert
     *
     * @return the converted collection of DTOs
     *
     * @since 1.0.0
     */
    default Collection<D> toDTOs(E[] entityArray) {
        return toDTOs(Arrays.asList(entityArray));
    }

    /**
     * Converts a collection of entities to a collection of DTOs.
     *
     * @param entityCollection the collection of entities to convert
     *
     * @return the converted collection of DTOs
     *
     * @since 1.0.0
     */
    default Collection<D> toDTOs(Collection<E> entityCollection) {
        return entityCollection.stream().map(this::toDTO).toList();
    }

    /**
     * Converts a collection of DTOs to a collection of entities.
     *
     * @param dtoCollection the collection of DTOs to convert
     *
     * @return the converted collection of entities
     *
     * @since 1.0.0
     */
    default Collection<E> toEntities(Collection<D> dtoCollection) {
        return dtoCollection.stream().map(this::toEntity).toList();
    }

    /**
     * Updates an entity with the values from a DTO.
     * <p>
     * Note: the id field will be ignored.
     *
     * @param dto    the DTO containing the updated values
     * @param entity the entity to update
     *
     * @since 1.0.0
     */
    @Mapping(target = "id", ignore = true)
    void updateEntity(D dto, @MappingTarget E entity);
}
