# bubblePhone's own R8 rules for the release build.

# LiteRT (the on-phone person cut-out) reaches these classes, their fields and methods from its native code by name, so
# R8 must neither remove nor rename them. Its own consumer rules may already cover this; this keeps it certain.
-keep class org.tensorflow.lite.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
