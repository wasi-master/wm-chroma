# Settings, palettes and share codes are read by key and by hand-built JSON, never by reflection,
# so R8 may rename freely.
-keepattributes *Annotation*

# Shizuku (and Sui) start ShellUserService in their own process from this APK, by class name, with
# its no-argument constructor. Nothing in the app constructs it, so without this R8 strips the
# constructor and the AIDL methods and the service never binds.
-keep class com.wasimaster.wmchroma.shell.ShellUserService {
    <init>();
    *;
}
