# ARTHEX private signed updates

One-time migration: generate a permanent release signing key on a trusted device, store an offline backup, then add the two repository Actions secrets. Never paste the key or password into chat or commit them. Existing CI debug APKs cannot update to the new signing certificate. Save your Upstox token privately before uninstalling old debug build; install the signed release, not the debug artifact.

With JDK keytool installed, run in a private directory:
    umask 077
    keytool -genkeypair -storetype PKCS12 -keystore arthex-release.p12 -alias arthex -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=ARTHEX"
Enter a strong unique password at the prompts. PKCS12 uses the same key and store password. Keep the key and password backed up separately. Encode locally (GNU base64):
    base64 -w 0 arthex-release.p12 > arthex-keystore-base64.txt
Set repository Settings > Secrets and variables > Actions > New repository secret:
- ARTHEX_KEYSTORE_B64: contents of arthex-keystore-base64.txt
- ARTHEX_KEYSTORE_PASSWORD: chosen password
Remove temporary base64 text after secure backup. Run Signed ARTHEX release workflow manually after setup. New versions require increasing both versionCode and versionName in app/build.gradle. Successful signed releases are published to private GitHub Releases, never debug APKs. No overwrite of existing tags.

For phone access create fine-grained personal access token restricted to Arthex-mobile, Contents read-only, with expiry. Enter it only in ARTHEX Settings > Check for app updates. The app checks latest release when the update screen opens, allows manual recheck, validates SHA-256, package, version and current signer before handing APK to Android installer. No secret sent to asset redirect hosts. User confirmation and permission to install unknown apps are required. No automatic background checks in this build. Android enforces signature matching again. No market data uploaded. If update token expires renew it. Signing key loss prevents in-place updates. Do not uninstall a signed build unless necessary; app data would be lost.
