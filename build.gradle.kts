plugins {
    `java-library`
    `maven-publish`
}

val minecraftVersion = "26.3"

repositories {
    mavenCentral()

    maven {
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }

    maven {
        url = uri("https://maven.enginehub.org/repo/")
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$minecraftVersion.build.277-stable")
    compileOnly("com.sk89q.worldguard:worldguard-bukkit:7.0.22")
    compileOnly("com.sk89q.worldedit:worldedit-bukkit:7.4.6")
}

group = "dev.tacker"
version = "1.7"
description = "MountAMate"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
    withJavadocJar()
    withSourcesJar()
}

tasks {
    compileJava {
        options.encoding = Charsets.UTF_8.name()
        options.release.set(25)
    }

    compileTestJava {
        options.encoding = Charsets.UTF_8.name()
        options.release.set(25)
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("passed", "skipped", "failed")
        }
    }

    javadoc {
        options.encoding = Charsets.UTF_8.name() // We want UTF-8 for everything
    }

    processResources {
        val metadata = mapOf(
            "finalversion" to "${project.version} ($minecraftVersion)",
            "mcapi" to minecraftVersion
        )
        inputs.properties(metadata)
        filesMatching("plugin.yml") {
            expand(metadata)
        }
    }

    jar {
        archiveFileName.set("${project.name}.jar")
    }
}
publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}


