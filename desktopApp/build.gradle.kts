import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "app.nexus.desktop.MainKt"
        // sqlite-jdbc and Skiko load native libraries, which newer JDKs warn about.
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }
}
