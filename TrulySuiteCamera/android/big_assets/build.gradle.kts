// The Camera's install-time Play asset pack (the user chose it, 2026-12-16:
// "Keep Camera offline: Play asset packs", over adding INTERNET): the
// transcriber's Whisper model, photo search's and the sensitive check's
// models and the place names, about 316 MB, out of the bundle's base module
// (Play's 200 MB per-device download limit). Play installs it with the app;
// the app downloads nothing. Only the Play bundle has it: the APK
// (trulysuite.com) still carries every file in its base.
//
// src/ is made at each bundle build by
// packages/truly_play_asset_pack/flutter_asset_pack.gradle.kts (applied in
// app/build.gradle.kts, which names the files) and kept out of git.
plugins {
    id("com.android.asset-pack")
}

assetPack {
    packName.set("big_assets")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}
