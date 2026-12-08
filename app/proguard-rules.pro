# NewPipe extractor relies on Rhino + reflection.
-keep class org.mozilla.javascript.** { *; }
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn javax.annotation.**
-dontwarn edu.umd.cs.findbugs.annotations.**
