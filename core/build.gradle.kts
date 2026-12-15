import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Lógica propia de Doable sin Android (captura rápida, vistas, filtros): se prueba en la JVM.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.obsidian.bridge)
    testImplementation(libs.junit)
}
