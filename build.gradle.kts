plugins {
    java
}

group = "id.zeno"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Change this to the exact Paper API version for your server (check https://docs.papermc.io)
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25)) // 26.x needs Java 25+
}

tasks.jar {
    archiveFileName.set("ZenoWelcome.jar")
}
