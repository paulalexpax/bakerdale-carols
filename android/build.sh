set -e
cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf build; mkdir -p build/cls
mkdir -p assets; cp ../index.html assets/index.html
javac -nowarn -source 8 -target 8 -bootclasspath $J -d build/cls $(find src -name '*.java') 2>&1 | grep -v -i 'warning\|Picked' || true
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/cls 2>&1 | grep -v Picked || true
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J -F build/u.apk
(cd build && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 build/u.apk build/a.apk
[ -f key/carol.keystore ] || { mkdir -p key; openssl rand -hex 12 > key/password.txt; keytool -genkeypair -keystore key/carol.keystore -storetype PKCS12 -alias carol -keyalg RSA -keysize 2048 -validity 12000 -dname "CN=Bakerdale carol songs" -storepass "$(cat key/password.txt)" 2>/dev/null; }
apksigner sign --ks key/carol.keystore --ks-pass file:key/password.txt --out ../bakerdale-carol.apk build/a.apk
