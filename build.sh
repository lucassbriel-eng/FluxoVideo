#!/bin/bash
set -eu
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
J=$ANDROID_HOME/platforms/android-35/android.jar
D=$(mktemp -d)
trap 'rm -rf "$D"' EXIT
mkdir -p "$D"/{gen,classes,dex}
aapt2 compile --dir res -o "$D/r.zip"
aapt2 link --manifest AndroidManifest.xml -I "$J" --java "$D/gen" -A assets -o "$D/app.apk" "$D/r.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 -cp "$J:lib/webkit.jar" -d "$D/classes" src/*.java $(find "$D/gen" -name '*.java')
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$D/classes:$J" -d "$D/test" tests/Verify.java
java -ea -cp "$D/test:$D/classes:$J" br.app.lumeguard.beta11.Verify
d8 --min-api 29 --lib "$J" --output "$D/dex" lib/webkit.jar lib/Pair.class $(find "$D/classes" -name '*.class')
zip -qj "$D/app.apk" "$D/dex/classes.dex"
zipalign -f 4 "$D/app.apk" "$D/a.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KSPASS --v4-signing-enabled false --out Lume-1.1-beta.apk "$D/a.apk"
apksigner verify --verbose Lume-1.1-beta.apk
