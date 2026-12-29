-optimizationpasses 5
-dontskipnonpubliclibraryclassmembers
-allowaccessmodification
-dontpreverify

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature
-keepattributes *Annotation*

-dontnote **
-dontwarn ru.radiationx.**

# okio
-keep class sun.misc.Unsafe { *; }
-dontwarn java.nio.file.*
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn okio.**
-dontnote okio.**

# OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

-dontwarn javax.inject.**
-dontwarn javax.annotation.**

-adaptclassstrings
