plugins {
	id("net.neoforged.moddev") version "2.0.148"
}

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenLocal()
	mavenCentral()
}

sourceSets.main {
	java.srcDir(rootProject.file("core/src/main/java"))
}

val probe = sourceSets.create("probe")

neoForge {
	version = "21.1.267"
	runs {
		register("server") {
			server()
			gameDirectory = project.file("run/server")
		}
		register("client") {
			client()
			gameDirectory = project.file("run/client")
		}
	}
	mods {
		register("codecore") {
			sourceSet(sourceSets.main.get())
		}
		register("codecoreprobe") {
			sourceSet(probe)
		}
	}
}

neoForge.addModdingDependenciesTo(probe)

dependencies {
	compileOnly("com.mrleonardos:codesides:1.1.0")
	compileOnly("com.twelvemonkeys.imageio:imageio-webp:3.9.4")
	"probeCompileOnly"(sourceSets.main.get().output)
	testImplementation(platform("org.junit:junit-bom:5.10.2"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
}

tasks.test {
	useJUnitPlatform()
}
