package going9.laptopgg.config;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordHasherTest {
    @Test
    void utf8BytePasswordHashesAndAuthenticatesWithoutTruncation() {
        PasswordHasher hasher = new PasswordHasher(
                new PasswordHashProperties(PasswordHashProperties.MIN_BCRYPT_STRENGTH));
        String password = "가".repeat(12) + UUID.randomUUID();
        String hash = hasher.hash(password);
        assertThat(hasher.matches(password, hash)).isTrue();
        assertThat(hasher.matches(password.substring(0, password.length() - 1) + "!", hash)).isFalse();
    }

    @Test
    void hashesAndVerifiesPasswordWithConfiguredBcryptStrength() {
        PasswordHasher hasher = new PasswordHasher(
                new PasswordHashProperties(PasswordHashProperties.MIN_BCRYPT_STRENGTH));
        String hash = hasher.hash("secret");
        assertThat(hasher.matches("secret", hash)).isTrue();
        assertThat(hasher.matches("wrong", hash)).isFalse();
    }

    @Test
    void bcryptStrengthIsBoundedToOperationalRange() {
        assertThat(new PasswordHashProperties(1).normalizedBcryptStrength())
                .isEqualTo(PasswordHashProperties.MIN_BCRYPT_STRENGTH);
        assertThat(new PasswordHashProperties(31).normalizedBcryptStrength())
                .isEqualTo(PasswordHashProperties.MAX_BCRYPT_STRENGTH);
    }
}
