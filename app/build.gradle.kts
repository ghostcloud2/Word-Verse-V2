plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "com.wordverse.game"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.wordverse.game"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val signingValues = listOf("WORDVERSE_KEYSTORE", "WORDVERSE_STORE_PASSWORD",
                "WORDVERSE_KEY_ALIAS", "WORDVERSE_KEY_PASSWORD").associateWith { providers.environmentVariable(it).orNull }
            if (signingValues.values.none { it.isNullOrBlank() }) {
                signingConfig = signingConfigs.create("ownerUpload") {
                    storeFile = file(signingValues.getValue("WORDVERSE_KEYSTORE")!!)
                    storePassword = signingValues.getValue("WORDVERSE_STORE_PASSWORD")
                    keyAlias = signingValues.getValue("WORDVERSE_KEY_ALIAS")
                    keyPassword = signingValues.getValue("WORDVERSE_KEY_PASSWORD")
                }
            }
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(project(":engine"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material)
    implementation(libs.compose.preview)
    implementation(libs.activity)
    implementation(libs.lifecycle.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.splash)
    implementation(libs.media)
    add("debugImplementation", libs.ads)
    add("debugImplementation", libs.ump)
    add("debugImplementation", libs.compose.tooling)
    add("debugImplementation", libs.compose.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.test.core)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.android.test)
}
