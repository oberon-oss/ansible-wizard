package eu.oberon.oss.app.aw.auth.config;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConfiguredArgon2PasswordEncoder implements PasswordEncoder {

    private static final Map<Integer, String> TYPE_NAMES = Map.of(
            Argon2Parameters.ARGON2_d, "argon2d",
            Argon2Parameters.ARGON2_i, "argon2i",
            Argon2Parameters.ARGON2_id, "argon2id");
    private static final Map<String, Integer> TYPES = Map.of(
            "argon2d", Argon2Parameters.ARGON2_d,
            "argon2i", Argon2Parameters.ARGON2_i,
            "argon2id", Argon2Parameters.ARGON2_id);
    private static final Pattern ENCODED_PASSWORD = Pattern.compile(
            "^\\$(argon2d|argon2i|argon2id)\\$v=(16|19)\\$m=(\\d+),t=(\\d+),p=(\\d+)\\$([A-Za-z0-9+/]+={0,2})\\$([A-Za-z0-9+/]+={0,2})$");

    private final Argon2EncryptionParameters parameters;
    private final SecureRandom secureRandom = new SecureRandom();

    public ConfiguredArgon2PasswordEncoder(Argon2EncryptionParameters parameters) {
        this.parameters = Objects.requireNonNull(parameters);
        validateParameters();
    }

    @Override
    public String encode(CharSequence rawPassword) {
        Objects.requireNonNull(rawPassword);
        byte[] salt = new byte[parameters.getArgon2SaltLength()];
        secureRandom.nextBytes(salt);
        byte[] hash = hash(rawPassword.toString().getBytes(parameters.getArgon2CharSet()), salt,
                parameters.getArgon2Type(), parameters.getArgon2Version(), parameters.getArgon2Iterations(),
                parameters.getArgon2MemoryLimit(), parameters.getArgon2Parallelism(), parameters.getArgon2HashLength());

        return "$%s$v=%d$m=%d,t=%d,p=%d$%s$%s".formatted(
                TYPE_NAMES.get(parameters.getArgon2Type()),
                parameters.getArgon2Version(),
                parameters.getArgon2MemoryLimit(),
                parameters.getArgon2Iterations(),
                parameters.getArgon2Parallelism(),
                Base64.getEncoder().withoutPadding().encodeToString(salt),
                Base64.getEncoder().withoutPadding().encodeToString(hash));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }

        Matcher matcher = ENCODED_PASSWORD.matcher(encodedPassword);
        if (!matcher.matches()) {
            return false;
        }

        try {
            int type = TYPES.get(matcher.group(1));
            int version = Integer.parseInt(matcher.group(2));
            int memory = Integer.parseInt(matcher.group(3));
            int iterations = Integer.parseInt(matcher.group(4));
            int parallelism = Integer.parseInt(matcher.group(5));
            byte[] salt = Base64.getDecoder().decode(matcher.group(6));
            byte[] expectedHash = Base64.getDecoder().decode(matcher.group(7));
            if (memory < 8L * parallelism || iterations < 1 || parallelism < 1
                    || salt.length < 8 || expectedHash.length < 4) {
                return false;
            }

            byte[] actualHash = hash(rawPassword.toString().getBytes(parameters.getArgon2CharSet()), salt,
                    type, version, iterations, memory, parallelism, expectedHash.length);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException _) {
            return false;
        }
    }

    @SuppressWarnings("java:S107") // Internally used only - not worth the effort of re-writing
    private byte[] hash(byte[] password, byte[] salt, int type, int version, int iterations,
                        int memory, int parallelism, int hashLength) {
        Argon2Parameters argon2Parameters = new Argon2Parameters.Builder(type)
                .withVersion(version)
                .withIterations(iterations)
                .withMemoryAsKB(memory)
                .withParallelism(parallelism)
                .withSalt(salt)
                .build();
        Argon2BytesGenerator generator = new Argon2BytesGenerator();
        generator.init(argon2Parameters);
        byte[] hash = new byte[hashLength];
        generator.generateBytes(password, hash);
        return hash;
    }

    private void validateParameters() {
        if (!TYPE_NAMES.containsKey(parameters.getArgon2Type())) {
            throw new IllegalArgumentException("Unsupported Argon2 type: " + parameters.getArgon2Type());
        }
        if (parameters.getArgon2Version() != Argon2Parameters.ARGON2_VERSION_10
                && parameters.getArgon2Version() != Argon2Parameters.ARGON2_VERSION_13) {
            throw new IllegalArgumentException("Unsupported Argon2 version: " + parameters.getArgon2Version());
        }
        if (parameters.getArgon2Iterations() < 1 || parameters.getArgon2Parallelism() < 1
                || parameters.getArgon2MemoryLimit() < 8L * parameters.getArgon2Parallelism()
                || parameters.getArgon2SaltLength() < 8 || parameters.getArgon2HashLength() < 4) {
            throw new IllegalArgumentException("Invalid Argon2 encryption parameters");
        }
    }
}