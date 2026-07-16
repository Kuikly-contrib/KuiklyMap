import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
}

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}
val tencentMapSdkKey = localProperties.getProperty("mapsdk.key", "")

android {
    namespace = "com.example.myapplication"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 24
        targetSdk = 30
        versionCode = 1
        versionName = "1.0"
        manifestPlaceholders["TencentMapSDK_KEY"] = tencentMapSdkKey
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":KuiklyMapAndroid"))

    implementation("com.tencent.kuikly-open:core:${Version.getKuiklyVersion()}")

    implementation("androidx.recyclerview:recyclerview:1.2.1")
    implementation("androidx.appcompat:appcompat:1.3.1")

    implementation("com.squareup.picasso:picasso:2.71828")

    implementation("androidx.core:core-ktx:1.6.0")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
    implementation("com.github.bumptech.glide:glide:4.12.0")
    implementation("com.tencent.map:tencent-map-vector-sdk:6.12.0.260611.2117a645.209828299")
    implementation("com.tencent.openmap:foundation:0.9.1.6875646")
    implementation("com.tencent.map:sdk-utilities:1.0.12")
    annotationProcessor("com.github.bumptech.glide:compiler:4.12.0")
    implementation("com.tencent.kuiklybase:KuiklyLocationAndroid:0.0.1-2.1.21")
}