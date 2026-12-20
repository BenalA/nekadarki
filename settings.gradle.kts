pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Proyika"

include(":core")
// Android SDK olmayan ortamlarda yalnızca iş mantığını derlemek için: ./gradlew -Pproyika.coreOnly :core:test
// (Bu modda kök derleme dosyası Android eklentisini yüklemeyen build-core.gradle.kts olur.)
if (providers.gradleProperty("proyika.coreOnly").isPresent) {
    rootProject.buildFileName = "build-core.gradle.kts"
} else {
    include(":app")
}
