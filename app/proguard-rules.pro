# Radio One keeps its own code as it is: the app is small, and some parts are found by name (the player service, receivers).
-keep class com.radioechoes.app.** { *; }

# Optional pieces that some libraries mention but the app does not use.
-dontwarn com.google.re2j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.jspecify.**
-dontwarn org.jetbrains.annotations.**
