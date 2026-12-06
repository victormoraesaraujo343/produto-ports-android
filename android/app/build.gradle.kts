plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.ports.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.ports.launcher"
        minSdk = 29
        targetSdk = 35
        versionCode = 18
        versionName = "2.7.0"
        manifestPlaceholders["nomeDoApp"] = "Ports"
    }

    buildTypes {
        // instala ao lado do app publicado: a chave de debug muda de PC pra PC
        debug { applicationIdSuffix = ".dev"; manifestPlaceholders["nomeDoApp"] = "Ports dev" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // por enquanto, assinado com a chave de debug: quem já tem o app de teste atualiza sem desinstalar
            signingConfig = signingConfigs.getByName("debug")
        }
        // igual ao release, instalada ao lado do app antigo pra testar no aparelho
        create("previa") { initWith(getByName("release")); applicationIdSuffix = ".v2"; manifestPlaceholders["nomeDoApp"] = "Ports 2"; matchingFallbacks += "release" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    // o leitor do IGDB usa org.json, que no Android é stub nos testes da JVM
    testOptions { unitTests.isReturnDefaultValues = true }

    buildFeatures {
        compose = true
        buildConfig = true // BuildConfig.DEBUG: catálogo de teste em debug (CatalogoOnline)
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
}
