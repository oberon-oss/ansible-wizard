package eu.oberon.oss.app.rest.backend.entity;

import eu.oberon.oss.app.aw.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A table intended to track changes to sensitive Ansible user fields. It will not record the actual value of any changed field, but will record the timestamp,
 * user, field name and the type of the modification
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "ansible_user_field_changes")
public class AnsibleUserFieldChange extends BaseEntity {


    /**
     * The type of modification that occurred to a field.
     *
     * @since 1.0.0
     */
    public enum ModificationType {
        /**
         * previously absent, now populated; also useful for initial credentials at creation.
         *
         * @since 1.0.0
         */
        FIELD_SET,
        /**
         * populated value replaced by a different populated value.
         *
         * @since 1.0.0
         */
        FIELD_MODIFIED,

        /**
         * previously populated, now absent. Normalize blank strings consistently before comparing.
         *
         * @since 1.0.0
         */
        FIELD_CLEARED
    }


    private UUID ansibleUserId;

    private UUID changeId;

    private Instant changedAt;

    private String changedBy;

    private String fieldName;

    @Enumerated(EnumType.STRING)
    private ModificationType modificationType;

}
