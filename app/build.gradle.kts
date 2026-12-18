plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // فاز ۴: پردازش‌گر annotation پکیج Room — با Kotlin 1.9.20 سازگار است.
    // (مهاجرت بعدی به KSP فقط تعویض همین پلاگین + room-compiler به configuration مربوطه است)
    id("kotlin-kapt")
}

android {
    namespace = "tax.app.mehdighobadi"
    compileSdk = 34

    defaultConfig {
        applicationId = "tax.app.mehdighobadi"
        minSdk = 24
        targetSdk = 34
        // فاز ۶: هم‌ترازی نسخه با انتشار رسمی v1.0.0
        // versionCode 3 تا روی دستگاه‌هایی که build های آزمایشی قبلی (کد ۱ و ۲) را دارند
        // به‌روزرسانی مستقیم نصب شود (downgrade ممکن نیست).
        versionCode = 3
        versionName = "1.0.0"

        // فاز ۲-ب-نهایی: آدرس پایه API از BuildConfig خوانده می‌شود؛
        // برای Staging فقط همین مقدار عوض می‌شود، نه کد
        buildConfigField("String", "API_BASE_URL", "\"https://mytx.ir/api/v1/\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // فاز ۶: امضای release با کلید debug تا APK روی دستگاه نصب شود.
            // برای انتشار استور، این خط باید با keystore اختصاصی جایگزین شود.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    packaging {
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.viewpager2:viewpager2:1.0.0")
    implementation("androidx.fragment:fragment-ktx:1.6.2")

    // ---------- لایه شبکه (فاز ۲-ب) ----------
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06") // EncryptedSharedPreferences
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // ---------- فاز ۴: کش محلی قوانین (Room) ----------
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
}
