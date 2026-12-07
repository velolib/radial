// Shared build script, evaluated once for every version in settings.gradle.kts.
// Per-version values come from stonecutter.properties.toml
plugins {
    // Applies the correct Loom variant for the Minecraft version
    id("dev.kikugie.loom-back-compat")
    id("me.modmuss50.mod-publish-plugin")
    `maven-publish`
}

// Don't set `group` here, Stonecutter needs the version projects to keep their own
version = "${property("mod.version")}+${sc.current.version}"
base.archivesName = property("mod.id") as String

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    else -> JavaVersion.VERSION_21
}

repositories {
    mavenCentral()

    exclusiveContent {
        forRepository {
            maven("https://api.modrinth.com/maven") { name = "Modrinth" }
        }
        filter {
            includeGroup("maven.modrinth")
        }
    }
    exclusiveContent {
        forRepository {
            maven("https://maven.quiltmc.org/repository/release") { name = "Quilt" }
        }
        filter {
            includeGroup("org.quiltmc.parsers")
        }
    }
    exclusiveContent {
        forRepository {
            maven("https://maven.fallenbreath.me/releases") { name = "Fallen's Maven" }
        }
        filter {
            includeGroup("me.fallenbreath")
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Applies Mojang mappings on obfuscated versions
    loomx.applyMojangMappings()

    // Use `mod{dependency type}` even on 26.1+, loom-back-compat converts them
    modImplementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")

    modImplementation("maven.modrinth:modmenu:${property("deps.modmenu")}")

    modCompileOnly("maven.modrinth:yacl:${property("deps.yacl")}")
    modLocalRuntime("maven.modrinth:yacl:${property("deps.yacl")}")

    modCompileOnly("maven.modrinth:malilib:${property("deps.malilib")}")
    modLocalRuntime("maven.modrinth:malilib:${property("deps.malilib")}")

    // Remapped mods lose their nested jars in the dev environment, so YACL and MaLiLib need their libraries
    // added back on obfuscated versions
    if (sc.current.parsed < "26.1") {
        localRuntime("org.quiltmc.parsers:json:0.2.1")
        localRuntime("org.quiltmc.parsers:gson:0.2.1")
        modLocalRuntime("me.fallenbreath:conditional-mixin-fabric:0.6.4")
    }
}

loom {
    // Obfuscated versions need the class tweaker in the named namespace
    accessWidenerPath = rootProject.file(
            if (sc.current.parsed >= "26.1") "src/main/resources/radial.classtweaker"
            else "src/main/resources/radial-named.classtweaker")

    runConfigs.all {
        // Shares the run directory between versions
        runDirectory = rootProject.file("run")
    }
}

java {
    // Loom will automatically attach sourcesJar to a RemapSourcesJar task and to the "build" task
    // if it is present.
    // If you remove this line, sources will not be generated.
    withSourcesJar()

    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release = requiredJava.majorVersion.toInt()
    }

    processResources {
        val props = mapOf(
            "version" to project.version.toString(),
            "minecraft" to project.property("mod.mc_compat").toString(),
            "loader" to project.property("deps.fabric_loader").toString(),
            "java" to requiredJava.majorVersion,
            "yacl" to project.property("deps.yacl").toString(),
            "modmenu" to project.property("deps.modmenu").toString(),
        )
        inputs.properties(props)

        filesMatching(listOf("fabric.mod.json", "*.mixins.json")) {
            expand(props)
        }

        // Ships the version's class tweaker as the one fabric.mod.json points to
        if (sc.current.parsed >= "26.1") {
            exclude("radial-named.classtweaker")
        } else {
            exclude("radial.classtweaker")
            filesMatching("radial-named.classtweaker") { name = "radial.classtweaker" }
        }
    }

    withType<Jar>().configureEach {
        val archivesName = base.archivesName.get()
        inputs.property("archivesName", archivesName)

        from(rootProject.file("LICENSE")) {
            rename { "${it}_$archivesName" }
        }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds the mod jar and copies it to the root `build/libs/`"

        // loomx.modJar is the jar task of the applied Loom variant
        from(loomx.modJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs"))
    }
}

// Publishes the jar to Modrinth, see .github/workflows/build.yml.
// Without a token it's a dry run, which only prints what would be uploaded
publishMods {
    file = loomx.modJar.flatMap { it.archiveFile }
    displayName = "Radial v${property("mod.version")} for Minecraft ${sc.current.version}"
    version = project.version.toString()
    changelog = providers.environmentVariable("CHANGELOG").orElse("")
    type = if (providers.environmentVariable("PRERELEASE").orNull == "true") BETA else STABLE
    modLoaders.add("fabric")
    dryRun = providers.environmentVariable("MODRINTH_TOKEN").orNull == null

    modrinth {
        projectId = "g52fu7eA"
        accessToken = providers.environmentVariable("MODRINTH_TOKEN")
        minecraftVersions.add(sc.current.version)

        requires("fabric-api")
        optional("yacl", "modmenu")
    }
}

// configure the maven publication
publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            groupId = project.property("mod.group").toString()
            artifactId = project.property("mod.id").toString()
            from(components["java"])
        }
    }

    // See https://docs.gradle.org/current/userguide/publishing_maven.html for information on how to set up publishing.
    repositories {
        // Add repositories to publish to here.
        // Notice: This block does NOT have the same function as the block in the top level.
        // The repositories here will be used for publishing your artifact, not for
        // retrieving dependencies.
    }
}
