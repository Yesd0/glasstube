# NewPipeExtractor uses Mozilla Rhino JS engine for signature deobfuscation
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**

# Keep NewPipeExtractor models
-keep class org.schabi.newpipe.extractor.** { *; }
