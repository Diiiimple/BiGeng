plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "com.novelstats"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        // 使用本机已安装的 PyCharm 作为 SDK，避免从网络下载几百 MB 的 IDE
        local("D:/Tool/PyCharm Community Edition 2024.3.1.1")
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "com.bigeng.writer"
        name = "笔耕 - 小说写作统计"
        version = "1.0.0"
        description = "笔耕不辍，记录每一天的写作。实时统计小说写作（写字累加、删字扣回），含月历热力图、每日字数、月份累计与章节列表。"
        vendor {
            name = "Bigeng"
        }
        ideaVersion {
            // 243 = 2024.3（与本机编译 SDK 一致，保证 API 兼容）
            // 不设上限，让 2024.3 及以后所有版本的 PyCharm / IntelliJ 系 IDE 都能安装
            sinceBuild = "243"
            untilBuild = "999.*"
        }
    }
    buildSearchableOptions = false
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
