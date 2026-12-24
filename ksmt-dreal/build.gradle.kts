plugins {
    id("io.ksmt.ksmt-base")
}

dependencies {
    api(project(":ksmt-core"))
    testImplementation(project(":ksmt-z3"))
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            addKsmtPom()
            addSourcesAndJavadoc(project)
            signKsmtPublication(project)
        }
    }
}
