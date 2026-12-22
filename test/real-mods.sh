#!/bin/sh
# Downloads real mods from Modrinth and checks them. Usage: test/real-mods.sh modmedic.jar [FOLDER to keep]
set -e
jar=$(realpath "$1")
dir=${2:-$(mktemp -d)}
get() { # loader version project
    url=$(curl -sfG "https://api.modrinth.com/v2/project/$3/version" -A 'modmedic-test' --data-urlencode "loaders=[\"$1\"]" --data-urlencode "game_versions=[\"$2\"]" |
        python3 -c 'import json,sys; v=json.load(sys.stdin)[0]["files"]; print(next((f for f in v if f["primary"]), v[0])["url"])')
    mkdir -p "$dir/$1"
    curl -sfL -A 'modmedic-test' -o "$dir/$1/$3.jar" "$url"
}
for mod in fabric-api sodium lithium iris modmenu cloth-config placeholder-api ferrite-core; do get fabric 1.21.1 $mod; done
for mod in jei mezzconfig create jade mouse-tweaks; do get neoforge 1.21.1 $mod; done
for mod in jei mezzconfig create jade; do get forge 1.20.1 $mod; done
for loader in fabric neoforge forge; do
    echo "== $loader"
    java -jar "$jar" "$dir/$loader"
done
echo "== without Sodium, with a mod for Forge and one mod twice"
rm "$dir/fabric/sodium.jar"
cp "$dir/fabric/lithium.jar" "$dir/fabric/lithium-old.jar"
cp "$dir/forge/jade.jar" "$dir/fabric/jade-forge.jar"
if java -jar "$jar" "$dir/fabric" > "$dir/out"; then echo "nothing found"; exit 1; fi
cat "$dir/out"
grep -q "^x jade-forge.jar is for Forge" "$dir/out"
grep -q "^x sodium is missing" "$dir/out"
grep -q "^x Lithium is there twice" "$dir/out"
[ "$(grep -c "^x " "$dir/out")" = 3 ]
[ -n "$2" ] || rm -r "$dir"
