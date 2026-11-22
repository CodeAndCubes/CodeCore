pluginManagement {
	repositories {
		maven {
			name = "GTNH Maven"
			url = uri("https://nexus.gtnewhorizons.com/repository/public/")
			mavenContent {
				includeGroup("com.gtnewhorizons")
				includeGroupByRegex("com\\.gtnewhorizons\\..+")
			}
		}
		maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
		gradlePluginPortal()
		mavenCentral()
		mavenLocal()
	}
}

plugins {
	id("com.gtnewhorizons.gtnhsettingsconvention") version "2.0.29"
}

rootProject.name = "CodeCore"

include("core", "forge-1.7.10", "neoforge-1.21.1")

gradle.beforeProject {
	buildscript.repositories {
		gradlePluginPortal()
		mavenCentral()
	}
}
