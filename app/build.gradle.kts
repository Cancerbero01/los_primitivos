import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// El token de solo lectura NUNCA se sube al repositorio:
// - en GitHub Actions llega por el secreto TOKEN_LECTURA
// - en local se puede poner en local.properties como token.lectura=...
val locales = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val tokenLectura: String = System.getenv("TOKEN_LECTURA") ?: locales.getProperty("token.lectura") ?: ""

// Número de versión: en GitHub Actions es el número de ejecución, así cada versión es mayor que la anterior
val versionCi: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

// Clave de firma fija (secretos FIRMA_KEYSTORE_B64 y FIRMA_CLAVE), para que cada versión
// se instale encima de la anterior
val firmaArchivo: String? = System.getenv("FIRMA_ARCHIVO") ?: locales.getProperty("firma.archivo")
val firmaClave: String = System.getenv("FIRMA_CLAVE") ?: locales.getProperty("firma.clave") ?: ""

android {
    namespace = "com.losprimitivos.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.losprimitivos.app"
        minSdk = 26
        targetSdk = 35
        versionCode = versionCi
        versionName = "0.2.$versionCi"
        buildConfigField("String", "REPO", "\"Cancerbero01/los_primitivos\"")
        buildConfigField("String", "TOKEN_LECTURA", "\"$tokenLectura\"")
    }

    signingConfigs {
        if (firmaArchivo != null) {
            create("colla") {
                storeFile = file(firmaArchivo!!)
                storePassword = firmaClave
                keyAlias = "los-primitivos"
                keyPassword = firmaClave
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (firmaArchivo != null) signingConfigs.getByName("colla") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
