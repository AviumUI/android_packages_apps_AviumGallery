# Preserve Kotlin metadata and coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Application & Activity entry points
-keep public class org.avium.gallery.GalleryApplication
-keep public class org.avium.gallery.GalleryActivity

# Keep ViewModel constructors
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Keep ExifInterface internals
-keep class androidx.exifinterface.media.ExifInterface { *; }

# Keep Compose runtime internals
-keep class androidx.compose.runtime.** { *; }
