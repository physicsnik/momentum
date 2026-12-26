import java.awt.*
import java.awt.image.BufferedImage
import java.awt.geom.Path2D
import javax.imageio.ImageIO
import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.xx.minitasks"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xx.minitasks"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "1.7"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = file("release.jks")
            storePassword = "minitasks_release_pass"
            keyAlias = "minitasks"
            keyPassword = "minitasks_release_pass"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.fragment:fragment-ktx:1.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.glance:glance-material3:1.2.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.register("generatePlayStoreAssets") {
    doLast {
        val outputDir = file("$projectDir/play_store_assets")
        if (!outputDir.exists()) outputDir.mkdirs()

        val artifactsDir = file("C:/Users/xie_x/AppData/Local/Google/AndroidStudio2026.2.3/projects/dailytick.27a93e65/.artifacts/cfb8816e-87a8-447a-9f77-6ecca5ec9cba")
        if (!artifactsDir.exists()) artifactsDir.mkdirs()

        // 1. App Icon 512x512
        val iconImg = BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB)
        val g2 = iconImg.createGraphics()
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

        g2.paint = GradientPaint(0f, 0f, Color(0x0F, 0x17, 0x2A), 512f, 512f, Color(0x1E, 0x1B, 0x4B))
        g2.fillRect(0, 0, 512, 512)

        val cx = 256.0
        val cy = 256.0

        g2.color = Color(0x1E, 0x29, 0x3B)
        g2.fillOval((cx - 215.0).toInt(), (cy - 215.0).toInt(), 430, 430)

        g2.stroke = BasicStroke(56f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g2.paint = GradientPaint(50f, 50f, Color(0x63, 0x66, 0xF1), 462f, 462f, Color(0x14, 0xB8, 0xA6))
        g2.drawOval((cx - 164.0).toInt(), (cy - 164.0).toInt(), 328, 328)

        g2.color = Color(0x0F, 0x17, 0x2A)
        g2.fillOval((cx - 112.0).toInt(), (cy - 112.0).toInt(), 224, 224)

        g2.color = Color(0x06, 0xB6, 0xD4, 89)
        g2.stroke = BasicStroke(20f)
        g2.drawOval((cx - 133.0).toInt(), (cy - 133.0).toInt(), 266, 266)

        g2.color = Color.WHITE
        val scale = 512.0 / 108.0
        val path = Path2D.Double()
        path.moveTo(48.0 * scale, 63.2 * scale)
        path.lineTo(38.8 * scale, 54.0 * scale)
        path.lineTo(35.6 * scale, 57.2 * scale)
        path.lineTo(48.0 * scale, 69.6 * scale)
        path.lineTo(74.4 * scale, 43.2 * scale)
        path.lineTo(71.2 * scale, 40.0 * scale)
        path.closePath()
        g2.fill(path)
        g2.dispose()

        val iconFile1 = File(outputDir, "app_icon_512.png")
        val iconFile2 = File(artifactsDir, "app_icon_512.png")
        ImageIO.write(iconImg, "png", iconFile1)
        ImageIO.write(iconImg, "png", iconFile2)

        // 2. Feature Graphic 1024x500
        val featImg = BufferedImage(1024, 500, BufferedImage.TYPE_INT_RGB)
        val fg = featImg.createGraphics()
        fg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        fg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
        fg.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)

        fg.paint = GradientPaint(0f, 0f, Color(0x09, 0x09, 0x0B), 1024f, 500f, Color(0x1E, 0x1B, 0x4B))
        fg.fillRect(0, 0, 1024, 500)

        fg.color = Color(0x63, 0x66, 0xF1, 40)
        fg.fillOval(-100, -100, 500, 500)
        fg.color = Color(0x14, 0xB8, 0xA6, 35)
        fg.fillOval(700, 200, 500, 500)

        fg.color = Color(0x1E, 0x29, 0x3B)
        fg.fillRoundRect(580, 85, 380, 330, 24, 24)

        fg.color = Color.WHITE
        fg.font = Font("SansSerif", Font.BOLD, 22)
        fg.drawString("Today's Focus", 615, 135)

        fg.color = Color(0x31, 0x2E, 0x81)
        fg.fillRoundRect(820, 110, 115, 32, 16, 16)
        fg.color = Color(0x81, 0x8C, 0xF8)
        fg.font = Font("SansSerif", Font.BOLD, 14)
        fg.drawString("5 Streak", 835, 131)

        val rowColors = arrayOf(Color(0x14, 0xB8, 0xA6), Color(0x63, 0x66, 0xF1), Color(0x47, 0x55, 0x69))
        val rowTexts = arrayOf("Morning Meditation", "Deep Work (2 hrs)", "Evening Workout")
        for (i in 0..2) {
            val y = 160 + i * 75
            fg.color = Color(0x0F, 0x17, 0x2A)
            fg.fillRoundRect(610, y, 320, 60, 16, 16)
            fg.color = rowColors[i]
            if (i < 2) fg.fillOval(630, y + 18, 24, 24) else fg.drawOval(630, y + 18, 24, 24)
            fg.color = Color(0x94, 0xA3, 0xB8)
            fg.font = Font("SansSerif", Font.PLAIN, 16)
            fg.drawString(rowTexts[i], 670, y + 36)
        }

        fg.color = Color.WHITE
        fg.font = Font("SansSerif", Font.BOLD, 48)
        fg.drawString("DailyTick", 160, 180)

        fg.color = Color(0x1E, 0x29, 0x3B)
        fg.fillRoundRect(70, 130, 70, 70, 16, 16)
        fg.color = Color(0x63, 0x66, 0xF1)
        fg.drawOval(85, 145, 40, 40)

        fg.color = Color(0x94, 0xA3, 0xB8)
        fg.font = Font("SansSerif", Font.PLAIN, 22)
        fg.drawString("Minimalist & Neural Habit Tracking", 70, 240)

        fg.color = Color(0x64, 0x74, 0x8B)
        fg.font = Font("SansSerif", Font.PLAIN, 16)
        fg.drawString("Build better habits, stay focused, and achieve your goals.", 70, 280)

        fg.dispose()
        val featFile1 = File(outputDir, "feature_graphic_1024.png")
        val featFile2 = File(artifactsDir, "feature_graphic_1024.png")
        ImageIO.write(featImg, "png", featFile1)
        ImageIO.write(featImg, "png", featFile2)
        println("Generated Play Store assets successfully in ${outputDir.absolutePath} and ${artifactsDir.absolutePath}")
    }
}
