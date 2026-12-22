import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.sqldelight)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    }
    android {
        namespace = "app.nexus.core"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.sqldelight.runtime)
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
        }
        // Code that needs the Java class library, which Windows and Android both have.
        val jvmShared = create("jvmShared") {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.fsrs)
            }
        }
        jvmMain {
            dependsOn(jvmShared)
            dependencies {
                implementation(libs.sqldelight.driver.jvm)
                implementation(libs.pdfbox)
            }
        }
        androidMain {
            dependsOn(jvmShared)
            dependencies {
                implementation(libs.sqldelight.driver.android)
            }
        }
    }
}

sqldelight {
    databases {
        create("NexusDatabase") {
            packageName = "app.nexus.core.database"
            // The numbered .sqm files are the only definition of the schema.
            deriveSchemaFromMigrations = true
        }
    }
}

tasks.withType<Test>().configureEach {
    // sqlite-jdbc loads a native library, which newer JDKs warn about.
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
