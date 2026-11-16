// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    //noinspection AndroidGradlePluginVersion
    id("com.android.application") version "8.9.1" apply false
    // tCar（Compose）移植：Kotlin 版本与依赖树里的 kotlin-stdlib 2.2.0 对齐，
    // Compose 编译器插件必须与 Kotlin 同版本。
    id("org.jetbrains.kotlin.android") version "2.2.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0" apply false
}