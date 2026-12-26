set -eu
echo "26a7a785cb83a203cc58bfe5ec5ed5a6cfce8deffff9e0e8b43b9aa00966b826  Lume-1.0-fonte.zip" | sha256sum -c -
unzip -oq Lume-1.0-fonte.zip 'lib/*' 'assets/*.txt' 'assets/LICENSE-*'
