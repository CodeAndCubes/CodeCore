listOf(":core", ":forge-1.7.10").forEach { path ->
	project(path) {
		pluginManager.withPlugin("java") {
			val classes = extensions.getByType(SourceSetContainer::class.java)
				.getByName("main").output.classesDirs
			val verify = tasks.register("verifyJava8Bytecode") {
				group = "verification"
				inputs.files(classes)
				doLast {
					val java8Major = 52
					val newer = classes.asFileTree.matching { include("**/*.class") }.files.filter { file ->
						file.inputStream().use { stream ->
							val head = ByteArray(8)
							stream.read(head) == 8 &&
								((head[6].toInt() and 0xff) shl 8 or (head[7].toInt() and 0xff)) > java8Major
						}
					}
					if (newer.isNotEmpty()) {
						throw GradleException(
							"Bytecode newer than Java 8 in " + path + ":\n" + newer.joinToString("\n"))
					}
				}
			}
			tasks.named("check") {
				dependsOn(verify)
			}
		}
	}
}
