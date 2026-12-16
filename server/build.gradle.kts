plugins {
    application
}

dependencies {
    implementation(project(":bedrock-data"))
    implementation(project(":plugin-api"))
    implementation(project(":script-runtime"))
}

application {
    mainClass.set("org.powertodium.server.PowerTodiumServer")
}
