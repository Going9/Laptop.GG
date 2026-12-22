plugins {
    `java-library`
}

dependencies {
    api(project(":laptop-taxonomy"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    api(project(":recommendation-contract"))
}
