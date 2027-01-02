// Truly Play asset pack (the user chose it, 2026-12-16, for Truly Suite
// Camera: "Keep Camera offline: Play asset packs"): the one copy of how an
// app's big Flutter assets leave the base module of its Play bundle for an
// INSTALL-TIME Play asset pack, so the base stays under Play's 200 MB
// download limit while nothing is downloaded by the app itself (no
// INTERNET: Play installs the pack together with the app).
//
// How it works, and why no Dart code changes:
// - The packages keep declaring their files as Flutter assets, as now, so
//   an APK (flutter build apk: assembleRelease) and every app that does not
//   opt in carry them in their base exactly as before.
// - Only when Gradle was asked for a bundle (flutter build appbundle:
//   bundleRelease) the files named are left out of the base's merged
//   assets (copyFlutterAssets<Variant>), and synced from the Flutter build's
//   own flutter_assets into the pack module's src/main/assets/flutter_assets
//   (the asset-pack plugin reads that one folder, nothing else).
// - Play installs an install-time pack as a split APK of the app, and
//   Android adds a split's assets to the app's AssetManager. The engine reads
//   every rootBundle asset through that AssetManager under flutter_assets/
//   (no AssetManifest check), so rootBundle.load('packages/...') finds the
//   file in the pack just as in the base: the same keys, the same code.
//
// Use, in the app's android/app/build.gradle.kts (TrulySuiteCamera is the
// first):
//   android { assetPacks.add(":big_assets") }
//   extra["trulyAssetPack.project"] = ":big_assets"
//   extra["trulyAssetPack.paths"] = listOf(
//       "packages/truly_transcriber/assets/whisper/**", ...)
//   apply(from = "../../../packages/truly_play_asset_pack/flutter_asset_pack.gradle.kts")
// with the pack module included in settings.gradle.kts and its own
// build.gradle.kts (plugin com.android.asset-pack, deliveryType
// install-time); its src/ is made by this script and kept out of git.
// Paths are relative to flutter_assets/; each must match at least one file,
// or the bundle build stops (a renamed asset would otherwise vanish from
// both the base and the pack).

val packPath = extra["trulyAssetPack.project"] as String
@Suppress("UNCHECKED_CAST")
val packPaths = extra["trulyAssetPack.paths"] as List<String>
val packAssets = File(rootProject.project(packPath).projectDir, "src/main/assets")

// The variants a bundle was asked for: bundleRelease -> Release. An APK
// build asks for none, so nothing below changes it.
val bundledVariants = gradle.startParameter.taskNames
    .map { it.substringAfterLast(':') }
    .filter { it.startsWith("bundle") && it.length > "bundle".length }
    .map { it.removePrefix("bundle") }
    .toSet()

for (variant in bundledVariants) {
    val stageName = "stagePlayAssetPack$variant"
    val compileName = "compileFlutterBuild$variant"
    val stage = tasks.register<Sync>(stageName) {
        description = "The big Flutter assets of $variant into the Play asset pack $packPath."
        dependsOn(compileName)
        from(provider {
            File(tasks.getByName(compileName).property("assetsDirectory") as String)
        }) {
            packPaths.forEach { include(it) }
            into("flutter_assets")
        }
        into(packAssets)
        doLast {
            val staged = fileTree(File(packAssets, "flutter_assets"))
            val missing = packPaths.filter { path -> staged.matching { include(path) }.isEmpty }
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "Play asset pack $packPath: no Flutter asset matches $missing. " +
                        "Fix trulyAssetPack.paths in the app's build.gradle.kts."
                )
            }
        }
    }
    // Out of the base module (the Flutter plugin's Copy into the merged
    // assets; its root excludes reach the flutter_assets spec within)...
    tasks.named { it == "copyFlutterAssets$variant" }.configureEach {
        val copy = this as Copy
        packPaths.forEach { copy.exclude("flutter_assets/$it") }
    }
    // ...and into the pack before the bundle reads it (AGP's
    // assetPack<Variant>PreBundleTask; the pack's folder is published as a
    // plain directory, so Gradle cannot see this order by itself).
    tasks.named {
        it != stageName &&
            it.contains("assetPack", ignoreCase = true) &&
            it.contains(variant)
    }.configureEach { dependsOn(stage) }
    logger.lifecycle("Play asset pack $packPath ($variant bundle): $packPaths leave the base.")
}
