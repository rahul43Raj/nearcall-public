plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val backendUrlProp = (project.findProperty("NEARCALL_BACKEND_URL") as String?).orEmpty()
val allowUpiProp = (project.findProperty("NEARCALL_ALLOW_UPI_CHECKOUT") as String?)?.toBooleanStrictOrNull() ?: false
val supportEmailProp = (project.findProperty("NEARCALL_SUPPORT_EMAIL") as String?).orEmpty()
val supportPhoneProp = (project.findProperty("NEARCALL_SUPPORT_PHONE") as String?).orEmpty()

android {
    namespace = "com.ankush.nearcall"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ankush.nearcall"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "DEFAULT_BACKEND_URL", "\"$backendUrlProp\"")
        buildConfigField("boolean", "ALLOW_ALTERNATIVE_UPI", allowUpiProp.toString())
        buildConfigField("boolean", "HAS_GOOGLE_SERVICES", file("google-services.json").exists().toString())
        buildConfigField("String", "SUPPORT_EMAIL", "\"$supportEmailProp\"")
        buildConfigField("String", "SUPPORT_PHONE", "\"$supportPhoneProp\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            manifestPlaceholders["usesCleartextTraffic"] = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            manifestPlaceholders["usesCleartextTraffic"] = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core-model"))
    implementation(project(":core-design"))
    implementation(project(":core-network"))
    implementation(project(":core-calling"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
