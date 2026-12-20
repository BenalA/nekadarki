// Yalnızca -Pproyika.coreOnly ile kullanılır (Android SDK gerektirmez).
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
