plugins {
    alias(libs.plugins.android.application)
}

// Lê a chave e os modelos do arquivo .env
val env: Map<String, String> = rootProject.file(".env").let { file ->
    if (!file.exists()) emptyMap()
    else file.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
        .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim().removeSurrounding("\"") }
}

if (env["OPENROUTER_API_KEY"].isNullOrBlank()) {
    logger.warn("AVISO: .env ausente ou sem OPENROUTER_API_KEY na raiz do projeto. O app vai compilar, mas a IA não vai responder.")
}

fun envField(name: String): String =
    "\"" + (env[name] ?: "").replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.luistech.libratimbum"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.luistech.libratimbum"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "OPENROUTER_API_KEY", envField("OPENROUTER_API_KEY"))
        buildConfigField("String", "OPENROUTER_CHAT_MODEL", envField("OPENROUTER_CHAT_MODEL"))
        buildConfigField("String", "OPENROUTER_EMBEDDING_MODEL", envField("OPENROUTER_EMBEDDING_MODEL"))
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    // Java 11 (o JDK 25 não aceita bem o Java 8)
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.pdfbox.android)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
