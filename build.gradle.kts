plugins {
	java
	id("org.springframework.boot") version "4.2.0"
	id("io.spring.dependency-management") version "1.1.7"
	id("io.openapiprocessor.openapi-processor") version "2026.2"
}

group = "com.asmln"
version = "0.0.1-SNAPSHOT"

val mockitoAgent = configurations.create("mockitoAgent")

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-actuator")
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-validation")

	implementation("org.apache.tika:tika-core:4.2.0")

	testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")

	//--- БД
	implementation("org.springframework.boot:spring-boot-starter-jdbc")
	runtimeOnly("org.postgresql:postgresql")
	testImplementation("org.springframework.boot:spring-boot-starter-jdbc-test")
	testImplementation("org.springframework.boot:spring-boot-testcontainers")
	testImplementation("org.testcontainers:testcontainers-postgresql")
	//---

	//--- БД миграция
	implementation("org.springframework.boot:spring-boot-starter-flyway")
	runtimeOnly("org.flywaydb:flyway-database-postgresql")
	//---

	mockitoAgent("net.bytebuddy:byte-buddy-agent") {
		isTransitive = false
	}
}

openapiProcessor {
    apiPath(layout.projectDirectory.file("doc/susek.openapi.yaml").asFile.path)
    process("spring") {
        processor("io.openapiprocessor:openapi-processor-spring:2026.3.2")
        targetDir(layout.buildDirectory.dir("generated/openapi").get().asFile.absolutePath)
        prop(
            "mapping",
            layout.projectDirectory.file("src/main/resources/openapi/mapping.yaml").asFile.absolutePath
        )
    }
}

sourceSets {
    main {
        java {
            srcDir(layout.buildDirectory.dir("generated/openapi"))
        }
    }
}

tasks.named("compileJava") {
    dependsOn(tasks.named("processSpring"))
}

tasks.withType<Test>().configureEach {
	useJUnitPlatform()
	jvmArgumentProviders.add(CommandLineArgumentProvider {
		listOf("-Xshare:off", "-javaagent:${mockitoAgent.singleFile.absolutePath}")
	})
}
