package eu.oberon.oss.app.aw;

import eu.oberon.oss.app.aw.entity.AuditedEntityTestFixture;
import eu.oberon.oss.app.aw.entity.BaseEntityTestFixture;
import eu.oberon.oss.app.aw.entity.VersionedAuditedEntityTestFixture;
import eu.oberon.oss.app.aw.entity.VersionedEntityTestFixture;
import eu.oberon.oss.app.aw.repository.AuditedEntityTestRepository;
import eu.oberon.oss.app.aw.repository.BaseEntityTestRepository;
import eu.oberon.oss.app.aw.repository.VersionedAuditedEntityTestRepository;
import eu.oberon.oss.app.aw.repository.VersionedEntityTestRepository;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackageClasses = {
        BaseEntityTestFixture.class,
        VersionedEntityTestFixture.class,
        AuditedEntityTestFixture.class,
        VersionedAuditedEntityTestFixture.class
})
@EnableJpaRepositories(basePackageClasses = {
        BaseEntityTestRepository.class,
        VersionedEntityTestRepository.class,
        AuditedEntityTestRepository.class,
        VersionedAuditedEntityTestRepository.class
})
public class CommonJpaTestApplication {
}
