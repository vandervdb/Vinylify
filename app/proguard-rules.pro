# Les AAR Spotify embarquent leurs propres règles consommateur.
-keep class com.spotify.** { *; }
-dontwarn com.spotify.**

# Crashlytics : numéros de ligne et noms d'exception exploitables dans les rapports.
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception
