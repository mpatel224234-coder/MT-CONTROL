plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace="com.mtcontrol.agent"; compileSdk=35
 defaultConfig { applicationId="com.mtcontrol.agent"; minSdk=26; targetSdk=35; versionCode=4; versionName="1.0.0-babu-alpha" }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
}