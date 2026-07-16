plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
    id("maven-publish")
}

val KEY_PAGE_NAME = "pageName"

kotlin {

    ohosArm64 {
        binaries.sharedLib(){
            freeCompilerArgs += "-Xadd-light-debug=enable"
        }
        val main by compilations.getting
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation("com.tencent.kuikly-open:core:${Version.getKuiklyOhosVersion()}")
                implementation("com.tencent.kuikly-open:core-annotations:${Version.getKuiklyOhosVersion()}")
                implementation("com.tencent.kuiklybase:KuiklyLocation:0.0.1-2.0.21-KBA-010")
                implementation(project(":KuiklyMap"))

            }
        }
    }
}

group = "com.example.myapplication"
version = System.getenv("kuiklyBizVersion") ?: "1.0.0"

publishing {
    repositories {
        maven {
            credentials {
                username = System.getenv("mavenUserName") ?: ""
                password = System.getenv("mavenPassword") ?: ""
            }
            rootProject.properties["mavenUrl"]?.toString()?.let { url = uri(it) }
        }
    }
}

ksp {
    arg(KEY_PAGE_NAME, getPageName())
}

dependencies {
    add("kspOhosArm64", "com.tencent.kuikly-open:core-ksp:${Version.getKuiklyOhosVersion()}")
}

fun getPageName(): String {
    return (project.properties[KEY_PAGE_NAME] as? String) ?: ""
}