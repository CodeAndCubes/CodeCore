plugins {
	`java-library`
	`java-test-fixtures`
}

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(17)
	}
}

repositories {
	mavenLocal()
	maven("https://nexus.gtnewhorizons.com/repository/public/") {
		name = "GTNH Maven"
		mavenContent {
			includeGroup("com.github.GTNewHorizons")
		}
	}
	mavenCentral()
}

val jabel = "com.github.GTNewHorizons:jabel-javac-plugin:1.0.2-GTNH"

dependencies {
	annotationProcessor(jabel)
	testAnnotationProcessor(jabel)
	compileOnly(jabel) {
		isTransitive = false
	}

	compileOnly("com.mrleonardos:codesides:1.1.0")
	compileOnly("com.google.code.gson:gson:2.2.4")
	compileOnly("org.apache.logging.log4j:log4j-api:2.0-beta9")
	implementation("com.electronwill.night-config:core:3.8.3")
	implementation("com.electronwill.night-config:toml:3.8.3")
	implementation("com.twelvemonkeys.imageio:imageio-webp:3.9.4")

	testImplementation(platform("org.junit:junit-bom:5.10.2"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testImplementation("com.mrleonardos:codesides:1.1.0")
	testImplementation("org.ow2.asm:asm-debug-all:5.0.3")
	testImplementation("com.google.code.gson:gson:2.2.4")
	testImplementation("org.apache.logging.log4j:log4j-api:2.0-beta9")
	testImplementation("org.apache.logging.log4j:log4j-core:2.0-beta9")
	testImplementation("org.xerial:sqlite-jdbc:3.45.1.0")
	testImplementation("com.h2database:h2:2.2.224")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")

	testFixturesAnnotationProcessor(jabel)
	testFixturesCompileOnly(jabel) {
		isTransitive = false
	}
	testFixturesImplementation(platform("org.junit:junit-bom:5.10.2"))
	testFixturesImplementation("org.junit.jupiter:junit-jupiter")
}

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
	sourceCompatibility = "17"
	options.release = 8
	options.compilerArgs.add("-Xlint:deprecation")
}

tasks.test {
	useJUnitPlatform()
	if (project.hasProperty("testJdk")) {
		javaLauncher = javaToolchains.launcherFor {
			languageVersion = JavaLanguageVersion.of((project.property("testJdk") as String).toInt())
		}
	}
	testLogging {
		events("failed", "skipped")
	}
}

sourceSets.test {
	runtimeClasspath = sourceSets.main.get().output + runtimeClasspath
}
