pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
    // Applies the correct Loom variant (remap for obfuscated versions, plain for 26.1+)
    id("dev.kikugie.loom-back-compat") version "0.4.3"
}

stonecutter {
    create(rootProject) {
        // Each entry is the version the mod is compiled against. The supported range is
        // set per version by `mod.mc_compat` in stonecutter.properties.toml
        versions("1.21.11", "26.1.2", "26.2", "26.3", "26.4.1")
        vcsVersion = "26.4.1"
    }
}

rootProject.name = "radial"
