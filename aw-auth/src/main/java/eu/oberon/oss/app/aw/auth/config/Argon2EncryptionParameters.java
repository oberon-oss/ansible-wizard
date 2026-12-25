package eu.oberon.oss.app.aw.auth.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Component
@ConfigurationProperties(prefix = "aw.auth.encryption.argon2")
@Getter
public class Argon2EncryptionParameters {
    private final int argon2Type;
    private final int argon2Version;
    private final int argon2Iterations;
    private final int argon2MemoryLimit;
    private final int argon2Parallelism;
    private final int argon2SaltLength;
    private final int argon2HashLength;
    private final Charset argon2CharSet;


    @Autowired
    public Argon2EncryptionParameters(Environment environment) {

        argon2Type = environment.getProperty("aw.auth.encryption.argon2.type", Integer.class, Argon2Parameters.ARGON2_id);
        argon2Version = environment.getProperty("aw.auth.encryption.argon2.version", Integer.class, Argon2Parameters.ARGON2_VERSION_13);
        argon2Iterations = environment.getProperty("aw.auth.encryption.argon2.iterations", Integer.class, 20);
        argon2MemoryLimit = environment.getProperty("aw.auth.encryption.argon2.memory.limit", Integer.class, 1024);
        argon2Parallelism = environment.getProperty("aw.auth.encryption.argon2.parallelism", Integer.class, 8);
        argon2SaltLength = environment.getProperty("aw.auth.encryption.argon2.salt.length", Integer.class, 16);
        argon2HashLength = environment.getProperty("aw.auth.encryption.argon2.hash.length", Integer.class, 48);
        String charSet = environment.getProperty("aw.auth.encryption.argon2.char.set", StandardCharsets.UTF_8.name());
        argon2CharSet = Charset.forName(charSet);

        LOGGER.debug("""
                        
                        ---- Encryption Parameters ----
                        argon2Type        : {}
                        argon2Version     : {}
                        argon2Iterations  : {}
                        argon2MemoryLimit : {}
                        argon2Parallelism : {}
                        argon2SaltLength  : {}
                        argon2HashLength  : {}
                        argon2CharSet     : {}
                        -------------------------------
                        """,
                ARGON_TYPES.get(argon2Type),
                ARGON_VERSIONS.get(argon2Version),
                argon2Iterations,
                argon2MemoryLimit,
                argon2Parallelism,
                argon2SaltLength,
                argon2HashLength,
                argon2CharSet);
    }

    private static final Map<Integer, String> ARGON_TYPES = Map.of(0, "Argon2d", 1, "Argon2i", 2, "Argon2id");
    private static final Map<Integer, String> ARGON_VERSIONS = Map.of(0x10, "Argon2_10", 0x13, "Argon2_13");
}
