package eu.oberon.oss.app.aw.auth.config;

import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConfiguredArgon2PasswordEncoder implements PasswordEncoder {

    private static final Map<Integer, String> TYPE_NAMES = Map.of(
            Argon2Parameters.ARGON2_d, "argon2d",
            Argon2Parameters.ARGON2_i, "argon2i",
            Argon2Parameters.ARGON2_id, "argon2id"
    );

    private static final Map<String, Integer> TYPES = Map.of(
            "argon2d", Argon2Parameters.ARGON2_d,
            "argon2i", Argon2Parameters.ARGON2_i,
            "argon2id", Argon2Parameters.ARGON2_id
    );

    private static final Pattern ENCODED_PASSWORD = Pattern.compile(
            "^" +
                    "\\$(argon2d|argon2i|argon2id)" +       // Argon 2 type
                    "\\$v=(16|19)" +                        // Version
                    "\\$m=(\\d+),t=(\\d+),p=(\\d+)" +       // Memory, iterations, parallelism
                    "\\$([A-Za-z0-9+/]+={0,2})" +           // Salt
                    "\\$([A-Za-z0-9+/]+={0,2})(?:" +        // Password hash
                    "\\$cs=([A-Za-z0-9._:-]{1,64}))?" +     // character set
                    "$");

    private final Supplier<Argon2SettingsDto> settingsSupplier;
    private final SecureRandom secureRandom = new SecureRandom();

    public ConfiguredArgon2PasswordEncoder(Supplier<Argon2SettingsDto> settingsSupplier) {
        this.settingsSupplier = Objects.requireNonNull(settingsSupplier);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        Objects.requireNonNull(rawPassword);
        Argon2SettingsDto settings = Objects.requireNonNull(settingsSupplier.get());
        int type = argon2Type(settings);
        int version = argon2Version(settings);
        validateParameters(settings, type, version);
        Charset charset = Charset.forName(settings.getArgon2CharacterSet());
        byte[] salt = new byte[settings.getArgon2SaltLength()];
        secureRandom.nextBytes(salt);
        byte[] hash = hash(passwordBytes(rawPassword, charset), salt,
                type, version, settings.getArgon2Iterations(), settings.getArgon2MemoryLimit(),
                settings.getArgon2Parallelism(), settings.getArgon2HashLength());

        return "$%s$v=%d$m=%d,t=%d,p=%d$%s$%s".formatted(
                TYPE_NAMES.get(type),
                version,
                settings.getArgon2MemoryLimit(),
                settings.getArgon2Iterations(),
                settings.getArgon2Parallelism(),
                Base64.getEncoder().withoutPadding().encodeToString(salt),
                Base64.getEncoder().withoutPadding().encodeToString(hash)) + "$cs=" + charset.name();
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
            Charset charset = matcher.group(8) == null
                    ? StandardCharsets.UTF_8
                    : Charset.forName(matcher.group(8));
            if (memory < 8L * parallelism || iterations < 1 || parallelism < 1
                    || salt.length < 8 || expectedHash.length < 4) {
                return false;
            }

            byte[] actualHash = hash(passwordBytes(rawPassword, charset), salt,
                    type, version, iterations, memory, parallelism, expectedHash.length);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException _) {
            return false;
        }
    }

    private static byte[] passwordBytes(CharSequence rawPassword, Charset charset) {
        try {
            ByteBuffer encoded = charset.newEncoder().encode(CharBuffer.wrap(rawPassword));
            byte[] passwordBytes = new byte[encoded.remaining()];
            encoded.get(passwordBytes);
            return passwordBytes;
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("Password cannot be encoded with charset " + charset.name(), exception);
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

    private static int argon2Type(Argon2SettingsDto settings) {
        return switch (Objects.requireNonNull(settings.getArgon2Type())) {
            case ARGON2D -> Argon2Parameters.ARGON2_d;
            case ARGON2I -> Argon2Parameters.ARGON2_i;
            case ARGON2ID -> Argon2Parameters.ARGON2_id;
        };
    }

    private static int argon2Version(Argon2SettingsDto settings) {
        return switch (Objects.requireNonNull(settings.getArgon2Version())) {
            case V1_0 -> Argon2Parameters.ARGON2_VERSION_10;
            case V1_3 -> Argon2Parameters.ARGON2_VERSION_13;
        };
    }

    private static void validateParameters(Argon2SettingsDto settings, int type, int version) {
        if (!TYPE_NAMES.containsKey(type)) {
            throw new IllegalArgumentException("Unsupported Argon2 type: " + settings.getArgon2Type());
        }
        if (version != Argon2Parameters.ARGON2_VERSION_10 && version != Argon2Parameters.ARGON2_VERSION_13) {
            throw new IllegalArgumentException("Unsupported Argon2 version: " + settings.getArgon2Version());
        }
        if (settings.getArgon2Iterations() < 1 || settings.getArgon2Parallelism() < 1
                || settings.getArgon2MemoryLimit() < 8L * settings.getArgon2Parallelism()
                || settings.getArgon2SaltLength() < 8 || settings.getArgon2HashLength() < 4) {
            throw new IllegalArgumentException("Invalid Argon2 encryption parameters");
        }
    }
}