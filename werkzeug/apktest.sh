#!/bin/bash
# Prueft den Bytecode aus der fertigen APK, nicht den Quelltext.
cd ~/tc; . env.sh
B=$HOME/tc/st/cfg:$HOME/tc/stub/out:$(ls roblibs/*.jar | sed "s#^#$HOME/tc/#" | tr '\n' ':')
rm -rf st/t; mkdir -p st/t
java -cp "$HOME/tc/d2j/lib/*" com.googlecode.dex2jar.tools.Dex2jarCmd -f -o jars/new.jar ~/tiefenlicht/build/tiefenlicht.apk 2>&1 | grep -v Picked
javac --release 17 -nowarn -Xlint:-options -cp jars/new.jar:$B:$ANDROID_JAR -d st/t ~/tiefenlicht/test/*.java 2>&1 | grep -v -E 'Picked|Note'
