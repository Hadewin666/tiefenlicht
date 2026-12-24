export ANDROID_JAR=$(ls ~/tc/sdk/android-all-15*.jar) ANDROID_RES=$(ls ~/tc/sdk/android-all-13*.jar) R8_JAR=~/tc/r8.jar KEY=~/tc/key.jks PASS=$(cat ~/tc/key.pass)
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(which javac))))
