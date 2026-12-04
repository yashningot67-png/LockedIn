plugins{id("com.android.application");id("org.jetbrains.kotlin.android")}

// ZARVIS on-device AI switch.
// true  = includes Google LiteRT-LM (local AI model, no API key, no cost).
// false = ZARVIS runs in basic (template) mode with no external library.
// If the GitHub build ever fails because of the AI library, change this to false, upload this one file, build again.
val withAI = false

android{
 namespace="com.lockedin";compileSdk=34
 defaultConfig{applicationId="com.lockedin";minSdk=26;targetSdk=34;versionCode=1;versionName="1.0"}
 signingConfigs{getByName("debug"){storeFile=file("debug.keystore");storePassword="android";keyAlias="androiddebugkey";keyPassword="android"}}
 compileOptions{sourceCompatibility=JavaVersion.VERSION_17;targetCompatibility=JavaVersion.VERSION_17}
 kotlinOptions{jvmTarget="17";freeCompilerArgs=freeCompilerArgs+listOf("-Xskip-metadata-version-check","-Xskip-prerelease-check")}
 sourceSets{getByName("main"){java.srcDir(if(withAI)"src/ai/java" else "src/noai/java")}}
 packaging{resources{excludes+=setOf("META-INF/DEPENDENCIES","META-INF/LICENSE*","META-INF/NOTICE*","META-INF/AL2.0","META-INF/LGPL2.1","META-INF/INDEX.LIST")}}
}
dependencies{
 if(withAI){implementation("com.google.ai.edge.litertlm:litertlm-android:latest.release")}
}
if(withAI){tasks.configureEach{if(name.endsWith("AarMetadata")){enabled=false}}}
