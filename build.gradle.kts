plugins {
    kotlin("jvm") version "2.4.0"
    id("net.fabricmc.fabric-loom") version "1.17-SNAPSHOT"
    id("com.google.devtools.ksp") version "2.2.10-2.0.2"
    id("me.owdding.auto-mixins") version "1.0.10"
}

group = "cat.mona"
version = "1.0.0"

repositories {
    mavenCentral()
    fun scopedMaven(url: String, vararg paths: String) = maven(url) { content { paths.forEach(::includeGroupAndSubgroups) } }

    scopedMaven("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1", "me.djtheredstoner")
    scopedMaven("https://maven.teamresourceful.com/repository/maven-public/", "tech.thatgravyboat", "me.owdding")
    scopedMaven("https://repo.hypixel.net/repository/Hypixel", "net.hypixel")
    scopedMaven("https://api.modrinth.com/maven", "maven.modrinth")
}

dependencies {
    minecraft("net.mojang:minecraft:26.2")
    implementation("net.fabricmc:fabric-loader:0.19.3")
    api("tech.thatgravyboat:skyblock-api:4.2.4") {
        capabilities { requireCapability("tech.thatgravyboat:skyblock-api-26.2") }
    }

    implementation("net.fabricmc:fabric-language-kotlin:1.13.12+kotlin.2.4.0")
    implementation("net.fabricmc.fabric-api:fabric-api:0.154.2+26.2")

    runtimeOnly("me.djtheredstoner:DevAuth-fabric:1.2.2")

    testImplementation(kotlin("test"))
}

loom {
    accessWidenerPath.set(layout.projectDirectory.file("src/main/resources/skyblock-world-exporter.classTweaker"))
}

kotlin {
    jvmToolchain(25)
}

tasks.test {
    useJUnitPlatform()
}

autoMixins {
    mixinPackage = "cat.mona.skycat.mixins"
}