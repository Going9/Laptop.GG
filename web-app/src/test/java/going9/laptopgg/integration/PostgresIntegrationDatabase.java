package going9.laptopgg.integration;

final class PostgresIntegrationDatabase {
    private static final String DEFAULT_DATABASE_URL = "jdbc:postgresql://localhost:5432/laptopgg_test";
    private static final String DEFAULT_USERNAME = "laptopgg";
    private static final String DEFAULT_PASSWORD = "laptopgg";

    private PostgresIntegrationDatabase() {
    }

    static String jdbcUrl() {
        return envOrDefault("POSTGRES_INTEGRATION_JDBC_URL", DEFAULT_DATABASE_URL);
    }

    static String username() {
        return envOrDefault("POSTGRES_INTEGRATION_USERNAME", DEFAULT_USERNAME);
    }

    static String password() {
        return envOrDefault("POSTGRES_INTEGRATION_PASSWORD", DEFAULT_PASSWORD);
    }

    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
