plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val sharedAppVersion = file("../../../VERSION").readText().trim()
val sharedVersionParts = sharedAppVersion.split('.').map { part ->
    part.toIntOrNull() ?: error("Invalid VERSION component '$part' in '$sharedAppVersion'")
}
require(sharedVersionParts.size == 2) { "VERSION must use MAJOR.MINOR format: '$sharedAppVersion'" }
val sharedAppVersionCode = sharedVersionParts[0] * 10000 + sharedVersionParts[1]
require(sharedAppVersionCode > 0) { "VERSION must produce a positive Android versionCode" }
android {
    namespace = "com.falloutlondon.companion"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.falloutlondon.companion"
        minSdk = 26
        targetSdk = 37
        versionCode = sharedAppVersionCode
        versionName = sharedAppVersion
        buildConfigField("boolean", "IS_TV", "false")
    }
    flavorDimensions += "device"
    productFlavors {
        create("mobile") {
            dimension = "device"
        }
        create("tv") {
            dimension = "device"
            applicationIdSuffix = ".tv"
            minSdk = 23
            buildConfigField("boolean", "IS_TV", "true")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    sourceSets["main"].kotlin.srcDir("../../../Shared/kotlin")
    sourceSets["test"].kotlin.srcDir("../../../Shared/test")
    sourceSets["main"].assets.srcDir("../../../Assets/Maps")
    sourceSets["main"].assets.srcDir("../../../Assets/Demo")
    sourceSets["main"].res.srcDir(layout.buildDirectory.dir("generated/companion/main").get().asFile)
    sourceSets["tv"].res.srcDir(layout.buildDirectory.dir("generated/companion/tv").get().asFile)
    val prepareCompanionResources = tasks.register<Sync>("prepareCompanionResources") {
        into(layout.buildDirectory.dir("generated/companion"))
        from("../../../Assets/Branding/FalloutCompanion.png") {
            into("main/drawable-nodpi")
            rename { "app_icon.png" }
        }
        from("../../../Assets/Branding/TVBanner.png") {
            into("tv/drawable-xhdpi")
            rename { "tv_banner.png" }
        }
        from("../../../Assets/Audio/menu_navigate.wav") { into("main/raw") }
    }
    tasks.named("preBuild").configure { dependsOn(prepareCompanionResources) }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("org.json:json:20250517")
    testImplementation("junit:junit:4.13.2")
}
