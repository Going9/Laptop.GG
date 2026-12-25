package going9.laptopgg.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.security.password")
public class PasswordHashProperties {
    public static final int DEFAULT_BCRYPT_STRENGTH = 10;
    public static final int MIN_BCRYPT_STRENGTH = 4;
    public static final int MAX_BCRYPT_STRENGTH = 16;

    private int bcryptStrength = DEFAULT_BCRYPT_STRENGTH;

    public PasswordHashProperties() {
    }

    public PasswordHashProperties(int bcryptStrength) {
        this.bcryptStrength = bcryptStrength;
    }

    public int getBcryptStrength() {
        return bcryptStrength;
    }

    public void setBcryptStrength(int bcryptStrength) {
        this.bcryptStrength = bcryptStrength;
    }

    public int normalizedBcryptStrength() {
        return Math.max(MIN_BCRYPT_STRENGTH, Math.min(MAX_BCRYPT_STRENGTH, bcryptStrength));
    }
}
