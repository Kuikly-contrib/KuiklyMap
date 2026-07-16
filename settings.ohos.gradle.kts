pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
        mavenLocal()
        maven {
            url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
        }
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        mavenLocal()
        maven {
            url = uri("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
        }
    }
}

rootProject.name = "MyApplication"

val buildFileName = "build.ohos.gradle.kts"
rootProject.buildFileName = buildFileName

include(":shared")
include(":KuiklyLocation")
include(":KuiklyMap")
// KuiklyLocation 已独立为单独项目：KuiklyLocation_New/
project(":shared").buildFileName = buildFileName
project(":KuiklyLocation").buildFileName = "build.ohos.gradle.kts"
project(":KuiklyMap").buildFileName = "build.ohos.gradle.kts"