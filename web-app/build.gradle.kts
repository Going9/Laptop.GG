import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.testing.Test

plugins {
	id("org.springframework.boot")
}

val testRuntimeClasspath = extensions.getByType<SourceSetContainer>()["test"].runtimeClasspath

tasks.register<JavaExec>("uiServer") {
	group = "verification"
	description = "Run the isolated UI fixture server (test classpath only)."
	dependsOn(tasks.named("testClasses"))
	classpath = testRuntimeClasspath
	mainClass.set("going9.laptopgg.ui.UiTestServer")
}

tasks.named<Test>("test") {
	maxParallelForks = minOf(3, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
}

dependencies {
	implementation(project(":recommendation-engine"))

	implementation(platform("org.springframework.ai:spring-ai-bom:2.1.1"))
	implementation("org.springframework.ai:spring-ai-starter-model-openai")

	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
	implementation("org.springframework.boot:spring-boot-starter-security")
	implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
	implementation("org.springframework.boot:spring-boot-starter-data-jpa")
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	runtimeOnly("org.flywaydb:flyway-database-postgresql")
	implementation("org.springframework.boot:spring-boot-starter-actuator")

	runtimeOnly("org.postgresql:postgresql")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
	testImplementation("org.springframework.boot:spring-boot-starter-security-test")
	testRuntimeOnly("com.h2database:h2")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
