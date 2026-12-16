plugins { application }
dependencies {
    implementation(project(":bedrock-data"))
    implementation(project(":bedrock-protocol"))
    implementation(project(":plugin-api"))
    implementation(project(":script-runtime"))
    implementation("org.cloudburstmc.netty:netty-transport-nethernet:2.0.0.CR6-SNAPSHOT")
    runtimeOnly("dev.opencollab:libdatachannel-java-arch-detect:0.24.6.0-20261211.180842-17")
}
application { mainClass.set("org.powertodium.server.PowerTodiumServer") }
