plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose"); id("com.google.devtools.ksp") }
android {
    namespace = "com.daily.tracker"; compileSdk = 35
    defaultConfig { applicationId = "com.daily.tracker"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0" }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-ktx:2.6.1"); ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
android {
    signingConfigs { getByName("debug") { storeFile = file("debug.p12"); storePassword = "android"; keyAlias = "key"; keyPassword = "android" } }
    defaultConfig { versionCode = 2; versionName = "2.0" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
android { defaultConfig { versionCode = 3; versionName = "3.0" } }
android { defaultConfig { versionCode = 4; versionName = "4.0" }; testOptions { unitTests { isIncludeAndroidResources = true } } }
dependencies { testImplementation("org.robolectric:robolectric:4.14.1"); testImplementation("androidx.test:core:1.6.1") }
android { defaultConfig { versionCode = 5; versionName = "5.0" } }
dependencies { implementation("androidx.compose.animation:animation") }
